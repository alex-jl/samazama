package dev.alexjl.samazama.api

import android.net.Uri
import dev.alexjl.samazama.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

private const val SYNC_CLOUD_URL = BuildConfig.CONVEX_URL
private const val SYNC_SITE_URL = BuildConfig.CONVEX_SITE_URL

private const val SYNC_APP_RETURN_URL = "$SYNC_SITE_URL/oauth/app-return"

private const val SIGN_IN_REDIRECT_SCHEME = "samazama"
private const val SIGN_IN_REDIRECT_HOST = "oauth"
private const val SIGN_IN_CODE_PARAM = "convexAuthCode"
private const val SIGN_IN_ERROR_PARAM = "convexAuthError"

class SyncServerException(message: String) : IOException(message)

data class GoogleSignIn(val url: String, val state: String)

data class SyncTokens(
    val accessToken: String,
    val refreshToken: String,
    val refreshTokenExpiresAt: Long
)

sealed interface SignInRedirect {
    data class Code(val code: String) : SignInRedirect
    data class Error(val error: String) : SignInRedirect
}

private val client = OkHttpClient.Builder()
    .connectTimeout(10, TimeUnit.SECONDS)
    .readTimeout(10, TimeUnit.SECONDS)
    .build()

private val JSON_MEDIA_TYPE = "application/json".toMediaType()

private suspend fun runMutation(path: String, args: JSONObject): Any? = withContext(Dispatchers.IO) {
    val body = JSONObject()
        .put("path", path)
        .put("args", args)
        .put("format", "json")
        .toString()
        .toRequestBody(JSON_MEDIA_TYPE)
    val request = Request.Builder().url("$SYNC_CLOUD_URL/api/mutation").post(body).build()
    client.newCall(request).execute().use { response ->
        if (response.code != 200) {
            throw SyncServerException("$path failed with HTTP ${response.code}")
        }
        parseFunctionResult(path, response.body?.string().orEmpty())
    }
}

internal fun parseFunctionResult(path: String, json: String): Any? {
    val result = JSONObject(json)
    if (result.optString("status") != "success") {
        throw SyncServerException("$path failed: ${result.optString("errorMessage")}")
    }
    return result.opt("value")
}

suspend fun startGoogleSignIn(): GoogleSignIn {
    val value = runMutation(
        "auth:startSignInWithGoogle",
        JSONObject().put("redirectTo", SYNC_APP_RETURN_URL)
    ) as JSONObject
    return GoogleSignIn(url = value.getString("redirect"), state = value.getString("state"))
}

suspend fun completeGoogleSignIn(code: String, state: String): SyncTokens =
    parseSignInResult(
        runMutation(
            "auth:completeSignInWithGoogle",
            JSONObject().put("code", code).put("state", state)
        ) as JSONObject
    )

internal fun parseSignInResult(result: JSONObject): SyncTokens {
    if (result.optString("status") != "complete") {
        throw SyncServerException("Sign-in was rejected: ${result.optJSONObject("userError")}")
    }
    val tokens = result.getJSONObject("tokens")
    return SyncTokens(
        accessToken = tokens.getString("accessToken"),
        refreshToken = tokens.getString("refreshToken"),
        refreshTokenExpiresAt = tokens.getLong("refreshTokenExpiresAt")
    )
}

suspend fun signOutOfSyncServer(refreshToken: String) {
    runMutation("auth:signOut", JSONObject().put("refreshToken", refreshToken))
}

fun parseSignInRedirect(uri: Uri): SignInRedirect? {
    if (uri.scheme != SIGN_IN_REDIRECT_SCHEME || uri.host != SIGN_IN_REDIRECT_HOST) return null
    uri.getQueryParameter(SIGN_IN_CODE_PARAM)?.let { return SignInRedirect.Code(it) }
    return SignInRedirect.Error(uri.getQueryParameter(SIGN_IN_ERROR_PARAM) ?: "missing code")
}
