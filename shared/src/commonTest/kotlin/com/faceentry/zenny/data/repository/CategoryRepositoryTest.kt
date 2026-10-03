package com.faceentry.zenny.data.repository

import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.ZennyError
import com.faceentry.zenny.testing.RecordedRequests
import com.faceentry.zenny.testing.bodyText
import com.faceentry.zenny.testing.categoryJson
import com.faceentry.zenny.testing.json
import com.faceentry.zenny.testing.listJson
import com.faceentry.zenny.testing.testApi
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class CategoryRepositoryTest {

    private val twoCategories = listJson(
        categoryJson(2, "Rent", "#2F9E5B", "home", sortOrder = 1),
        categoryJson(1, "Food", "#E4572E", "restaurant", sortOrder = 0)
    )

    private fun repository(recorded: RecordedRequests = RecordedRequests(), handler: suspend io.ktor.client.engine.mock.MockRequestHandleScope.(io.ktor.client.request.HttpRequestData) -> io.ktor.client.request.HttpResponseData) =
        CategoryRepository(testApi(recorded = recorded, handler = handler))

    @Test
    fun `refresh loads categories in sort order`() = runTest {
        val repo = repository { json(twoCategories) }

        assertIs<ApiResult.Success<Unit>>(repo.refresh())

        assertEquals(listOf("Food", "Rent"), repo.categories.value.map { it.name })
    }

    @Test
    fun `refresh is cached until forced`() = runTest {
        val recorded = RecordedRequests()
        val repo = repository(recorded) { json(twoCategories) }

        repo.refresh()
        repo.refresh()
        assertEquals(1, recorded.count)

        repo.refresh(force = true)
        assertEquals(2, recorded.count)
    }

    @Test
    fun `a failed refresh keeps the list empty and can be retried`() = runTest {
        var healthy = false
        val repo = repository { if (healthy) json(twoCategories) else json("{}", HttpStatusCode.Forbidden) }

        val failure = repo.refresh()
        assertIs<ApiResult.Failure>(failure)
        assertTrue(repo.categories.value.isEmpty())

        healthy = true
        assertIs<ApiResult.Success<Unit>>(repo.refresh())
        assertEquals(2, repo.categories.value.size)
    }

    @Test
    fun `create appends the new category and sends the next sort order`() = runTest {
        val recorded = RecordedRequests()
        val repo = repository(recorded) { request ->
            if (request.method == HttpMethod.Post) {
                json("""{"message":"ok","data":${categoryJson(3, "Pets", "#A94FC9", "pets", 2)}}""", HttpStatusCode.Created)
            } else json(twoCategories)
        }
        repo.refresh()

        val result = repo.create(TransactionType.Expense, "Pets", 0xFFA94FC9L, "pets")

        assertIs<ApiResult.Success<*>>(result)
        assertTrue("\"sort_order\":2" in recorded.last.bodyText(), recorded.last.bodyText())
        assertEquals(listOf("Food", "Rent", "Pets"), repo.categories.value.map { it.name })
    }

    @Test
    fun `first ever category gets sort order zero`() = runTest {
        val recorded = RecordedRequests()
        val repo = repository(recorded) { json("""{"data":${categoryJson(1, "Food", sortOrder = 0)}}""", HttpStatusCode.Created) }

        repo.create(TransactionType.Expense, "Food", 0xFFE4572EL, "restaurant")

        assertTrue("\"sort_order\":0" in recorded.last.bodyText(), recorded.last.bodyText())
    }

    @Test
    fun `a failed create leaves the list untouched`() = runTest {
        val repo = repository { request ->
            if (request.method == HttpMethod.Post) json("{}", HttpStatusCode.UnprocessableEntity) else json(twoCategories)
        }
        repo.refresh()

        val result = repo.create(TransactionType.Expense, "", 0xFFE4572EL, "restaurant")

        assertEquals(422, ((result as ApiResult.Failure).error as ZennyError.Http).status)
        assertEquals(2, repo.categories.value.size)
    }

    @Test
    fun `update sends only what changed and replaces the cached row`() = runTest {
        val recorded = RecordedRequests()
        val repo = repository(recorded) { request ->
            if (request.method == HttpMethod.Patch) {
                json("""{"data":${categoryJson(1, "Dining", "#E4572E", "restaurant", 0)}}""")
            } else json(twoCategories)
        }
        repo.refresh()

        repo.update("1", "Dining", 0xFFE4572EL, "restaurant")

        assertEquals("/api/categories/1", recorded.last.url.encodedPath)
        assertEquals("""{"name":"Dining"}""", recorded.last.bodyText())
        assertEquals("Dining", repo.categories.value.first { it.id == "1" }.name)
    }

    @Test
    fun `update with no changes makes no request`() = runTest {
        val recorded = RecordedRequests()
        val repo = repository(recorded) { json(twoCategories) }
        repo.refresh()

        val result = repo.update("1", "Food", 0xFFE4572EL, "restaurant")

        assertIs<ApiResult.Success<Unit>>(result)
        assertEquals(1, recorded.count, "only the initial list call")
    }

    @Test
    fun `update of an unknown id is a quiet no-op`() = runTest {
        val recorded = RecordedRequests()
        val repo = repository(recorded) { json(twoCategories) }
        repo.refresh()

        assertIs<ApiResult.Success<Unit>>(repo.update("999", "Ghost", 0xFF000000L, "train"))
        assertEquals(1, recorded.count)
    }

    @Test
    fun `clear empties the cache and forces a reload`() = runTest {
        val recorded = RecordedRequests()
        val repo = repository(recorded) { json(twoCategories) }
        repo.refresh()

        repo.clear()
        assertTrue(repo.categories.value.isEmpty())

        repo.refresh()
        assertEquals(2, recorded.count, "cleared cache means the next refresh hits the network")
        assertEquals(2, repo.categories.value.size)
    }
}
