package dev.alexjl.samazama.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.alexjl.samazama.api.NotLoggedInException
import dev.alexjl.samazama.api.fetchUserProfile
import dev.alexjl.samazama.api.logOutOfBookmeter
import dev.alexjl.samazama.data.UserProfile
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

interface Session {
    val profile: UserProfile?
    val shelvesVersion: Int
    fun onShelvesChanged()
}

/** Shared by every screen, so that changes made on one (such as moving a book) show up on the others. */
object SessionStore : Session {
    private const val TAG = "SessionStore"
    private val scope = MainScope()

    private val session = Loadable<UserProfile?>(scope, TAG, "Failed to load profile") {
        try {
            fetchUserProfile()
        } catch (_: NotLoggedInException) {
            null
        }
    }

    val loggedIn: Result<Boolean>? get() = session.result?.map { it != null }
    override val profile: UserProfile? get() = session.result?.getOrNull()
    val refreshing: Boolean get() = session.refreshing
    var loggingOut by mutableStateOf(false)
        private set
    var logOutFailed by mutableStateOf(false)
        private set
    override var shelvesVersion by mutableIntStateOf(0)
        private set

    override fun onShelvesChanged() {
        shelvesVersion++
        refresh()
    }

    fun loadIfNeeded() = session.loadIfNeeded()

    fun reload() {
        logOutFailed = false
        session.load()
    }

    fun refresh() {
        logOutFailed = false
        session.refresh()
    }

    fun logOut() {
        if (loggingOut) return
        session.cancel()
        loggingOut = true
        logOutFailed = false
        scope.launch {
            loadResult(TAG, "Failed to log out") { logOutOfBookmeter() }
                .onSuccess { session.set(null) }
                .onFailure { logOutFailed = true }
            loggingOut = false
        }
    }
}
