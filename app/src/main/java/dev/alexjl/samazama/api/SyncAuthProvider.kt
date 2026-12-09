package dev.alexjl.samazama.api

import android.content.Context
import android.util.Base64
import android.util.Log
import dev.convex.android.AuthProvider
import dev.convex.android.ConvexClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

private const val TAG = "SyncAuthProvider"
private const val RENEW_BEFORE_EXPIRY_MS = 15_000L
private const val MIN_RENEWAL_DELAY_MS = 5_000L
private const val FALLBACK_RENEWAL_DELAY_MS = 30_000L
private const val RETRY_DELAY_MS = 10_000L

// Sign-in happens in the browser, so login only resumes a session whose tokens are already stored.
// The Convex client never renews an expiring token by itself, so this pushes one before each expires.
class SyncAuthProvider(
    private val authClient: ConvexClient,
    private val scope: CoroutineScope,
    private val loadTokens: () -> SyncTokens?,
    private val saveTokens: (SyncTokens?) -> Unit
) : AuthProvider<SyncTokens> {
    private val lock = Mutex()
    private var renewal: Job? = null

    override suspend fun login(context: Context, onIdToken: (String?) -> Unit): Result<SyncTokens> =
        loginFromCache(onIdToken)

    override suspend fun loginFromCache(onIdToken: (String?) -> Unit): Result<SyncTokens> {
        val tokens = try {
            renew() ?: return Result.failure(SyncServerException("The sync session has ended"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return Result.failure(e)
        }
        keepRenewed(tokens.accessToken, onIdToken)
        return Result.success(tokens)
    }

    override suspend fun logout(context: Context): Result<Void?> {
        renewal?.cancel()
        val tokens = lock.withLock {
            loadTokens().also { saveTokens(null) }
        } ?: return Result.success(null)
        try {
            authClient.signOutOfSyncServer(tokens.refreshToken)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to end the server session: ${e.message}")
        }
        return Result.success(null)
    }

    override fun extractIdToken(authResult: SyncTokens): String = authResult.accessToken

    // Refresh tokens are single use, so refreshes must not overlap.
    private suspend fun renew(): SyncTokens? = lock.withLock {
        val current = loadTokens() ?: return@withLock null
        val renewed = authClient.refreshSyncSession(current.refreshToken)
        if (loadTokens() == current) saveTokens(renewed)
        renewed
    }

    private fun keepRenewed(accessToken: String, onIdToken: (String?) -> Unit) {
        renewal?.cancel()
        renewal = scope.launch {
            var nextDelay = renewalDelay(accessToken)
            while (true) {
                delay(nextDelay)
                nextDelay = try {
                    val tokens = renew()
                    onIdToken(tokens?.accessToken)
                    if (tokens == null) return@launch
                    renewalDelay(tokens.accessToken)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to renew the sync session: ${e.message}")
                    RETRY_DELAY_MS
                }
            }
        }
    }

    // Timed from the token's own issue time, so a wrong device clock doesn't matter.
    private fun renewalDelay(accessToken: String): Long =
        try {
            val payload = accessToken.split(".")[1]
            val flags = Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
            val claims = JSONObject(String(Base64.decode(payload, flags)))
            val lifetimeMs = (claims.getLong("exp") - claims.getLong("iat")) * 1000
            (lifetimeMs - RENEW_BEFORE_EXPIRY_MS).coerceAtLeast(MIN_RENEWAL_DELAY_MS)
        } catch (e: Exception) {
            Log.e(TAG, "Couldn't read the access token's lifetime: ${e.message}")
            FALLBACK_RENEWAL_DELAY_MS
        }
}
