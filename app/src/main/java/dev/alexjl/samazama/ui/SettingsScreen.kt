package dev.alexjl.samazama.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.alexjl.samazama.R
import dev.alexjl.samazama.api.BOOKMETER_BASE_URL
import dev.alexjl.samazama.data.ThemeMode
import dev.alexjl.samazama.data.UserProfile
import dev.alexjl.samazama.data.sampleUserProfile
import dev.alexjl.samazama.ui.icons.open_in_new
import dev.alexjl.samazama.ui.theme.SamazamaTheme

@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    profile: UserProfile?,
    loggedIn: Boolean?,
    loggingOut: Boolean,
    logOutFailed: Boolean,
    onLogInClick: () -> Unit,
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
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            ThemeMode.entries.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = option == themeMode,
                    onClick = { onThemeModeChange(option) },
                    shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        activeBorderColor = Color.Transparent,
                        inactiveBorderColor = Color.Transparent
                    ),
                    icon = {}
                ) {
                    Text(stringResource(option.labelRes))
                }
            }
        }
        if (loggedIn != null || loggingOut) {
            SectionHeader(stringResource(R.string.account))
        }
        if (loggedIn == true || loggingOut) {
            ListItem(
                headlineContent = {
                    Text(
                        text = profile?.name.orEmpty(),
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 1
                    )
                },
                leadingContent = {
                    AsyncImage(
                        model = profile?.imageUrl,
                        contentDescription = null,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentScale = ContentScale.Crop
                    )
                },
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
                trailingContent = {
                    OutlinedButton(onClick = onLogOutClick, enabled = !loggingOut) {
                        Text(stringResource(if (loggingOut) R.string.logging_out else R.string.log_out))
                    }
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            )
        } else if (loggedIn == false) {
            ListItem(
                headlineContent = { Text(stringResource(R.string.log_in)) },
                modifier = Modifier.clickable(onClick = onLogInClick),
                supportingContent = { Text(stringResource(R.string.log_in_prompt)) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            )
        }
        SectionHeader(stringResource(R.string.sync_server))
        if (syncLoggedIn) {
            ListItem(
                headlineContent = { Text(stringResource(R.string.logged_in_with_google)) },
                trailingContent = {
                    OutlinedButton(onClick = onSyncLogOutClick) {
                        Text(stringResource(R.string.log_out))
                    }
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            )
        } else {
            ListItem(
                headlineContent = {
                    Text(
                        stringResource(
                            if (syncLoggingIn) R.string.logging_in else R.string.log_in_with_google
                        )
                    )
                },
                modifier = Modifier.clickable(enabled = !syncLoggingIn, onClick = onSyncLogInClick),
                supportingContent = if (syncLogInFailed) {
                    {
                        Text(
                            text = stringResource(R.string.failed_to_log_in),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    null
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            )
        }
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
            profile = sampleUserProfile,
            loggedIn = true,
            loggingOut = false,
            logOutFailed = false,
            onLogInClick = {},
            onLogOutClick = {},
            syncLoggedIn = false,
            syncLoggingIn = false,
            syncLogInFailed = false,
            onSyncLogInClick = {},
            onSyncLogOutClick = {}
        )
    }
}
