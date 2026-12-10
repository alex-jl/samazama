package dev.alexjl.samazama.ui

import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.alexjl.samazama.api.fetchShelf
import dev.alexjl.samazama.data.BookPage
import dev.alexjl.samazama.data.BookShelf
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

class BookShelfViewModel(
    private val userId: Int,
    val shelf: BookShelf,
    private val savedState: SavedStateHandle,
    private val session: Session = SessionStore,
    fetch: suspend (userId: Int, shelf: BookShelf, page: Int) -> BookPage = ::fetchShelf
) : ViewModel() {
    private var page = savedState.get<Int>(PAGE_KEY) ?: 1

    val ownShelf: BookShelf?
        get() = shelf.takeIf { userId == session.profile?.id }

    val books = Loadable(viewModelScope, "BookShelfViewModel", "Failed to load shelf") {
        fetch(userId, shelf, page)
    }

    init {
        books.load()
        viewModelScope.launch {
            snapshotFlow { session.shelvesVersion }.drop(1).collect { books.refresh() }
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
