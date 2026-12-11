package dev.alexjl.samazama.ui

import androidx.compose.runtime.snapshots.Snapshot
import dev.alexjl.samazama.data.Book
import dev.alexjl.samazama.data.BookPage
import dev.alexjl.samazama.data.BookShelf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HomeViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val requests = mutableListOf<Pair<BookShelf, Int>>()

    private fun book(id: Int) = Book(id, "Book $id", "Author", "https://example.com/$id.jpg")

    private val fetch: suspend (Int, BookShelf, Int) -> BookPage = { _, shelf, page ->
        requests += shelf to page
        BookPage(listOf(book(shelf.ordinal)), page = page, pageCount = 1, totalCount = 1)
    }

    @Test
    fun `loads the first page of every shelf`() {
        val viewModel = HomeViewModel(FakeSession(), fetch)

        assertEquals(BookShelf.entries.map { it to 1 }.toSet(), requests.toSet())
        BookShelf.entries.forEach { shelf ->
            assertEquals(listOf(book(shelf.ordinal)), viewModel.shelves.getValue(shelf).result?.getOrNull()?.books)
        }
    }

    @Test
    fun `loads nothing when logged out`() {
        val viewModel = HomeViewModel(FakeSession(profile = null), fetch)

        assertTrue(requests.isEmpty())
        viewModel.refresh()
        assertTrue(requests.isEmpty())
        assertNull(viewModel.shelves.getValue(BookShelf.READ).result)
    }

    @Test
    fun `refreshes every shelf when a book moves between shelves`() {
        val session = FakeSession()
        val viewModel = HomeViewModel(session, fetch)
        requests.clear()

        session.onShelvesChanged()
        Snapshot.sendApplyNotifications()

        assertEquals(BookShelf.entries.size, requests.size)
        assertFalse(viewModel.refreshing)
    }
}
