package dev.alexjl.samazama.ui

import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dev.alexjl.samazama.api.fetchShelf
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

class BookShelfViewModel(private val savedState: SavedStateHandle) : ViewModel() {
    private val route = savedState.toRoute<BookShelfRoute>()

    val shelf = route.shelf
    private var page = savedState.get<Int>(PAGE_KEY) ?: 1

    val books = Loadable(viewModelScope, "BookShelfViewModel", "Failed to load shelf") {
        fetchShelf(route.userId, shelf, page)
    }

    init {
        books.load()
        viewModelScope.launch {
            snapshotFlow { SessionStore.shelvesVersion }.drop(1).collect { books.refresh() }
        }
    }

    fun goToPage(page: Int) {
        this.page = page
        savedState[PAGE_KEY] = page
        books.load()
    }

    private companion object {
        const val PAGE_KEY = "page"
    }
}
