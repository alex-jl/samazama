package dev.alexjl.samazama.ui

import dev.alexjl.samazama.api.ProgressUnit
import dev.alexjl.samazama.data.BookEdition
import dev.alexjl.samazama.data.BookReviewPage
import dev.alexjl.samazama.data.BookShelf
import dev.alexjl.samazama.data.sampleBookDetails
import dev.alexjl.samazama.data.sampleUserProfile
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.LocalDate

class BookDetailsViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val firstReviews = sampleBookDetails.reviews.reviews
    private val extraReview = firstReviews.first().copy(id = 1, content = "追加")

    @Test
    fun `loads the book and its first reviews`() {
        val viewModel = BookDetailsViewModel(
            bookId = sampleBookDetails.id,
            session = FakeSession(),
            fetchDetails = { sampleBookDetails }
        )

        assertEquals(sampleBookDetails, viewModel.details.result?.getOrNull())
        assertEquals(firstReviews, viewModel.reviews.state.items)
        assertTrue(viewModel.reviews.state.hasMore)
    }

    @Test
    fun `loads more reviews after the ones already shown, without repeats`() {
        val offsets = mutableListOf<Int>()
        val viewModel = BookDetailsViewModel(
            bookId = sampleBookDetails.id,
            session = FakeSession(),
            fetchDetails = { sampleBookDetails },
            fetchReviews = { _, offset ->
                offsets += offset
                BookReviewPage(listOf(firstReviews.last(), extraReview), offset, totalCount = 3)
            }
        )

        viewModel.reviews.loadMore()

        assertEquals(listOf(firstReviews.size), offsets)
        assertEquals(firstReviews + extraReview, viewModel.reviews.state.items)
        assertFalse(viewModel.reviews.state.hasMore)
    }

    @Test
    fun `a failed load more keeps the reviews and reports the failure`() {
        val viewModel = BookDetailsViewModel(
            bookId = sampleBookDetails.id,
            session = FakeSession(),
            fetchDetails = { sampleBookDetails },
            fetchReviews = { _, _ -> throw IOException("offline") }
        )

        viewModel.reviews.loadMore()

        assertEquals(firstReviews, viewModel.reviews.state.items)
        assertTrue(viewModel.reviews.state.failed)
        assertFalse(viewModel.reviews.state.loading)
    }

    @Test
    fun `a refresh drops a load more that is still in progress`() {
        val pendingPage = CompletableDeferred<BookReviewPage>()
        val refreshedReviews = listOf(extraReview)
        var details = sampleBookDetails
        val viewModel = BookDetailsViewModel(
            bookId = sampleBookDetails.id,
            session = FakeSession(),
            fetchDetails = { details },
            fetchReviews = { _, _ -> pendingPage.await() }
        )

        viewModel.reviews.loadMore()
        assertTrue(viewModel.reviews.state.loading)
        details = sampleBookDetails.copy(reviews = BookReviewPage(refreshedReviews, 0, 1))
        viewModel.details.refresh()
        pendingPage.complete(BookReviewPage(firstReviews, 2, 4))

        assertEquals(refreshedReviews, viewModel.reviews.state.items)
        assertFalse(viewModel.reviews.state.loading)
    }

    @Test
    fun `a failed refresh keeps the book on screen`() {
        var fail = false
        val viewModel = BookDetailsViewModel(
            bookId = sampleBookDetails.id,
            session = FakeSession(),
            fetchDetails = { if (fail) throw IOException("offline") else sampleBookDetails }
        )

        fail = true
        viewModel.details.refresh()

        assertEquals(sampleBookDetails, viewModel.details.result?.getOrNull())
        assertFalse(viewModel.details.refreshing)
    }

    @Test
    fun `a move updates the shelves and tells the session`() {
        val session = FakeSession()
        var movedBy: Int? = null
        val viewModel = BookDetailsViewModel(
            bookId = sampleBookDetails.id,
            session = session,
            fetchDetails = { sampleBookDetails },
            moveBook = { userId, _, _, _ -> movedBy = userId }
        )

        viewModel.moveToShelf(BookShelf.WISH, readOn = null)

        assertEquals(sampleUserProfile.id, movedBy)
        assertEquals(listOf(BookShelf.WISH), viewModel.details.result?.getOrNull()?.shelves)
        assertNull(viewModel.movingToShelf)
        assertFalse(viewModel.shelfMoveFailed)
        assertEquals(1, session.shelvesChangedCount)
    }

    @Test
    fun `a failed move shows the shelves the book is really on`() {
        val session = FakeSession()
        val viewModel = BookDetailsViewModel(
            bookId = sampleBookDetails.id,
            session = session,
            fetchDetails = { sampleBookDetails },
            fetchShelves = { _, _ -> listOf(BookShelf.READ, BookShelf.WISH) },
            moveBook = { _, _, _, _ -> throw IOException("offline") }
        )

        viewModel.moveToShelf(BookShelf.WISH, readOn = LocalDate.of(2026, 12, 1))

        assertEquals(
            listOf(BookShelf.READ, BookShelf.WISH),
            viewModel.details.result?.getOrNull()?.shelves
        )
        assertTrue(viewModel.shelfMoveFailed)
        assertNull(viewModel.movingToShelf)
        assertEquals(1, session.shelvesChangedCount)
    }

    @Test
    fun `removing the book clears its shelves and tells the session`() {
        val session = FakeSession()
        var removedBy: Int? = null
        val viewModel = BookDetailsViewModel(
            bookId = sampleBookDetails.id,
            session = session,
            fetchDetails = { sampleBookDetails },
            removeBook = { userId, _ -> removedBy = userId }
        )

        viewModel.removeFromShelves()

        assertEquals(sampleUserProfile.id, removedBy)
        assertEquals(emptyList<BookShelf>(), viewModel.details.result?.getOrNull()?.shelves)
        assertNull(viewModel.movingToShelf)
        assertFalse(viewModel.shelfMoveFailed)
        assertEquals(1, session.shelvesChangedCount)
    }

    @Test
    fun `a failed removal shows the shelves the book is really on`() {
        val viewModel = BookDetailsViewModel(
            bookId = sampleBookDetails.id,
            session = FakeSession(),
            fetchDetails = { sampleBookDetails },
            fetchShelves = { _, _ -> listOf(BookShelf.READ) },
            removeBook = { _, _ -> throw IOException("offline") }
        )

        viewModel.removeFromShelves()

        assertEquals(listOf(BookShelf.READ), viewModel.details.result?.getOrNull()?.shelves)
        assertTrue(viewModel.shelfMoveFailed)
        assertNull(viewModel.movingToShelf)
    }

    @Test
    fun `loads the pages read when logged in to sync`() {
        val viewModel = BookDetailsViewModel(
            bookId = sampleBookDetails.id,
            session = FakeSession(),
            sync = FakeReadingSync(pagesRead = 40),
            fetchDetails = { sampleBookDetails }
        )

        assertTrue(viewModel.canLogPages)
        assertEquals(40, viewModel.pagesRead)
    }

    @Test
    fun `shows pages read changed elsewhere`() {
        val sync = FakeReadingSync(pagesRead = 40)
        val viewModel = BookDetailsViewModel(
            bookId = sampleBookDetails.id,
            session = FakeSession(),
            sync = sync,
            fetchDetails = { sampleBookDetails }
        )

        sync.serverProgress.value = ReadingProgress(ProgressUnit.PAGES, 90, 372)

        assertEquals(90, viewModel.pagesRead)
    }

    @Test
    fun `estimates the pages read from characters read elsewhere`() {
        val viewModel = BookDetailsViewModel(
            bookId = sampleBookDetails.id,
            session = FakeSession(),
            sync = FakeReadingSync(progress = ReadingProgress(ProgressUnit.CHARACTERS, 50_000, 200_000)),
            fetchDetails = { sampleBookDetails }
        )

        assertEquals(93, viewModel.pagesRead)
    }

    @Test
    fun `shelf moves and removals are synced`() {
        val sync = FakeReadingSync(storedShelves = mapOf(sampleBookDetails.id to BookShelf.READ))
        val viewModel = BookDetailsViewModel(
            bookId = sampleBookDetails.id,
            session = FakeSession(),
            sync = sync,
            fetchDetails = { sampleBookDetails },
            moveBook = { _, _, _, _ -> },
            removeBook = { _, _ -> }
        )

        viewModel.moveToShelf(BookShelf.READING, readOn = null)
        viewModel.moveToShelf(BookShelf.READ, readOn = null)
        viewModel.removeFromShelves()

        assertEquals(
            listOf(BookShelf.READING, BookShelf.READ, null).map { sampleBookDetails.id to it },
            sync.shelved
        )
    }

    @Test
    fun `syncs the shelf seen on Bookmeter when it differs from the synced one`() {
        val sync = FakeReadingSync(storedShelves = mapOf(sampleBookDetails.id to BookShelf.READING))

        BookDetailsViewModel(
            bookId = sampleBookDetails.id,
            session = FakeSession(),
            sync = sync,
            fetchDetails = { sampleBookDetails }
        )

        assertEquals(listOf(sampleBookDetails.id to BookShelf.READ), sync.shelved)
        assertEquals(listOf(4965693, 550290), sync.aliases[sampleBookDetails.id])
    }

    @Test
    fun `syncs a removal seen on Bookmeter`() {
        val sync = FakeReadingSync(storedShelves = mapOf(sampleBookDetails.id to BookShelf.READING))

        BookDetailsViewModel(
            bookId = sampleBookDetails.id,
            session = FakeSession(),
            sync = sync,
            fetchDetails = { sampleBookDetails.copy(shelves = emptyList()) }
        )

        assertEquals(listOf(sampleBookDetails.id to null), sync.shelved)
    }

    @Test
    fun `leaves the synced shelf alone when it matches, or when Bookmeter's is unknown`() {
        val matching = FakeReadingSync(storedShelves = mapOf(sampleBookDetails.id to BookShelf.READ))
        BookDetailsViewModel(
            bookId = sampleBookDetails.id,
            session = FakeSession(),
            sync = matching,
            fetchDetails = { sampleBookDetails.copy(shelves = listOf(BookShelf.STACKED, BookShelf.READ)) }
        )
        val unknown = FakeReadingSync(storedShelves = mapOf(sampleBookDetails.id to BookShelf.READING))
        BookDetailsViewModel(
            bookId = sampleBookDetails.id,
            session = FakeSession(),
            sync = unknown,
            fetchDetails = { sampleBookDetails.copy(shelves = null) }
        )

        assertTrue(matching.shelved.isEmpty())
        assertTrue(unknown.shelved.isEmpty())
    }

    @Test
    fun `a shelf move sends the other editions as aliases`() {
        val sync = FakeReadingSync()
        val viewModel = BookDetailsViewModel(
            bookId = sampleBookDetails.id,
            session = FakeSession(),
            sync = sync,
            fetchDetails = {
                sampleBookDetails.copy(editions = sampleBookDetails.editions + BookEdition(sampleBookDetails.id))
            },
            moveBook = { _, _, _, _ -> }
        )

        viewModel.moveToShelf(BookShelf.READING, readOn = null)

        assertEquals(listOf(4965693, 550290), sync.aliases[sampleBookDetails.id])
    }

    @Test
    fun `a failed move syncs the shelf the book is really on`() {
        val sync = FakeReadingSync(storedShelves = mapOf(sampleBookDetails.id to BookShelf.READ))
        val viewModel = BookDetailsViewModel(
            bookId = sampleBookDetails.id,
            session = FakeSession(),
            sync = sync,
            fetchDetails = { sampleBookDetails },
            fetchShelves = { _, _ -> listOf(BookShelf.STACKED) },
            moveBook = { _, _, _, _ -> throw IOException("offline") }
        )

        viewModel.moveToShelf(BookShelf.READ, readOn = null)

        assertEquals(listOf(sampleBookDetails.id to BookShelf.STACKED), sync.shelved)
    }

    @Test
    fun `logging pages sets the total pages read`() {
        val sync = FakeReadingSync(pagesRead = 40)
        val viewModel = BookDetailsViewModel(
            bookId = sampleBookDetails.id,
            session = FakeSession(),
            sync = sync,
            fetchDetails = { sampleBookDetails }
        )

        viewModel.logPages(65)

        assertEquals(
            listOf(Triple(sampleBookDetails.id, 65, sampleBookDetails.pageCount!!)),
            sync.logged
        )
        assertEquals(65, viewModel.pagesRead)
        assertFalse(viewModel.loggingPages)
        assertFalse(viewModel.logPagesFailed)
    }

    @Test
    fun `won't log more pages than the book has`() {
        val sync = FakeReadingSync(pagesRead = 40)
        val viewModel = BookDetailsViewModel(
            bookId = sampleBookDetails.id,
            session = FakeSession(),
            sync = sync,
            fetchDetails = { sampleBookDetails }
        )

        viewModel.logPages(sampleBookDetails.pageCount!! + 1)

        assertTrue(sync.logged.isEmpty())
        assertEquals(40, viewModel.pagesRead)
    }

    @Test
    fun `a failed log keeps the pages read and reports the failure`() {
        val viewModel = BookDetailsViewModel(
            bookId = sampleBookDetails.id,
            session = FakeSession(),
            sync = FakeReadingSync(pagesRead = 40, failLog = true),
            fetchDetails = { sampleBookDetails }
        )

        viewModel.logPages(25)

        assertEquals(40, viewModel.pagesRead)
        assertTrue(viewModel.logPagesFailed)
        assertFalse(viewModel.loggingPages)
    }

    @Test
    fun `can't log pages when logged out of sync`() {
        val viewModel = BookDetailsViewModel(
            bookId = sampleBookDetails.id,
            session = FakeSession(),
            sync = FakeReadingSync(loggedIn = false, pagesRead = 40),
            fetchDetails = { sampleBookDetails }
        )

        assertFalse(viewModel.canLogPages)
        assertNull(viewModel.pagesRead)
    }

    @Test
    fun `a failed move keeps the old shelves when they can't be read back`() {
        val viewModel = BookDetailsViewModel(
            bookId = sampleBookDetails.id,
            session = FakeSession(profile = null),
            fetchDetails = { sampleBookDetails },
            moveBook = { _, _, _, _ -> throw IOException("offline") }
        )

        viewModel.moveToShelf(BookShelf.WISH, readOn = null)

        assertEquals(sampleBookDetails.shelves, viewModel.details.result?.getOrNull()?.shelves)
        assertTrue(viewModel.shelfMoveFailed)
    }
}
