package dev.alexjl.samazama.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.alexjl.samazama.api.fetchRankings
import dev.alexjl.samazama.data.Book
import dev.alexjl.samazama.data.BookFormat
import dev.alexjl.samazama.data.RankingPeriod

class BookRankingViewModel(
    private val savedState: SavedStateHandle,
    fetch: suspend (BookFormat, RankingPeriod) -> List<Book> = { format, period ->
        fetchRankings(format = format, period = period)
    }
) : ViewModel() {
    var format by mutableStateOf(savedState.get<BookFormat>(FORMAT_KEY) ?: BookFormat.BUNKO)
        private set
    var period by mutableStateOf(savedState.get<RankingPeriod>(PERIOD_KEY) ?: RankingPeriod.MONTH)
        private set

    val rankings = Loadable(viewModelScope, "BookRankingViewModel", "Failed to load rankings") {
        fetch(format, period)
    }

    init {
        rankings.load()
    }

    fun selectFormat(format: BookFormat) {
        this.format = format
        savedState[FORMAT_KEY] = format
        rankings.load()
    }

    fun selectPeriod(period: RankingPeriod) {
        this.period = period
        savedState[PERIOD_KEY] = period
        rankings.load()
    }

    private companion object {
        const val FORMAT_KEY = "format"
        const val PERIOD_KEY = "period"
    }
}
