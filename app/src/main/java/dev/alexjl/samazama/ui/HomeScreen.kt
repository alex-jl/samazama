package dev.alexjl.samazama.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.alexjl.samazama.R
import dev.alexjl.samazama.data.Book
import dev.alexjl.samazama.data.BookPage
import dev.alexjl.samazama.data.BookShelf
import dev.alexjl.samazama.data.sampleBooks
import dev.alexjl.samazama.ui.icons.chevron_right
import dev.alexjl.samazama.ui.theme.SerifFontFamily
import kotlinx.coroutines.delay
import java.text.NumberFormat

private const val SHELF_PREVIEW_SIZE = 5
private const val SYNC_ORDER_WAIT_MS = 2_000L
private val HomeCoverWidth = 96.dp
private val HomeCoverHeight = 144.dp
private val HomeCoverShape = RoundedCornerShape(4.dp)
private val HomeShelfOrder = listOf(BookShelf.READ, BookShelf.READING, BookShelf.WISH, BookShelf.STACKED)

@Composable
fun HomeScreen(
    loggedIn: Result<Boolean>?,
    shelves: Map<BookShelf, Result<BookPage>?>,
    onShelfClick: (BookShelf) -> Unit,
    onBookClick: (Int) -> Unit,
    onLogInClick: () -> Unit,
    onRetryProfile: () -> Unit,
    onRetryShelf: (BookShelf) -> Unit,
    modifier: Modifier = Modifier,
    refreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null
) = AppScreen(
    title = stringResource(R.string.my_books),
    modifier = modifier,
    refreshing = refreshing,
    onRefresh = onRefresh
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp)
    ) {
        when {
            loggedIn == null -> PlaceholderShelves(loading = true)
            loggedIn.isFailure -> ProfilePlaceholder(
                message = stringResource(R.string.failed_to_load_profile),
                actionLabel = stringResource(R.string.retry),
                onAction = onRetryProfile
            )
            loggedIn.getOrNull() == true -> HomeShelfOrder.forEach { shelf ->
                ShelfSection(
                    shelf = shelf,
                    page = shelves[shelf],
                    onShelfClick = { onShelfClick(shelf) },
                    onBookClick = onBookClick,
                    onRetry = { onRetryShelf(shelf) }
                )
            }
            else -> ProfilePlaceholder(
                message = stringResource(R.string.log_in_prompt),
                actionLabel = stringResource(R.string.log_in),
                onAction = onLogInClick
            )
        }
    }
}

@Composable
private fun ShelfSection(
    shelf: BookShelf,
    page: Result<BookPage>?,
    onShelfClick: () -> Unit,
    onBookClick: (Int) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        ShelfHeader(shelf = shelf, count = page?.getOrNull()?.totalCount, onClick = onShelfClick)
        when {
            page == null -> CoverSkeletons(loading = true)
            page.isFailure -> ShelfMessage(
                message = stringResource(R.string.failed_to_load_books),
                actionLabel = stringResource(R.string.retry),
                onAction = onRetry
            )
            else -> {
                val pageBooks = page.getOrThrow().books
                when {
                    pageBooks.isEmpty() -> ShelfMessage(message = stringResource(R.string.no_books_on_shelf))
                    shelf == BookShelf.READING -> RecentlyReadCarousel(
                        pageBooks = pageBooks,
                        onBookClick = onBookClick,
                        onShowMore = onShelfClick
                    )
                    else -> ShelfCarousel(
                        books = pageBooks.take(SHELF_PREVIEW_SIZE),
                        onBookClick = onBookClick,
                        onShowMore = onShelfClick
                    )
                }
            }
        }
    }
}

@Composable
private fun ShelfHeader(
    shelf: BookShelf,
    count: Int?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .padding(top = 10.dp)
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp)
            .semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = shelf.icon(selected = false),
            contentDescription = null,
            modifier = Modifier
                .padding(end = 8.dp)
                .size(20.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Text(
            text = stringResource(shelf.titleRes),
            modifier = Modifier.weight(1f),
            fontFamily = SerifFontFamily,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.titleMedium,
            overflow = TextOverflow.Ellipsis,
            maxLines = 1
        )
        if (count != null) {
            Text(
                text = NumberFormat.getIntegerInstance().format(count),
                modifier = Modifier.padding(start = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
            )
        }
    }
}

