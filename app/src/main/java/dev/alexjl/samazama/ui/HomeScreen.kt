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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.alexjl.samazama.R
import dev.alexjl.samazama.api.DEFAULT_PROFILE_IMAGE_URL
import dev.alexjl.samazama.data.BookShelf
import dev.alexjl.samazama.data.UserProfile
import dev.alexjl.samazama.data.sampleBooks
import dev.alexjl.samazama.data.sampleUserProfile
import dev.alexjl.samazama.ui.icons.search
import kotlin.math.roundToInt

private val ProfilePictureSize = 72.dp

private val PlaceholderProfile =
    UserProfile(id = 0, name = "", imageUrl = DEFAULT_PROFILE_IMAGE_URL)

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
                ProfileSummary(
                    profile = null,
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
            profile != null -> ProfileSummary(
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
        val fraction = entry?.progress?.fraction ?: 0f
        val description = stringResource(R.string.percent_read, (fraction * 100).roundToInt())
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .clearAndSetSemantics { contentDescription = description },
            drawStopIndicator = {}
        )
    }
}

@Composable
private fun ProfilePlaceholder(
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        ProfileSummary(
            profile = PlaceholderProfile,
            modifier = Modifier
                .alpha(0.25f)
                .clearAndSetSemantics {}
        )
        Surface(
            modifier = Modifier.padding(horizontal = 32.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.titleSmall,
                    textAlign = TextAlign.Center
                )
                Button(onClick = onAction, modifier = Modifier.padding(top = 8.dp)) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
private fun ProfileSummary(
    profile: UserProfile?,
    modifier: Modifier = Modifier,
    onShelfClick: ((BookShelf) -> Unit)? = null
) {
    val skeletonAlpha: (() -> Float)? = if (profile == null) {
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
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (skeletonAlpha != null) {
                Box(
                    modifier = Modifier
                        .size(ProfilePictureSize)
                        .graphicsLayer { alpha = skeletonAlpha() }
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
                TextSkeleton(
                    style = MaterialTheme.typography.headlineSmall,
                    width = 160.dp,
                    alpha = skeletonAlpha,
                    modifier = Modifier.padding(start = 16.dp)
                )
            } else if (profile != null) {
                AsyncImage(
                    model = profile.imageUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .size(ProfilePictureSize)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentScale = ContentScale.Crop
                )
                Text(
                    text = profile.name,
                    modifier = Modifier.padding(start = 16.dp),
                    style = MaterialTheme.typography.headlineSmall,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 2
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf(
                BookShelf.READ to profile?.readCount,
                BookShelf.READING to profile?.readingCount,
                BookShelf.STACKED to profile?.stackedCount,
                BookShelf.WISH to profile?.wishCount,
            ).forEach { (shelf, count) ->
                BookCount(
                    labelRes = shelf.labelRes,
                    count = count,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .then(
                            if (onShelfClick != null) {
                                Modifier.clickable { onShelfClick(shelf) }
                            } else {
                                Modifier
                            }
                        )
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    skeletonAlpha = skeletonAlpha
                )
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
            latestReadBook = Result.success(BookWithProgress(sampleBooks[0], ReadingProgress(320, totalPages = 320))),
            lastReadBook = Result.success(BookWithProgress(sampleBooks[1], ReadingProgress(130, totalPages = 320))),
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
