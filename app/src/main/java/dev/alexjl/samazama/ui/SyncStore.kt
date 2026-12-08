package dev.alexjl.samazama.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import dev.alexjl.samazama.api.SignInRedirect
import dev.alexjl.samazama.api.completeGoogleSignIn
import dev.alexjl.samazama.api.signOutOfSyncServer
import dev.alexjl.samazama.api.startGoogleSignIn
import dev.alexjl.samazama.data.loadPendingSignInState
import dev.alexjl.samazama.data.loadSyncTokens
import dev.alexjl.samazama.data.savePendingSignInState
import dev.alexjl.samazama.data.saveSyncTokens
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

object SyncStore {
    private const val TAG = "SyncStore"
    private val scope = MainScope()

    var loggedIn by mutableStateOf(false)
        private set
    var loggingIn by mutableStateOf(false)
        private set
    var logInFailed by mutableStateOf(false)
        private set

    fun load(context: Context) {
        loggedIn = loadSyncTokens(context) != null
    }

    fun logIn(context: Context) {
        if (loggingIn) return
        val appContext = context.applicationContext
        loggingIn = true
        logInFailed = false
        scope.launch {
            loadResult(TAG, "Failed to start sign-in") { startGoogleSignIn() }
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
            loadResult(TAG, "Failed to complete sign-in") { completeGoogleSignIn(redirect.code, state) }
                .onSuccess { tokens ->
                    saveSyncTokens(appContext, tokens)
                    loggedIn = true
                }
                .onFailure { logInFailed = true }
            loggingIn = false
        }
    }

    fun logOut(context: Context) {
        val appContext = context.applicationContext
        val tokens = loadSyncTokens(appContext)
        saveSyncTokens(appContext, null)
        loggedIn = false
        logInFailed = false
        if (tokens == null) return
        scope.launch {
            loadResult(TAG, "Failed to end the server session") { signOutOfSyncServer(tokens.refreshToken) }
        }
    }
}
