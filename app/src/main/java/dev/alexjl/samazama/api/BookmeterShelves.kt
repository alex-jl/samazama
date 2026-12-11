package dev.alexjl.samazama.api

import dev.alexjl.samazama.data.BookPage
import dev.alexjl.samazama.data.BookShelf
import org.json.JSONException
import org.json.JSONObject
import org.jsoup.Jsoup
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val BookShelf.urlSegment: String
    get() = when (this) {
        BookShelf.READ -> "read"
        BookShelf.READING -> "reading"
        BookShelf.STACKED -> "stacked"
        BookShelf.WISH -> "wish"
    }

fun shelfUrl(userId: Int, shelf: BookShelf, page: Int = 1): String =
    "$BOOKMETER_BASE_URL/users/$userId/books/${shelf.urlSegment}?page=$page"

suspend fun fetchShelf(userId: Int, shelf: BookShelf, page: Int = 1): BookPage =
    parseShelfPage(fetchBookmeterPage(shelfUrl(userId, shelf, page)))

fun bookShelvesUrl(userId: Int, bookId: Int): String =
    "$BOOKMETER_BASE_URL/users/$userId/books.json?book_ids=%5B$bookId%5D"

suspend fun fetchBookShelves(userId: Int, bookId: Int): List<BookShelf> =
    fetchShelfRecords(userId, bookId).keys.toList()

fun parseShelfRecords(json: String, bookId: Int): Map<BookShelf, List<Long>> {
    val status = JSONObject(json).optJSONObject(bookId.toString()) ?: return emptyMap()
    return BookShelf.entries.mapNotNull { shelf ->
        val single = "${shelf.urlSegment}_book_id"
        val ids = status.optJSONArray("${single}s")
            ?.let { array -> List(array.length()) { array.optLong(it) } }
            ?: listOfNotNull(if (status.isNull(single)) null else status.optLong(single))
        ids.filter { it > 0 }.takeIf { it.isNotEmpty() }?.let { shelf to it }
    }.toMap()
}

fun shelfRecordUrl(shelf: BookShelf, recordId: Long): String =
    "$BOOKMETER_BASE_URL/${shelf.urlSegment}_books/$recordId"

fun addToShelfUrl(userId: Int, shelf: BookShelf): String =
    "$BOOKMETER_BASE_URL/users/$userId/books/${shelf.urlSegment}"

fun addToShelfFields(bookId: Int, shelf: BookShelf, readOn: LocalDate?): List<Pair<String, String>> =
    if (shelf == BookShelf.READ) {
        listOfNotNull(
            "utf8" to "✓",
            "read_book[book_id]" to bookId.toString(),
            "read_book[is_reviewed]" to "0",
            readOn?.let { "read_book[read_at]" to it.format(READ_AT_FORMAT) },
            "read_book[read_at_unknown]" to if (readOn == null) "1" else "0",
            "read_book[review]" to "",
            "read_book[review_is_netabare]" to "0",
            "read_book[author_name]" to "",
            "read_book[page]" to ""
        )
    } else {
        listOf("book[book_id]" to bookId.toString())
    }

suspend fun moveBookToShelf(userId: Int?, bookId: Int, shelf: BookShelf, readOn: LocalDate?) {
    val user = userId ?: fetchCurrentUserId()
    // Each step reads the shelves afresh, so repeating the whole move is safe.
    withCsrfToken { token ->
        val records = fetchShelfRecords(user, bookId)
        val current = if (shelf in records) {
            records
        } else {
            postBookmeterForm(
                url = addToShelfUrl(user, shelf),
                fields = addToShelfFields(bookId, shelf, readOn),
                csrfToken = token,
                referer = bookUrl(bookId),
                ajax = true
            )
            fetchShelfRecords(user, bookId)
        }
        current.filterKeys { it != shelf }.forEach { (otherShelf, recordIds) ->
            recordIds.forEach { recordId ->
                postBookmeterForm(
                    url = shelfRecordUrl(otherShelf, recordId),
                    fields = listOf("_method" to "delete"),
                    csrfToken = token,
                    referer = bookUrl(bookId),
                    ajax = true
                )
            }
        }
    }
}

suspend fun removeBookFromShelves(userId: Int?, bookId: Int) {
    val user = userId ?: fetchCurrentUserId()
    withCsrfToken { token ->
        fetchShelfRecords(user, bookId).forEach { (shelf, recordIds) ->
            recordIds.forEach { recordId ->
                postBookmeterForm(
                    url = shelfRecordUrl(shelf, recordId),
                    fields = listOf("_method" to "delete"),
                    csrfToken = token,
                    referer = bookUrl(bookId),
                    ajax = true
                )
            }
        }
    }
}

private suspend fun fetchCurrentUserId(): Int {
    val home = fetchBookmeterPage(BOOKMETER_HOME_URL, requiresLogin = true)
    rememberCsrfToken(home)
    return Jsoup.parse(home).currentUserId()
        ?: throw IOException("GET $BOOKMETER_HOME_URL returned a page without a current user")
}

private suspend fun fetchShelfRecords(userId: Int, bookId: Int): Map<BookShelf, List<Long>> {
    val url = bookShelvesUrl(userId, bookId)
    val json = fetchBookmeterPage(url)
    return try {
        parseShelfRecords(json, bookId)
    } catch (e: JSONException) {
        throw IOException("GET $url returned malformed shelves", e)
    }
}

private val READ_AT_FORMAT = DateTimeFormatter.ofPattern("yyyy/MM/dd")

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
        totalCount = totalCount,
        ownerName = document.selectFirst(".userdata-side__name")?.text()?.ifBlank { null }
    )
}

private val PAGE_QUERY = Regex("[?&]page=(\\d+)")
private val TOTAL_COUNT = Regex("全([\\d,]+)件")
