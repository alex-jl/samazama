package dev.alexjl.samazama.api

import android.net.Uri
import dev.alexjl.samazama.BuildConfig
import dev.alexjl.samazama.data.BookShelf
import dev.convex.android.ConvexClient
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import java.io.IOException

private const val SYNC_APP_RETURN_URL = "${BuildConfig.CONVEX_SITE_URL}/oauth/app-return"

private const val SYNC_SOURCE = "samazama"

private const val SIGN_IN_REDIRECT_SCHEME = "samazama"
private const val SIGN_IN_REDIRECT_HOST = "oauth"
private const val SIGN_IN_CODE_PARAM = "convexAuthCode"
private const val SIGN_IN_ERROR_PARAM = "convexAuthError"

class SyncServerException(message: String) : IOException(message)

@Serializable
data class GoogleSignIn(@SerialName("redirect") val url: String, val state: String)

data class SyncTokens(
    val accessToken: String,
    val refreshToken: String,
    val refreshTokenExpiresAt: Long
)

sealed interface SignInRedirect {
    data class Code(val code: String) : SignInRedirect
    data class Error(val error: String) : SignInRedirect
}

@Serializable
internal data class TokenBundle(
    val accessToken: String,
    val refreshToken: String,
    val refreshTokenExpiresAt: Double
) {
    fun toSyncTokens() = SyncTokens(accessToken, refreshToken, refreshTokenExpiresAt.toLong())
}

@Serializable
internal data class SignInResult(
    val status: String,
    val tokens: TokenBundle? = null,
    val userError: JsonElement? = null
) {
    fun toSyncTokens(): SyncTokens {
        if (status != "complete" || tokens == null) {
            throw SyncServerException("Sign-in was rejected: $userError")
        }
        return tokens.toSyncTokens()
    }
}

@Serializable
internal data class RefreshResult(val kind: String, val tokens: TokenBundle? = null) {
    fun toSyncTokens(): SyncTokens? =
        when (kind) {
            "rotated" -> tokens?.toSyncTokens() ?: throw SyncServerException("Refresh gave no tokens")
            "noSession" -> null
            else -> throw SyncServerException("Unexpected refresh result: $kind")
        }
}

@Serializable
enum class ProgressUnit {
    @SerialName("pages") PAGES,
    @SerialName("characters") CHARACTERS
}

@Serializable
data class SyncedProgress(
    val unit: ProgressUnit,
    @SerialName("read") private val readValue: Double,
    @SerialName("total") private val totalValue: Double
) {
    val read: Int get() = readValue.toInt()
    val total: Int get() = totalValue.toInt()
}

@Serializable
enum class SyncedShelf(val value: String) {
    @SerialName("wish") WISH("wish"),
    @SerialName("owned") OWNED("owned"),
    @SerialName("reading") READING("reading"),
    @SerialName("completed") COMPLETED("completed")
}

fun BookShelf.toSyncedShelf() = when (this) {
    BookShelf.WISH -> SyncedShelf.WISH
    BookShelf.STACKED -> SyncedShelf.OWNED
    BookShelf.READING -> SyncedShelf.READING
    BookShelf.READ -> SyncedShelf.COMPLETED
}

fun SyncedShelf.toBookShelf() = when (this) {
    SyncedShelf.WISH -> BookShelf.WISH
    SyncedShelf.OWNED -> BookShelf.STACKED
    SyncedShelf.READING -> BookShelf.READING
    SyncedShelf.COMPLETED -> BookShelf.READ
}

@Serializable
data class SyncedBook(
    @SerialName("bookmeterId") private val bookmeterIdValue: Double,
    val progress: SyncedProgress? = null,
    val shelf: SyncedShelf? = null,
    @SerialName("lastReadAt") private val lastReadAtValue: Double? = null
) {
    val bookmeterId: Int get() = bookmeterIdValue.toInt()
    val lastReadAt: Long? get() = lastReadAtValue?.toLong()
}

suspend fun ConvexClient.startGoogleSignIn(): GoogleSignIn =
    mutation<GoogleSignIn>("auth:startSignInWithGoogle", mapOf("redirectTo" to SYNC_APP_RETURN_URL))

suspend fun ConvexClient.completeGoogleSignIn(code: String, state: String): SyncTokens =
    mutation<SignInResult>(
        "auth:completeSignInWithGoogle",
        mapOf("code" to code, "state" to state)
    ).toSyncTokens()

suspend fun ConvexClient.refreshSyncSession(refreshToken: String): SyncTokens? =
    mutation<RefreshResult>("auth:refreshSession", mapOf("refreshToken" to refreshToken))
        .toSyncTokens()

suspend fun ConvexClient.signOutOfSyncServer(refreshToken: String) {
    mutation<JsonElement?>("auth:signOut", mapOf("refreshToken" to refreshToken))
}

// Convex validates these as v.number(), and the client would send an Int as an int64.
fun ConvexClient.subscribeToBook(bookId: Int): Flow<Result<SyncedBook?>> =
    subscribe("books:get", mapOf("bookmeterId" to bookId.toDouble()))

fun ConvexClient.subscribeToBooks(bookIds: List<Int>): Flow<Result<List<SyncedBook>>> =
    subscribe("books:byIds", mapOf("bookmeterIds" to bookIds.map { it.toDouble() }))

fun ConvexClient.subscribeToRecentBooks(limit: Int): Flow<Result<List<SyncedBook>>> =
    subscribe("books:recent", mapOf("limit" to limit.toDouble()))

suspend fun ConvexClient.saveShelf(bookId: Int, shelf: SyncedShelf?, aliasIds: List<Int>) {
    mutation<JsonElement?>(
        "books:setShelf",
        mapOf(
            "bookmeterId" to bookId.toDouble(),
            "source" to SYNC_SOURCE,
            "shelf" to shelf?.value,
            "aliasBookmeterIds" to aliasIds.map { it.toDouble() }
        )
    )
}

suspend fun ConvexClient.recordPagesRead(bookId: Int, pagesRead: Int, totalPages: Int) {
    mutation<JsonElement?>(
        "books:recordProgress",
        mapOf(
            "bookmeterId" to bookId.toDouble(),
            "source" to SYNC_SOURCE,
            "unit" to "pages",
            "read" to pagesRead.toDouble(),
            "total" to totalPages.toDouble()
        )
    )
}

fun parseSignInRedirect(uri: Uri): SignInRedirect? {
    if (uri.scheme != SIGN_IN_REDIRECT_SCHEME || uri.host != SIGN_IN_REDIRECT_HOST) return null
    uri.getQueryParameter(SIGN_IN_CODE_PARAM)?.let { return SignInRedirect.Code(it) }
    return SignInRedirect.Error(uri.getQueryParameter(SIGN_IN_ERROR_PARAM) ?: "missing code")
}
