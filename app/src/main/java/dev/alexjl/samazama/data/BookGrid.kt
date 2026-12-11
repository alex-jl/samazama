package dev.alexjl.samazama.data

import android.content.Context
import androidx.core.content.edit

private const val BOOK_GRID_KEY = "book_grid"

fun loadBookGrid(context: Context): Boolean =
    context.getSharedPreferences(SETTINGS_PREFS, Context.MODE_PRIVATE).getBoolean(BOOK_GRID_KEY, false)

fun saveBookGrid(context: Context, grid: Boolean) {
    context.getSharedPreferences(SETTINGS_PREFS, Context.MODE_PRIVATE).edit {
        putBoolean(BOOK_GRID_KEY, grid)
    }
}
