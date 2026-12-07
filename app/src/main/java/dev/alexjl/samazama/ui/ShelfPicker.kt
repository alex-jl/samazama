package dev.alexjl.samazama.ui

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.alexjl.samazama.R
import dev.alexjl.samazama.data.BookShelf
import dev.alexjl.samazama.ui.icons.bookmarks
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private val EdgePadding = 16.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ShelfButton(
    shelves: List<BookShelf>,
    movingToShelf: BookShelf?,
    moveFailed: Boolean,
    onMoveToShelf: (BookShelf, LocalDate?) -> Unit,
    modifier: Modifier = Modifier
) {
    var showSheet by rememberSaveable { mutableStateOf(false) }

    FilterChip(
        selected = shelves.isNotEmpty(),
        onClick = { showSheet = true },
        label = {
            Text(
                if (shelves.isEmpty()) {
                    stringResource(R.string.add_to_shelf)
                } else {
                    shelves.map { stringResource(it.labelRes) }.joinToString(" · ")
                }
            )
        },
        modifier = modifier,
        leadingIcon = {
            Icon(
                imageVector = if (shelves.isEmpty()) bookmarks else Icons.Filled.Check,
                contentDescription = null,
                modifier = Modifier.size(FilterChipDefaults.IconSize)
            )
        },
        trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) }
    )
    if (showSheet) {
        ModalBottomSheet(onDismissRequest = { showSheet = false }) {
            ShelfSheetContent(shelves, movingToShelf, moveFailed, onMoveToShelf)
        }
    }
}

@Composable
private fun ShelfSheetContent(
    shelves: List<BookShelf>,
    movingToShelf: BookShelf?,
    moveFailed: Boolean,
    onMoveToShelf: (BookShelf, LocalDate?) -> Unit
) {
    var confirmingShelf by rememberSaveable { mutableStateOf<BookShelf?>(null) }
    var pickingReadDate by rememberSaveable { mutableStateOf(false) }

    Column(modifier = Modifier.padding(bottom = 16.dp)) {
        SectionHeader(stringResource(R.string.your_shelves))
        Column(modifier = Modifier.selectableGroup()) {
            BookShelf.entries.forEach { shelf ->
                val selected = shelf in shelves
                ListItem(
                    headlineContent = { Text(stringResource(shelf.labelRes)) },
                    modifier = Modifier.selectable(
                        selected = selected,
                        enabled = movingToShelf == null,
                        role = Role.RadioButton,
                        onClick = {
                            when {
                                shelves == listOf(shelf) -> Unit
                                BookShelf.READ in shelves && shelf != BookShelf.READ ->
                                    confirmingShelf = shelf
                                shelf == BookShelf.READ && BookShelf.READ !in shelves ->
                                    pickingReadDate = true
                                else -> onMoveToShelf(shelf, null)
                            }
                        }
                    ),
                    leadingContent = {
                        if (shelf == movingToShelf) {
                            Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            }
                        } else {
                            RadioButton(selected = selected, onClick = null)
                        }
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                )
            }
        }
        if (moveFailed) {
            Text(
                text = stringResource(R.string.failed_to_move_book),
                modifier = Modifier.padding(horizontal = EdgePadding, vertical = 8.dp),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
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

private val EARLIEST_READ_DATE = LocalDate.of(1970, 1, 1)

private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.toUtcDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
