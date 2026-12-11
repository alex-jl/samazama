package dev.alexjl.samazama.data

interface Page<T> {
    val items: List<T>
    val hasNextPage: Boolean
}

data class BookPage(
    val books: List<Book> = emptyList(),
    val page: Int = 1,
    val pageCount: Int = 0,
    val totalCount: Int = 0,
    val ownerName: String? = null
) : Page<Book> {
    override val items: List<Book> get() = books
    override val hasNextPage: Boolean get() = page < pageCount
}
