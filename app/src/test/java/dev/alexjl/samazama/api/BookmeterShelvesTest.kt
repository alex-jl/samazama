package dev.alexjl.samazama.api

import dev.alexjl.samazama.data.Book
import dev.alexjl.samazama.data.BookPage
import dev.alexjl.samazama.data.BookShelf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BookmeterShelvesTest {

    private val html: String =
        checkNotNull(javaClass.getResourceAsStream("/shelf_read.html")) {
            "missing test fixture"
        }.reader().use { it.readText() }

    @Test
    fun `parses every book on the shelf, with full titles`() {
        val page = parseShelfPage(html)

        assertEquals(
            BookPage(
                books = listOf(
                    Book(
                        499296,
                        "砂糖の世界史 (岩波ジュニア新書 276)",
                        "川北 稔",
                        "https://m.media-amazon.com/images/I/41p4bOBy2wL._SL500_.jpg",
                        registrationCount = 6341
                    ),
                    Book(
                        22180218,
                        "NEXUS 情報の人類史 上: 人間のネットワーク",
                        "ユヴァル・ノア・ハラリ",
                        "https://m.media-amazon.com/images/I/41R6ux-867L._SL500_.jpg",
                        registrationCount = 2047
                    ),
                ),
                page = 1,
                pageCount = 25,
                totalCount = 497
            ),
            page
        )
        assertTrue(page.hasNextPage)
    }

    @Test
    fun `counts the current page when it is the last one`() {
        val last = parseShelfPage(
            "<ul class=\"bm-pagination\">" +
                    "<li><a class=\"bm-pagination__link\" href=\"/users/123456/books/read?page=24\">24</a></li>" +
                    "<li class=\"active\"><a class=\"bm-pagination__link\" href=\"/users/123456/books/read?page=25\">25</a></li>" +
                    "<li class=\"disable\"><div class=\"bm-pagination__link\">最後</div></li>" +
                    "</ul><div class=\"bm-pagination-notice\">全497件中　481 - 497 件を表示</div>"
        )
        assertEquals(25, last.page)
        assertEquals(25, last.pageCount)
        assertFalse(last.hasNextPage)
    }

    @Test
    fun `reads the name of the shelf's owner`() {
        val page = parseShelfPage(
            "<div class=\"userdata-side__name\">赤星琢哉</div>" +
                    "<figure class=\"userdata-side__avatar\"><img alt=\"赤星琢哉\" /></figure>"
        )
        assertEquals("赤星琢哉", page.ownerName)
    }

    @Test
    fun `finds no books or pages on an empty shelf`() {
        assertEquals(
            BookPage(books = emptyList(), page = 1, pageCount = 0, totalCount = 0),
            parseShelfPage("<div class=\"bm-pagination-notice\">表示項目がありません</div>")
        )
    }

    @Test
    fun `reads which shelves a book is on, with its records on each`() {
        assertEquals(
            mapOf(BookShelf.READ to listOf(139452227L), BookShelf.STACKED to listOf(25314244L)),
            parseShelfRecords(
                "{\"9521677\":{\"read_book_ids\":[139452227],\"reading_book_id\":null," +
                        "\"stacked_book_id\":25314244,\"wish_book_id\":null}}",
                9521677
            )
        )
        assertEquals(
            mapOf(BookShelf.READ to listOf(1L, 2L)),
            parseShelfRecords("{\"9521677\":{\"read_book_ids\":[1,2]}}", 9521677)
        )
        assertEquals(
            emptyMap<BookShelf, List<Long>>(),
            parseShelfRecords("{\"9521677\":{\"read_book_ids\":[],\"wish_book_id\":null}}", 9521677)
        )
        assertEquals(emptyMap<BookShelf, List<Long>>(), parseShelfRecords("{}", 9521677))
    }

    @Test
    fun `builds the book status URL from the user and book`() {
        assertEquals(
            "https://bookmeter.com/users/123456/books.json?book_ids=%5B20248400%5D",
            bookShelvesUrl(123456, 20248400)
        )
    }

    @Test
    fun `builds the URL for adding a book to a shelf`() {
        assertEquals(
            "https://bookmeter.com/users/123456/books/stacked",
            addToShelfUrl(123456, BookShelf.STACKED)
        )
    }

    @Test
    fun `sends the read form with the finished date for the read shelf`() {
        assertEquals(
            listOf(
                "utf8" to "✓",
                "read_book[book_id]" to "20248400",
                "read_book[is_reviewed]" to "0",
                "read_book[read_at]" to "2026/03/07",
                "read_book[read_at_unknown]" to "0",
                "read_book[review]" to "",
                "read_book[review_is_netabare]" to "0",
                "read_book[author_name]" to "",
                "read_book[page]" to ""
            ),
            addToShelfFields(20248400, BookShelf.READ, readOn = LocalDate.of(2026, 3, 7))
        )
        assertEquals(
            listOf("book[book_id]" to "20248400"),
            addToShelfFields(20248400, BookShelf.WISH, readOn = null)
        )
    }

    @Test
    fun `leaves out the finished date when it's unknown`() {
        assertEquals(
            listOf(
                "utf8" to "✓",
                "read_book[book_id]" to "20248400",
                "read_book[is_reviewed]" to "0",
                "read_book[read_at_unknown]" to "1",
                "read_book[review]" to "",
                "read_book[review_is_netabare]" to "0",
                "read_book[author_name]" to "",
                "read_book[page]" to ""
            ),
            addToShelfFields(20248400, BookShelf.READ, readOn = null)
        )
    }

    @Test
    fun `builds the URL of a book's record on a shelf`() {
        assertEquals(
            "https://bookmeter.com/read_books/119112212",
            shelfRecordUrl(BookShelf.READ, 119112212)
        )
        assertEquals("https://bookmeter.com/wish_books/42", shelfRecordUrl(BookShelf.WISH, 42))
    }

    @Test
    fun `builds the shelf URL from the user, shelf and page`() {
        assertEquals("https://bookmeter.com/users/123456/books/read?page=1", shelfUrl(123456, BookShelf.READ))
        assertEquals("https://bookmeter.com/users/123456/books/wish?page=3", shelfUrl(123456, BookShelf.WISH, page = 3))
    }
}
