package com.faceentry.zenny.data.repository

import com.faceentry.zenny.data.domain.Transaction
import com.faceentry.zenny.data.domain.TransactionItem
import com.faceentry.zenny.data.domain.TransactionType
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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.io.IOException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class TransactionRepositoryTest {

    @Test
    fun `create posts whole yen and an ISO date and caches the reply`() = runTest {
        val recorded = RecordedRequests()
        val repo = TransactionRepository(testApi(recorded = recorded) {
            json("""{"data":${expenseJson(9, amount = "\"1320.00\"", categoryId = 2, paymentMethodId = 3, counterparty = "Lawson")}}""", HttpStatusCode.Created)
        })

        val result = repo.create(TransactionType.Expense, 1320, "2", "3", LocalDate(2026, 9, 7), "Lawson", memo = null)

        val request = recorded.last
        assertEquals(HttpMethod.Post, request.method)
        assertEquals("/api/expenses", request.url.encodedPath)
        assertEquals(
            """{"type":"expense","amount":1320,"category_id":"2","payment_method_id":"3","spent_on":"2026-09-07","merchant_name":"Lawson"}""",
            request.bodyText()
        )
        assertIs<ApiResult.Success<*>>(result)
        assertEquals(1320L, repo.transactions.value.single().amountYen)
        assertEquals("Lawson", repo.transactions.value.single().counterparty)
    }

    @Test
    fun `a Laravel datetime in spent_on is read as its date`() = runTest {
        val repo = TransactionRepository(testApi {
            json("""{"data":${expenseJson(1, occurredOn = "2026-09-07T00:00:00.000000Z")}}""", HttpStatusCode.Created)
        })

        repo.create(TransactionType.Expense, 1320, "1", "1", LocalDate(2026, 9, 7), null, null)

        assertEquals(LocalDate(2026, 9, 7), repo.transactions.value.single().occurredOn)
    }

    @Test
    fun `a failed create leaves the cache empty`() = runTest {
        val repo = TransactionRepository(testApi { json("{}", HttpStatusCode.UnprocessableEntity) })

        val result = repo.create(TransactionType.Expense, 1320, "1", "1", LocalDate(2026, 9, 7), null, null)

        assertEquals(422, ((result as ApiResult.Failure).error as ZennyError.Http).status)
        assertTrue(repo.transactions.value.isEmpty())
    }

    @Test
    fun `a create is never retried`() = runTest {
        val recorded = RecordedRequests()
        val repo = TransactionRepository(testApi(recorded = recorded) { json("{}", HttpStatusCode.ServiceUnavailable) })

        repo.create(TransactionType.Expense, 1320, "1", "1", LocalDate(2026, 9, 7), null, null)

        assertEquals(1, recorded.count)
    }

    @Test
    fun `refresh lists newest first by date then by id`() = runTest {
        val recorded = RecordedRequests()
        val repo = TransactionRepository(testApi(recorded = recorded) {
            json(listJson(
                expenseJson(9, occurredOn = "2026-09-28"),
                expenseJson(10, occurredOn = "2026-09-30"),
                expenseJson(2, occurredOn = "2026-09-30")
            ))
        })

        val result = repo.refresh()

        assertIs<ApiResult.Success<*>>(result)
        assertEquals(HttpMethod.Get, recorded.last.method)
        assertEquals("/api/expenses", recorded.last.url.encodedPath)
        assertEquals(listOf("10", "2", "9"), repo.transactions.value.map { it.id })
    }

    @Test
    fun `refresh hits the network once unless forced`() = runTest {
        val recorded = RecordedRequests()
        val repo = TransactionRepository(testApi(recorded = recorded) { json(listJson(expenseJson(1))) })

        repo.refresh()
        repo.refresh()
        assertEquals(1, recorded.count)

        repo.refresh(force = true)
        assertEquals(2, recorded.count)
    }

    @Test
    fun `a create after refresh slots into date order`() = runTest {
        val repo = TransactionRepository(testApi { request ->
            if (request.method == HttpMethod.Post) {
                json("""{"data":${expenseJson(5, occurredOn = "2026-09-29")}}""", HttpStatusCode.Created)
            } else {
                json(listJson(expenseJson(4, occurredOn = "2026-09-30"), expenseJson(3, occurredOn = "2026-09-28")))
            }
        })

        repo.refresh()
        repo.create(TransactionType.Expense, 1320, "1", "1", LocalDate(2026, 9, 29), null, null)

        assertEquals(listOf("4", "5", "3"), repo.transactions.value.map { it.id })
    }

    @Test
    fun `clear empties the cache and the next refresh reloads`() = runTest {
        val recorded = RecordedRequests()
        val repo = TransactionRepository(testApi(recorded = recorded) { json(listJson(expenseJson(1))) })

        repo.refresh()
        repo.clear()
        assertTrue(repo.transactions.value.isEmpty())

        repo.refresh()
        assertEquals(2, recorded.count)
        assertEquals(1, repo.transactions.value.size)
    }

    @Test
    fun `a failed refresh keeps what was cached`() = runTest {
        var fail = false
        val repo = TransactionRepository(testApi {
            if (fail) json("{}", HttpStatusCode.Forbidden) else json(listJson(expenseJson(1)))
        })

        repo.refresh()
        fail = true
        val result = repo.refresh(force = true)

        assertIs<ApiResult.Failure>(result)
        assertEquals(listOf("1"), repo.transactions.value.map { it.id })
    }

    @Test
    fun `update patches only the changed fields and replaces the cached transaction`() = runTest {
        val recorded = RecordedRequests()
        val repo = TransactionRepository(testApi(recorded = recorded) { request ->
            if (request.method == HttpMethod.Patch) {
                json("""{"data":${expenseJson(1, amount = "\"1500.00\"", counterparty = "Lawson")}}""")
            } else {
                json(listJson(expenseJson(1, amount = "\"1320.00\"", counterparty = "Lawson")))
            }
        })
        repo.refresh()

        val result = repo.update("1", 1500, "1", "1", LocalDate(2026, 9, 30), "Lawson", memo = null, items = emptyList())

        assertIs<ApiResult.Success<*>>(result)
        assertEquals(HttpMethod.Patch, recorded.last.method)
        assertEquals("/api/expenses/1", recorded.last.url.encodedPath)
        assertEquals("""{"amount":1500}""", recorded.last.bodyText())
        assertEquals(1500L, repo.transactions.value.single().amountYen)
    }

    @Test
    fun `an update that changes nothing sends nothing`() = runTest {
        val recorded = RecordedRequests()
        val repo = TransactionRepository(testApi(recorded = recorded) { json(listJson(expenseJson(1, counterparty = "Lawson"))) })
        repo.refresh()

        repo.update("1", 1320, "1", "1", LocalDate(2026, 9, 30), "Lawson", memo = null, items = emptyList())

        assertEquals(1, recorded.count)
    }

    @Test
    fun `delete removes the transaction from the cache`() = runTest {
        val recorded = RecordedRequests()
        val repo = TransactionRepository(testApi(recorded = recorded) { request ->
            if (request.method == HttpMethod.Delete) json("", HttpStatusCode.NoContent)
            else json(listJson(expenseJson(2), expenseJson(1)))
        })
        repo.refresh()

        val result = repo.delete("1")

        assertIs<ApiResult.Success<*>>(result)
        assertEquals(HttpMethod.Delete, recorded.last.method)
        assertEquals("/api/expenses/1", recorded.last.url.encodedPath)
        assertEquals(listOf("2"), repo.transactions.value.map { it.id })
    }

    @Test
    fun `a failed delete keeps the transaction`() = runTest {
        val repo = TransactionRepository(testApi { request ->
            if (request.method == HttpMethod.Delete) json("{}", HttpStatusCode.Forbidden)
            else json(listJson(expenseJson(1)))
        })
        repo.refresh()

        val result = repo.delete("1")

        assertEquals(403, ((result as ApiResult.Failure).error as ZennyError.Http).status)
        assertEquals(listOf("1"), repo.transactions.value.map { it.id })
    }

    @Test
    fun `income is posted with its type and cached as income`() = runTest {
        val recorded = RecordedRequests()
        val repo = TransactionRepository(testApi(recorded = recorded) {
            json("""{"data":${expenseJson(9, amount = "\"280000.00\"", type = "income")}}""", HttpStatusCode.Created)
        })

        repo.create(TransactionType.Income, 280_000, "1", "1", LocalDate(2026, 9, 25), "Mirai Inc", null)

        assertTrue(recorded.last.bodyText().startsWith("""{"type":"income","amount":280000,"""), recorded.last.bodyText())
        assertTrue(repo.transactions.value.single().isIncome)
    }

    @Test
    fun `items are posted with their line totals in order`() = runTest {
        val recorded = RecordedRequests()
        val repo = TransactionRepository(testApi(recorded = recorded) {
            json("""{"data":${expenseJson(9, amount = "\"1000.00\"", items = """[{"name":"Milk","unit_price":"218.00","quantity":"2.000"}]""")}}""", HttpStatusCode.Created)
        })

        repo.create(
            TransactionType.Expense, 1000, "1", "1", LocalDate(2026, 9, 7), null, null,
            items = listOf(TransactionItem("Milk", 218, 2.0, taxRate = 8), TransactionItem("Bread", 158))
        )

        assertTrue(
            recorded.last.bodyText().endsWith(
                """"items":[{"name":"Milk","unit_price":218,"quantity":2.0,"line_total":436,"tax_rate":8,"sort_order":0},""" +
                    """{"name":"Bread","unit_price":158,"quantity":1.0,"line_total":158,"sort_order":1}]}"""
            ),
            recorded.last.bodyText()
        )
        assertEquals(436L, repo.transactions.value.single().itemsTotalYen)
    }

    private fun threeEntries(delete: HttpStatusCode, recorded: RecordedRequests = RecordedRequests()) = TransactionRepository(testApi(recorded = recorded) { request ->
        if (request.method == HttpMethod.Delete) json("", delete)
        else json(listJson(expenseJson(3, occurredOn = "2026-09-03"), expenseJson(2, occurredOn = "2026-09-02"), expenseJson(1, occurredOn = "2026-09-01")))
    })

    private fun TransactionRepository.ids() = transactions.value.map { it.id }

    @Test
    fun `a hidden entry stays hidden through a refresh`() = runTest {
        val repo = threeEntries(HttpStatusCode.NoContent)
        repo.refresh()

        repo.hide("2")
        assertEquals(listOf("3", "1"), repo.ids())
        repo.refresh(force = true)

        assertEquals(listOf("3", "1"), repo.ids())
    }

    @Test
    fun `unhide brings it back in order`() = runTest {
        val repo = threeEntries(HttpStatusCode.NoContent)
        repo.refresh()

        repo.hide("2")
        repo.unhide("2")

        assertEquals(listOf("3", "2", "1"), repo.ids())
    }

    @Test
    fun `a failed delete brings the entry back`() = runTest {
        val repo = threeEntries(HttpStatusCode.UnprocessableEntity)
        repo.refresh()
        repo.hide("2")

        assertIs<ApiResult.Failure>(repo.commitDelete("2"))

        assertEquals(listOf("3", "2", "1"), repo.ids())
    }

    @Test
    fun `deleting what is already gone is fine`() = runTest {
        val recorded = RecordedRequests()
        val repo = threeEntries(HttpStatusCode.NotFound, recorded)
        repo.refresh()
        repo.hide("2")

        assertIs<ApiResult.Success<*>>(repo.commitDelete("2"))

        assertEquals("/api/expenses/2", recorded.last.url.encodedPath)
        assertEquals(listOf("3", "1"), repo.ids())
    }

    @Test
    fun `a list fetched before the delete does not bring the entry back`() = runTest {
        val repo = threeEntries(HttpStatusCode.NoContent)
        repo.refresh()
        repo.hide("2")
        repo.commitDelete("2")

        repo.refresh(force = true)

        assertEquals(listOf("3", "1"), repo.ids())
    }

    private suspend fun TransactionRepository.addCoffee() =
        create(TransactionType.Expense, 480, "1", "1", LocalDate(2026, 12, 8), "Doutor", memo = null)

    private fun coffee(id: Int) = expenseJson(id, amount = "480", occurredOn = "2026-12-08", counterparty = "Doutor")

    @Test
    fun `an entry added while the list is fetched stays`() = runTest {
        val asked = CompletableDeferred<Unit>()
        val answer = CompletableDeferred<Unit>()
        var saved = false
        val repo = TransactionRepository(testApi { request ->
            if (request.method == HttpMethod.Post) {
                saved = true
                json("""{"data":${coffee(7)}}""", HttpStatusCode.Created)
            } else {
                val list = if (saved) listJson(coffee(7), expenseJson(1)) else listJson(expenseJson(1))
                asked.complete(Unit)
                answer.await()
                json(list)
            }
        })
        val refresh = async { repo.refresh(force = true) }
        asked.await()

        repo.addCoffee()
        answer.complete(Unit)
        refresh.await()

        assertEquals(listOf("7", "1"), repo.transactions.value.map { it.id })
    }

    @Test
    fun `an entry the list already has is not added twice`() = runTest {
        val saved = CompletableDeferred<Unit>()
        val answer = CompletableDeferred<Unit>()
        val repo = TransactionRepository(testApi { request ->
            if (request.method == HttpMethod.Post) {
                saved.complete(Unit)
                answer.await()
                json("""{"data":${coffee(7)}}""", HttpStatusCode.Created)
            } else json(listJson(coffee(7)))
        })
        val adding = async { repo.addCoffee() }
        saved.await()

        repo.refresh()
        answer.complete(Unit)
        adding.await()

        assertEquals(listOf("7"), repo.transactions.value.map { it.id })
    }

    @Test
    fun `a list asked for before clear is dropped`() = runTest {
        val asked = CompletableDeferred<Unit>()
        val answer = CompletableDeferred<Unit>()
        val repo = TransactionRepository(testApi {
            asked.complete(Unit)
            answer.await()
            json(listJson(coffee(7)))
        })
        val refresh = async { repo.refresh() }
        asked.await()

        // On another thread, so waiting for the list would show as a timeout.
        withContext(Dispatchers.Default) { withTimeout(5.seconds) { repo.clear() } }
        answer.complete(Unit)

        assertIs<ApiResult.Failure>(refresh.await())
        assertTrue(repo.transactions.value.isEmpty())
    }

    /** Saves coffees; the reply to the first one is lost, after saving it if [firstArrives]. */
    private class TunnelServer(firstArrives: Boolean, coffee: (Int) -> String) {
        val ids = mutableListOf<Int>()
        var posts = 0
        val repo = TransactionRepository(testApi { request ->
            if (request.method == HttpMethod.Post) {
                posts++
                if (posts > 1 || firstArrives) ids += 6 + posts
                if (posts == 1) throw IOException("no signal")
                json("""{"data":${coffee(ids.last())}}""", HttpStatusCode.Created)
            } else json(listJson(*ids.map(coffee).toTypedArray()))
        })
    }

    @Test
    fun `trying again after a lost reply finds the entry that was saved`() = runTest {
        val server = TunnelServer(firstArrives = true, ::coffee)
        server.repo.refresh()
        assertIs<ApiResult.Failure>(server.repo.addCoffee())

        val again = server.repo.addCoffee()

        assertEquals("7", assertIs<ApiResult.Success<Transaction>>(again).value.id)
        assertEquals(1, server.posts)
    }

    @Test
    fun `trying again sends it when the first one never arrived`() = runTest {
        val server = TunnelServer(firstArrives = false, ::coffee)
        server.repo.refresh()
        server.repo.addCoffee()

        assertIs<ApiResult.Success<Transaction>>(server.repo.addCoffee())

        assertEquals(listOf("8"), server.repo.transactions.value.map { it.id })
    }

    @Test
    fun `the same purchase once the lost one has been seen is a second one`() = runTest {
        val server = TunnelServer(firstArrives = true, ::coffee)
        server.repo.refresh()
        server.repo.addCoffee()
        server.repo.refresh(force = true)

        server.repo.addCoffee()

        assertEquals(listOf("8", "7"), server.repo.transactions.value.map { it.id })
    }
}
