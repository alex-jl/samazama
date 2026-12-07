package dev.alexjl.samazama.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.alexjl.samazama.api.NotLoggedInException
import dev.alexjl.samazama.api.fetchUserProfile
import dev.alexjl.samazama.api.logOutOfBookmeter
import dev.alexjl.samazama.data.UserProfile
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class SessionViewModel : ViewModel() {
    var loggedIn by mutableStateOf<Result<Boolean>?>(null)
        private set
    var profile by mutableStateOf<UserProfile?>(null)
        private set
    var loggingOut by mutableStateOf(false)
        private set
    var logOutFailed by mutableStateOf(false)
        private set
    var refreshing by mutableStateOf(false)
        private set

    private var loading: Job? = null

    init {
        reload()
    }

    fun reload() = load(refresh = false)

    fun refresh() = load(refresh = true)

    private fun load(refresh: Boolean) {
        loading?.cancel()
        if (!refresh) loggedIn = null
        refreshing = refresh
        logOutFailed = false
        loading = viewModelScope.launch {
            val result = loadResult("SessionViewModel", "Failed to load profile") {
                fetchUserProfile()
            }
            val failure = result.exceptionOrNull()
            val status = when {
                failure == null -> Result.success(true)
                failure is NotLoggedInException -> Result.success(false)
                else -> Result.failure(failure)
            }
            if (status.isSuccess || loggedIn?.isSuccess != true) {
                profile = result.getOrNull()
                loggedIn = status
            }
            refreshing = false
        }
    }

    fun logOut() {
        if (loggingOut) return
        loading?.cancel()
        refreshing = false
        loggingOut = true
        logOutFailed = false
        viewModelScope.launch {
            loadResult("SessionViewModel", "Failed to log out") { logOutOfBookmeter() }
                .onSuccess {
                    profile = null
                    loggedIn = Result.success(false)
                }
                .onFailure { logOutFailed = true }
            loggingOut = false
        }
    }
}
