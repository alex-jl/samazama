package dev.alexjl.samazama.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.alexjl.samazama.R
import dev.alexjl.samazama.data.Book

@Composable
internal fun PagedBookList(
    books: MoreItems<Book>,
    totalCount: Int,
    emptyMessage: String,
    onBookClick: (Book) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
    showShelfBadges: Boolean = true,
    showProgress: Boolean = false,
    grid: Boolean = false
) {
    Column(modifier = modifier.fillMaxSize()) {
        if (books.items.isEmpty()) {
            // Scrollable so that pull-to-refresh still works.
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                item {
                    Box(modifier = Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = emptyMessage,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            BookList(
                books = books.items,
                onBookClick = onBookClick,
                modifier = Modifier.weight(1f),
                showShelfBadges = showShelfBadges,
                showProgress = showProgress,
                grid = grid,
                footer = {
                    BookListFooter(books = books, totalCount = totalCount, onLoadMore = onLoadMore)
                }
            )
        }
    }
}

@Composable
private fun BookListFooter(books: MoreItems<Book>, totalCount: Int, onLoadMore: () -> Unit) {
    val shown = books.items.size
    val summary = if (books.hasMore) {
        pluralStringResource(R.plurals.books_shown, totalCount, 1, shown, totalCount)
    } else {
        pluralStringResource(R.plurals.all_books_shown, shown, shown)
    }
    val style = MaterialTheme.typography.bodySmall
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (books.failed && !books.loading) {
            Text(
                text = stringResource(R.string.failed_to_load_more),
                color = MaterialTheme.colorScheme.error,
                style = style
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = summary,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = style,
                textAlign = TextAlign.Center
            )
            if (books.hasMore) {
                Text(
                    text = " · ",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = style
                )
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.show_more),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(enabled = !books.loading, role = Role.Button, onClick = onLoadMore)
                            .alpha(if (books.loading) 0f else 1f),
                        color = MaterialTheme.colorScheme.primary,
                        style = style
                    )
                    if (books.loading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    }
                }
            }
        }
    }
}
