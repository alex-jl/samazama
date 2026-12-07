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

class BookDetailsViewModel(savedState: SavedStateHandle) : ViewModel() {
    private val bookId = savedState.toRoute<BookRoute>().id

    var details by mutableStateOf<Result<BookDetails>?>(null)
        private set
    var reviews by mutableStateOf(emptyList<BookReview>())
        private set
    var hasMoreReviews by mutableStateOf(false)
        private set
    var loadingMoreReviews by mutableStateOf(false)
        private set

    var movingToShelf by mutableStateOf<BookShelf?>(null)
        private set
    var shelfMoveFailed by mutableStateOf(false)
        private set
    var refreshing by mutableStateOf(false)
        private set

    private var lastReviewPage = BookReviewPage()
    private var loading: Job? = null

    init {
        load()
    }

    fun retry() = load()

    fun moveToShelf(shelf: BookShelf, onMoved: () -> Unit) {
        if (movingToShelf != null) return
        movingToShelf = shelf
        shelfMoveFailed = false
        viewModelScope.launch {
            loadResult(TAG, "Failed to move book to $shelf") { moveBookToShelf(bookId, shelf) }
                .onSuccess {
                    details = details?.map { book ->
                        book.copy(shelves = shelvesAfterMove(book.shelves.orEmpty(), shelf))
                    }
                    onMoved()
                }
                .onFailure { shelfMoveFailed = true }
            movingToShelf = null
        }
    }

    fun loadMoreReviews() {
        if (loadingMoreReviews) return
        loadingMoreReviews = true
        viewModelScope.launch {
            loadResult(TAG, "Failed to load reviews") {
                fetchBookReviews(
                    bookId,
                    offset = lastReviewPage.offset + lastReviewPage.reviews.size
                )
            }.onSuccess(::addReviews)
            loadingMoreReviews = false
        }
    }

    fun refresh() = load(refresh = true)

    private fun load(refresh: Boolean = false) {
        loading?.cancel()
        if (!refresh) details = null
        refreshing = refresh
        loading = viewModelScope.launch {
            val result = loadResult(TAG, "Failed to load book") { fetchBookDetails(bookId) }
            result.onSuccess {
                reviews = emptyList()
                addReviews(it.reviews)
            }
            details = details.refreshedWith(result)
            refreshing = false
        }
    }

    private fun addReviews(page: BookReviewPage) {
        val known = reviews.mapTo(HashSet()) { it.id }
        reviews = reviews + page.reviews.filter { known.add(it.id) }
        lastReviewPage = page
        hasMoreReviews = page.hasNextPage
    }

    private companion object {
        const val TAG = "BookDetailsViewModel"
    }
}
