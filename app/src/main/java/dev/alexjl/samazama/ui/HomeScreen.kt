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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.alexjl.samazama.R
import dev.alexjl.samazama.api.ProgressUnit
import dev.alexjl.samazama.data.BookShelf
import dev.alexjl.samazama.data.UserProfile
import dev.alexjl.samazama.data.sampleBooks
import dev.alexjl.samazama.data.sampleUserProfile
import dev.alexjl.samazama.ui.icons.check
import dev.alexjl.samazama.ui.icons.search
import java.text.NumberFormat
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    loggedIn: Result<Boolean>?,
    profile: UserProfile?,
    onShelfClick: (BookShelf) -> Unit,
    onLogInClick: () -> Unit,
    onRetryProfile: () -> Unit,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier,
    latestReadBook: Result<BookWithProgress?>? = Result.success(null),
    lastReadBook: Result<BookWithProgress?>? = Result.success(null),
    wishPick: Result<BookWithProgress?>? = Result.success(null),
    onBookClick: (Int) -> Unit = {},
    refreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null
) = AppScreen(
    title = stringResource(R.string.my_books),
    modifier = modifier,
    topBarActions = {
        IconButton(onClick = onSearchClick) {
            Icon(search, stringResource(R.string.search))
        }
    },
    refreshing = refreshing,
    onRefresh = onRefresh
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        when {
            loggedIn == null -> {
                val loadingLabel = stringResource(R.string.loading_profile)
                ShelfButtons(
                    profile = null,
                    loading = true,
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = loadingLabel
                        progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                    }
                )
            }
            loggedIn.isFailure -> ProfilePlaceholder(
                message = stringResource(R.string.failed_to_load_profile),
                actionLabel = stringResource(R.string.retry),
                onAction = onRetryProfile
            )
            profile != null -> ShelfButtons(
                profile = profile,
                onShelfClick = onShelfClick
            )
            else -> ProfilePlaceholder(
                message = stringResource(R.string.log_in_prompt),
                actionLabel = stringResource(R.string.log_in),
                onAction = onLogInClick
            )
        }
        val slots = listOf(latestReadBook, lastReadBook, wishPick)
        if (slots.any { it == null || it.getOrNull() != null }) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                slots.forEach { slot ->
                    if (slot == null) {
                        HomeBookSkeleton(modifier = Modifier.weight(1f))
                    } else {
                        val entry = slot.getOrNull()
                        HomeBookColumn(
                            entry = entry,
                            onClick = { entry?.let { onBookClick(it.book.id) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeBookSkeleton(modifier: Modifier = Modifier) {
    val alpha by rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = 1f,
        targetValue = 0.5f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "skeletonAlpha"
    )
    val loadingLabel = stringResource(R.string.loading_book)
    Column(
        modifier = modifier
            .graphicsLayer { this.alpha = alpha }
            .clearAndSetSemantics {
                contentDescription = loadingLabel
                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
        LinearProgressIndicator(
            progress = { 0f },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            drawStopIndicator = {}
        )
    }
}

@Composable
private fun HomeBookColumn(
    entry: BookWithProgress?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .clickable(
                enabled = entry != null,
                onClickLabel = stringResource(R.string.view_book),
                onClick = onClick
            )
    ) {
        AsyncImage(
            model = entry?.book?.imageUrl,
            contentDescription = entry?.book?.title,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentScale = ContentScale.Crop
        )
        val completed = entry?.completed == true
        val fraction = if (completed) 1f else entry?.progress?.fraction ?: 0f
        val description = if (completed) {
            stringResource(R.string.finished)
        } else {
            stringResource(R.string.percent_read, (fraction * 100).roundToInt())
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp)
                .height(CompletedBadgeSize)
                .clearAndSetSemantics { contentDescription = description },
            contentAlignment = Alignment.Center
        ) {
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth(),
                drawStopIndicator = {}
            )
            if (completed) {
                Box(
                    modifier = Modifier
                        .size(CompletedBadgeSize)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = check,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp),
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

private val CompletedBadgeSize = 16.dp

@Composable
private fun ProfilePlaceholder(
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        ShelfButtons(
            profile = null,
            modifier = Modifier
                .alpha(0.38f)
                .clearAndSetSemantics {}
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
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
    }
}

@Composable
private fun ShelfButtons(
    profile: UserProfile?,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    onShelfClick: ((BookShelf) -> Unit)? = null
) {
    val skeletonAlpha: (() -> Float)? = if (loading) {
        val pulse = rememberInfiniteTransition(label = "skeleton").animateFloat(
            initialValue = 1f,
            targetValue = 0.5f,
            animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
            label = "skeletonAlpha"
        )
        pulse::value
    } else {
        null
    }
    val countStyle = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum")
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf(
            BookShelf.READ to profile?.readCount,
            BookShelf.READING to profile?.readingCount,
            BookShelf.STACKED to profile?.stackedCount,
            BookShelf.WISH to profile?.wishCount,
        ).chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { (shelf, count) ->
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .then(
                                if (onShelfClick != null) {
                                    Modifier.clickable { onShelfClick(shelf) }
                                } else {
                                    Modifier
                                }
                            )
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(shelf.labelRes),
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            overflow = TextOverflow.Ellipsis,
                            maxLines = 1
                        )
                        if (skeletonAlpha != null) {
                            TextSkeleton(style = countStyle, width = 32.dp, alpha = skeletonAlpha)
                        } else {
                            Text(
                                text = count?.let { NumberFormat.getIntegerInstance().format(it) } ?: "–",
                                modifier = Modifier.padding(start = 8.dp),
                                style = countStyle,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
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

@Preview(showBackground = true, widthDp = 320, heightDp = 640)
@Composable
private fun HomeScreenPreview() {
    BookPreviewTheme {
        HomeScreen(
            loggedIn = Result.success(true),
            profile = sampleUserProfile,
            onShelfClick = {},
            onLogInClick = {},
            onRetryProfile = {},
            onSearchClick = {},
            latestReadBook = Result.success(BookWithProgress(sampleBooks[0], ReadingProgress(ProgressUnit.PAGES, 280, 320), completed = true)),
            lastReadBook = Result.success(BookWithProgress(sampleBooks[1], ReadingProgress(ProgressUnit.PAGES, 130, 320))),
            wishPick = null
        )
    }
}

@Preview(showBackground = true, widthDp = 320, heightDp = 480)
@Composable
private fun LoadingHomeScreenPreview() {
    BookPreviewTheme {
        HomeScreen(
            loggedIn = null,
            profile = null,
            onShelfClick = {},
            onLogInClick = {},
            onRetryProfile = {},
            onSearchClick = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 320, heightDp = 480)
@Composable
private fun LoggedOutHomeScreenPreview() {
    BookPreviewTheme {
        HomeScreen(
            loggedIn = Result.success(false),
            profile = null,
            onShelfClick = {},
            onLogInClick = {},
            onRetryProfile = {},
            onSearchClick = {}
        )
    }
}
