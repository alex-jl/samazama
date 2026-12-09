package dev.alexjl.samazama.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.alexjl.samazama.R
import dev.alexjl.samazama.ui.icons.two_pager

data class PageLogState(
    val pagesRead: Int? = null,
    val logging: Boolean = false,
    val failed: Boolean = false
)

@Composable
internal fun LogPagesButton(
    state: PageLogState,
    totalPages: Int,
    onLogPages: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val pagesRead = state.pagesRead
    var showDialog by rememberSaveable { mutableStateOf(false) }

    AssistChip(
        onClick = { showDialog = true },
        label = {
            Text(
                if (pagesRead == null) {
                    stringResource(R.string.log_pages)
                } else {
                    pluralStringResource(R.plurals.pages_read_of_total, totalPages, pagesRead, totalPages)
                }
            )
        },
        modifier = modifier,
        leadingIcon = {
            Icon(
                imageVector = two_pager,
                contentDescription = null,
                modifier = Modifier.size(AssistChipDefaults.IconSize)
            )
        }
    )
    if (showDialog) {
        LogPagesDialog(
            pagesRead = pagesRead,
            totalPages = totalPages,
            logging = state.logging,
            failed = state.failed,
            onDismiss = { showDialog = false },
            onLogPages = onLogPages
        )
    }
}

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
