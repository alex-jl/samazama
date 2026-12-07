package dev.alexjl.samazama.ui

import dev.alexjl.samazama.data.BookShelf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoutesTest {

    @Test
    fun routeForUrl_opensBooks() {
        assertEquals(BookRoute(4965689), routeForUrl("https://bookmeter.com/books/4965689"))
        assertEquals(BookRoute(4965689), routeForUrl("http://bookmeter.com/books/4965689/?ref=x"))
    }

    @Test
    fun routeForUrl_opensShelves() {
        assertEquals(
            BookShelfRoute(123456, BookShelf.STACKED),
            routeForUrl("https://bookmeter.com/users/123456/books/stacked?page=2")
        )
        assertNull(routeForUrl("https://bookmeter.com/users/123456/books/unknown"))
    }

    @Test
    fun routeForUrl_opensAuthors() {
        assertEquals(
            AuthorRoute("辻村 深月"),
            routeForUrl("https://bookmeter.com/search?author=%E8%BE%BB%E6%9D%91+%E6%B7%B1%E6%9C%88")
        )
        assertNull(routeForUrl("https://bookmeter.com/search?keyword=x"))
    }

    @Test
    fun routeForUrl_ignoresOtherPages() {
        assertNull(routeForUrl("https://bookmeter.com/books/4965689/reviews"))
        assertNull(routeForUrl("https://example.com/books/4965689"))
        assertNull(routeForUrl("not a url"))
    }
}
