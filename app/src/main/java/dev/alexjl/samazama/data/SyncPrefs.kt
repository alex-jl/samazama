package dev.alexjl.samazama.data

import android.content.Context
import androidx.core.content.edit
import dev.alexjl.samazama.api.SyncTokens

private const val SYNC_PREFS = "sync"
private const val ACCESS_TOKEN_KEY = "access_token"
private const val REFRESH_TOKEN_KEY = "refresh_token"
private const val REFRESH_TOKEN_EXPIRES_AT_KEY = "refresh_token_expires_at"
private const val PENDING_SIGN_IN_STATE_KEY = "pending_sign_in_state"

private fun Context.syncPrefs() = getSharedPreferences(SYNC_PREFS, Context.MODE_PRIVATE)

fun loadSyncTokens(context: Context): SyncTokens? {
    val prefs = context.syncPrefs()
    val accessToken = prefs.getString(ACCESS_TOKEN_KEY, null) ?: return null
    val refreshToken = prefs.getString(REFRESH_TOKEN_KEY, null) ?: return null
    val expiresAt = prefs.getLong(REFRESH_TOKEN_EXPIRES_AT_KEY, 0)
    if (expiresAt <= System.currentTimeMillis()) return null
    return SyncTokens(accessToken, refreshToken, expiresAt)
}

fun saveSyncTokens(context: Context, tokens: SyncTokens?) {
    context.syncPrefs().edit {
        if (tokens == null) {
            remove(ACCESS_TOKEN_KEY)
            remove(REFRESH_TOKEN_KEY)
            remove(REFRESH_TOKEN_EXPIRES_AT_KEY)
        } else {
            putString(ACCESS_TOKEN_KEY, tokens.accessToken)
            putString(REFRESH_TOKEN_KEY, tokens.refreshToken)
            putLong(REFRESH_TOKEN_EXPIRES_AT_KEY, tokens.refreshTokenExpiresAt)
        }
    }
}

fun savePendingSignInState(context: Context, state: String?) {
    context.syncPrefs().edit {
        if (state == null) remove(PENDING_SIGN_IN_STATE_KEY) else putString(PENDING_SIGN_IN_STATE_KEY, state)
    }
}

fun loadPendingSignInState(context: Context): String? =
    context.syncPrefs().getString(PENDING_SIGN_IN_STATE_KEY, null)
