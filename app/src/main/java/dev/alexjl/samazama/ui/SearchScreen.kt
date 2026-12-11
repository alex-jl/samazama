package dev.alexjl.samazama.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.alexjl.samazama.R
import dev.alexjl.samazama.data.Book
import dev.alexjl.samazama.data.BookPage
import dev.alexjl.samazama.data.sampleBooks
import dev.alexjl.samazama.ui.icons.close
import dev.alexjl.samazama.ui.icons.search

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onBookClick: (Book) -> Unit,
    grid: Boolean,
    onToggleGrid: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }

    AppScreen(
        title = "",
        modifier = modifier,
        topBarActions = {
            BookGridToggle(grid = grid, onToggle = onToggleGrid, modifier = Modifier.padding(end = 4.dp))
        },
        refreshing = viewModel.results.refreshing,
        onRefresh = if (viewModel.keyword != null) viewModel.results::refresh else null,
        topBarContent = {
            SearchField(
                query = viewModel.query,
                onQueryChange = viewModel::updateQuery,
                onSearch = viewModel::search,
                onClear = {
                    viewModel.clear()
                    focusRequester.requestFocus()
                },
                clearable = viewModel.query.isNotEmpty() || viewModel.keyword != null,
                modifier = Modifier.focusRequester(focusRequester)
            )
        }
    ) {
        SearchContent(
            hasSearched = viewModel.keyword != null,
            results = viewModel.results.result,
            books = viewModel.books.state,
            onBookClick = onBookClick,
            onLoadMore = viewModel.books::loadMore,
            onRetry = viewModel.results::load,
            grid = grid
        )
    }
}

@Composable
fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit,
    clearable: Boolean,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val interactionSource = remember { MutableInteractionSource() }
    val colors = TextFieldDefaults.colors(
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent
    )

    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 4.dp)
            .height(48.dp),
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            color = MaterialTheme.colorScheme.onSurface
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(
            onSearch = {
                focusManager.clearFocus()
                onSearch()
            }
        ),
        singleLine = true,
        interactionSource = interactionSource
    ) { innerTextField ->
        TextFieldDefaults.DecorationBox(
            value = query,
            innerTextField = innerTextField,
            enabled = true,
            singleLine = true,
            visualTransformation = VisualTransformation.None,
            interactionSource = interactionSource,
            placeholder = { Text(stringResource(R.string.search_hint)) },
            leadingIcon = { Icon(search, contentDescription = null) },
            trailingIcon = {
                if (clearable) {
                    IconButton(onClick = onClear) {
                        Icon(close, stringResource(R.string.clear))
                    }
                }
            },
            shape = CircleShape,
            colors = colors,
            contentPadding = TextFieldDefaults.contentPaddingWithoutLabel(top = 0.dp, bottom = 0.dp)
        )
    }
}

@Composable
private fun SearchPrompt(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = search,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = stringResource(R.string.search_prompt),
            modifier = Modifier.padding(top = 16.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SearchContent(
    hasSearched: Boolean,
    results: Result<BookPage>?,
    books: MoreItems<Book>,
    onBookClick: (Book) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    grid: Boolean = false
) {
    Box(modifier = modifier.fillMaxSize()) {
        when {
            !hasSearched -> SearchPrompt()
            results == null -> LoadingScreen(stringResource(R.string.searching))
            else -> results.fold(
                onSuccess = {
                    PagedBookList(
                        books = books,
                        totalCount = it.totalCount,
                        emptyMessage = stringResource(R.string.no_results),
                        onBookClick = onBookClick,
                        onLoadMore = onLoadMore,
                        grid = grid
                    )
                },
                onFailure = {
                    ErrorScreen(
                        message = stringResource(R.string.failed_to_search),
                        onRetry = onRetry
                    )
                }
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 320, heightDp = 480)
@Composable
private fun SearchScreenPreview() {
    BookPreviewTheme {
        SearchContent(
            hasSearched = true,
            results = Result.success(
                BookPage(books = sampleBooks, page = 1, pageCount = 3, totalCount = 51)
            ),
            books = MoreItems(sampleBooks, hasMore = true),
            onBookClick = {},
            onLoadMore = {},
            onRetry = {}
        )
    }
}
