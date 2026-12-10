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
        val progress = json.decodeFromString<BookProgress>(
            """{"_id":"k1","_creationTime":1.7e12,"bookmeterId":4965689,"pagesRead":120,"totalPages":372}"""
        )

        assertEquals(120, progress.pagesRead)
    }

    @Test
    fun `reads the recently read books`() {
        val books = json.decodeFromString<List<RecentBook>>(
            """[{"bookmeterId":4965689,"pagesRead":120,"totalPages":372,"charactersRead":0,"totalCharacters":0,"lastReadAt":1.7e12}]"""
        )

        assertEquals(4965689, books.single().bookmeterId)
        assertEquals(120, books.single().progress.pagesRead)
        assertEquals(372, books.single().progress.totalPages)
    }

    @Test
    fun `reads the characters read from a tracked book`() {
        val progress = json.decodeFromString<BookProgress>(
            """{"_id":"k1","_creationTime":1.7e12,"bookmeterId":4965689,"pagesRead":120,"totalPages":372,"charactersRead":5000,"totalCharacters":180000}"""
        )

        assertEquals(5000, progress.charactersRead)
        assertEquals(180000, progress.totalCharacters)
    }
}
