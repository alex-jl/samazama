package dev.alexjl.samazama.api

import android.net.Uri
import dev.alexjl.samazama.BuildConfig
import dev.convex.android.ConvexClient
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import java.io.IOException

private const val SYNC_APP_RETURN_URL = "${BuildConfig.CONVEX_SITE_URL}/oauth/app-return"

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
data class BookProgress(
    @SerialName("pagesRead") private val pagesReadValue: Double,
    @SerialName("charactersRead") private val charactersReadValue: Double = 0.0,
    @SerialName("totalCharacters") private val totalCharactersValue: Double = 0.0,
    @SerialName("totalPages") private val totalPagesValue: Double = 0.0
) {
    val pagesRead: Int get() = pagesReadValue.toInt()
    val charactersRead: Int get() = charactersReadValue.toInt()
    val totalCharacters: Int get() = totalCharactersValue.toInt()
    val totalPages: Int get() = totalPagesValue.toInt()
}

@Serializable
data class RecentBook(
    @SerialName("bookmeterId") private val bookmeterIdValue: Double,
    @SerialName("pagesRead") private val pagesReadValue: Double,
    @SerialName("charactersRead") private val charactersReadValue: Double = 0.0,
    @SerialName("totalCharacters") private val totalCharactersValue: Double = 0.0,
    @SerialName("totalPages") private val totalPagesValue: Double = 0.0
) {
    val bookmeterId: Int get() = bookmeterIdValue.toInt()
    val progress: BookProgress
        get() = BookProgress(pagesReadValue, charactersReadValue, totalCharactersValue, totalPagesValue)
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
fun ConvexClient.subscribeToBookProgress(bookId: Int): Flow<Result<BookProgress?>> =
    subscribe("books:get", mapOf("bookmeterId" to bookId.toDouble()))

fun ConvexClient.subscribeToRecentBooks(limit: Int): Flow<Result<List<RecentBook>>> =
    subscribe("books:recent", mapOf("limit" to limit.toDouble()))

suspend fun ConvexClient.savePagesRead(bookId: Int, pagesRead: Int, totalPages: Int) {
    mutation<Double>(
        "books:setPagesRead",
        mapOf(
            "bookmeterId" to bookId.toDouble(),
            "pagesRead" to pagesRead.toDouble(),
            "totalPages" to totalPages.toDouble()
        )
    )
}

fun parseSignInRedirect(uri: Uri): SignInRedirect? {
    if (uri.scheme != SIGN_IN_REDIRECT_SCHEME || uri.host != SIGN_IN_REDIRECT_HOST) return null
    uri.getQueryParameter(SIGN_IN_CODE_PARAM)?.let { return SignInRedirect.Code(it) }
    return SignInRedirect.Error(uri.getQueryParameter(SIGN_IN_ERROR_PARAM) ?: "missing code")
}
