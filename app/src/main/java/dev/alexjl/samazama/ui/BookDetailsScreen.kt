package dev.alexjl.samazama.ui

import android.content.Intent
import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import coil3.compose.AsyncImage
import dev.alexjl.samazama.R
import dev.alexjl.samazama.data.BookDetails
import dev.alexjl.samazama.data.BookEdition
import dev.alexjl.samazama.data.BookReview
import dev.alexjl.samazama.data.BookShelf
import dev.alexjl.samazama.data.sampleBookDetails
import dev.alexjl.samazama.ui.icons.bookmarks
import dev.alexjl.samazama.ui.icons.kid_star
import dev.alexjl.samazama.ui.icons.newsstand
import dev.alexjl.samazama.ui.icons.shopping_cart
import dev.alexjl.samazama.ui.icons.two_pager
import java.text.NumberFormat
import java.time.LocalDate

private val EdgePadding = 16.dp

private val PlaceholderEdition = BookEdition(id = -1, registrationCount = 0)

private val BookDetails.currentEdition: BookEdition
    get() = BookEdition(id, format, publisher, registrationCount)

private val FormatLabels = mapOf(
    "単行本" to R.string.format_tankobon,
    "単行本（ソフトカバー）" to R.string.format_softcover,
    "ハードカバー" to R.string.format_hardcover,
    "ペーパーバック" to R.string.format_paperback,
    "文庫" to R.string.format_bunko,
    "新書" to R.string.format_shinsho,
    "Kindle版" to R.string.format_kindle,
    "Audible版" to R.string.format_audible,
    "オーディオCD" to R.string.format_audio_cd,
    "コミック" to R.string.format_comic,
    "大型本" to R.string.format_oversized,
    "ムック" to R.string.format_mook,
    "雑誌" to R.string.format_magazine,
    "ボードブック" to R.string.format_board_book,
    "楽譜" to R.string.format_sheet_music,
    "その他" to R.string.format_other,
)

@Composable
private fun formatLabel(format: String?): String {
    if (format == null) return stringResource(R.string.unknown_format)
    return FormatLabels[format]?.let { stringResource(it) } ?: format
}

private val RedirectParams = listOf("vc_url", "pc")

private fun storeHost(url: String): String? {
    val uri = url.toUri()
    val target = RedirectParams.firstNotNullOfOrNull { uri.getQueryParameter(it) }
        ?.toUri()
        ?.takeIf { it.host != null }
        ?: uri
    return target.host
}

private fun mainTitle(title: String): String =
    IMPRINT_SUFFIX.find(title)?.range?.first?.let { title.substring(0, it) } ?: title

@Composable
fun BookDetailsScreen(
    viewModel: BookDetailsViewModel,
    onBackClick: () -> Unit,
    onEditionClick: (Int) -> Unit,
    onAuthorClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val loaded = viewModel.details.result?.getOrNull()
    var lastLoaded by remember { mutableStateOf(loaded) }
    LaunchedEffect(loaded) {
        if (loaded != null) lastLoaded = loaded
    }
    val shown = loaded ?: lastLoaded
    AppScreen(
        title = shown?.let { mainTitle(it.title) }.orEmpty(),
        onBackClick = onBackClick,
        modifier = modifier,
        topBarSections = {
            if (shown == null) {
                EditionTabs(
                    editions = listOf(PlaceholderEdition),
                    selectedId = PlaceholderEdition.id,
                    onEditionClick = {},
                    modifier = Modifier
                        .alpha(0f)
                        .clearAndSetSemantics {}
                )
                HorizontalDivider()
            } else if (shown.editions.isNotEmpty() || shown.format != null) {
                EditionTabs(
                    editions = (listOf(shown.currentEdition) + shown.editions)
                        .sortedByDescending { it.registrationCount ?: -1 },
                    selectedId = viewModel.bookId,
                    onEditionClick = onEditionClick
                )
                HorizontalDivider()
            }
        },
        refreshing = viewModel.details.refreshing,
        onRefresh = viewModel.details::refresh
    ) {
        when (val result = viewModel.details.result) {
            null -> LoadingScreen(stringResource(R.string.loading_book))
            else -> result.fold(
                onSuccess = {
                    BookDetailsContent(
                        details = it,
                        reviews = viewModel.reviews.state,
                        movingToShelf = viewModel.movingToShelf,
                        shelfMoveFailed = viewModel.shelfMoveFailed,
                        pageLog = if (viewModel.canLogPages) {
                            PageLogState(
                                progress = viewModel.progress,
                                logging = viewModel.loggingPages,
                                failed = viewModel.logPagesFailed
                            )
                        } else {
                            null
                        },
                        onLoadMoreReviews = viewModel.reviews::loadMore,
                        onMoveToShelf = viewModel::moveToShelf,
                        onRemoveFromShelves = viewModel::removeFromShelves,
                        onLogPages = viewModel::logPages,
                        onAuthorClick = onAuthorClick
                    )
                },
                onFailure = {
                    ErrorScreen(
                        message = stringResource(R.string.failed_to_load_book),
                        onRetry = viewModel.details::load
                    )
                }
            )
        }
    }
}

