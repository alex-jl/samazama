package dev.alexjl.samazama.ui

import androidx.lifecycle.SavedStateHandle
import dev.alexjl.samazama.data.BookPage
import dev.alexjl.samazama.data.sampleBooks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SearchViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val requests = mutableListOf<Pair<String, Int>>()
    private val search: suspend (String, Int) -> BookPage = { keyword, page ->
        requests += keyword to page
        BookPage(sampleBooks, page = page, pageCount = 5)
    }

    @Test
    fun `waits for a search before loading anything`() {
        val viewModel = SearchViewModel(SavedStateHandle(), search)

        assertTrue(requests.isEmpty())
        assertNull(viewModel.results.result)
    }

    @Test
    fun `searches for the trimmed query from the first page`() {
        val viewModel = SearchViewModel(SavedStateHandle(), search)

        viewModel.updateQuery("  十角館  ")
        viewModel.search()

        assertEquals(listOf("十角館" to 1), requests)
        assertEquals(sampleBooks, viewModel.books.state.items)
    }

    @Test
    fun `shows more results from the next page`() {
        val viewModel = SearchViewModel(SavedStateHandle(mapOf("keyword" to "辻村")), search)

        viewModel.books.loadMore()

        assertEquals(listOf("辻村" to 1, "辻村" to 2), requests)
        assertTrue(viewModel.books.state.hasMore)
    }

    @Test
    fun `clearing forgets the query and the search`() {
        val savedState = SavedStateHandle(mapOf("query" to "辻村", "keyword" to "辻村"))
        val viewModel = SearchViewModel(savedState, search)

        viewModel.clear()

        assertEquals("", viewModel.query)
        assertNull(viewModel.keyword)
        assertNull(savedState.get<String>("keyword"))
    }

    @Test
    fun `ignores a blank query`() {
        val viewModel = SearchViewModel(SavedStateHandle(), search)

        viewModel.updateQuery("   ")
        viewModel.search()

        assertTrue(requests.isEmpty())
    }

    @Test
    fun `resumes the last search after the process is restored`() {
        SearchViewModel(SavedStateHandle(mapOf("keyword" to "辻村")), search)

        assertEquals(listOf("辻村" to 1), requests)
    }
}
