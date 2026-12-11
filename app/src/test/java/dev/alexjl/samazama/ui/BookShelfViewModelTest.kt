package dev.alexjl.samazama.ui

import androidx.compose.runtime.snapshots.Snapshot
import dev.alexjl.samazama.data.BookPage
import dev.alexjl.samazama.data.BookShelf
import dev.alexjl.samazama.data.sampleBooks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class BookShelfViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private fun booksFrom(firstId: Int) = sampleBooks.mapIndexed { i, book -> book.copy(id = firstId + i) }

    @Test
    fun `refreshes from the first page when a book moves between shelves`() {
        val session = FakeSession()
        val requests = mutableListOf<Int>()
        val viewModel = BookShelfViewModel(
            userId = 123456,
            shelf = BookShelf.WISH,
            session = session,
            fetch = { _, _, page ->
                requests += page
                BookPage(booksFrom(page * 100), page = page, pageCount = 3, totalCount = 50)
            }
        )
        viewModel.more.loadMore()

        session.onShelvesChanged()
        Snapshot.sendApplyNotifications()

        assertEquals(listOf(1, 2, 1), requests)
        assertEquals(booksFrom(100), viewModel.more.state.items)
        assertFalse(viewModel.books.refreshing)
    }

    @Test
    fun `appends the next page when showing more`() {
        val viewModel = BookShelfViewModel(
            userId = 123456,
            shelf = BookShelf.READ,
            session = FakeSession(),
            fetch = { _, _, page -> BookPage(booksFrom(page * 100), page = page, pageCount = 2) }
        )

        viewModel.more.loadMore()

        assertEquals(booksFrom(100) + booksFrom(200), viewModel.more.state.items)
        assertFalse(viewModel.more.state.hasMore)
    }
}
