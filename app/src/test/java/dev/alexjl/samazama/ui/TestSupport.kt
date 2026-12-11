package dev.alexjl.samazama.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import dev.alexjl.samazama.api.ProgressUnit
import dev.alexjl.samazama.data.BookShelf
import dev.alexjl.samazama.data.UserProfile
import dev.alexjl.samazama.data.sampleUserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

class FakeReadingSync(
    override var loggedIn: Boolean = true,
    pagesRead: Int? = null,
    var failLog: Boolean = false,
    progress: ReadingProgress? = pagesRead?.let { ReadingProgress(ProgressUnit.PAGES, it, 400) },
    private val storedShelves: Map<Int, BookShelf> = emptyMap()
) : ReadingSync {
    val serverProgress = MutableStateFlow(progress)
    val logged = mutableListOf<Triple<Int, Int, Int>>()
    val shelved = mutableListOf<Pair<Int, BookShelf?>>()
    val aliases = mutableMapOf<Int, List<Int>>()

    override fun progress(bookId: Int): Flow<ReadingProgress?> = serverProgress

    override suspend fun setPagesRead(bookId: Int, pagesRead: Int, totalPages: Int) {
        if (failLog) throw java.io.IOException("offline")
        logged += Triple(bookId, pagesRead, totalPages)
        serverProgress.value = ReadingProgress(ProgressUnit.PAGES, pagesRead, totalPages)
    }

    override suspend fun setShelf(bookId: Int, shelf: BookShelf?, aliasIds: List<Int>) {
        shelved += bookId to shelf
        aliases[bookId] = aliasIds
    }

    override fun statuses(bookIds: List<Int>): Flow<Map<Int, ReadingStatus>> =
        serverProgress.map { progress ->
            bookIds.associateWith { id ->
                val last = shelved.lastOrNull { it.first == id }
                ReadingStatus(progress, if (last != null) last.second else storedShelves[id])
            }
        }
}

class FakeSession(override var profile: UserProfile? = sampleUserProfile) : Session {
    override var shelvesVersion by mutableIntStateOf(0)
    var shelvesChangedCount = 0

    override fun onShelvesChanged() {
        shelvesChangedCount++
        shelvesVersion++
    }
}
