package dev.alexjl.samazama.ui

import androidx.compose.runtime.snapshots.Snapshot
import dev.alexjl.samazama.data.Book
import dev.alexjl.samazama.data.BookPage
import dev.alexjl.samazama.data.BookShelf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class HomeViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private fun book(id: Int) = Book(id, "Book $id", "Author", "https://example.com/$id.jpg")

    private val wishPages = mapOf(
        1 to listOf(book(1), book(2)),
        2 to listOf(book(3), book(4)),
        3 to listOf(book(5))
    )

    private fun fetchShelf(shelf: BookShelf, page: Int): BookPage =
        when (shelf) {
            BookShelf.READ -> BookPage(listOf(book(100), book(101)), page = 1, pageCount = 1, totalCount = 2)
            BookShelf.WISH -> BookPage(wishPages.getValue(page), page = page, pageCount = 3, totalCount = 5)
            else -> BookPage()
        }

    @Test
    fun `shows the latest read book`() {
        val viewModel = HomeViewModel(FakeSession(), FakeReadingSync(), fetch = { _, shelf, page -> fetchShelf(shelf, page) })

        assertEquals(100, viewModel.latestReadBook?.getOrNull()?.book?.id)
    }

    @Test
    fun `is loading until the shelf arrives`() {
        val viewModel = HomeViewModel(
            FakeSession(),
            FakeReadingSync(),
            fetch = { _, _, _ -> kotlinx.coroutines.awaitCancellation() }
        )

        assertNull(viewModel.latestReadBook)
        assertNull(viewModel.wishPick)
    }

    @Test
    fun `picks a book from any page of the want to read list`() {
        val requests = mutableListOf<Pair<BookShelf, Int>>()
        val viewModel = HomeViewModel(
            FakeSession(),
            FakeReadingSync(),
            fetch = { _, shelf, page ->
                requests += shelf to page
                fetchShelf(shelf, page)
            },
            randomIndex = { until ->
                assertEquals(5, until)
                3
            }
        )

        assertEquals(4, viewModel.wishPick?.getOrNull()?.book?.id)
        assertEquals(listOf(BookShelf.WISH to 1, BookShelf.WISH to 2), requests.filter { it.first == BookShelf.WISH })
    }

    @Test
    fun `picks again when the shelves change`() {
        val session = FakeSession()
        var nextIndex = 0
        val viewModel = HomeViewModel(
            session,
            FakeReadingSync(),
            fetch = { _, shelf, page -> fetchShelf(shelf, page) },
            randomIndex = { nextIndex }
        )

        nextIndex = 4
        session.onShelvesChanged()
        Snapshot.sendApplyNotifications()
        Snapshot.sendApplyNotifications()

        assertEquals(5, viewModel.wishPick?.getOrNull()?.book?.id)
    }

    @Test
    fun `adds the synced progress of each book`() {
        val viewModel = HomeViewModel(
            FakeSession(),
            FakeReadingSync(pagesRead = 42),
            fetch = { _, shelf, page -> fetchShelf(shelf, page) }
        )

        assertEquals(42, viewModel.latestReadBook?.getOrNull()?.progress?.read)
        assertEquals(42, viewModel.wishPick?.getOrNull()?.progress?.read)
    }

    @Test
    fun `has no progress without a sync login`() {
        val viewModel = HomeViewModel(
            FakeSession(),
            FakeReadingSync(loggedIn = false, pagesRead = 42),
            fetch = { _, shelf, page -> fetchShelf(shelf, page) }
        )

        assertEquals(100, viewModel.latestReadBook?.getOrNull()?.book?.id)
        assertNull(viewModel.latestReadBook?.getOrNull()?.progress)
    }

    @Test
    fun `only the latest read book is completed`() {
        listOf(true, false).forEach { loggedIn ->
            val viewModel = HomeViewModel(
                FakeSession(),
                FakeReadingSync(loggedIn = loggedIn, pagesRead = 42),
                fetch = { _, shelf, page -> fetchShelf(shelf, page) }
            )

            assertEquals(true, viewModel.latestReadBook?.getOrNull()?.completed)
            assertEquals(false, viewModel.wishPick?.getOrNull()?.completed)
        }
    }

    @Test
    fun `shows nothing when logged out`() {
        val viewModel = HomeViewModel(FakeSession(profile = null), FakeReadingSync(), fetch = { _, shelf, page -> fetchShelf(shelf, page) })

        assertEquals(Result.success(null), viewModel.latestReadBook)
        assertEquals(Result.success(null), viewModel.wishPick)
    }
}
