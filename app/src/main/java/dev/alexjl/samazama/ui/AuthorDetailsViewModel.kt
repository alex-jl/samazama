package dev.alexjl.samazama.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dev.alexjl.samazama.api.fetchAuthorBooks
import dev.alexjl.samazama.api.fetchAuthorDetails
import dev.alexjl.samazama.data.AuthorDetails
import dev.alexjl.samazama.data.Book
import dev.alexjl.samazama.data.BookPage
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

data class AuthorDetailsUiState(
    val details: Result<AuthorDetails>? = null,
    val books: List<Book> = emptyList(),
    val hasMoreBooks: Boolean = false,
    val loadingMoreBooks: Boolean = false,
    val loadMoreBooksFailed: Boolean = false,
    val refreshing: Boolean = false
)

class AuthorDetailsViewModel(savedState: SavedStateHandle) : ViewModel() {
    private val authorName = savedState.toRoute<AuthorRoute>().name

    var state by mutableStateOf(AuthorDetailsUiState())
        private set

    private var lastBookPage = BookPage()
    private var loading: Job? = null
    private var loadingMore: Job? = null

    init {
        load()
    }

    fun retry() = load()

    fun refresh() = load(refresh = true)

    fun loadMoreBooks() {
        if (state.loadingMoreBooks) return
        state = state.copy(loadingMoreBooks = true, loadMoreBooksFailed = false)
        loadingMore = viewModelScope.launch {
            val result = loadResult(TAG, "Failed to load books") {
                fetchAuthorBooks(authorName, page = lastBookPage.page + 1)
            }
            result.onSuccess(::addBooks)
            state = state.copy(loadingMoreBooks = false, loadMoreBooksFailed = result.isFailure)
        }
    }

    private fun load(refresh: Boolean = false) {
        loading?.cancel()
        state = if (refresh) state.copy(refreshing = true) else state.copy(details = null, refreshing = false)
        loading = viewModelScope.launch {
            val result = loadResult(TAG, "Failed to load author") { fetchAuthorDetails(authorName) }
            result.onSuccess {
                loadingMore?.cancel()
                state = state.copy(
                    books = emptyList(),
                    loadingMoreBooks = false,
                    loadMoreBooksFailed = false
                )
                addBooks(it.books)
            }
            state = state.copy(details = state.details.refreshedWith(result), refreshing = false)
        }
    }

    private fun addBooks(page: BookPage) {
        val known = state.books.mapTo(HashSet()) { it.id }
        lastBookPage = page
        state = state.copy(
            books = state.books + page.books.filter { known.add(it.id) },
            hasMoreBooks = page.hasNextPage
        )
    }

    private companion object {
        const val TAG = "AuthorDetailsViewModel"
    }
}
