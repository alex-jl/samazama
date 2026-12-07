package dev.alexjl.samazama.ui

import dev.alexjl.samazama.api.authorNameFromUrl
import dev.alexjl.samazama.data.BookShelf
import kotlinx.serialization.Serializable
import java.net.URI

@Serializable
data object HomeRoute

@Serializable
data object RankingsRoute

@Serializable
data object ProfileRoute

@Serializable
data object LoginRoute

@Serializable
data object SearchRoute

@Serializable
data object SettingsRoute

@Serializable
data class BookRoute(val id: Int)

@Serializable
data class AuthorRoute(val name: String)

@Serializable
data class BookShelfRoute(val userId: Int, val shelf: BookShelf)

private val BOOK_PATH = Regex("/books/(\\d+)")
private val SHELF_PATH = Regex("/users/(\\d+)/books/([a-z]+)")

fun routeForUrl(url: String): Any? {
    val uri = runCatching { URI(url) }.getOrNull() ?: return null
    if (uri.host != "bookmeter.com") return null
    val path = uri.path.orEmpty().trimEnd('/')
    BOOK_PATH.matchEntire(path)?.let { match ->
        return match.groupValues[1].toIntOrNull()?.let(::BookRoute)
    }
    SHELF_PATH.matchEntire(path)?.let { match ->
        val userId = match.groupValues[1].toIntOrNull() ?: return null
        val shelf = BookShelf.entries.firstOrNull { it.name.equals(match.groupValues[2], ignoreCase = true) }
            ?: return null
        return BookShelfRoute(userId, shelf)
    }
    if (path == "/search") return authorNameFromUrl(url)?.let(::AuthorRoute)
    return null
}
