package com.faceentry.zenny.data.remote

import com.faceentry.zenny.testing.RecordedRequests
import com.faceentry.zenny.testing.json
import com.faceentry.zenny.testing.listJson
import com.faceentry.zenny.testing.testApi
import com.faceentry.zenny.testing.testHttpClient
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ZennyHttpClientTest {

    @Test
    fun `every request asks for JSON`() = runTest {
        val recorded = RecordedRequests()
        val api = testApi(recorded = recorded) { json(listJson()) }

        api.categories()

        assertEquals("application/json", recorded.last.headers[HttpHeaders.Accept])
    }

    @Test
    fun `saved token is sent up front as a bearer`() = runTest {
        val recorded = RecordedRequests()
        val tokens = InMemoryTokenStore().apply { save("secret-token") }
        val api = testApi(tokenStore = tokens, recorded = recorded) { json(listJson()) }

        api.categories()

        assertEquals("Bearer secret-token", recorded.last.headers[HttpHeaders.Authorization])
        assertEquals(1, recorded.count, "no 401 round trip needed to attach the token")
    }

    @Test
    fun `sign in never carries a token`() = runTest {
        val recorded = RecordedRequests()
        val tokens = InMemoryTokenStore().apply { save("stale") }
        val api = testApi(tokenStore = tokens, recorded = recorded) { json("{}", HttpStatusCode.Unauthorized) }

        api.signIn("a@b.co", "password1")

        assertNull(recorded.last.headers[HttpHeaders.Authorization])
    }

    @Test
    fun `a 401 on a normal call reports the session as rejected`() = runTest {
        var rejected = 0
        val client = testHttpClient(onUnauthorized = { rejected++ }) { json("{}", HttpStatusCode.Unauthorized) }

        val result = safeCall { client.get("api/categories/list") }

        assertEquals(1, rejected, "reported exactly once, not once per attempt")
        assertEquals(ZennyError.Unauthorized, (result as ApiResult.Failure).error)
    }

    @Test
    fun `a 401 on sign in is a wrong password and not a dead session`() = runTest {
        var rejected = 0
        val recorded = RecordedRequests()
        val tokens = InMemoryTokenStore().apply { save("stale") }
        val api = ZennyApi(
            testHttpClient(tokenStore = tokens, onUnauthorized = { rejected++ }, recorded = recorded) {
                json("{}", HttpStatusCode.Unauthorized)
            }
        )

        val result = api.signIn("a@b.co", "password1")

        assertEquals(0, rejected)
        assertEquals(1, recorded.count, "not re-sent with the saved token")
        assertEquals(ZennyError.Unauthorized, (result as ApiResult.Failure).error)
    }

    @Test
    fun `a failing GET is retried twice`() = runTest {
        val recorded = RecordedRequests()
        val api = testApi(recorded = recorded) { json("{}", HttpStatusCode.InternalServerError) }

        val result = api.categories()

        assertEquals(3, recorded.count, "first try plus two retries")
        assertEquals(500, ((result as ApiResult.Failure).error as ZennyError.Http).status)
    }

    @Test
    fun `a failing POST is never retried`() = runTest {
        val recorded = RecordedRequests()
        val client = testHttpClient(recorded = recorded) { json("{}", HttpStatusCode.InternalServerError) }

        safeCall { client.post("api/categories/create") }

        assertEquals(1, recorded.count, "retrying a POST could create a duplicate")
    }

    @Test
    fun `a dropped connection is retried for GET only`() = runTest {
        val getRequests = RecordedRequests()
        val postRequests = RecordedRequests()
        val getClient = testHttpClient(recorded = getRequests) { throw IOException("offline") }
        val postClient = testHttpClient(recorded = postRequests) { throw IOException("offline") }

        val getResult = safeCall { getClient.get("api/categories/list") }
        val postResult = safeCall { postClient.post("api/categories/create") }

        assertEquals(3, getRequests.count)
        assertEquals(1, postRequests.count)
        assertEquals(ZennyError.Offline, (getResult as ApiResult.Failure).error)
        assertEquals(ZennyError.Offline, (postResult as ApiResult.Failure).error)
    }

    @Test
    fun `4xx responses are not retried`() = runTest {
        val recorded = RecordedRequests()
        val api = testApi(recorded = recorded) { json("{}", HttpStatusCode.Forbidden) }

        api.categories()

        assertEquals(1, recorded.count)
        assertTrue(recorded.last.method == HttpMethod.Get)
    }
}
