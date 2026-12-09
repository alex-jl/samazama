package dev.alexjl.samazama.ui

import android.content.Intent
import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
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
import dev.alexjl.samazama.ui.icons.chevron_right
import dev.alexjl.samazama.ui.icons.menu_book
import dev.alexjl.samazama.ui.icons.open_in_new
import dev.alexjl.samazama.ui.icons.two_pager
import java.text.NumberFormat
import java.time.LocalDate

private val EdgePadding = 16.dp
private val CardWidth = 220.dp
private val CardHeight = 64.dp
private val CardSpacing = 8.dp

private data class BookLink(val label: String, val url: String)

@Composable
fun BookDetailsScreen(
    viewModel: BookDetailsViewModel,
    onBackClick: () -> Unit,
    onEditionClick: (Int) -> Unit,
    onAuthorClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    AppScreen(
        title = stringResource(R.string.book_details),
        onBackClick = onBackClick,
        modifier = modifier,
        topBarActions = { HoshiButton(viewModel.bookId) },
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
                        onEditionClick = onEditionClick,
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

@Composable
private fun HoshiButton(bookId: Int) {
    val context = LocalContext.current
    val intent = remember(bookId) {
        Intent(Intent.ACTION_VIEW, "hoshi://bookmeter/books/$bookId".toUri())
    }
    val installed = remember(intent) { intent.resolveActivity(context.packageManager) != null }
    if (installed) {
        IconButton(onClick = { context.startActivity(intent) }) {
            Icon(menu_book, stringResource(R.string.open_in_hoshi))
        }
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
    onEditionClick: (Int) -> Unit,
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
        if (details.shelves != null || pageLog != null) {
            item {
                ReadingStatus(
                    details = details,
                    movingToShelf = movingToShelf,
                    shelfMoveFailed = shelfMoveFailed,
                    pageLog = pageLog,
                    onMoveToShelf = onMoveToShelf,
                    onRemoveFromShelves = onRemoveFromShelves,
                    onLogPages = onLogPages
                )
            }
        }
        val currentEdition = BookEdition(
            id = details.id,
            format = details.format,
            publisher = details.publisher,
            registrationCount = details.registrationCount
        )
        if (details.editions.isNotEmpty() || currentEdition != BookEdition(details.id)) {
            item {
                EditionList(
                    editions = (listOf(currentEdition) + details.editions)
                        .sortedByDescending { it.registrationCount ?: -1 },
                    selectedId = details.id,
                    onEditionClick = onEditionClick,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
        if (details.trialUrl != null || details.stores.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.links)) }
            item {
                val sample = details.trialUrl?.let {
                    BookLink(stringResource(R.string.read_sample), it)
                }
                LinkGrid(listOfNotNull(sample) + details.stores.map { BookLink(it.name, it.url) })
            }
        }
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
private fun ReadingStatus(
    details: BookDetails,
    movingToShelf: BookShelf?,
    shelfMoveFailed: Boolean,
    pageLog: PageLogState?,
    onMoveToShelf: (BookShelf, LocalDate?) -> Unit,
    onRemoveFromShelves: () -> Unit,
    onLogPages: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(horizontal = EdgePadding)) {
        if (details.shelves != null) {
            ShelfSelector(
                shelves = details.shelves,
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
        if (pageLog != null) {
            ReadingProgressPanel(
                state = pageLog,
                totalPages = details.pageCount,
                onLogPages = onLogPages,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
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
                if (authors.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        authors.forEach { author ->
                            Text(
                                text = author,
                                modifier = Modifier.clickable(
                                    onClickLabel = stringResource(R.string.view_author),
                                    onClick = { onAuthorClick(author) }
                                ),
                                color = MaterialTheme.colorScheme.primary,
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
private fun LinkGrid(links: List<BookLink>, modifier: Modifier = Modifier) {
    CardGrid(itemCount = links.size, modifier = modifier) {
        items(links) { link -> LinkEntry(link) }
    }
}

@Composable
private fun LinkEntry(link: BookLink, modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    OutlinedCard(
        onClick = { uriHandler.openUri(link.url) },
        modifier = modifier.width(CardWidth)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = link.label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1
            )
            Icon(
                imageVector = open_in_new,
                contentDescription = null,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EditionList(
    editions: List<BookEdition>,
    selectedId: Int,
    onEditionClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(horizontal = 8.dp)) {
        editions.forEach { edition ->
            EditionEntry(
                edition = edition,
                selected = edition.id == selectedId,
                onClick = { onEditionClick(edition.id) }
            )
        }
    }
}

@Composable
private fun CardGrid(
    itemCount: Int,
    modifier: Modifier = Modifier,
    content: LazyGridScope.() -> Unit
) {
    val rows = minOf(itemCount, 2)
    LazyHorizontalGrid(
        rows = GridCells.Fixed(rows),
        modifier = modifier.height(CardHeight * rows + CardSpacing * (rows - 1)),
        contentPadding = PaddingValues(horizontal = EdgePadding),
        horizontalArrangement = Arrangement.spacedBy(CardSpacing),
        verticalArrangement = Arrangement.spacedBy(CardSpacing),
        content = content
    )
}

@Composable
private fun EditionEntry(
    edition: BookEdition,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (selected) {
                    Modifier
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .semantics { this.selected = true }
                } else {
                    Modifier.clickable(onClick = onClick)
                }
            )
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val format = edition.format ?: stringResource(R.string.unknown_format)
        val secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant
        Text(
            text = buildAnnotatedString {
                append(format)
                if (edition.publisher != null) {
                    withStyle(SpanStyle(color = secondaryColor)) {
                        append(" · ")
                        append(edition.publisher)
                    }
                }
            },
            modifier = Modifier.weight(1f),
            color = if (selected) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            style = MaterialTheme.typography.bodyMedium,
            overflow = TextOverflow.Ellipsis,
            maxLines = 1
        )
        if (edition.registrationCount != null) {
            RegistrationChip(
                count = edition.registrationCount,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
        Box(
            modifier = Modifier
                .padding(start = 4.dp)
                .size(24.dp)
        ) {
            if (!selected) {
                Icon(
                    imageVector = chevron_right,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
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
            onEditionClick = {},
            onAuthorClick = {}
        )
    }
}
