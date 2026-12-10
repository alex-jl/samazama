package dev.alexjl.samazama.ui

import androidx.lifecycle.SavedStateHandle
import dev.alexjl.samazama.data.Book
import dev.alexjl.samazama.data.BookFormat
import dev.alexjl.samazama.data.RankingPeriod
import dev.alexjl.samazama.data.sampleBooks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class BookRankingViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val fetched = mutableListOf<Pair<BookFormat, RankingPeriod>>()

    private fun viewModel() = BookRankingViewModel(SavedStateHandle()) { format, period ->
        fetched += format to period
        listOf<Book>(sampleBooks.first())
    }

    @Test
    fun `loads only the selected format at first`() {
        val viewModel = viewModel()

        assertEquals(listOf(BookFormat.BUNKO to RankingPeriod.MONTH), fetched)
        assertNull(viewModel.rankings(BookFormat.COMIC).result)
    }

    @Test
    fun `each format is loaded once however often it is shown`() {
        val viewModel = viewModel()

        viewModel.loadIfNeeded(BookFormat.COMIC)
        viewModel.selectFormat(BookFormat.COMIC)
        viewModel.selectFormat(BookFormat.BUNKO)
        viewModel.loadIfNeeded(BookFormat.COMIC)

        assertEquals(
            listOf(BookFormat.BUNKO to RankingPeriod.MONTH, BookFormat.COMIC to RankingPeriod.MONTH),
            fetched
        )
        assertEquals(BookFormat.BUNKO, viewModel.format)
    }

    @Test
    fun `changing the period reloads every format that was shown`() {
        val viewModel = viewModel()
        viewModel.loadIfNeeded(BookFormat.COMIC)
        fetched.clear()

        viewModel.selectPeriod(RankingPeriod.WEEK)

        assertEquals(
            setOf(BookFormat.BUNKO to RankingPeriod.WEEK, BookFormat.COMIC to RankingPeriod.WEEK),
            fetched.toSet()
        )
        assertNull(viewModel.rankings(BookFormat.LIGHT_NOVEL).result)
    }
}
