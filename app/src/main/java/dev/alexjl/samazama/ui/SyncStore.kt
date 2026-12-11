package dev.alexjl.samazama.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import dev.alexjl.samazama.BuildConfig
import dev.alexjl.samazama.api.ProgressUnit
import dev.alexjl.samazama.api.SignInRedirect
import dev.alexjl.samazama.api.SyncAuthProvider
import dev.alexjl.samazama.api.SyncTokens
import dev.alexjl.samazama.api.SyncedProgress
import dev.alexjl.samazama.api.completeGoogleSignIn
import dev.alexjl.samazama.api.fetchBook
import dev.alexjl.samazama.api.recordPagesRead
import dev.alexjl.samazama.api.saveShelf
import dev.alexjl.samazama.api.startGoogleSignIn
import dev.alexjl.samazama.api.subscribeToBook
import dev.alexjl.samazama.api.subscribeToBooks
import dev.alexjl.samazama.api.subscribeToRecentBooks
import dev.alexjl.samazama.api.toBookShelf
import dev.alexjl.samazama.api.toSyncedShelf
import dev.alexjl.samazama.data.Book
import dev.alexjl.samazama.data.BookShelf
import dev.alexjl.samazama.data.loadPendingSignInState
import dev.alexjl.samazama.data.loadSyncTokens
import dev.alexjl.samazama.data.savePendingSignInState
import dev.alexjl.samazama.data.saveSyncTokens
import dev.convex.android.ConvexClient
import dev.convex.android.ConvexClientWithAuth
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class ReadingProgress(
    val unit: ProgressUnit,
    val read: Int,
    val total: Int
) {
    val fraction: Float
        get() = if (total > 0) (read.toFloat() / total).coerceIn(0f, 1f) else 0f

    fun pagesRead(pageCount: Int): Int = when (unit) {
        ProgressUnit.PAGES -> read.coerceAtMost(pageCount)
        ProgressUnit.CHARACTERS -> (fraction * pageCount).roundToInt()
    }
}

data class BookWithProgress(
    val book: Book,
    val progress: ReadingProgress? = null,
    val completed: Boolean = false
)

interface ReadingSync {
    val loggedIn: Boolean
    fun progress(bookId: Int): Flow<ReadingProgress?>
    suspend fun setPagesRead(bookId: Int, pagesRead: Int, totalPages: Int)
    suspend fun setShelf(bookId: Int, shelf: BookShelf?, aliasIds: List<Int>)
    fun statuses(bookIds: List<Int>): Flow<Map<Int, ReadingStatus>>
}

private fun SyncedProgress.toReadingProgress() = ReadingProgress(unit, read, total)

object SyncStore : ReadingSync {
    private const val TAG = "SyncStore"
    private val scope = MainScope()

    @Volatile
    private var tokens: SyncTokens? = null
    private var persistTokens: (SyncTokens?) -> Unit = {}

    // Auth calls go through their own client: the signed-in client asks for tokens while it
    // reconnects, and must not wait on itself for them.
    private val authClient by lazy { ConvexClient(BuildConfig.CONVEX_URL) }
    private val client by lazy {
        ConvexClientWithAuth(
            BuildConfig.CONVEX_URL,
            SyncAuthProvider(authClient, scope, loadTokens = { tokens }, saveTokens = ::setTokens)
        )
    }

    override var loggedIn by mutableStateOf(false)
        private set
    var loggingIn by mutableStateOf(false)
        private set
    var logInFailed by mutableStateOf(false)
        private set
    var lastReadBook by mutableStateOf<Result<BookWithProgress?>?>(Result.success(null))
        private set

    private var lastReadBookJob: Job? = null
    private val bookCache = mutableMapOf<Int, Book>()

    fun load(context: Context) {
        if (tokens != null) return
        val appContext = context.applicationContext
        persistTokens = { saveSyncTokens(appContext, it) }
        tokens = loadSyncTokens(appContext)
        loggedIn = tokens != null
        if (loggedIn) resumeSession()
    }

    private fun setTokens(newTokens: SyncTokens?) {
        tokens = newTokens
        persistTokens(newTokens)
        loggedIn = newTokens != null
    }

