package dev.alexjl.samazama.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.alexjl.samazama.R
import dev.alexjl.samazama.api.ProgressUnit
import java.text.NumberFormat

data class PageLogState(
    val progress: ReadingProgress? = null,
    val logging: Boolean = false,
    val failed: Boolean = false
)

@Composable
internal fun ReadingProgressPanel(
    state: PageLogState,
    totalPages: Int?,
    onLogPages: (Int) -> Unit,
    modifier: Modifier = Modifier,
    completed: Boolean = false
) {
    val progress = state.progress
    var showDialog by rememberSaveable { mutableStateOf(false) }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        val characters = progress?.takeIf { it.unit == ProgressUnit.CHARACTERS && it.total > 0 }
        val hasPages = totalPages != null && totalPages > 0
        val gaugeModifier = Modifier.fillMaxWidth(0.5f)
        val logLabel = if (hasPages) stringResource(R.string.log_pages) else null
        val onLog = if (hasPages) ({ showDialog = true }) else null
        when {
            characters != null -> ProgressGauge(
                value = if (completed) characters.total else characters.read,
                total = characters.total,
                totalText = pluralStringResource(R.plurals.of_total_characters, characters.total, characters.total),
                emptyText = "",
                description = pluralStringResource(
                    R.plurals.characters_read_of_total,
                    characters.total,
                    if (completed) characters.total else characters.read,
                    characters.total
                ),
                modifier = gaugeModifier,
                onClickLabel = logLabel,
                onClick = onLog
            )
            totalPages != null && hasPages -> {
                val pagesRead = if (completed) totalPages else progress?.pagesRead(totalPages) ?: 0
                ProgressGauge(
                    value = pagesRead,
                    total = totalPages,
                    totalText = pluralStringResource(R.plurals.of_total_pages, totalPages, totalPages),
                    emptyText = "",
                    description = pluralStringResource(R.plurals.pages_read_of_total, totalPages, pagesRead, totalPages),
                    modifier = gaugeModifier,
                    onClickLabel = logLabel,
                    onClick = onLog
                )
            }
            else -> ProgressGauge(
                value = null,
                total = 0,
                totalText = "",
                emptyText = stringResource(R.string.no_page_count),
                description = stringResource(R.string.no_page_count),
                modifier = gaugeModifier,
                full = completed
            )
        }
    }
    if (showDialog && totalPages != null) {
        LogPagesDialog(
            pagesRead = progress?.pagesRead(totalPages),
            totalPages = totalPages,
            logging = state.logging,
            failed = state.failed,
            onDismiss = { showDialog = false },
            onLogPages = onLogPages
        )
    }
}

@Composable
private fun ProgressGauge(
    value: Int?,
    total: Int,
    totalText: String,
    emptyText: String,
    description: String,
    modifier: Modifier = Modifier,
    onClickLabel: String? = null,
    onClick: (() -> Unit)? = null,
    full: Boolean = false
) {
    val fraction by animateFloatAsState(
        targetValue = when {
            full -> 1f
            value == null || total <= 0 -> 0f
            else -> (value.toFloat() / total).coerceIn(0f, 1f)
        },
        label = "gaugeProgress"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val progressColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .widthIn(max = GaugeMaxWidth)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClickLabel = onClickLabel, onClick = onClick)
                } else {
                    Modifier
                }
            )
            .clearAndSetSemantics { contentDescription = description }
            .padding(8.dp)
            .aspectRatio(1.8f),
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val stroke = GaugeStroke.toPx()
            val diameter = minOf(size.width, size.height * 2 - stroke) - stroke
            val topLeft = Offset((size.width - diameter) / 2, stroke / 2)
            val arcSize = Size(diameter, diameter)
            val style = Stroke(width = stroke, cap = StrokeCap.Round)
            drawArc(trackColor, 180f, 180f, useCenter = false, topLeft = topLeft, size = arcSize, style = style)
            if (fraction > 0f) {
                drawArc(progressColor, 180f, 180f * fraction, useCenter = false, topLeft = topLeft, size = arcSize, style = style)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (value == null) {
                Text(
                    text = emptyText,
                    color = if (onClick != null) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    style = MaterialTheme.typography.labelLarge
                )
            } else {
                Text(
                    text = NumberFormat.getIntegerInstance().format(value),
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = totalText,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

private val GaugeMaxWidth = 168.dp
private val GaugeStroke = 8.dp

@Composable
private fun LogPagesDialog(
    pagesRead: Int?,
    totalPages: Int,
    logging: Boolean,
    failed: Boolean,
    onDismiss: () -> Unit,
    onLogPages: (Int) -> Unit
) {
    var text by rememberSaveable { mutableStateOf(pagesRead?.toString().orEmpty()) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val entered = text.toIntOrNull()
    val pages = entered?.takeIf { it in 0..totalPages }
    val submit = {
        if (pages != null && !logging) {
            submitted = true
            onLogPages(pages)
        }
    }

    LaunchedEffect(submitted, logging, failed) {
        if (submitted && !logging) {
            submitted = false
            if (!failed) onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.log_pages)) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { value -> text = value.filter { it.isDigit() }.take(5) },
                    label = { Text(stringResource(R.string.pages_read_label)) },
                    trailingIcon = {
                        Text(
                            text = stringResource(R.string.pages_total_suffix, totalPages),
                            modifier = Modifier.padding(end = 16.dp),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    },
                    isError = entered != null && pages == null,
                    singleLine = true,
                    enabled = !logging,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() })
                )
                if (failed) {
                    Text(
                        text = stringResource(R.string.failed_to_log_pages),
                        modifier = Modifier.padding(top = 8.dp),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = submit, enabled = pages != null && !logging) {
                if (logging) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Text(stringResource(R.string.log))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
