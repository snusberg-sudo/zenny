package com.faceentry.zenny.data.repository

import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.InMemoryTokenStore
import com.faceentry.zenny.data.remote.ZennyError
import com.faceentry.zenny.testing.json
import com.faceentry.zenny.testing.testApi
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AuthRepositoryTest {
    private val loginOk = """{"message":"Login Successful","token":"7|tok","user":{"id":1,"name":"T","email":"t@e.co","base_currency":"JPY"}}"""

    @Test
    fun `successful sign in saves the token and resets session state`() = runTest {
        val tokens = InMemoryTokenStore()
        var cleared = 0
        val repo = AuthRepository(testApi { json(loginOk) }, tokens) { cleared++ }

        val result = repo.signIn("t@e.co", "password1")

        assertIs<ApiResult.Success<Unit>>(result)
        assertEquals("7|tok", tokens.accessToken())
        assertEquals(1, cleared, "stale HTTP auth cache must be dropped after a new login")
        assertTrue(repo.hasSession())
    }

    @Test
    fun `failed sign in saves nothing`() = runTest {
        val tokens = InMemoryTokenStore()
        var cleared = 0
        val repo = AuthRepository(testApi { json("{}", HttpStatusCode.Unauthorized) }, tokens) { cleared++ }

        val result = repo.signIn("t@e.co", "wrong-password")

        assertEquals(ZennyError.Unauthorized, (result as ApiResult.Failure).error)
        assertNull(tokens.accessToken())
        assertEquals(0, cleared)
        assertFalse(repo.hasSession())
    }

    @Test
    fun `sign out clears the token resets state and announces the end of the session`() = runTest {
        val tokens = InMemoryTokenStore().apply { save("7|tok") }
        var cleared = 0
        val repo = AuthRepository(testApi { json("{}") }, tokens) { cleared++ }

        var announced = false
        // subscribe first: the flow does not replay, so an emit with no collector is lost
        val collector = launch(start = CoroutineStart.UNDISPATCHED) {
            repo.sessionEnded.first()
            announced = true
        }

        repo.signOut()
        collector.join()

        assertNull(tokens.accessToken())
        assertEquals(1, cleared)
        assertTrue(announced)
        assertFalse(repo.hasSession())
    }

    @Test
    fun `hasSession reflects the stored token`() = runTest {
        val tokens = InMemoryTokenStore()
        val repo = AuthRepository(testApi { json("{}") }, tokens) {}

        assertFalse(repo.hasSession())
        tokens.save("abc")
        assertTrue(repo.hasSession())
    }
}
