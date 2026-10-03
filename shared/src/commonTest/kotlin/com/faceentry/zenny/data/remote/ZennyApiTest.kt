package com.faceentry.zenny.data.remote

import com.faceentry.zenny.data.remote.dto.CreateCategoryDto
import com.faceentry.zenny.testing.RecordedRequests
import com.faceentry.zenny.testing.bodyText
import com.faceentry.zenny.testing.categoryJson
import com.faceentry.zenny.testing.json
import com.faceentry.zenny.testing.listJson
import com.faceentry.zenny.testing.testApi
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ZennyApiTest {

    private fun <T> ApiResult<T>.success(): T = (this as ApiResult.Success).value
    private fun <T> ApiResult<T>.failure(): ZennyError = (this as ApiResult.Failure).error

    @Test
    fun `list unwraps the data envelope and accepts integer ids`() = runTest {
        val api = testApi { json(listJson(categoryJson(1, "Food"), categoryJson(2, "Rent", sortOrder = 1))) }

        val categories = api.categories().success()

        assertEquals(listOf("1", "2"), categories.map { it.id })
        assertEquals(listOf("Food", "Rent"), categories.map { it.name })
        assertEquals(false, categories.first().isDefault, "backend sends no is_default")
    }

    @Test
    fun `a bare array without the envelope is an unexpected failure`() = runTest {
        val api = testApi { json("[${categoryJson(1, "Food")}]") }

        assertIs<ZennyError.Unexpected>(api.categories().failure())
    }

    @Test
    fun `malformed JSON is an unexpected failure and not a crash`() = runTest {
        val api = testApi { json("{ not json") }

        assertIs<ZennyError.Unexpected>(api.categories().failure())
    }

    @Test
    fun `unauthorized maps to its own error`() = runTest {
        val api = testApi { json("""{"message":"Unauthenticated."}""", HttpStatusCode.Unauthorized) }

        assertEquals(ZennyError.Unauthorized, api.categories().failure())
    }

    @Test
    fun `client errors keep the status and body`() = runTest {
        val api = testApi { json("""{"message":"The name field is required."}""", HttpStatusCode.UnprocessableEntity) }

        val error = api.createCategory(CreateCategoryDto(type = "expense", name = "")).failure()

        assertIs<ZennyError.Http>(error)
        assertEquals(422, error.status)
        assertTrue(error.body.orEmpty().contains("name field is required"))
    }

    @Test
    fun `server errors keep the status`() = runTest {
        val api = testApi { json("{}", HttpStatusCode.ServiceUnavailable) }

        assertEquals(503, (api.createCategory(CreateCategoryDto(type = "expense", name = "x")).failure() as ZennyError.Http).status)
    }

    @Test
    fun `a request timeout maps to Timeout`() = runTest {
        val api = testApi { throw HttpRequestTimeoutException("http://test.local/", 30_000) }

        assertEquals(ZennyError.Timeout, api.categories().failure())
    }

    @Test
    fun `create posts name colour icon and sort order and unwraps the reply`() = runTest {
        val recorded = RecordedRequests()
        val api = testApi(recorded = recorded) {
            json("""{"message":"Category Created SuccessFully","data":${categoryJson(9, "Pets", "#A94FC9", "pets", 4)}}""", HttpStatusCode.Created)
        }

        val created = api.createCategory(CreateCategoryDto("expense", "Pets", "#A94FC9", "pets", sortOrder = 4)).success()

        assertEquals(HttpMethod.Post, recorded.last.method)
        assertEquals("/api/categories", recorded.last.url.encodedPath)
        val body = recorded.last.bodyText()
        assertTrue(""""sort_order":4""" in body, body)
        assertTrue(""""color":"#A94FC9"""" in body, body)
        assertEquals("9", created.id)
        assertEquals("Pets", created.name)
    }

    @Test
    fun `sign in decodes the token and user`() = runTest {
        val api = testApi {
            json("""{"message":"Login Successful","token":"1|abc","user":{"id":1,"name":"Test User","email":"test@example.com","base_currency":"JPY"}}""")
        }

        val response = api.signIn("test@example.com", "password").success()

        assertEquals("1|abc", response.token)
        assertEquals("JPY", response.user.baseCurrency)
    }
}
