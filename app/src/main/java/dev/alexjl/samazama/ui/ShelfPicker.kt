package dev.alexjl.samazama.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.alexjl.samazama.R
import dev.alexjl.samazama.data.BookShelf
import dev.alexjl.samazama.ui.icons.auto_stories
import dev.alexjl.samazama.ui.icons.auto_stories_filled
import dev.alexjl.samazama.ui.icons.bookmark
import dev.alexjl.samazama.ui.icons.bookmark_filled
import dev.alexjl.samazama.ui.icons.check_circle
import dev.alexjl.samazama.ui.icons.check_circle_filled
import dev.alexjl.samazama.ui.icons.home_storage
import dev.alexjl.samazama.ui.icons.home_storage_filled
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
internal fun ShelfSelector(
    shelves: List<BookShelf>,
    movingToShelf: BookShelf?,
    onMoveToShelf: (BookShelf, LocalDate?) -> Unit,
    onRemoveFromShelves: () -> Unit,
    modifier: Modifier = Modifier
) {
    var confirmingShelf by rememberSaveable { mutableStateOf<BookShelf?>(null) }
    var pickingReadDate by rememberSaveable { mutableStateOf(false) }
    var removingShelf by rememberSaveable { mutableStateOf<BookShelf?>(null) }

    Row(modifier = modifier.selectableGroup()) {
        SelectorOrder.forEach { shelf ->
            val selected = shelf in shelves
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .selectable(
                        selected = selected,
                        enabled = movingToShelf == null,
                        role = Role.RadioButton,
                        onClick = {
                            when {
                                shelves == listOf(shelf) -> removingShelf = shelf
                                BookShelf.READ in shelves && shelf != BookShelf.READ ->
                                    confirmingShelf = shelf
                                shelf == BookShelf.READ && BookShelf.READ !in shelves ->
                                    pickingReadDate = true
                                else -> onMoveToShelf(shelf, null)
                            }
                        }
                    )
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 56.dp, height = 32.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (shelf == movingToShelf) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = shelf.icon(selected),
                            contentDescription = null,
                            tint = if (selected) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
                Text(
                    text = stringResource(shelf.labelRes),
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
    confirmingShelf?.let { shelf ->
        AlertDialog(
            onDismissRequest = { confirmingShelf = null },
            title = {
                Text(stringResource(R.string.move_completed_book_title, stringResource(shelf.labelRes)))
            },
            text = {
                Text(
                    stringResource(
                        R.string.move_completed_book_message,
                        stringResource(BookShelf.READ.labelRes)
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingShelf = null
                        onMoveToShelf(shelf, null)
                    }
                ) {
                    Text(stringResource(R.string.move))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingShelf = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
    removingShelf?.let { shelf ->
        AlertDialog(
            onDismissRequest = { removingShelf = null },
            title = {
                Text(stringResource(R.string.remove_from_shelf_title, stringResource(shelf.labelRes)))
            },
            text = {
                Text(
                    stringResource(
                        if (shelf == BookShelf.READ) {
                            R.string.remove_completed_book_message
                        } else {
                            R.string.remove_from_shelf_message
                        }
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        removingShelf = null
                        onRemoveFromShelves()
                    }
                ) {
                    Text(stringResource(R.string.remove))
                }
            },
            dismissButton = {
                TextButton(onClick = { removingShelf = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
    if (pickingReadDate) {
        ReadDatePickerDialog(
            onDismiss = { pickingReadDate = false },
            onConfirm = { date ->
                pickingReadDate = false
                onMoveToShelf(BookShelf.READ, date)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReadDatePickerDialog(onDismiss: () -> Unit, onConfirm: (LocalDate?) -> Unit) {
    val today = remember { LocalDate.now() }
    var dateUnknown by rememberSaveable { mutableStateOf(false) }
    val state = rememberDatePickerState(
        initialSelectedDateMillis = today.toUtcMillis(),
        yearRange = EARLIEST_READ_DATE.year..today.year,
        selectableDates = remember(today) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    utcTimeMillis in EARLIEST_READ_DATE.toUtcMillis()..today.toUtcMillis()
            }
        }
    )
    LaunchedEffect(state.selectedDateMillis) {
        if (state.selectedDateMillis != null) dateUnknown = false
    }
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    if (dateUnknown) {
                        onConfirm(null)
                    } else {
                        state.selectedDateMillis?.let { onConfirm(it.toUtcDate()) }
                    }
                },
                enabled = dateUnknown || state.selectedDateMillis != null
            ) {
                Text(stringResource(R.string.mark_completed))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    ) {
        val dateFormatter = remember { DatePickerDefaults.dateFormatter() }
        DatePicker(
            state = state,
            title = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 12.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.date_finished),
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .toggleable(
                                value = dateUnknown,
                                role = Role.Checkbox,
                                onValueChange = { unknown ->
                                    dateUnknown = unknown
                                    if (unknown) state.selectedDateMillis = null
                                }
                            )
                            .padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = dateUnknown, onCheckedChange = null, modifier = Modifier.padding(8.dp))
                        Text(stringResource(R.string.unknown))
                    }
                }
            },
            headline = {
                val headlineModifier = Modifier.padding(start = 24.dp, end = 12.dp, bottom = 12.dp)
                if (dateUnknown) {
                    Text(
                        text = stringResource(R.string.date_unknown),
                        modifier = headlineModifier,
                        style = MaterialTheme.typography.headlineLarge
                    )
                } else {
                    DatePickerDefaults.DatePickerHeadline(
                        selectedDateMillis = state.selectedDateMillis,
                        displayMode = state.displayMode,
                        dateFormatter = dateFormatter,
                        modifier = headlineModifier
                    )
                }
            }
        )
    }
}

private val SelectorOrder = listOf(BookShelf.WISH, BookShelf.STACKED, BookShelf.READING, BookShelf.READ)

internal fun BookShelf.icon(selected: Boolean): ImageVector = when (this) {
    BookShelf.READ -> if (selected) check_circle_filled else check_circle
    BookShelf.READING -> if (selected) auto_stories_filled else auto_stories
    BookShelf.STACKED -> if (selected) home_storage_filled else home_storage
    BookShelf.WISH -> if (selected) bookmark_filled else bookmark
}

private val EARLIEST_READ_DATE = LocalDate.of(1970, 1, 1)

private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.toUtcDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
