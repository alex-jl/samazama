package dev.alexjl.samazama.ui

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import dev.alexjl.samazama.R
import dev.alexjl.samazama.data.Book
import dev.alexjl.samazama.data.sampleBooks
import dev.alexjl.samazama.ui.icons.grid_view
import dev.alexjl.samazama.ui.icons.view_list
import dev.alexjl.samazama.ui.theme.SamazamaTheme
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed

private const val GRID_COLUMNS = 3
private const val COVER_ASPECT_RATIO = 2f / 3f

@Composable
fun BookList(
    books: List<Book>,
    onBookClick: (Book) -> Unit,
    modifier: Modifier = Modifier,
    numbered: Boolean = false,
    showShelfBadges: Boolean = true,
    showProgress: Boolean = false,
    grid: Boolean = false,
    footer: (@Composable () -> Unit)? = null
) {
    val lookUp = showShelfBadges || showProgress
    val bookIds = remember(books, lookUp) { if (lookUp) books.map { it.id } else emptyList() }
    val statuses = rememberReadingStatuses(bookIds)
    val status = { book: Book -> if (showShelfBadges) statuses?.invoke(book.id) else null }
    val progress = { book: Book -> if (showProgress) statuses?.invoke(book.id) ?: ReadingStatus() else null }
    if (grid) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(GRID_COLUMNS),
            modifier = modifier,
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            gridItemsIndexed(items = books) { i, book ->
                Column(
                    modifier = Modifier.clickable(
                        onClickLabel = stringResource(R.string.view_book),
                        onClick = { onBookClick(book) }
                    )
                ) {
                    BookCover(
                        book = book,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(COVER_ASPECT_RATIO),
                        displayIndex = if (numbered) i + 1 else null,
                        status = status(book)
                    )
                    progress(book)?.let { BookProgressBar(status = it, modifier = Modifier.padding(top = 2.dp)) }
                }
            }
            if (footer != null) {
                item(span = { GridItemSpan(maxLineSpan) }) { footer() }
            }
        }
    } else {
        LazyColumn(modifier = modifier) {
            itemsIndexed(items = books) { i, book ->
                BookListEntry(
                    book = book,
                    onClick = { onBookClick(book) },
                    displayIndex = if (numbered) i + 1 else null,
                    status = status(book),
                    progress = progress(book)
                )
            }
            if (footer != null) {
                item { footer() }
            }
        }
    }
}

@Composable
internal fun BookGridToggle(grid: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onToggle, modifier = modifier) {
        Icon(
            imageVector = if (grid) view_list else grid_view,
            contentDescription = stringResource(if (grid) R.string.show_as_list else R.string.show_as_grid)
        )
    }
}

@OptIn(ExperimentalCoilApi::class)
@Composable
internal fun BookPreviewTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val previewHandler = AsyncImagePreviewHandler {
        checkNotNull(
            ContextCompat.getDrawable(
                context,
                R.drawable.example_cover
            )
        ).asImage(shareable = true)
    }
    CompositionLocalProvider(LocalAsyncImagePreviewHandler provides previewHandler) {
        SamazamaTheme(content = content)
    }
}

@Preview(showBackground = true, widthDp = 320)
@Preview(
    showBackground = true,
    widthDp = 320,
    uiMode = UI_MODE_NIGHT_YES,
    name = "BookListPreviewDark"
)
@Composable
private fun BookListPreview() {
    BookPreviewTheme {
        BookList(sampleBooks, onBookClick = {})
    }
}

@Preview(showBackground = true, widthDp = 320)
@Preview(
    showBackground = true,
    widthDp = 320,
    uiMode = UI_MODE_NIGHT_YES,
    name = "NumberedBookListPreviewDark"
)
@Composable
private fun NumberedBookListPreview() {
    BookPreviewTheme {
        BookList(sampleBooks, onBookClick = {}, numbered = true)
    }
}
