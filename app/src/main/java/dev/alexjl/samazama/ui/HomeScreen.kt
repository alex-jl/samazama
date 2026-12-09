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
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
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
import dev.alexjl.samazama.api.BOOKMETER_BASE_URL
import dev.alexjl.samazama.api.DEFAULT_PROFILE_IMAGE_URL
import dev.alexjl.samazama.data.BookShelf
import dev.alexjl.samazama.data.UserProfile
import dev.alexjl.samazama.data.sampleUserProfile
import dev.alexjl.samazama.ui.icons.chevron_right
import dev.alexjl.samazama.ui.icons.open_in_new
import dev.alexjl.samazama.ui.icons.search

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
    val uriHandler = LocalUriHandler.current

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
        SectionHeader(stringResource(R.string.other))
        SectionLink(
            label = stringResource(R.string.visit_bookmeter),
            onClick = { uriHandler.openUri(BOOKMETER_BASE_URL) },
            icon = open_in_new
        )
        Text(
            text = stringResource(R.string.about_unofficial, stringResource(R.string.app_name)),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            color = MaterialTheme.colorScheme.outline,
            style = MaterialTheme.typography.bodySmall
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

@Composable
private fun SectionLink(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = chevron_right
) {
    ListItem(
        headlineContent = { Text(label) },
        modifier = modifier.clickable(onClick = onClick),
        trailingContent = { Icon(icon, contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    )
}

@Preview(showBackground = true, widthDp = 320, heightDp = 480)
@Composable
private fun HomeScreenPreview() {
    BookPreviewTheme {
        HomeScreen(
            loggedIn = Result.success(true),
            profile = sampleUserProfile,
            onShelfClick = {},
            onLogInClick = {},
            onRetryProfile = {},
            onSearchClick = {}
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
