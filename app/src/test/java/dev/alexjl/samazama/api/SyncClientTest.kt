package dev.alexjl.samazama.api

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SyncClientTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `reads the tokens of a completed sign-in`() {
        val result = json.decodeFromString<SignInResult>(
            """{"status":"complete","tokens":{"accessToken":"a","refreshToken":"r","refreshTokenExpiresAt":1767225600000,"userId":"u"}}"""
        )

        assertEquals(SyncTokens("a", "r", 1767225600000), result.toSyncTokens())
    }

    @Test(expected = SyncServerException::class)
    fun `throws when the sign-in is rejected`() {
        json.decodeFromString<SignInResult>("""{"status":"error","userError":{"error":"INVALID_CODE"}}""")
            .toSyncTokens()
    }

    @Test
    fun `reads the rotated tokens of a refresh`() {
        val result = json.decodeFromString<RefreshResult>(
            """{"kind":"rotated","tokens":{"accessToken":"a2","refreshToken":"r2","refreshTokenExpiresAt":1767225600000,"userId":"u"}}"""
        )

        assertEquals(SyncTokens("a2", "r2", 1767225600000), result.toSyncTokens())
    }

    @Test
    fun `a refresh without a session gives no tokens`() {
        assertNull(json.decodeFromString<RefreshResult>("""{"kind":"noSession"}""").toSyncTokens())
    }

    @Test
    fun `reads the pages read from a tracked book`() {
        val book = json.decodeFromString<SyncedBook>(
            """{"bookmeterId":4965689,"trackedAt":1.7e12,"lastReadAt":1.7e12,"shelf":"reading","progress":{"unit":"pages","read":120,"total":372,"fraction":0.32}}"""
        )

        assertEquals(SyncedProgress(ProgressUnit.PAGES, 120.0, 372.0), book.progress)
        assertEquals(120, book.progress?.read)
    }

    @Test
    fun `reads the characters read from a tracked book`() {
        val book = json.decodeFromString<SyncedBook>(
            """{"bookmeterId":4965689,"trackedAt":1.7e12,"lastReadAt":1.7e12,"shelf":"reading","progress":{"unit":"characters","read":5000,"total":180000,"fraction":0.03}}"""
        )

        assertEquals(ProgressUnit.CHARACTERS, book.progress?.unit)
        assertEquals(5000, book.progress?.read)
        assertEquals(180000, book.progress?.total)
    }

    @Test
    fun `reads a tracked book without progress`() {
        val book = json.decodeFromString<SyncedBook>(
            """{"bookmeterId":4965689,"trackedAt":1.7e12,"lastReadAt":1.7e12,"shelf":"owned","progress":null}"""
        )

        assertNull(book.progress)
        assertEquals(SyncedShelf.OWNED, book.shelf)
    }

    @Test
    fun `reads the recently read books`() {
        val books = json.decodeFromString<List<SyncedBook>>(
            """[{"bookmeterId":4965689,"trackedAt":1.7e12,"lastReadAt":1.7e12,"shelf":"reading","progress":{"unit":"pages","read":120,"total":372,"fraction":0.32}}]"""
        )

        assertEquals(4965689, books.single().bookmeterId)
        assertEquals(372, books.single().progress?.total)
    }
}
