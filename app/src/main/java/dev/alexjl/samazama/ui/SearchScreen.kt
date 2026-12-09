package dev.alexjl.samazama.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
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
    modifier: Modifier = Modifier,
    focusSearchField: Boolean = false,
    onSearchFieldFocused: () -> Unit = {}
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(focusSearchField) {
        if (focusSearchField) {
            focusRequester.requestFocus()
            onSearchFieldFocused()
        }
    }

    AppScreen(
        title = "",
        modifier = modifier,
        refreshing = viewModel.results.refreshing,
        onRefresh = if (viewModel.keyword != null) viewModel.results::refresh else null,
        topBarContent = {
            SearchField(
                query = viewModel.query,
                onQueryChange = viewModel::updateQuery,
                onSearch = viewModel::search,
                modifier = Modifier.focusRequester(focusRequester)
            )
        }
    ) {
        SearchContent(
            hasSearched = viewModel.keyword != null,
            results = viewModel.results.result,
            onBookClick = onBookClick,
            onPageChange = viewModel::goToPage,
            onRetry = viewModel.results::load
        )
    }
}

@Composable
fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current

    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        placeholder = { Text(stringResource(R.string.search_hint)) },
        leadingIcon = { Icon(search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(close, stringResource(R.string.clear))
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(
            onSearch = {
                focusManager.clearFocus()
                onSearch()
            }
        ),
        singleLine = true,
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent
        )
    )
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
    onBookClick: (Book) -> Unit,
    onPageChange: (Int) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        when {
            !hasSearched -> SearchPrompt()
            results == null -> LoadingScreen(stringResource(R.string.searching))
            else -> results.fold(
                onSuccess = {
                    PagedBookList(
                        results = it,
                        emptyMessage = stringResource(R.string.no_results),
                        onBookClick = onBookClick,
                        onPageChange = onPageChange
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
                BookPage(books = sampleBooks, page = 2, pageCount = 3, totalCount = 51)
            ),
            onBookClick = {},
            onPageChange = {},
            onRetry = {}
        )
    }
}