@Composable
private fun RecentlyReadCarousel(pageBooks: List<Book>, onBookClick: (Int) -> Unit, onShowMore: () -> Unit) {
    val statuses = rememberReadingStatuses(remember(pageBooks) { pageBooks.map { it.id } })
    val synced = statuses != null && pageBooks.none { statuses(it.id).loading }
    var timedOut by remember(pageBooks) { mutableStateOf(false) }
    LaunchedEffect(pageBooks) {
        delay(SYNC_ORDER_WAIT_MS)
        timedOut = true
    }
    // Waits for the synced order rather than showing Bookmeter's and then reordering, and
    // keeps the last order on screen while a refresh looks the books up again.
    val ordered = when {
        statuses != null && synced -> pageBooks.sortedByDescending { statuses(it.id).lastReadAt ?: Long.MIN_VALUE }
        statuses == null || timedOut -> pageBooks
        else -> null
    }?.take(SHELF_PREVIEW_SIZE)
    var lastOrdered by remember { mutableStateOf<List<Book>?>(null) }
    SideEffect { if (ordered != null) lastOrdered = ordered }
    val shown = ordered ?: lastOrdered
    if (shown == null) {
        CoverSkeletons(loading = true)
    } else {
        ShelfCarousel(
            books = shown,
            onBookClick = onBookClick,
            onShowMore = onShowMore,
            progress = statuses ?: { ReadingStatus() }
        )
    }
}

@Composable
private fun ShelfCarousel(
    books: List<Book>,
    onBookClick: (Int) -> Unit,
    onShowMore: () -> Unit,
    progress: ((Int) -> ReadingStatus)? = null
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(books, key = { it.id }) { book ->
            Column(
                modifier = Modifier
                    .animateItem()
                    .width(HomeCoverWidth)
                    .clip(HomeCoverShape)
                    .clickable(
                        onClickLabel = stringResource(R.string.view_book),
                        onClick = { onBookClick(book.id) }
                    )
            ) {
                BookCover(book = book, modifier = Modifier.size(width = HomeCoverWidth, height = HomeCoverHeight))
                if (progress != null) {
                    BookProgressBar(status = progress(book.id), modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
        item(key = "more") {
            ShowMoreTile(onClick = onShowMore)
        }
    }
}

@Composable
private fun ShowMoreTile(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier = modifier.height(HomeCoverHeight), contentAlignment = Alignment.Center) {
        IconButton(onClick = onClick) {
            Icon(
                imageVector = chevron_right,
                contentDescription = stringResource(R.string.show_more),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun CoverSkeletons(loading: Boolean, modifier: Modifier = Modifier) {
    val alpha = if (loading) {
        val pulse = rememberInfiniteTransition(label = "skeleton").animateFloat(
            initialValue = 1f,
            targetValue = 0.5f,
            animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
            label = "skeletonAlpha"
        )
        pulse::value
    } else {
        { 1f }
    }
    val loadingLabel = stringResource(R.string.loading_books)
    Row(
        modifier = modifier
            .padding(horizontal = 16.dp)
            .graphicsLayer { this.alpha = alpha() }
            .clearAndSetSemantics {
                if (loading) {
                    contentDescription = loadingLabel
                    progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                }
            },
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(SHELF_PREVIEW_SIZE) {
            Box(
                modifier = Modifier
                    .size(width = HomeCoverWidth, height = HomeCoverHeight)
                    .clip(HomeCoverShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
        }
    }
}

@Composable
private fun ShelfMessage(
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(HomeCoverHeight)
            .padding(horizontal = 16.dp)
            .clip(HomeCoverShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = message,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium
        )
        if (actionLabel != null) {
            TextButton(onClick = onAction, modifier = Modifier.padding(start = 4.dp)) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun PlaceholderShelves(loading: Boolean, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        HomeShelfOrder.forEach { shelf ->
            ShelfHeader(shelf = shelf, count = null)
            CoverSkeletons(loading = loading)
        }
    }
}

@Composable
private fun ProfilePlaceholder(
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message,
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
            FilledTonalButton(onClick = onAction, modifier = Modifier.padding(start = 12.dp)) {
                Text(actionLabel)
            }
        }
        PlaceholderShelves(
            loading = false,
            modifier = Modifier
                .alpha(0.38f)
                .clearAndSetSemantics {}
        )
    }
}

@Composable
internal fun SectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.titleSmall
    )
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun HomeScreenPreview() {
    BookPreviewTheme {
        HomeScreen(
            loggedIn = Result.success(true),
            shelves = mapOf(
                BookShelf.READ to Result.success(BookPage(sampleBooks, totalCount = 497)),
                BookShelf.READING to Result.success(BookPage(sampleBooks.take(1), totalCount = 1)),
                BookShelf.STACKED to Result.success(BookPage()),
                BookShelf.WISH to null
            ),
            onShelfClick = {},
            onBookClick = {},
            onLogInClick = {},
            onRetryProfile = {},
            onRetryShelf = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun LoggedOutHomeScreenPreview() {
    BookPreviewTheme {
        HomeScreen(
            loggedIn = Result.success(false),
            shelves = emptyMap(),
            onShelfClick = {},
            onBookClick = {},
            onLogInClick = {},
            onRetryProfile = {},
            onRetryShelf = {}
        )
    }
}
