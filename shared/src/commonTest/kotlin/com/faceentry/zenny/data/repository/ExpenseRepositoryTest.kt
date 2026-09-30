package com.faceentry.zenny.data.repository

import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.ZennyError
import com.faceentry.zenny.testing.RecordedRequests
import com.faceentry.zenny.testing.bodyText
import com.faceentry.zenny.testing.expenseJson
import com.faceentry.zenny.testing.json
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
}
