package dev.alexjl.samazama.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.alexjl.samazama.api.fetchShelf
import dev.alexjl.samazama.data.Book
import dev.alexjl.samazama.data.BookPage
import dev.alexjl.samazama.data.BookShelf
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.random.Random

class HomeViewModel(
    session: Session = SessionStore,
    private val sync: ReadingSync = SyncStore,
    private val fetch: suspend (userId: Int, shelf: BookShelf, page: Int) -> BookPage = ::fetchShelf,
    private val randomIndex: (until: Int) -> Int = { Random.nextInt(it) }
) : ViewModel() {
    private var latestReadBookOnly by mutableStateOf<Result<Book?>?>(Result.success(null))
    private var wishPickOnly by mutableStateOf<Result<Book?>?>(Result.success(null))
    var latestReadBook by mutableStateOf<Result<BookWithProgress?>?>(Result.success(null))
        private set
    var wishPick by mutableStateOf<Result<BookWithProgress?>?>(Result.success(null))
        private set

    init {
        viewModelScope.launch {
            snapshotFlow { session.profile?.id to session.shelvesVersion }
                .distinctUntilChanged()
                .collectLatest { (userId, _) ->
                    if (userId == null) {
                        latestReadBookOnly = Result.success(null)
                        wishPickOnly = Result.success(null)
                        return@collectLatest
                    }
                    latestReadBookOnly = latestReadBookOnly?.takeIf { it.getOrNull() != null }
                    wishPickOnly = wishPickOnly?.takeIf { it.getOrNull() != null }
                    coroutineScope {
                        launch {
                            latestReadBookOnly = loadResult(TAG, "Failed to load the latest read book") {
                                fetch(userId, BookShelf.READ, 1).books.firstOrNull()
                            }
                        }
                        launch {
                            wishPickOnly = loadResult(TAG, "Failed to pick a book to read") { pickWish(userId) }
                        }
                    }
                }
        }
        withProgress({ latestReadBookOnly }, completed = true) { latestReadBook = it }
        withProgress({ wishPickOnly }, completed = false) { wishPick = it }
    }

    private fun withProgress(
        book: () -> Result<Book?>?,
        completed: Boolean,
        set: (Result<BookWithProgress?>?) -> Unit
    ) {
        viewModelScope.launch {
            snapshotFlow { book() to sync.loggedIn }
                .distinctUntilChanged()
                .collectLatest { (result, loggedIn) ->
                    set(result?.map { it?.let { book -> BookWithProgress(book, completed = completed) } })
                    val current = result?.getOrNull()
                    if (current != null && loggedIn) {
                        sync.progress(current.id).collect {
                            set(Result.success(BookWithProgress(current, it, completed)))
                        }
                    }
                }
        }
    }

    private suspend fun pickWish(userId: Int): Book? {
        val first = fetch(userId, BookShelf.WISH, 1)
        if (first.books.isEmpty()) return null
        val perPage = first.books.size
        val index = randomIndex(maxOf(first.totalCount, perPage))
        val page = (index / perPage + 1).coerceAtMost(maxOf(first.pageCount, 1))
        val books = if (page == 1) first.books else fetch(userId, BookShelf.WISH, page).books
        return books.getOrNull(index % perPage) ?: books.lastOrNull() ?: first.books.last()
    }

    private companion object {
        const val TAG = "HomeViewModel"
    }
}
