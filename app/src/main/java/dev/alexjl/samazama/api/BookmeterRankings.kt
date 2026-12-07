package dev.alexjl.samazama.api

import dev.alexjl.samazama.data.Book
import dev.alexjl.samazama.data.BookFormat
import dev.alexjl.samazama.data.RankingKind
import dev.alexjl.samazama.data.RankingPeriod
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

private val RankingKind.urlSegment: String
    get() = when (this) {
        RankingKind.READ_BOOK -> "read_book"
        RankingKind.WISH_BOOK -> "wish_book"
    }

private val BookFormat.urlSegment: String
    get() = when (this) {
        BookFormat.BUNKO -> "bunko"
        BookFormat.TANKOUBON -> "tankoubon"
        BookFormat.COMIC -> "comic"
        BookFormat.LIGHT_NOVEL -> "light_novel"
        BookFormat.OTHERS -> "others"
    }

private val RankingPeriod.urlSegment: String
    get() = when (this) {
        RankingPeriod.DAY -> "day"
        RankingPeriod.WEEK -> "week"
        RankingPeriod.MONTH -> "month"
    }

fun rankingUrl(kind: RankingKind, format: BookFormat, period: RankingPeriod): String =
    "$BOOKMETER_BASE_URL/rankings/latest/${kind.urlSegment}/${format.urlSegment}/${period.urlSegment}"

suspend fun fetchRankings(
    kind: RankingKind = RankingKind.READ_BOOK,
    format: BookFormat = BookFormat.BUNKO,
    period: RankingPeriod = RankingPeriod.MONTH
): List<Book> = parseRankingBooks(fetchBookmeterPage(rankingUrl(kind, format, period)))

fun parseRankingBooks(html: String): List<Book> =
    Jsoup.parse(html).select("li.list__book").mapNotNull { parseBook(it) }

internal fun parseBook(item: Element, preferCoverTitle: Boolean = false): Book? {
    val id = item.bookId() ?: return null
    val cover = item.selectFirst("img[src]") ?: return null
    val imageUrl = cover.attr("src").takeIf { it.isNotEmpty() } ?: return null
    val coverTitle = if (preferCoverTitle) cover.attr("alt").trim() else ""
    val title = coverTitle.ifEmpty { item.selectFirst(".detail__title a")?.text().orEmpty() }
        .takeIf { it.isNotEmpty() } ?: return null
    return Book(
        id = id,
        title = title,
        author = item.authorNames(".detail__authors"),
        imageUrl = imageUrl,
        registrationCount = item.selectFirst("dt.options__title:containsOwn(登録) + dd")?.int()
    )
}

internal fun Element.bookId(): Int? =
    selectFirst("a[href*=/books/]")?.attr("href")
        ?.let { BOOK_PATH.find(it)?.groupValues?.get(1)?.toIntOrNull() }

internal fun Element.authorNames(listSelector: String): String =
    select("$listSelector a").map { it.text() }.filter { it.isNotEmpty() }.joinToString(",")

internal fun Element.int(): Int? = text().replace(",", "").toIntOrNull()

private val BOOK_PATH = Regex("/books/(\\d+)")
