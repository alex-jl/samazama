package dev.alexjl.samazama.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.alexjl.samazama.api.fetchAuthorBooks
import dev.alexjl.samazama.api.fetchAuthorDetails
import dev.alexjl.samazama.data.AuthorDetails
import dev.alexjl.samazama.data.Book
import dev.alexjl.samazama.data.BookPage

class AuthorDetailsViewModel(
    authorName: String,
    fetchDetails: suspend (name: String) -> AuthorDetails = ::fetchAuthorDetails,
    fetchBooks: suspend (name: String, page: Int) -> BookPage = ::fetchAuthorBooks
) : ViewModel() {
    val books = MoreLoader<Book, BookPage>(
        viewModelScope,
        TAG,
        "Failed to load books",
        key = { it.id }
    ) { last ->
        fetchBooks(authorName, last.page + 1)
    }
    val details = Loadable(
        viewModelScope,
        TAG,
        "Failed to load author",
        onLoaded = { books.reset(it.books) }
    ) {
        fetchDetails(authorName)
    }

    init {
        details.load()
    }

    private companion object {
        const val TAG = "AuthorDetailsViewModel"
    }
}
