package dev.alexjl.samazama.api

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class SyncClientTest {

    @Test
    fun `returns the value of a successful call`() {
        val value = parseFunctionResult("auth:isAuthenticated", """{"status":"success","value":false}""")

        assertEquals(false, value)
    }

    @Test(expected = SyncServerException::class)
    fun `throws when the call fails`() {
        parseFunctionResult("auth:signOut", """{"status":"error","errorMessage":"Server Error"}""")
    }

    @Test
    fun `reads the tokens of a completed sign-in`() {
        val tokens = parseSignInResult(
            JSONObject(
                """{"status":"complete","tokens":{"accessToken":"a","refreshToken":"r","refreshTokenExpiresAt":1767225600000,"userId":"u"}}"""
            )
        )

        assertEquals(SyncTokens("a", "r", 1767225600000), tokens)
    }

    @Test(expected = SyncServerException::class)
    fun `throws when the sign-in is rejected`() {
        parseSignInResult(JSONObject("""{"status":"error","userError":{"error":"INVALID_CODE"}}"""))
    }
}
