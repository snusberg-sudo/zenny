package com.faceentry.zenny.ui.recurring

import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import com.faceentry.zenny.data.repository.RecurringRepository
import com.faceentry.zenny.data.repository.TransactionRepository
import com.faceentry.zenny.testing.MainDispatcherTest
import com.faceentry.zenny.testing.RecordedRequests
import com.faceentry.zenny.testing.awaitState
import com.faceentry.zenny.testing.categoryJson
import com.faceentry.zenny.testing.expenseJson
import com.faceentry.zenny.testing.json
import com.faceentry.zenny.testing.listJson
import com.faceentry.zenny.testing.recurringJson
import com.faceentry.zenny.testing.testApi
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.err_generic
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RecurringViewModelTest : MainDispatcherTest() {
    private val today = LocalDate(2026, 10, 4)

    private fun viewModel(
        recorded: RecordedRequests = RecordedRequests(),
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData
    ): RecurringViewModel {
        val api = testApi(recorded = recorded, handler = handler)
        val transactions = TransactionRepository(api)
        val repo = RecurringRepository(api, transactions, PaymentMethodRepository(api))
        return RecurringViewModel(repo, CategoryRepository(api)) { today }
    }

    private suspend fun RecurringViewModel.loaded() = state.awaitState { !it.loading }

    private val rules = listJson(
        recurringJson(1, name = "Netflix", amount = "1590", categoryId = 7, startDate = "2026-08-02", nextDueOn = "2026-09-02"),
        recurringJson(2, name = "Gym", amount = "7800", nextDueOn = "2026-10-11"),
        recurringJson(3, name = "Salary", amount = "280000", nextDueOn = "2026-10-25", type = "income"),
        recurringJson(4, name = "Old plan", amount = "999", isActive = false)
    )

    @Test
    fun `sorts into due income bills and paused with the monthly bill total`() = runTest {
        val vm = viewModel { request ->
            if ("categories" in request.url.encodedPath) json(listJson(categoryJson(7, "Subscriptions")))
            else json(rules)
        }

        val state = vm.loaded()

        val due = state.due.single()
        assertEquals("Netflix", due.row.rule.name)
        assertEquals("Subscriptions", due.row.category?.name)
        assertEquals(LocalDate(2026, 9, 2), due.dueOn)
        assertEquals(1, due.more)
        assertEquals(listOf("Salary"), state.income.map { it.rule.name })
        assertEquals(listOf("Netflix", "Gym"), state.bills.map { it.rule.name })
        assertEquals(listOf("Old plan"), state.paused.map { it.rule.name })
        assertEquals(1590L + 7800L, state.monthlyYen)
        assertEquals(2, state.activeBills)
        assertEquals(NextUp("Gym", 7800, 7), state.nextUp)
    }

    @Test
    fun `logging posts the oldest due occurrence and moves the rule on`() = runTest {
        val recorded = RecordedRequests()
        val vm = viewModel(recorded) { request ->
            val path = request.url.encodedPath
            when {
                path == "/api/recurring-transactions" -> json(listJson(recurringJson(1, startDate = "2026-08-02", nextDueOn = "2026-09-02")))
                path == "/api/categories" -> json(listJson())
                path == "/api/expenses" && request.method == HttpMethod.Get -> json(listJson())
                path == "/api/expenses" -> json("""{"data":${expenseJson(9, occurredOn = "2026-09-02")}}""", HttpStatusCode.Created)
                else -> json("""{"data":${recurringJson(1, startDate = "2026-08-02", nextDueOn = "2026-10-02")}}""")
            }
        }
        vm.loaded()

        vm.log("1")
        val state = vm.state.awaitState { it.loggingId == null && it.due.single().dueOn == LocalDate(2026, 10, 2) }

        assertTrue(recorded.all.single { it.method == HttpMethod.Post }.let { "\"spent_on\":\"2026-09-02\"" in (it.body as io.ktor.http.content.TextContent).text })
        assertEquals(0, state.due.single().more)
        assertNull(state.logError)
    }

    @Test
    fun `a failed log shows an error and keeps it due`() = runTest {
        val vm = viewModel { request ->
            val path = request.url.encodedPath
            when {
                path == "/api/recurring-transactions" -> json(listJson(recurringJson(1, nextDueOn = "2026-10-02")))
                request.method == HttpMethod.Get -> json(listJson())
                else -> json("{}", HttpStatusCode.UnprocessableEntity)
            }
        }
        vm.loaded()

        vm.log("1")
        val state = vm.state.awaitState { it.logError != null }

        assertEquals(Res.string.err_generic, state.logError)
        assertEquals(LocalDate(2026, 10, 2), state.due.single().dueOn)
    }

    @Test
    fun `a failed load with nothing cached offers a retry`() = runTest {
        val state = viewModel { json("{}", HttpStatusCode.Forbidden) }.loaded()

        assertTrue(state.isEmpty)
        assertEquals(Res.string.err_generic, state.error)
    }
}
