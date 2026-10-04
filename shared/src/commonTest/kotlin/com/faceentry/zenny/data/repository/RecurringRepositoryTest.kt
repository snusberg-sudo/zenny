package com.faceentry.zenny.data.repository

import com.faceentry.zenny.data.domain.Frequency
import com.faceentry.zenny.data.domain.RecurringTransaction
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.ZennyApi
import com.faceentry.zenny.testing.RecordedRequests
import com.faceentry.zenny.testing.bodyText
import com.faceentry.zenny.testing.expenseJson
import com.faceentry.zenny.testing.json
import com.faceentry.zenny.testing.listJson
import com.faceentry.zenny.testing.paymentMethodJson
import com.faceentry.zenny.testing.recurringJson
import com.faceentry.zenny.testing.testApi
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class RecurringRepositoryTest {

    private fun repository(api: ZennyApi): RecurringRepository {
        val payments = PaymentMethodRepository(api)
        return RecurringRepository(api, TransactionRepository(api), payments)
    }

    @Test
    fun `refresh lists active ones soonest first and cancelled last`() = runTest {
        val recorded = RecordedRequests()
        val repo = repository(testApi(recorded = recorded) {
            json(listJson(
                recurringJson(1, name = "Gym", nextDueOn = "2026-10-15"),
                recurringJson(2, name = "Old plan", isActive = false, nextDueOn = "2026-01-01"),
                recurringJson(3, name = "Netflix", nextDueOn = "2026-10-02")
            ))
        })

        repo.refresh()

        assertEquals("/api/recurring-transactions", recorded.last.url.encodedPath)
        assertEquals(listOf("Netflix", "Gym", "Old plan"), repo.recurring.value.map { it.name })
    }

    @Test
    fun `create posts whole yen and the ERD columns`() = runTest {
        val recorded = RecordedRequests()
        val repo = repository(testApi(recorded = recorded) {
            json("""{"data":${recurringJson(7)}}""", HttpStatusCode.Created)
        })
        val rule = RecurringTransaction(
            id = "", type = TransactionType.Expense, name = "Netflix", amountYen = 1590, categoryId = "2",
            paymentMethodId = "3", frequency = Frequency.Monthly, intervalCount = 1,
            startDate = LocalDate(2026, 10, 2), endDate = null, nextDueOn = LocalDate(2026, 10, 2),
            remindDaysBefore = 2, isActive = true
        )

        val result = repo.create(rule)

        assertIs<ApiResult.Success<*>>(result)
        assertEquals(HttpMethod.Post, recorded.last.method)
        assertEquals(
            """{"type":"expense","name":"Netflix","amount":1590,"category_id":"2","payment_method_id":"3",""" +
                """"frequency":"monthly","interval_count":1,"start_date":"2026-10-02","next_due_on":"2026-10-02",""" +
                """"remind_days_before":2,"is_active":true}""",
            recorded.last.bodyText()
        )
        assertEquals("7", repo.recurring.value.single().id)
    }

    @Test
    fun `logging posts a linked transaction then moves next_due_on on`() = runTest {
        val recorded = RecordedRequests()
        val repo = repository(testApi(recorded = recorded) { request ->
            val path = request.url.encodedPath
            when {
                path == "/api/recurring-transactions" -> json(listJson(recurringJson(4, nextDueOn = "2026-10-02")))
                path == "/api/expenses" && request.method == HttpMethod.Get -> json(listJson())
                path == "/api/expenses" -> json(
                    """{"data":${expenseJson(9, amount = "1590", occurredOn = "2026-10-02").dropLast(1)},"recurring_transaction_id":4}}""",
                    HttpStatusCode.Created
                )
                else -> json("""{"data":${recurringJson(4, nextDueOn = "2026-11-02")}}""")
            }
        })
        repo.refresh()

        val result = repo.logDue("4", LocalDate(2026, 10, 2))

        assertIs<ApiResult.Success<*>>(result)
        val post = recorded.all.single { it.method == HttpMethod.Post }
        assertEquals(
            """{"type":"expense","amount":1590,"category_id":"1","payment_method_id":"1","spent_on":"2026-10-02",""" +
                """"merchant_name":"Netflix","recurring_transaction_id":"4"}""",
            post.bodyText()
        )
        val patch = recorded.last
        assertEquals(HttpMethod.Patch, patch.method)
        assertEquals("/api/recurring-transactions/4", patch.url.encodedPath)
        assertEquals("""{"next_due_on":"2026-11-02"}""", patch.bodyText())
        assertEquals(LocalDate(2026, 11, 2), repo.recurring.value.single().nextDueOn)
    }

    @Test
    fun `an occurrence already logged is not posted again`() = runTest {
        val recorded = RecordedRequests()
        val repo = repository(testApi(recorded = recorded) { request ->
            when (request.url.encodedPath) {
                "/api/recurring-transactions" -> json(listJson(recurringJson(4, nextDueOn = "2026-10-02")))
                "/api/expenses" -> json(listJson(
                    expenseJson(9, occurredOn = "2026-10-02").dropLast(1) + ""","recurring_transaction_id":4}"""
                ))
                else -> json("""{"data":${recurringJson(4, nextDueOn = "2026-11-02")}}""")
            }
        })
        repo.refresh()

        repo.logDue("4", LocalDate(2026, 10, 2))

        assertTrue(recorded.all.none { it.method == HttpMethod.Post })
        assertEquals(HttpMethod.Patch, recorded.last.method)
    }

    @Test
    fun `a missing payment method falls back to the default one`() = runTest {
        val recorded = RecordedRequests()
        val repo = repository(testApi(recorded = recorded) { request ->
            when {
                request.url.encodedPath == "/api/recurring-transactions" ->
                    json(listJson(recurringJson(4, paymentMethodId = null, nextDueOn = "2026-10-02")))
                request.url.encodedPath == "/api/payment-methods" ->
                    json(listJson(paymentMethodJson(5, "Cash"), paymentMethodJson(6, "Card", isDefault = true)))
                request.url.encodedPath == "/api/expenses" && request.method == HttpMethod.Get -> json(listJson())
                request.url.encodedPath == "/api/expenses" -> json("""{"data":${expenseJson(9, paymentMethodId = 6)}}""", HttpStatusCode.Created)
                else -> json("""{"data":${recurringJson(4, nextDueOn = "2026-11-02")}}""")
            }
        })
        repo.refresh()

        repo.logDue("4", LocalDate(2026, 10, 2))

        assertTrue(recorded.all.single { it.method == HttpMethod.Post }.bodyText().contains(""""payment_method_id":"6""""))
    }

    @Test
    fun `a failed post leaves next_due_on alone`() = runTest {
        val recorded = RecordedRequests()
        val repo = repository(testApi(recorded = recorded) { request ->
            when {
                request.url.encodedPath == "/api/recurring-transactions" -> json(listJson(recurringJson(4, nextDueOn = "2026-10-02")))
                request.method == HttpMethod.Get -> json(listJson())
                else -> json("{}", HttpStatusCode.UnprocessableEntity)
            }
        })
        repo.refresh()

        val result = repo.logDue("4", LocalDate(2026, 10, 2))

        assertIs<ApiResult.Failure>(result)
        assertTrue(recorded.all.none { it.method == HttpMethod.Patch })
        assertEquals(LocalDate(2026, 10, 2), repo.recurring.value.single().nextDueOn)
    }

    @Test
    fun `the last occurrence before the end date deactivates it`() = runTest {
        val recorded = RecordedRequests()
        val repo = repository(testApi(recorded = recorded) { request ->
            when {
                request.url.encodedPath == "/api/recurring-transactions" ->
                    json(listJson(recurringJson(4, nextDueOn = "2026-10-02", endDate = "2026-10-31")))
                request.method == HttpMethod.Get -> json(listJson())
                request.method == HttpMethod.Post -> json("""{"data":${expenseJson(9)}}""", HttpStatusCode.Created)
                else -> json("""{"data":${recurringJson(4, nextDueOn = "2026-10-02", endDate = "2026-10-31", isActive = false)}}""")
            }
        })
        repo.refresh()

        repo.logDue("4", LocalDate(2026, 10, 2))

        assertEquals("""{"is_active":false}""", recorded.last.bodyText())
        assertFalse(repo.recurring.value.single().isActive)
    }

    @Test
    fun `delete removes it from the cache`() = runTest {
        val repo = repository(testApi { request ->
            if (request.method == HttpMethod.Delete) json("", HttpStatusCode.NoContent)
            else json(listJson(recurringJson(4), recurringJson(5, name = "Gym")))
        })
        repo.refresh()

        repo.delete("4")

        assertEquals(listOf("5"), repo.recurring.value.map { it.id })
    }
}
