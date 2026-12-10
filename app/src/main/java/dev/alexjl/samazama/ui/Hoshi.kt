package dev.alexjl.samazama.ui

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri

@Composable
internal fun rememberOpenInHoshi(bookId: Int): (() -> Unit)? {
    val context = LocalContext.current
    return remember(bookId) {
        val intent = Intent(Intent.ACTION_VIEW, "hoshi://bookmeter/books/$bookId".toUri())
        if (intent.resolveActivity(context.packageManager) != null) {
            { context.startActivity(intent) }
        } else {
            null
        }
    }
}
