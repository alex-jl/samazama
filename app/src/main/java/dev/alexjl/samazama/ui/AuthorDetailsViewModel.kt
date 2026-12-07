package dev.alexjl.samazama.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dev.alexjl.samazama.api.fetchAuthorBooks
import dev.alexjl.samazama.api.fetchAuthorDetails
import dev.alexjl.samazama.data.Book
import dev.alexjl.samazama.data.BookPage

class AuthorDetailsViewModel(savedState: SavedStateHandle) : ViewModel() {
    private val authorName = savedState.toRoute<AuthorRoute>().name

    val books = MoreLoader<Book, BookPage>(
        viewModelScope,
        TAG,
        "Failed to load books",
        key = { it.id }
    ) { last ->
        fetchAuthorBooks(authorName, page = last.page + 1)
    }
    val details = Loadable(
        viewModelScope,
        TAG,
        "Failed to load author",
        onLoaded = { books.reset(it.books) }
    ) {
        fetchAuthorDetails(authorName)
    }

    init {
        details.load()
    }

    private companion object {
        const val TAG = "AuthorDetailsViewModel"
    }
}
