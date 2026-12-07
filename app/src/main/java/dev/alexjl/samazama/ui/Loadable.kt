package dev.alexjl.samazama.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.alexjl.samazama.data.Page
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class Loadable<T>(
    private val scope: CoroutineScope,
    private val tag: String,
    private val failure: String,
    private val onLoaded: (T) -> Unit = {},
    private val fetch: suspend () -> T
) {
    var result by mutableStateOf<Result<T>?>(null)
        private set
    var refreshing by mutableStateOf(false)
        private set

    private var job: Job? = null

    fun load() = start(refresh = false)

    fun loadIfNeeded() {
        if (job == null) load()
    }

    fun refresh() = start(refresh = true)

    fun cancel() {
        job?.cancel()
        refreshing = false
    }

    fun set(value: T) {
        cancel()
        result = Result.success(value)
    }

    fun update(transform: (T) -> T) {
        result = result?.map(transform)
    }

    private fun start(refresh: Boolean) {
        job?.cancel()
        if (!refresh) result = null
        refreshing = refresh
        job = scope.launch {
            val loaded = loadResult(tag, failure) { fetch() }
            loaded.onSuccess(onLoaded)
            result = result.refreshedWith(loaded)
            refreshing = false
        }
    }
}

data class MoreItems<T>(
    val items: List<T> = emptyList(),
    val hasMore: Boolean = false,
    val loading: Boolean = false,
    val failed: Boolean = false
)

class MoreLoader<T, P : Page<T>>(
    private val scope: CoroutineScope,
    private val tag: String,
    private val failure: String,
    private val key: (T) -> Any,
    private val fetchAfter: suspend (P) -> P
) {
    var state by mutableStateOf(MoreItems<T>())
        private set

    private var lastPage: P? = null
    private var job: Job? = null

    fun reset(page: P) {
        job?.cancel()
        lastPage = page
        state = MoreItems(page.items.distinctBy(key), page.hasNextPage)
    }

    fun loadMore() {
        val last = lastPage ?: return
        if (state.loading) return
        state = state.copy(loading = true, failed = false)
        job = scope.launch {
            val result = loadResult(tag, failure) { fetchAfter(last) }
            result.onSuccess { page ->
                lastPage = page
                val known = state.items.mapTo(HashSet(), key)
                state = state.copy(
                    items = state.items + page.items.filter { known.add(key(it)) },
                    hasMore = page.hasNextPage
                )
            }
            state = state.copy(loading = false, failed = result.isFailure)
        }
    }
}