    private fun resumeSession() {
        lastReadBook = null
        scope.launch {
            client.loginFromCache()
                .onSuccess { watchLastReadBook() }
                .onFailure {
                    Log.e(TAG, "Failed to resume the session: ${it.message}")
                    lastReadBook = Result.failure(it)
                }
        }
    }

    private fun watchLastReadBook() {
        lastReadBookJob?.cancel()
        lastReadBookJob = scope.launch {
            client.subscribeToRecentBooks(limit = 1)
                .catch {
                    Log.e(TAG, "Last read book subscription failed: ${it.message}")
                    emit(Result.failure(it))
                }
                .collectLatest { result ->
                    lastReadBook = result
                        .onFailure { Log.e(TAG, "Failed to load the last read book: ${it.message}") }
                        .map { recent ->
                            recent.firstOrNull()?.let { latest ->
                                cachedBook(latest.bookmeterId)
                                    ?.let { BookWithProgress(it, latest.progress?.toReadingProgress()) }
                            }
                        }
                }
        }
    }

    private suspend fun cachedBook(bookId: Int): Book? =
        bookCache[bookId]
            ?: loadResult(TAG, "Failed to load book $bookId") { fetchBook(bookId) }
                .getOrNull()
                ?.also { bookCache[bookId] = it }

    override fun progress(bookId: Int): Flow<ReadingProgress?> =
        client.subscribeToBook(bookId)
            .onEach { result -> result.onFailure { Log.e(TAG, "Failed to load reading progress: ${it.message}") } }
            .filter { it.isSuccess }
            .map { result ->
                result.getOrNull()?.progress?.toReadingProgress()
            }
            .catch { Log.e(TAG, "Reading progress subscription failed: ${it.message}") }

    override suspend fun setPagesRead(bookId: Int, pagesRead: Int, totalPages: Int) =
        client.recordPagesRead(bookId, pagesRead, totalPages)

    override suspend fun setShelf(bookId: Int, shelf: BookShelf?, aliasIds: List<Int>) =
        client.saveShelf(bookId, shelf?.toSyncedShelf(), aliasIds)

    override fun statuses(bookIds: List<Int>): Flow<Map<Int, ReadingStatus>> =
        client.subscribeToBooks(bookIds)
            .onEach { result -> result.onFailure { Log.e(TAG, "Failed to load reading statuses: ${it.message}") } }
            .filter { it.isSuccess }
            .map { result ->
                result.getOrThrow().associate { book ->
                    book.bookmeterId to ReadingStatus(
                        progress = book.progress?.toReadingProgress(),
                        shelf = book.shelf?.toBookShelf(),
                        lastReadAt = book.lastReadAt
                    )
                }
            }
            .catch { Log.e(TAG, "Reading status subscription failed: ${it.message}") }

    fun logIn(context: Context) {
        if (loggingIn) return
        val appContext = context.applicationContext
        loggingIn = true
        logInFailed = false
        scope.launch {
            loadResult(TAG, "Failed to start sign-in") { authClient.startGoogleSignIn() }
                .onSuccess { signIn ->
                    savePendingSignInState(appContext, signIn.state)
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, signIn.url.toUri()))
                    } catch (e: ActivityNotFoundException) {
                        Log.e(TAG, "No browser to sign in with: ${e.message}")
                        logInFailed = true
                    }
                }
                .onFailure { logInFailed = true }
            loggingIn = false
        }
    }

    fun completeLogIn(context: Context, redirect: SignInRedirect) {
        val appContext = context.applicationContext
        val state = loadPendingSignInState(appContext)
        savePendingSignInState(appContext, null)
        if (redirect !is SignInRedirect.Code || state == null) {
            Log.e(TAG, "Sign-in did not complete: $redirect")
            logInFailed = true
            return
        }
        loggingIn = true
        logInFailed = false
        scope.launch {
            loadResult(TAG, "Failed to complete sign-in") { authClient.completeGoogleSignIn(redirect.code, state) }
                .onSuccess {
                    setTokens(it)
                    resumeSession()
                }
                .onFailure { logInFailed = true }
            loggingIn = false
        }
    }

    fun logOut(context: Context) {
        logInFailed = false
        if (tokens == null) return
        val appContext = context.applicationContext
        loggedIn = false
        lastReadBookJob?.cancel()
        lastReadBook = Result.success(null)
        scope.launch { client.logout(appContext) }
    }
}
