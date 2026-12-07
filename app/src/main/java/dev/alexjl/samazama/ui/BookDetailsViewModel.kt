package dev.alexjl.samazama.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dev.alexjl.samazama.api.BookShelf
import dev.alexjl.samazama.api.fetchBookDetails
import dev.alexjl.samazama.api.fetchBookReviews
import dev.alexjl.samazama.api.moveBookToShelf
import dev.alexjl.samazama.api.shelvesAfterMove
import dev.alexjl.samazama.data.BookDetails
import dev.alexjl.samazama.data.BookReview
import dev.alexjl.samazama.data.BookReviewPage
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

data class BookDetailsUiState(
    val details: Result<BookDetails>? = null,
    val reviews: List<BookReview> = emptyList(),
    val hasMoreReviews: Boolean = false,
    val loadingMoreReviews: Boolean = false,
    val movingToShelf: BookShelf? = null,
    val shelfMoveFailed: Boolean = false,
    val refreshing: Boolean = false
)

class BookDetailsViewModel(savedState: SavedStateHandle) : ViewModel() {
    private val bookId = savedState.toRoute<BookRoute>().id

    var state by mutableStateOf(BookDetailsUiState())
        private set

    private var lastReviewPage = BookReviewPage()
    private var loading: Job? = null

    init {
        load()
    }

    fun retry() = load()

    fun refresh() = load(refresh = true)

    fun moveToShelf(shelf: BookShelf) {
        if (state.movingToShelf != null) return
        state = state.copy(movingToShelf = shelf, shelfMoveFailed = false)
        viewModelScope.launch {
            loadResult(TAG, "Failed to move book to $shelf") { moveBookToShelf(bookId, shelf) }
                .onSuccess {
                    state = state.copy(
                        details = state.details?.map { book ->
                            book.copy(shelves = shelvesAfterMove(book.shelves.orEmpty(), shelf))
                        }
                    )
                    SessionStore.refresh()
                }
                .onFailure { state = state.copy(shelfMoveFailed = true) }
            state = state.copy(movingToShelf = null)
        }
    }

    fun loadMoreReviews() {
        if (state.loadingMoreReviews) return
        state = state.copy(loadingMoreReviews = true)
        viewModelScope.launch {
            loadResult(TAG, "Failed to load reviews") {
                fetchBookReviews(
                    bookId,
                    offset = lastReviewPage.offset + lastReviewPage.reviews.size
                )
            }.onSuccess(::addReviews)
            state = state.copy(loadingMoreReviews = false)
        }
    }

    private fun load(refresh: Boolean = false) {
        loading?.cancel()
        state = if (refresh) state.copy(refreshing = true) else state.copy(details = null, refreshing = false)
        loading = viewModelScope.launch {
            val result = loadResult(TAG, "Failed to load book") { fetchBookDetails(bookId) }
            result.onSuccess {
                state = state.copy(reviews = emptyList())
                addReviews(it.reviews)
            }
            state = state.copy(details = state.details.refreshedWith(result), refreshing = false)
        }
    }

    private fun addReviews(page: BookReviewPage) {
        val known = state.reviews.mapTo(HashSet()) { it.id }
        lastReviewPage = page
        state = state.copy(
            reviews = state.reviews + page.reviews.filter { known.add(it.id) },
            hasMoreReviews = page.hasNextPage
        )
    }

    private companion object {
        const val TAG = "BookDetailsViewModel"
    }
}
