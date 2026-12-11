package dev.alexjl.samazama.ui

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.alexjl.samazama.R
import dev.alexjl.samazama.ui.theme.SerifFontFamily
import dev.alexjl.samazama.data.Book
import dev.alexjl.samazama.data.BookFormat
import dev.alexjl.samazama.data.RankingPeriod
import dev.alexjl.samazama.data.sampleBooks
import dev.alexjl.samazama.ui.icons.category
import dev.alexjl.samazama.ui.icons.collections_bookmark
import dev.alexjl.samazama.ui.icons.expand_more
import dev.alexjl.samazama.ui.icons.history_edu
import dev.alexjl.samazama.ui.icons.import_contacts
import dev.alexjl.samazama.ui.icons.manga

@Composable
fun BookRankingScreen(
    viewModel: BookRankingViewModel,
    onBookClick: (Book) -> Unit,
    grid: Boolean,
    onToggleGrid: () -> Unit,
    modifier: Modifier = Modifier
) {
    val formats = BookFormat.entries
    val pagerState = rememberPagerState(initialPage = viewModel.format.ordinal) { formats.size }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { viewModel.selectFormat(formats[it]) }
    }
    LaunchedEffect(viewModel.format) {
        val page = viewModel.format.ordinal
        if (pagerState.currentPage != page) pagerState.animateScrollToPage(page)
    }
    AppScreen(
        title = stringResource(R.string.book_rankings),
        modifier = modifier,
        topBarActions = { BookGridToggle(grid = grid, onToggle = onToggleGrid) },
        refreshing = viewModel.rankings.refreshing,
        onRefresh = viewModel.rankings::refresh,
        topBarTitle = {
            PeriodTitle(selected = viewModel.period, onSelect = viewModel::selectPeriod)
        },
        topBarSections = {
            FormatSelector(
                selected = formats[pagerState.targetPage],
                onSelect = viewModel::selectFormat
            )
        }
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1,
            key = { formats[it] }
        ) { page ->
            val format = formats[page]
            LaunchedEffect(format) { viewModel.loadIfNeeded(format) }
            val rankings = viewModel.rankings(format)
            BookRankingContent(
                rankings = rankings.result,
                onBookClick = onBookClick,
                onRetry = rankings::load,
                grid = grid
            )
        }
    }
}

@Composable
private fun BookRankingContent(
    rankings: Result<List<Book>>?,
    onBookClick: (Book) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    grid: Boolean = false
) {
    Box(modifier = modifier.fillMaxSize()) {
        when (rankings) {
            null -> LoadingScreen(stringResource(R.string.loading_rankings))
            else -> rankings.fold(
                onSuccess = { books ->
                    BookList(books = books, onBookClick = onBookClick, numbered = true, grid = grid)
                },
                onFailure = {
                    ErrorScreen(
                        message = stringResource(R.string.failed_to_load_rankings),
                        onRetry = onRetry
                    )
                }
            )
        }
    }
}

@Composable
private fun FormatSelector(
    selected: BookFormat,
    onSelect: (BookFormat) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BookFormat.entries.forEach { format ->
            FormatOption(
                format = format,
                selected = format == selected,
                onClick = { onSelect(format) }
            )
        }
    }
}

@Composable
private fun FormatOption(
    format: BookFormat,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = stringResource(format.labelRes)
    val containerColor by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    )
    val contentColor by animateColorAsState(
        if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
    )
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(CircleShape)
            .background(containerColor)
            .selectable(selected = selected, onClick = onClick, role = Role.Tab)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(format.icon, contentDescription = label, tint = contentColor)
        AnimatedVisibility(
            visible = selected,
            enter = expandHorizontally() + fadeIn(),
            exit = shrinkHorizontally() + fadeOut()
        ) {
            Text(
                text = label,
                modifier = Modifier
                    .padding(start = 8.dp, end = 4.dp)
                    .clearAndSetSemantics {},
                color = contentColor,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1
            )
        }
    }
}

private val BookFormat.icon: ImageVector
    get() = when (this) {
        BookFormat.BUNKO -> collections_bookmark
        BookFormat.TANKOUBON -> import_contacts
        BookFormat.COMIC -> manga
        BookFormat.LIGHT_NOVEL -> history_edu
        BookFormat.OTHERS -> category
    }

@Composable
private fun PeriodTitle(
    selected: RankingPeriod,
    onSelect: (RankingPeriod) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(
                    onClickLabel = stringResource(R.string.change_period),
                    role = Role.DropdownList
                ) { expanded = true }
                .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(selected.titleRes),
                fontFamily = SerifFontFamily,
                fontWeight = FontWeight.SemiBold,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1
            )
            Icon(
                expand_more,
                contentDescription = null,
                modifier = Modifier
                    .padding(start = 4.dp)
                    .size(20.dp)
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            RankingPeriod.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(stringResource(option.labelRes)) },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    }
                )
            }
        }
    }
}

private val RankingPeriod.titleRes: Int
    @StringRes get() = when (this) {
        RankingPeriod.DAY -> R.string.daily_rankings
        RankingPeriod.WEEK -> R.string.weekly_rankings
        RankingPeriod.MONTH -> R.string.monthly_rankings
    }

private val BookFormat.labelRes: Int
    @StringRes get() = when (this) {
        BookFormat.BUNKO -> R.string.bunko
        BookFormat.TANKOUBON -> R.string.tankoubon
        BookFormat.COMIC -> R.string.comic
        BookFormat.LIGHT_NOVEL -> R.string.light_novel
        BookFormat.OTHERS -> R.string.other
    }

private val RankingPeriod.labelRes: Int
    @StringRes get() = when (this) {
        RankingPeriod.DAY -> R.string.period_day
        RankingPeriod.WEEK -> R.string.period_week
        RankingPeriod.MONTH -> R.string.period_month
    }

@Preview(showBackground = true, widthDp = 320)
@Preview(
    showBackground = true,
    widthDp = 320,
    uiMode = UI_MODE_NIGHT_YES,
    name = "BookRankingContentPreviewDark"
)
@Composable
private fun BookRankingContentPreview() {
    BookPreviewTheme {
        BookRankingContent(
            rankings = Result.success(sampleBooks),
            onBookClick = {},
            onRetry = {}
        )
    }
}
