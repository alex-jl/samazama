package dev.alexjl.samazama.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import dev.alexjl.samazama.R
import dev.alexjl.samazama.data.Book
import dev.alexjl.samazama.data.BookPage
import dev.alexjl.samazama.data.BookShelf
import dev.alexjl.samazama.data.sampleBooks

@Composable
fun BookShelfScreen(
    viewModel: BookShelfViewModel,
    onBookClick: (Book) -> Unit,
    grid: Boolean,
    onToggleGrid: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ownShelf = viewModel.isOwnShelf
    AppScreen(
        title = stringResource(if (ownShelf) viewModel.shelf.ownTitleRes else viewModel.shelf.titleRes),
        subtitle = if (ownShelf) null else viewModel.books.result?.getOrNull()?.ownerName,
        modifier = modifier,
        topBarActions = { BookGridToggle(grid = grid, onToggle = onToggleGrid) },
        refreshing = viewModel.books.refreshing,
        onRefresh = viewModel.books::refresh
    ) {
        BookShelfContent(
            books = viewModel.books.result,
            more = viewModel.more.state,
            onBookClick = onBookClick,
            onLoadMore = viewModel.more::loadMore,
            onRetry = viewModel.books::load,
            showShelfBadges = !viewModel.isOwnShelf,
            showProgress = viewModel.isOwnShelf && viewModel.shelf == BookShelf.READING,
            grid = grid
        )
    }
}

@Composable
private fun BookShelfContent(
    books: Result<BookPage>?,
    more: MoreItems<Book>,
    onBookClick: (Book) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    showShelfBadges: Boolean = true,
    showProgress: Boolean = false,
    grid: Boolean = false
) {
    Box(modifier = modifier.fillMaxSize()) {
        when (books) {
            null -> LoadingScreen(stringResource(R.string.loading_books))
            else -> books.fold(
                onSuccess = {
                    PagedBookList(
                        books = more,
                        totalCount = it.totalCount,
                        emptyMessage = stringResource(R.string.no_books_on_shelf),
                        onBookClick = onBookClick,
                        onLoadMore = onLoadMore,
                        showShelfBadges = showShelfBadges,
                        showProgress = showProgress,
                        grid = grid
                    )
                },
                onFailure = {
                    ErrorScreen(
                        message = stringResource(R.string.failed_to_load_books),
                        onRetry = onRetry
                    )
                }
            )
        }
    }
}

internal val BookShelf.labelRes: Int
    @StringRes get() = when (this) {
        BookShelf.READ -> R.string.count_read
        BookShelf.READING -> R.string.count_reading
        BookShelf.STACKED -> R.string.count_owned
        BookShelf.WISH -> R.string.count_wish
    }

internal val BookShelf.titleRes: Int
    @StringRes get() = when (this) {
        BookShelf.READ -> R.string.completed_books
        BookShelf.READING -> R.string.in_progress_books
        BookShelf.STACKED -> R.string.owned_books
        BookShelf.WISH -> R.string.want_to_read_books
    }

private val BookShelf.ownTitleRes: Int
    @StringRes get() = when (this) {
        BookShelf.READ -> R.string.my_completed_books
        BookShelf.READING -> R.string.my_in_progress_books
        BookShelf.STACKED -> R.string.my_owned_books
        BookShelf.WISH -> R.string.my_want_to_read_books
    }

@Preview(showBackground = true, widthDp = 320, heightDp = 480)
@Composable
private fun BookShelfContentPreview() {
    BookPreviewTheme {
        BookShelfContent(
            books = Result.success(
                BookPage(books = sampleBooks, page = 1, pageCount = 25, totalCount = 497)
            ),
            more = MoreItems(sampleBooks, hasMore = true),
            onBookClick = {},
            onLoadMore = {},
            onRetry = {}
        )
    }
}
