package dev.alexjl.samazama.ui

import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.SavedStateHandle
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

    @Test
    fun `refreshes when a book moves between shelves`() {
        val session = FakeSession()
        val requests = mutableListOf<Int>()
        val viewModel = BookShelfViewModel(
            userId = 123456,
            shelf = BookShelf.WISH,
            savedState = SavedStateHandle(mapOf("page" to 2)),
            session = session,
            fetch = { _, _, page ->
                requests += page
                BookPage(sampleBooks, page = page, pageCount = 3, totalCount = 50)
            }
        )

        session.onShelvesChanged()
        Snapshot.sendApplyNotifications()

        assertEquals(listOf(2, 2), requests)
        assertFalse(viewModel.books.refreshing)
    }

    @Test
    fun `remembers the page it moves to`() {
        val savedState = SavedStateHandle()
        val viewModel = BookShelfViewModel(
            userId = 123456,
            shelf = BookShelf.READ,
            savedState = savedState,
            session = FakeSession(),
            fetch = { _, _, page -> BookPage(sampleBooks, page = page, pageCount = 3) }
        )

        viewModel.goToPage(3)

        assertEquals(3, savedState.get<Int>("page"))
        assertEquals(3, viewModel.books.result?.getOrNull()?.page)
    }
}
