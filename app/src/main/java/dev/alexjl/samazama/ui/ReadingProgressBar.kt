package dev.alexjl.samazama.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import dev.alexjl.samazama.R
import dev.alexjl.samazama.data.BookShelf
import dev.alexjl.samazama.ui.icons.check
import kotlin.math.roundToInt

data class ReadingStatus(
    val progress: ReadingProgress? = null,
    val shelf: BookShelf? = null,
    val loading: Boolean = false,
    val lastReadAt: Long? = null
)

private val LoadingStatus = ReadingStatus(loading = true)

@Composable
internal fun rememberReadingStatuses(
    bookIds: List<Int>,
    sync: ReadingSync = SyncStore
): ((Int) -> ReadingStatus)? {
    val loggedIn = sync.loggedIn
    val statuses by produceState<Map<Int, ReadingStatus>?>(null, bookIds, loggedIn) {
        value = null
        if (loggedIn && bookIds.isNotEmpty()) sync.statuses(bookIds).collect { value = it }
    }
    if (!loggedIn) return null
    val loaded = statuses
    return { bookId -> loaded?.let { it[bookId] ?: ReadingStatus() } ?: LoadingStatus }
}

private val CompletedBadgeSize = 16.dp
private val ShelfBadgeSize = 22.dp
private const val FILL_DURATION_MS = 600

private class ProgressLook(
    val shown: () -> Float,
    val color: Color,
    val trackColor: Color,
    val description: String
)

@Composable
private fun animateProgressLook(
    fraction: Float,
    completed: Boolean,
    onShelf: Boolean,
    loading: Boolean,
    color: Color,
    trackColor: Color,
    mutedColor: Color,
    mutedTrackColor: Color
): ProgressLook {
    val target = when {
        loading -> 0f
        completed -> 1f
        else -> fraction
    }
    val shown = animateFloatAsState(target, tween(FILL_DURATION_MS), label = "readingProgress")
    val muted = !loading && !onShelf
    val animatedColor by animateColorAsState(
        if (muted) mutedColor else color,
        tween(FILL_DURATION_MS),
        label = "readingProgressColor"
    )
    val animatedTrackColor by animateColorAsState(
        if (muted || loading) mutedTrackColor else trackColor,
        tween(FILL_DURATION_MS),
        label = "readingProgressTrackColor"
    )
    val description = when {
        loading -> stringResource(R.string.loading_book)
        completed -> stringResource(R.string.finished)
        !onShelf -> stringResource(R.string.not_on_a_shelf)
        else -> stringResource(R.string.percent_read, (target * 100).roundToInt())
    }
    return ProgressLook(shown::value, animatedColor, animatedTrackColor, description)
}

@Composable
internal fun BookProgressBar(status: ReadingStatus, modifier: Modifier = Modifier) {
    ReadingProgressBar(
        fraction = status.progress?.fraction ?: 0f,
        completed = false,
        modifier = modifier,
        loading = status.loading
    )
}

@Composable
internal fun ReadingProgressBar(
    fraction: Float,
    completed: Boolean,
    modifier: Modifier = Modifier,
    onShelf: Boolean = true,
    loading: Boolean = false
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val look = animateProgressLook(
        fraction, completed, onShelf, loading,
        color = ProgressIndicatorDefaults.linearColor,
        trackColor = ProgressIndicatorDefaults.linearTrackColor,
        mutedColor = onSurface.copy(alpha = 0.38f),
        mutedTrackColor = onSurface.copy(alpha = 0.12f)
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(CompletedBadgeSize)
            .clearAndSetSemantics { contentDescription = look.description },
        contentAlignment = Alignment.Center
    ) {
        LinearProgressIndicator(
            progress = look.shown,
            modifier = Modifier.fillMaxWidth(),
            color = look.color,
            trackColor = look.trackColor,
            drawStopIndicator = {}
        )
        CompletedBadge(visible = completed && !loading)
    }
}

@Composable
internal fun ShelfBadge(shelf: BookShelf?, modifier: Modifier = Modifier) {
    AnimatedContent(
        targetState = shelf,
        modifier = modifier,
        transitionSpec = {
            (scaleIn(tween(FILL_DURATION_MS / 2)) + fadeIn(tween(FILL_DURATION_MS / 2)))
                .togetherWith(scaleOut(tween(FILL_DURATION_MS / 2)) + fadeOut(tween(FILL_DURATION_MS / 2)))
        },
        contentAlignment = Alignment.Center,
        label = "shelfBadge"
    ) { shown ->
        if (shown != null) {
            val label = stringResource(shown.labelRes)
            Box(
                modifier = Modifier
                    .size(ShelfBadgeSize)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                    .clearAndSetSemantics { contentDescription = label },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (shown == BookShelf.READ) check else shown.icon(selected = true),
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
        } else {
            Box(modifier = Modifier.size(ShelfBadgeSize))
        }
    }
}

@Composable
private fun CompletedBadge(visible: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = scaleIn(tween(FILL_DURATION_MS / 2, delayMillis = FILL_DURATION_MS / 2)) +
            fadeIn(tween(FILL_DURATION_MS / 2, delayMillis = FILL_DURATION_MS / 2)),
        exit = scaleOut() + fadeOut()
    ) {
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
