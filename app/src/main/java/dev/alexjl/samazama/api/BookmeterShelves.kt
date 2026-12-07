package dev.alexjl.samazama.api

import dev.alexjl.samazama.data.BookPage
import org.json.JSONException
import org.json.JSONObject
import org.jsoup.Jsoup
import java.io.IOException

enum class BookShelf(internal val urlSegment: String) {
    READ("read"),
    READING("reading"),
    STACKED("stacked"),
    WISH("wish"),
}

fun shelfUrl(userId: Int, shelf: BookShelf, page: Int = 1): String =
    "$BOOKMETER_BASE_URL/users/$userId/books/${shelf.urlSegment}?page=$page"

suspend fun fetchShelf(userId: Int, shelf: BookShelf, page: Int = 1): BookPage =
    parseShelfPage(fetchBookmeterPage(shelfUrl(userId, shelf, page)))

fun bookShelvesUrl(userId: Int, bookId: Int): String =
    "$BOOKMETER_BASE_URL/users/$userId/books.json?book_ids=%5B$bookId%5D"

suspend fun fetchBookShelves(userId: Int, bookId: Int): List<BookShelf> {
    val url = bookShelvesUrl(userId, bookId)
    val json = fetchBookmeterPage(url)
    return try {
        parseBookShelves(json, bookId)
    } catch (e: JSONException) {
        throw IOException("GET $url returned malformed shelves", e)
    }
}

fun parseBookShelves(json: String, bookId: Int): List<BookShelf> {
    val status = JSONObject(json).optJSONObject(bookId.toString()) ?: return emptyList()
    return BookShelf.entries.filter { !status.isNull("${it.urlSegment}_book_id") }
}

/** Moving to 読んだ本 needs the read date and review form, so only the unread shelves are offered. */
val BookShelf.isMovable: Boolean
    get() = this != BookShelf.READ

fun addToShelfUrl(userId: Int, shelf: BookShelf): String =
    "$BOOKMETER_BASE_URL/users/$userId/books/${shelf.urlSegment}"

suspend fun moveBookToShelf(bookId: Int, shelf: BookShelf) {
    require(shelf.isMovable) { "$shelf can't be moved to directly" }
    val home = fetchBookmeterPage(BOOKMETER_HOME_URL, requiresLogin = true)
    val userId = Jsoup.parse(home).currentUserId()
        ?: throw IOException("GET $BOOKMETER_HOME_URL returned a page without a current user")
    val token = parseCsrfToken(home)
        ?: throw IOException("GET $BOOKMETER_HOME_URL returned a page without a CSRF token")
    val url = addToShelfUrl(userId, shelf)
    val code = postBookmeterForm(
        url = url,
        fields = listOf("book[book_id]" to bookId.toString()),
        csrfToken = token,
        referer = bookUrl(bookId),
        accept = "application/json"
    )
    if (code !in 200..299) {
        throw IOException("POST $url failed with HTTP $code")
    }
}

/** Bookmeter takes a book off the other unread shelves when it's added to one, but keeps it as read. */
fun shelvesAfterMove(shelves: List<BookShelf>, shelf: BookShelf): List<BookShelf> =
    BookShelf.entries.filter { it == shelf || it == BookShelf.READ && it in shelves }

fun parseShelfPage(html: String): BookPage {
    val document = Jsoup.parse(html)
    val books = document.select("li.group__book")
        .mapNotNull { parseBook(it, preferCoverTitle = true) }
    val page = document.selectFirst(".bm-pagination li.active")?.int() ?: 1
    val lastLinkedPage = document.select(".bm-pagination a[href]")
        .mapNotNull { PAGE_QUERY.find(it.attr("href"))?.groupValues?.get(1)?.toIntOrNull() }
        .maxOrNull()
    val totalCount = document.selectFirst(".bm-pagination-notice")?.text()
        ?.let { TOTAL_COUNT.find(it)?.groupValues?.get(1) }
        ?.replace(",", "")?.toIntOrNull()
        ?: books.size
    return BookPage(
        books = books,
        page = page,
        pageCount = if (totalCount == 0) 0 else maxOf(page, lastLinkedPage ?: 1),
        totalCount = totalCount
    )
}

private val PAGE_QUERY = Regex("[?&]page=(\\d+)")
private val TOTAL_COUNT = Regex("全([\\d,]+)件")
