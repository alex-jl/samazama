package dev.alexjl.samazama.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dev.alexjl.samazama.api.fetchBookDetails
import dev.alexjl.samazama.api.fetchBookReviews
import dev.alexjl.samazama.api.fetchBookShelves
import dev.alexjl.samazama.api.moveBookToShelf
import dev.alexjl.samazama.data.BookReview
import dev.alexjl.samazama.data.BookReviewPage
import dev.alexjl.samazama.data.BookShelf
import kotlinx.coroutines.launch
import java.time.LocalDate

class BookDetailsViewModel(savedState: SavedStateHandle) : ViewModel() {
    private val bookId = savedState.toRoute<BookRoute>().id

    val reviews = MoreLoader<BookReview, BookReviewPage>(
        viewModelScope,
        TAG,
        "Failed to load reviews",
        key = { it.id }
    ) { last ->
        fetchBookReviews(bookId, offset = last.offset + last.reviews.size)
    }
    val details = Loadable(
        viewModelScope,
        TAG,
        "Failed to load book",
        onLoaded = { reviews.reset(it.reviews) }
    ) {
        fetchBookDetails(bookId)
    }
    var movingToShelf by mutableStateOf<BookShelf?>(null)
        private set
    var shelfMoveFailed by mutableStateOf(false)
        private set

    init {
        details.load()
    }

    fun moveToShelf(shelf: BookShelf, readOn: LocalDate?) {
        if (movingToShelf != null) return
        movingToShelf = shelf
        shelfMoveFailed = false
        viewModelScope.launch {
            val moved = loadResult(TAG, "Failed to move book to $shelf") {
                moveBookToShelf(SessionStore.profile?.id, bookId, shelf, readOn)
            }
            // A failed move may have got partway, so the shelves are read back rather than assumed.
            val shelves = if (moved.isSuccess) listOf(shelf) else fetchCurrentShelves()
            if (shelves != null) details.update { it.copy(shelves = shelves) }
            movingToShelf = null
            shelfMoveFailed = moved.isFailure
            SessionStore.onShelvesChanged()
        }
    }

    private suspend fun fetchCurrentShelves(): List<BookShelf>? {
        val userId = SessionStore.profile?.id ?: return null
        return loadResult(TAG, "Failed to reload shelves") { fetchBookShelves(userId, bookId) }
            .getOrNull()
    }

    private companion object {
        const val TAG = "BookDetailsViewModel"
    }
}
