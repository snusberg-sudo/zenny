package com.faceentry.zenny.data.repository

import com.faceentry.zenny.data.domain.Frequency
import com.faceentry.zenny.data.domain.RecurringTransaction
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.data.local.InMemoryPreferencesStore
import com.faceentry.zenny.data.local.PreferencesStore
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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class RecurringRepositoryTest {
    private val today = LocalDate(2026, 10, 5)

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

        val result = repo.logDue("4", LocalDate(2026, 10, 2), today)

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

        repo.logDue("4", LocalDate(2026, 10, 2), today)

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

        repo.logDue("4", LocalDate(2026, 10, 2), today)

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

        val result = repo.logDue("4", LocalDate(2026, 10, 2), today)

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

        repo.logDue("4", LocalDate(2026, 10, 2), today)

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

    /** A small server: one monthly bill and the entries logged from it. */
    private class BillServer(var nextDue: String, var isActive: Boolean = true, val start: String = nextDue, val end: String? = null, entries: List<Pair<Int, String>> = emptyList()) {
        val entries = entries.toMutableList()
        val recorded = RecordedRequests()
        var patchFails = false

        /** Entries are saved, but the app never hears of it. */
        var loseReplies = false
        var beforeList: suspend () -> Unit = {}
        var beforePatch: suspend () -> Unit = {}
        private var nextId = 50

        private fun entry(id: Int, on: String) = expenseJson(id, amount = "1590", occurredOn = on).dropLast(1) + ""","recurring_transaction_id":4}"""
        private fun rule() = recurringJson(4, startDate = start, nextDueOn = nextDue, endDate = end, isActive = isActive)

        val api = testApi(recorded = recorded) { request ->
            val body = if (request.method == HttpMethod.Post || request.method == HttpMethod.Patch) request.bodyText() else ""
            fun field(name: String) = Regex(""""$name":"?([^",}]+)""").find(body)?.groupValues?.get(1)
            when {
                request.method == HttpMethod.Post -> {
                    val made = nextId++ to field("spent_on")!!
                    this@BillServer.entries += made
                    if (loseReplies) throw IOException("no signal")
                    json("""{"data":${entry(made.first, made.second)}}""", HttpStatusCode.Created)
                }
                request.method == HttpMethod.Delete -> {
                    val id = request.url.encodedPath.substringAfterLast('/').toInt()
                    this@BillServer.entries.removeAll { it.first == id }
                    json("", HttpStatusCode.NoContent)
                }
                request.method == HttpMethod.Patch && patchFails -> json("{}", HttpStatusCode.UnprocessableEntity)
                request.method == HttpMethod.Patch -> {
                    beforePatch()
                    field("next_due_on")?.let { nextDue = it }
                    field("is_active")?.let { isActive = it == "true" }
                    json("""{"data":${rule()}}""")
                }
                "recurring" in request.url.encodedPath -> {
                    val list = listJson(rule())
                    beforeList()
                    json(list)
                }
                else -> json(listJson(*this@BillServer.entries.map { entry(it.first, it.second) }.toTypedArray()))
            }
        }

        fun repository(preferences: PreferencesStore = InMemoryPreferencesStore()) =
            RecurringRepository(api, TransactionRepository(api), PaymentMethodRepository(api), preferences)

        val posts get() = recorded.all.count { it.method == HttpMethod.Post }
    }

    private val december8 = LocalDate(2026, 12, 8)
    private val december15 = LocalDate(2026, 12, 15)

    @Test
    fun `paying early records today`() = runTest {
        val server = BillServer("2026-12-15")
        val repo = server.repository().apply { refresh() }

        val logged = assertIs<ApiResult.Success<LoggedDue?>>(repo.logDue("4", december15, december8)).value!!

        assertTrue(""""spent_on":"2026-12-08"""" in server.recorded.all.single { it.method == HttpMethod.Post }.bodyText())
        assertEquals("""{"next_due_on":"2027-01-15"}""", server.recorded.last.bodyText())
        assertEquals("50", logged.transactionId)
        assertEquals(december15, logged.before.nextDueOn)
    }

    @Test
    fun `paying late records the due date`() = runTest {
        val server = BillServer("2026-12-15")
        val repo = server.repository().apply { refresh() }

        repo.logDue("4", december15, LocalDate(2026, 12, 20))

        assertEquals(listOf(50 to "2026-12-15"), server.entries)
    }

    @Test
    fun `two quick taps log once`() = runTest {
        val server = BillServer("2026-12-15")
        val repo = server.repository().apply { refresh() }

        val results = List(2) { async { repo.logDue("4", december15, december8) } }.awaitAll()

        assertEquals(1, server.posts)
        assertEquals(1, results.count { (it as ApiResult.Success).value != null })
    }

    @Test
    fun `a retry after a failed patch does not log twice`() = runTest {
        val preferences = InMemoryPreferencesStore()
        val server = BillServer("2026-12-15").apply { patchFails = true }
        val repo = server.repository(preferences).apply { refresh() }
        assertIs<ApiResult.Failure>(repo.logDue("4", december15, december8))
        assertIs<ApiResult.Failure>(repo.logDue("4", december15, december8))

        // The app was closed in between, and it is another day.
        server.patchFails = false
        val logged = server.repository(preferences).apply { refresh() }.logDue("4", december15, LocalDate(2026, 12, 9))

        assertEquals("50", assertIs<ApiResult.Success<LoggedDue?>>(logged).value?.transactionId)
        assertEquals(1, server.posts)
        assertEquals("2027-01-15", server.nextDue)
    }

    @Test
    fun `an entry deleted after a failed patch is logged again`() = runTest {
        val server = BillServer("2026-12-15").apply { patchFails = true }
        val transactions = TransactionRepository(server.api)
        val repo = RecurringRepository(server.api, transactions, PaymentMethodRepository(server.api)).apply { refresh() }
        repo.logDue("4", december15, december8)
        transactions.delete("50")
        server.patchFails = false

        repo.logDue("4", december15, december8)

        assertEquals(listOf(51), server.entries.map { it.first })
    }

    @Test
    fun `a retry after a lost reply does not log twice`() = runTest {
        val preferences = InMemoryPreferencesStore()
        val server = BillServer("2026-12-15").apply { loseReplies = true }
        assertIs<ApiResult.Failure>(server.repository(preferences).apply { refresh() }.logDue("4", december15, december8))

        // The app was closed in between, and it is another day.
        server.loseReplies = false
        val logged = server.repository(preferences).apply { refresh() }.logDue("4", december15, LocalDate(2026, 12, 9))

        assertEquals("50", assertIs<ApiResult.Success<LoggedDue?>>(logged).value?.transactionId)
        assertEquals(1, server.posts)
        assertEquals("2027-01-15", server.nextDue)
    }

    @Test
    fun `a retry in the same minute does not log twice either`() = runTest {
        val server = BillServer("2026-12-15").apply { loseReplies = true }
        val repo = server.repository().apply { refresh() }
        repo.logDue("4", december15, december8)
        server.loseReplies = false

        repo.logDue("4", december15, december8)

        assertEquals(1, server.posts)
        assertEquals("2027-01-15", server.nextDue)
    }

    @Test
    fun `a bill paid while the list is fetched is not due again`() = runTest {
        val server = BillServer("2026-12-15")
        val repo = server.repository().apply { refresh() }
        val asked = CompletableDeferred<Unit>()
        val answer = CompletableDeferred<Unit>()
        server.beforeList = {
            asked.complete(Unit)
            answer.await()
        }
        val refresh = async { repo.refresh(force = true) }
        asked.await()

        repo.logDue("4", december15, december8)
        answer.complete(Unit)
        refresh.await()

        assertEquals(LocalDate(2027, 1, 15), repo.recurring.value.single().nextDueOn)
    }

    @Test
    fun `an amount changed while the bill is being paid leaves the new date alone`() = runTest {
        val server = BillServer("2026-12-15")
        val repo = server.repository().apply { refresh() }
        val asked = CompletableDeferred<Unit>()
        val answer = CompletableDeferred<Unit>()
        server.beforePatch = {
            asked.complete(Unit)
            answer.await()
        }
        val paying = async { repo.logDue("4", december15, december8) }
        asked.await()

        val changing = async { repo.update("4") { it.copy(amountYen = 8420) } }
        runCurrent()
        answer.complete(Unit)
        paying.await()
        changing.await()

        assertEquals("2027-01-15", server.nextDue)
    }

    @Test
    fun `changing a bills date never hides a real one`() = runTest {
        val server = BillServer("2026-12-20", entries = listOf(9 to "2026-11-25"))
        val repo = server.repository().apply { refresh() }

        repo.logDue("4", LocalDate(2026, 12, 20), december8)

        assertEquals(1, server.posts)
    }

    @Test
    fun `undo deletes the entry and restores the due date`() = runTest {
        val server = BillServer("2026-12-15")
        val repo = server.repository().apply { refresh() }
        val logged = (repo.logDue("4", december15, december8) as ApiResult.Success).value!!

        assertIs<ApiResult.Success<Unit>>(repo.undoLog(logged))

        assertTrue(server.entries.isEmpty())
        assertEquals("2026-12-15", server.nextDue)
        assertEquals(december15, repo.recurring.value.single().nextDueOn)
        repo.logDue("4", december15, december8)
        assertEquals(1, server.entries.size)
    }

    @Test
    fun `undo restores the last one before the end date`() = runTest {
        val server = BillServer("2026-12-15", end = "2026-12-31")
        val repo = server.repository().apply { refresh() }
        val logged = (repo.logDue("4", december15, december8) as ApiResult.Success).value!!
        assertFalse(server.isActive)

        repo.undoLog(logged)

        assertTrue(server.isActive)
        assertTrue(repo.recurring.value.single().isActive)
    }

    @Test
    fun `a hidden rule stays out of the list until it is brought back`() = runTest {
        val repo = repository(testApi { json(listJson(recurringJson(1), recurringJson(2, name = "Gym"))) })
        repo.refresh()

        repo.hide("1")
        repo.refresh(force = true)
        assertEquals(listOf("2"), repo.recurring.value.map { it.id })

        repo.unhide("1")
        assertEquals(setOf("1", "2"), repo.recurring.value.map { it.id }.toSet())
    }

    @Test
    fun `a rule that could not be deleted comes back`() = runTest {
        val repo = repository(testApi { request ->
            if (request.method == HttpMethod.Delete) json("{}", HttpStatusCode.UnprocessableEntity) else json(listJson(recurringJson(1)))
        })
        repo.refresh()
        repo.hide("1")

        assertIs<ApiResult.Failure>(repo.commitDelete("1"))

        assertEquals(listOf("1"), repo.recurring.value.map { it.id })
    }
}
