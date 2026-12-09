package dev.alexjl.samazama.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.alexjl.samazama.R
import dev.alexjl.samazama.api.BOOKMETER_BASE_URL
import dev.alexjl.samazama.data.ThemeMode
import dev.alexjl.samazama.ui.icons.open_in_new
import dev.alexjl.samazama.ui.theme.SamazamaTheme

@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    loggedIn: Boolean,
    loggingOut: Boolean,
    logOutFailed: Boolean,
    onLogOutClick: () -> Unit,
    syncLoggedIn: Boolean,
    syncLoggingIn: Boolean,
    syncLogInFailed: Boolean,
    onSyncLogInClick: () -> Unit,
    onSyncLogOutClick: () -> Unit,
    modifier: Modifier = Modifier
) = AppScreen(
    title = stringResource(R.string.settings),
    modifier = modifier
) {
    val uriHandler = LocalUriHandler.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        SectionHeader(stringResource(R.string.dark_mode))
        Column(modifier = Modifier.selectableGroup()) {
            ThemeMode.entries.forEach { option ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .selectable(
                            selected = option == themeMode,
                            onClick = { onThemeModeChange(option) },
                            role = Role.RadioButton
                        )
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = option == themeMode, onClick = null)
                    Text(
                        text = stringResource(option.labelRes),
                        modifier = Modifier.padding(start = 16.dp)
                    )
                }
            }
        }
        if (loggedIn || loggingOut) {
            SectionHeader(stringResource(R.string.account))
            ListItem(
                headlineContent = {
                    Text(stringResource(if (loggingOut) R.string.logging_out else R.string.log_out))
                },
                modifier = Modifier.clickable(enabled = !loggingOut, onClick = onLogOutClick),
                supportingContent = if (logOutFailed) {
                    {
                        Text(
                            text = stringResource(R.string.failed_to_log_out),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    null
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            )
        }
        SectionHeader(stringResource(R.string.sync_server))
        ListItem(
            headlineContent = {
                Text(
                    stringResource(
                        when {
                            syncLoggingIn -> R.string.logging_in
                            syncLoggedIn -> R.string.log_out
                            else -> R.string.log_in_with_google
                        }
                    )
                )
            },
            modifier = Modifier.clickable(
                enabled = !syncLoggingIn,
                onClick = if (syncLoggedIn) onSyncLogOutClick else onSyncLogInClick
            ),
            supportingContent = when {
                syncLogInFailed -> {
                    {
                        Text(
                            text = stringResource(R.string.failed_to_log_in),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                syncLoggedIn -> {
                    { Text(stringResource(R.string.logged_in_with_google)) }
                }
                else -> null
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent)
        )
        SectionHeader(stringResource(R.string.other))
        ListItem(
            headlineContent = { Text(stringResource(R.string.visit_bookmeter)) },
            modifier = Modifier.clickable { uriHandler.openUri(BOOKMETER_BASE_URL) },
            trailingContent = { Icon(open_in_new, contentDescription = null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent)
        )
        Text(
            text = stringResource(R.string.about_unofficial, stringResource(R.string.app_name)),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            color = MaterialTheme.colorScheme.outline,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

private val ThemeMode.labelRes: Int
    @StringRes get() = when (this) {
        ThemeMode.SYSTEM -> R.string.dark_mode_system
        ThemeMode.LIGHT -> R.string.dark_mode_off
        ThemeMode.DARK -> R.string.dark_mode_on
    }

@Preview(showBackground = true, widthDp = 320, heightDp = 640)
@Composable
private fun SettingsScreenPreview() {
    SamazamaTheme {
        SettingsScreen(
            themeMode = ThemeMode.SYSTEM,
            onThemeModeChange = {},
            loggedIn = true,
            loggingOut = false,
            logOutFailed = false,
            onLogOutClick = {},
            syncLoggedIn = false,
            syncLoggingIn = false,
            syncLogInFailed = false,
            onSyncLogInClick = {},
            onSyncLogOutClick = {}
        )
    }
}
