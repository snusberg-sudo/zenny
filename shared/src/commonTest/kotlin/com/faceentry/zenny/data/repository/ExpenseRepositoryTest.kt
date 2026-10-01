package com.faceentry.zenny.data.repository

import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.ZennyError
import com.faceentry.zenny.testing.RecordedRequests
import com.faceentry.zenny.testing.bodyText
import com.faceentry.zenny.testing.expenseJson
import com.faceentry.zenny.testing.json
import com.faceentry.zenny.testing.listJson
import com.faceentry.zenny.testing.testApi
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ExpenseRepositoryTest {

    @Test
    fun `create posts whole yen and an ISO date and caches the reply`() = runTest {
        val recorded = RecordedRequests()
        val repo = ExpenseRepository(testApi(recorded = recorded) {
            json("""{"data":${expenseJson(9, amount = "\"1320.00\"", categoryId = 2, paymentMethodId = 3, merchant = "Lawson")}}""", HttpStatusCode.Created)
        })

        val result = repo.create(1320, "2", "3", LocalDate(2026, 9, 7), "Lawson", memo = null)

        val request = recorded.last
        assertEquals(HttpMethod.Post, request.method)
        assertEquals("/api/expenses", request.url.encodedPath)
        assertEquals(
            """{"amount":1320,"category_id":"2","payment_method_id":"3","spent_on":"2026-09-07","merchant_name":"Lawson"}""",
            request.bodyText()
        )
        assertIs<ApiResult.Success<*>>(result)
        assertEquals(1320L, repo.expenses.value.single().amountYen)
        assertEquals("Lawson", repo.expenses.value.single().merchant)
    }

    @Test
    fun `a Laravel datetime in spent_on is read as its date`() = runTest {
        val repo = ExpenseRepository(testApi {
            json("""{"data":${expenseJson(1, spentOn = "2026-09-07T00:00:00.000000Z")}}""", HttpStatusCode.Created)
        })

        repo.create(1320, "1", "1", LocalDate(2026, 9, 7), null, null)

        assertEquals(LocalDate(2026, 9, 7), repo.expenses.value.single().spentOn)
    }

    @Test
    fun `a failed create leaves the cache empty`() = runTest {
        val repo = ExpenseRepository(testApi { json("{}", HttpStatusCode.UnprocessableEntity) })

        val result = repo.create(1320, "1", "1", LocalDate(2026, 9, 7), null, null)

        assertEquals(422, ((result as ApiResult.Failure).error as ZennyError.Http).status)
        assertTrue(repo.expenses.value.isEmpty())
    }

    @Test
    fun `a create is never retried`() = runTest {
        val recorded = RecordedRequests()
        val repo = ExpenseRepository(testApi(recorded = recorded) { json("{}", HttpStatusCode.ServiceUnavailable) })

        repo.create(1320, "1", "1", LocalDate(2026, 9, 7), null, null)

        assertEquals(1, recorded.count)
    }

    @Test
    fun `refresh lists newest first by date then by id`() = runTest {
        val recorded = RecordedRequests()
        val repo = ExpenseRepository(testApi(recorded = recorded) {
            json(listJson(
                expenseJson(9, spentOn = "2026-09-28"),
                expenseJson(10, spentOn = "2026-09-30"),
                expenseJson(2, spentOn = "2026-09-30")
            ))
        })

        val result = repo.refresh()

        assertIs<ApiResult.Success<*>>(result)
        assertEquals(HttpMethod.Get, recorded.last.method)
        assertEquals("/api/expenses", recorded.last.url.encodedPath)
        assertEquals(listOf("10", "2", "9"), repo.expenses.value.map { it.id })
    }

    @Test
    fun `refresh hits the network once unless forced`() = runTest {
        val recorded = RecordedRequests()
        val repo = ExpenseRepository(testApi(recorded = recorded) { json(listJson(expenseJson(1))) })

        repo.refresh()
        repo.refresh()
        assertEquals(1, recorded.count)

        repo.refresh(force = true)
        assertEquals(2, recorded.count)
    }

    @Test
    fun `a create after refresh slots into date order`() = runTest {
        val repo = ExpenseRepository(testApi { request ->
            if (request.method == HttpMethod.Post) {
                json("""{"data":${expenseJson(5, spentOn = "2026-09-29")}}""", HttpStatusCode.Created)
            } else {
                json(listJson(expenseJson(4, spentOn = "2026-09-30"), expenseJson(3, spentOn = "2026-09-28")))
            }
        })

        repo.refresh()
        repo.create(1320, "1", "1", LocalDate(2026, 9, 29), null, null)

        assertEquals(listOf("4", "5", "3"), repo.expenses.value.map { it.id })
    }

    @Test
    fun `clear empties the cache and the next refresh reloads`() = runTest {
        val recorded = RecordedRequests()
        val repo = ExpenseRepository(testApi(recorded = recorded) { json(listJson(expenseJson(1))) })

        repo.refresh()
        repo.clear()
        assertTrue(repo.expenses.value.isEmpty())

        repo.refresh()
        assertEquals(2, recorded.count)
        assertEquals(1, repo.expenses.value.size)
    }

    @Test
    fun `a failed refresh keeps what was cached`() = runTest {
        var fail = false
        val repo = ExpenseRepository(testApi {
            if (fail) json("{}", HttpStatusCode.Forbidden) else json(listJson(expenseJson(1)))
        })

        repo.refresh()
        fail = true
        val result = repo.refresh(force = true)

        assertIs<ApiResult.Failure>(result)
        assertEquals(listOf("1"), repo.expenses.value.map { it.id })
    }

    @Test
    fun `update patches only the changed fields and replaces the cached expense`() = runTest {
        val recorded = RecordedRequests()
        val repo = ExpenseRepository(testApi(recorded = recorded) { request ->
            if (request.method == HttpMethod.Patch) {
                json("""{"data":${expenseJson(1, amount = "\"1500.00\"", merchant = "Lawson")}}""")
            } else {
                json(listJson(expenseJson(1, amount = "\"1320.00\"", merchant = "Lawson")))
            }
        })
        repo.refresh()

        val result = repo.update("1", 1500, "1", "1", LocalDate(2026, 9, 30), "Lawson", memo = null)

        assertIs<ApiResult.Success<*>>(result)
        assertEquals(HttpMethod.Patch, recorded.last.method)
        assertEquals("/api/expenses/1", recorded.last.url.encodedPath)
        assertEquals("""{"amount":1500}""", recorded.last.bodyText())
        assertEquals(1500L, repo.expenses.value.single().amountYen)
    }

    @Test
    fun `an update that changes nothing sends nothing`() = runTest {
        val recorded = RecordedRequests()
        val repo = ExpenseRepository(testApi(recorded = recorded) { json(listJson(expenseJson(1, merchant = "Lawson"))) })
        repo.refresh()

        repo.update("1", 1320, "1", "1", LocalDate(2026, 9, 30), "Lawson", memo = null)

        assertEquals(1, recorded.count)
    }

    @Test
    fun `delete removes the expense from the cache`() = runTest {
        val recorded = RecordedRequests()
        val repo = ExpenseRepository(testApi(recorded = recorded) { request ->
            if (request.method == HttpMethod.Delete) json("", HttpStatusCode.NoContent)
            else json(listJson(expenseJson(2), expenseJson(1)))
        })
        repo.refresh()

        val result = repo.delete("1")

        assertIs<ApiResult.Success<*>>(result)
        assertEquals(HttpMethod.Delete, recorded.last.method)
        assertEquals("/api/expenses/1", recorded.last.url.encodedPath)
        assertEquals(listOf("2"), repo.expenses.value.map { it.id })
    }

    @Test
    fun `a failed delete keeps the expense`() = runTest {
        val repo = ExpenseRepository(testApi { request ->
            if (request.method == HttpMethod.Delete) json("{}", HttpStatusCode.Forbidden)
            else json(listJson(expenseJson(1)))
        })
        repo.refresh()

        val result = repo.delete("1")

        assertEquals(403, ((result as ApiResult.Failure).error as ZennyError.Http).status)
        assertEquals(listOf("1"), repo.expenses.value.map { it.id })
    }
}