private const val DisabledAlpha = 0.38f

private data class BookAction(val label: String, val icon: ImageVector, val onClick: (() -> Unit)?)

@Composable
private fun BookActions(details: BookDetails, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val hoshiIntent = remember(details.id) {
        Intent(Intent.ACTION_VIEW, "hoshi://bookmeter/books/${details.id}".toUri())
    }
    val hoshiInstalled = remember(hoshiIntent) {
        hoshiIntent.resolveActivity(context.packageManager) != null
    }
    fun storeAction(label: String, icon: ImageVector, host: String): BookAction {
        val store = details.stores.firstOrNull { storeHost(it.url)?.endsWith(host) == true }
        return BookAction(label, icon, store?.let { { uriHandler.openUri(it.url) } })
    }
    val actions = listOf(
        BookAction(
            stringResource(R.string.hoshi),
            kid_star,
            if (hoshiInstalled) ({ context.startActivity(hoshiIntent) }) else null
        ),
        BookAction(
            stringResource(R.string.sample),
            two_pager,
            details.trialUrl?.let { { uriHandler.openUri(it) } }
        ),
        storeAction(stringResource(R.string.bookwalker), newsstand, "bookwalker.jp"),
        storeAction(stringResource(R.string.amazon), shopping_cart, "amazon.co.jp")
    )
    Column(
        modifier = modifier.padding(horizontal = EdgePadding, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        actions.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { action ->
                    BookActionButton(action, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun BookActionButton(action: BookAction, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .alpha(if (action.onClick != null) 1f else DisabledAlpha)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .clickable(
                enabled = action.onClick != null,
                role = Role.Button,
                onClick = { action.onClick?.invoke() }
            )
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = action.icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = action.label,
            modifier = Modifier.padding(start = 12.dp),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1
        )
    }
}

@Composable
private fun BookDetailsContent(
    details: BookDetails,
    reviews: MoreItems<BookReview>,
    movingToShelf: BookShelf?,
    shelfMoveFailed: Boolean,
    pageLog: PageLogState?,
    onLoadMoreReviews: () -> Unit,
    onMoveToShelf: (BookShelf, LocalDate?) -> Unit,
    onRemoveFromShelves: () -> Unit,
    onLogPages: (Int) -> Unit,
    onAuthorClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val numberFormat = remember { NumberFormat.getIntegerInstance() }

    LazyColumn(modifier = modifier.fillMaxSize()) {
        item {
            BookHeader(
                details = details,
                showPageCount = pageLog == null,
                onAuthorClick = onAuthorClick
            )
        }
        if (details.shelves != null) {
            item {
                ShelfStatus(
                    shelves = details.shelves,
                    movingToShelf = movingToShelf,
                    shelfMoveFailed = shelfMoveFailed,
                    onMoveToShelf = onMoveToShelf,
                    onRemoveFromShelves = onRemoveFromShelves
                )
            }
        }
        if (pageLog != null) {
            item {
                ReadingProgressPanel(
                    state = pageLog,
                    totalPages = details.pageCount,
                    onLogPages = onLogPages,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = EdgePadding)
                        .padding(top = 8.dp)
                )
            }
        }
        item { BookActions(details) }
        item {
            val reviewCount = details.reviewCount ?: details.reviews.totalCount
            SectionHeader(
                stringResource(R.string.reviews_with_count, numberFormat.format(reviewCount))
            )
        }
        if (reviews.items.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.no_reviews),
                    modifier = Modifier.padding(horizontal = EdgePadding, vertical = 12.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(reviews.items, key = { "review-${it.id}" }) { review ->
            ReviewEntry(review)
        }
        if (reviews.hasMore) {
            item {
                LoadMoreButton(
                    loading = reviews.loading,
                    failed = reviews.failed,
                    onClick = onLoadMoreReviews
                )
            }
        }
    }
}

@Composable
private fun ShelfStatus(
    shelves: List<BookShelf>,
    movingToShelf: BookShelf?,
    shelfMoveFailed: Boolean,
    onMoveToShelf: (BookShelf, LocalDate?) -> Unit,
    onRemoveFromShelves: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(horizontal = EdgePadding)) {
        ShelfSelector(
            shelves = shelves,
            movingToShelf = movingToShelf,
            onMoveToShelf = onMoveToShelf,
            onRemoveFromShelves = onRemoveFromShelves
        )
        if (shelfMoveFailed) {
            Text(
                text = stringResource(R.string.failed_to_move_book),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun BookHeader(
    details: BookDetails,
    showPageCount: Boolean,
    onAuthorClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(EdgePadding)) {
        Row {
            AsyncImage(
                model = details.imageUrl,
                contentDescription = "Cover image for " + details.title,
                modifier = Modifier
                    .size(width = 96.dp, height = 144.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentScale = ContentScale.Crop
            )
            Column(modifier = Modifier.padding(start = 16.dp)) {
                val suffixStart = IMPRINT_SUFFIX.find(details.title)?.range?.first
                Text(
                    text = if (suffixStart != null) details.title.substring(0, suffixStart) else details.title,
                    style = MaterialTheme.typography.titleLarge
                )
                if (suffixStart != null) {
                    Text(
                        text = details.title.substring(suffixStart).trim(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                val authors = details.author.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                if (authors.isNotEmpty() || details.publisher != null) {
                    FlowRow(
                        modifier = Modifier.padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        authors.forEachIndexed { index, author ->
                            Text(
                                text = author,
                                modifier = Modifier
                                    .padding(end = if (index < authors.lastIndex) 6.dp else 0.dp)
                                    .clickable(
                                        onClickLabel = stringResource(R.string.view_author),
                                        onClick = { onAuthorClick(author) }
                                    ),
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                        if (details.publisher != null) {
                            Text(
                                text = if (authors.isEmpty()) {
                                    details.publisher
                                } else {
                                    "· ${details.publisher}"
                                },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            }
        }
        if (showPageCount && details.pageCount != null && details.pageCount > 0) {
            InfoChip(
                text = pluralStringResource(
                    R.plurals.page_count,
                    details.pageCount,
                    details.pageCount
                ),
                modifier = Modifier.padding(top = 12.dp),
                icon = two_pager
            )
        }
    }
}

@Composable
private fun EditionTabs(
    editions: List<BookEdition>,
    selectedId: Int,
    onEditionClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier) {
        val minTabWidth = maxWidth / editions.size
        SecondaryScrollableTabRow(
            selectedTabIndex = editions.indexOfFirst { it.id == selectedId }.coerceAtLeast(0),
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.primary,
            edgePadding = 0.dp,
            divider = {}
        ) {
            editions.forEach { edition ->
                val selected = edition.id == selectedId
                Tab(
                    selected = selected,
                    onClick = { if (!selected) onEditionClick(edition.id) },
                    modifier = Modifier.widthIn(min = minTabWidth),
                    text = { EditionTabLabel(edition) },
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EditionTabLabel(edition: BookEdition) {
    val numberFormat = remember { NumberFormat.getIntegerInstance() }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = formatLabel(edition.format),
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1
        )
        if (edition.registrationCount != null) {
            val description = pluralStringResource(
                R.plurals.registration_count,
                edition.registrationCount,
                edition.registrationCount
            )
            Row(
                modifier = Modifier.clearAndSetSemantics { contentDescription = description },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = bookmarks,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(end = 2.dp)
                        .size(12.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = numberFormat.format(edition.registrationCount),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 320, heightDp = 720)
@Preview(
    showBackground = true,
    widthDp = 320,
    heightDp = 720,
    uiMode = UI_MODE_NIGHT_YES,
    name = "BookDetailsContentPreviewDark"
)
@Composable
private fun BookDetailsContentPreview() {
    BookPreviewTheme {
        BookDetailsContent(
            details = sampleBookDetails,
            reviews = MoreItems(sampleBookDetails.reviews.reviews, hasMore = true),
            movingToShelf = null,
            shelfMoveFailed = false,
            pageLog = PageLogState(ReadingProgress(120, 41_250, 132_800)),
            onLoadMoreReviews = {},
            onMoveToShelf = { _, _ -> },
            onRemoveFromShelves = {},
            onLogPages = {},
            onAuthorClick = {}
        )
    }
}
