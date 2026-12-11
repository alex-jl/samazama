package dev.alexjl.samazama.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.alexjl.samazama.api.ProgressUnit
import dev.alexjl.samazama.api.fetchBookDetails
import dev.alexjl.samazama.api.fetchBookReviews
import dev.alexjl.samazama.api.fetchBookShelves
import dev.alexjl.samazama.api.moveBookToShelf
import dev.alexjl.samazama.api.removeBookFromShelves
import dev.alexjl.samazama.data.BookDetails
import dev.alexjl.samazama.data.BookReview
import dev.alexjl.samazama.data.BookReviewPage
import dev.alexjl.samazama.data.BookShelf
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.time.LocalDate

class BookDetailsViewModel(
    val bookId: Int,
    private val session: Session = SessionStore,
    private val sync: ReadingSync = SyncStore,
    fetchDetails: suspend (bookId: Int) -> BookDetails = ::fetchBookDetails,
    fetchReviews: suspend (bookId: Int, offset: Int) -> BookReviewPage = ::fetchBookReviews,
    private val fetchShelves: suspend (userId: Int, bookId: Int) -> List<BookShelf> =
        ::fetchBookShelves,
    private val moveBook: suspend (userId: Int?, bookId: Int, BookShelf, LocalDate?) -> Unit =
        ::moveBookToShelf,
    private val removeBook: suspend (userId: Int?, bookId: Int) -> Unit = ::removeBookFromShelves
) : ViewModel() {
    val reviews = MoreLoader<BookReview, BookReviewPage>(
        viewModelScope,
        TAG,
        "Failed to load reviews",
        key = { it.id }
    ) { last ->
        fetchReviews(bookId, last.offset + last.reviews.size)
    }
    val details = Loadable(
        viewModelScope,
        TAG,
        "Failed to load book",
        onLoaded = {
            reviews.reset(it.reviews)
            syncShelfIfChanged(it)
        }
    ) {
        fetchDetails(bookId)
    }
    var movingToShelf by mutableStateOf<BookShelf?>(null)
        private set
    var shelfMoveFailed by mutableStateOf(false)
        private set
    val canLogPages: Boolean get() = sync.loggedIn
    var progress by mutableStateOf<ReadingProgress?>(null)
        private set
    val pagesRead: Int?
        get() {
            val progress = progress ?: return null
            val pageCount = details.result?.getOrNull()?.pageCount
            return when {
                pageCount != null -> progress.pagesRead(pageCount)
                progress.unit == ProgressUnit.PAGES -> progress.read
                else -> null
            }
        }
    var loggingPages by mutableStateOf(false)
        private set
    var logPagesFailed by mutableStateOf(false)
        private set

    init {
        details.load()
        if (sync.loggedIn) {
            viewModelScope.launch {
                sync.progress(bookId).collect { progress = it }
            }
        }
    }

    fun logPages(newPagesRead: Int) {
        val totalPages = details.result?.getOrNull()?.pageCount ?: return
        if (loggingPages || newPagesRead !in 0..totalPages) return
        loggingPages = true
        logPagesFailed = false
        viewModelScope.launch {
            loadResult(TAG, "Failed to log $newPagesRead pages read") {
                sync.setPagesRead(bookId, newPagesRead, totalPages)
            }
                .onSuccess {
                    progress = ReadingProgress(ProgressUnit.PAGES, newPagesRead, totalPages)
                }
                .onFailure { logPagesFailed = true }
            loggingPages = false
        }
    }

    fun moveToShelf(shelf: BookShelf, readOn: LocalDate?) {
        if (movingToShelf != null) return
        movingToShelf = shelf
        shelfMoveFailed = false
        viewModelScope.launch {
            val moved = loadResult(TAG, "Failed to move book to $shelf") {
                moveBook(session.profile?.id, bookId, shelf, readOn)
            }
            // A failed move may have got partway, so the shelves are read back rather than assumed.
            val shelves = if (moved.isSuccess) listOf(shelf) else fetchCurrentShelves()
            if (shelves != null) showShelves(shelves)
            movingToShelf = null
            shelfMoveFailed = moved.isFailure
            session.onShelvesChanged()
        }
    }

    fun removeFromShelves() {
        val shelves = details.result?.getOrNull()?.shelves
        if (movingToShelf != null || shelves.isNullOrEmpty()) return
        movingToShelf = shelves.first()
        shelfMoveFailed = false
        viewModelScope.launch {
            val removed = loadResult(TAG, "Failed to remove book from its shelves") {
                removeBook(session.profile?.id, bookId)
            }
            val newShelves = if (removed.isSuccess) emptyList() else fetchCurrentShelves()
            if (newShelves != null) showShelves(newShelves)
            movingToShelf = null
            shelfMoveFailed = removed.isFailure
            session.onShelvesChanged()
        }
    }

    private suspend fun showShelves(shelves: List<BookShelf>) {
        details.update { it.copy(shelves = shelves) }
        if (sync.loggedIn) {
            loadResult(TAG, "Failed to sync the shelf") {
                sync.setShelf(bookId, shelves.firstOrNull(), aliasIds(details.result?.getOrNull()))
            }
        }
    }

    private fun syncShelfIfChanged(loaded: BookDetails) {
        val shelves = loaded.shelves ?: return
        if (!sync.loggedIn) return
        viewModelScope.launch {
            val statuses = sync.statuses(listOf(bookId)).firstOrNull() ?: return@launch
            val syncedShelf = statuses[bookId]?.shelf
            val matches = if (syncedShelf == null) shelves.isEmpty() else syncedShelf in shelves
            if (matches || movingToShelf != null) return@launch
            loadResult(TAG, "Failed to sync the shelf seen on Bookmeter") {
                sync.setShelf(bookId, shelves.firstOrNull(), aliasIds(loaded))
            }
        }
    }

    private fun aliasIds(loaded: BookDetails?): List<Int> =
        loaded?.editions.orEmpty().map { it.id }.filter { it != bookId }

    private suspend fun fetchCurrentShelves(): List<BookShelf>? {
        val userId = session.profile?.id ?: return null
        return loadResult(TAG, "Failed to reload shelves") { fetchShelves(userId, bookId) }
            .getOrNull()
    }

    private companion object {
        const val TAG = "BookDetailsViewModel"
    }
}
