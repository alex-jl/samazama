package dev.alexjl.samazama.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.alexjl.samazama.api.searchBooks
import dev.alexjl.samazama.data.Book
import dev.alexjl.samazama.data.BookPage

class SearchViewModel(
    private val savedState: SavedStateHandle,
    search: suspend (keyword: String, page: Int) -> BookPage = ::searchBooks
) : ViewModel() {
    var query by mutableStateOf(savedState.get<String>(QUERY_KEY).orEmpty())
        private set
    var keyword by mutableStateOf(savedState.get<String>(KEYWORD_KEY))
        private set

    val books = MoreLoader<Book, BookPage>(viewModelScope, TAG, "Failed to search", key = { it.id }) { last ->
        search(checkNotNull(keyword), last.page + 1)
    }

    val results = Loadable(viewModelScope, TAG, "Failed to search", onLoaded = books::reset) {
        search(checkNotNull(keyword), 1)
    }

    init {
        if (keyword != null) results.load()
    }

    fun updateQuery(query: String) {
        this.query = query
        savedState[QUERY_KEY] = query
    }

    fun search() {
        if (query.isBlank()) return
        keyword = query.trim()
        savedState[KEYWORD_KEY] = keyword
        results.load()
    }

    fun clear() {
        updateQuery("")
        keyword = null
        savedState.remove<String>(KEYWORD_KEY)
        results.cancel()
    }

    private companion object {
        const val TAG = "SearchViewModel"
        const val QUERY_KEY = "query"
        const val KEYWORD_KEY = "keyword"
    }
}
