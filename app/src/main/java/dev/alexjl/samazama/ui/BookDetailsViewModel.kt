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
import dev.alexjl.samazama.api.fetchBookShelves
import dev.alexjl.samazama.api.moveBookToShelf
import dev.alexjl.samazama.data.BookDetails
import dev.alexjl.samazama.data.BookReview
import dev.alexjl.samazama.data.BookReviewPage
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate

data class BookDetailsUiState(
    val details: Result<BookDetails>? = null,
    val reviews: List<BookReview> = emptyList(),
    val hasMoreReviews: Boolean = false,
    val loadingMoreReviews: Boolean = false,
    val loadMoreReviewsFailed: Boolean = false,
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
    private var loadingMore: Job? = null

    init {
        load()
    }

    fun retry() = load()

    fun refresh() = load(refresh = true)

    fun moveToShelf(shelf: BookShelf, readOn: LocalDate?) {
        if (state.movingToShelf != null) return
        state = state.copy(movingToShelf = shelf, shelfMoveFailed = false)
        viewModelScope.launch {
            val moved = loadResult(TAG, "Failed to move book to $shelf") {
                moveBookToShelf(bookId, shelf, readOn)
            }
            // A failed move may have got partway, so the shelves are read back rather than assumed.
            val shelves = if (moved.isSuccess) listOf(shelf) else fetchCurrentShelves()
            state = state.copy(
                details = state.details?.map { details ->
                    shelves?.let { details.copy(shelves = it) } ?: details
                },
                movingToShelf = null,
                shelfMoveFailed = moved.isFailure
            )
            SessionStore.onShelvesChanged()
        }
    }

    private suspend fun fetchCurrentShelves(): List<BookShelf>? {
        val userId = SessionStore.profile?.id ?: return null
        return loadResult(TAG, "Failed to reload shelves") { fetchBookShelves(userId, bookId) }
            .getOrNull()
    }

    fun loadMoreReviews() {
        if (state.loadingMoreReviews) return
        state = state.copy(loadingMoreReviews = true, loadMoreReviewsFailed = false)
        loadingMore = viewModelScope.launch {
            val result = loadResult(TAG, "Failed to load reviews") {
                fetchBookReviews(
                    bookId,
                    offset = lastReviewPage.offset + lastReviewPage.reviews.size
                )
            }
            result.onSuccess(::addReviews)
            state = state.copy(loadingMoreReviews = false, loadMoreReviewsFailed = result.isFailure)
        }
    }

    private fun load(refresh: Boolean = false) {
        loading?.cancel()
        state = if (refresh) state.copy(refreshing = true) else state.copy(details = null, refreshing = false)
        loading = viewModelScope.launch {
            val result = loadResult(TAG, "Failed to load book") { fetchBookDetails(bookId) }
            result.onSuccess {
                loadingMore?.cancel()
                state = state.copy(
                    reviews = emptyList(),
                    loadingMoreReviews = false,
                    loadMoreReviewsFailed = false
                )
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
