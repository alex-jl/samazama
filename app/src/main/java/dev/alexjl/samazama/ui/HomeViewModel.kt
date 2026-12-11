package dev.alexjl.samazama.ui

import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.alexjl.samazama.api.fetchShelf
import dev.alexjl.samazama.data.BookPage
import dev.alexjl.samazama.data.BookShelf
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class HomeViewModel(
    private val session: Session = SessionStore,
    fetch: suspend (userId: Int, shelf: BookShelf, page: Int) -> BookPage = ::fetchShelf
) : ViewModel() {
    val shelves: Map<BookShelf, Loadable<BookPage>> = BookShelf.entries.associateWith { shelf ->
        Loadable(viewModelScope, TAG, "Failed to load the $shelf shelf") {
            fetch(checkNotNull(session.profile).id, shelf, 1)
        }
    }

    val refreshing: Boolean
        get() = shelves.values.any { it.refreshing }

    init {
        viewModelScope.launch {
            var loadedUserId: Int? = null
            snapshotFlow { session.profile?.id to session.shelvesVersion }
                .distinctUntilChanged()
                .collect { (userId, _) ->
                    when (userId) {
                        null -> shelves.values.forEach { it.cancel() }
                        loadedUserId -> refresh()
                        else -> shelves.values.forEach { it.load() }
                    }
                    loadedUserId = userId
                }
        }
    }

    fun refresh() {
        if (session.profile != null) shelves.values.forEach { it.refresh() }
    }

    private companion object {
        const val TAG = "HomeViewModel"
    }
}
