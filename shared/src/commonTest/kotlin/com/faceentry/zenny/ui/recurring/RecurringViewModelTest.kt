package com.faceentry.zenny.ui.recurring

import com.faceentry.zenny.data.UndoCenter
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import com.faceentry.zenny.data.repository.RecurringRepository
import com.faceentry.zenny.data.repository.TransactionRepository
import com.faceentry.zenny.testing.MainDispatcherTest
import com.faceentry.zenny.testing.RecordedRequests
import com.faceentry.zenny.testing.awaitState
import com.faceentry.zenny.testing.bodyText
import com.faceentry.zenny.testing.json
import com.faceentry.zenny.testing.listJson
import com.faceentry.zenny.testing.paymentMethodJson
import com.faceentry.zenny.testing.recurringJson
import com.faceentry.zenny.testing.testApi
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.err_generic
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration

class RecurringViewModelTest : MainDispatcherTest() {
    private val today = LocalDate(2026, 10, 4)
    private val recorded = RecordedRequests()
    private val undo = UndoCenter(CoroutineScope(Dispatchers.Main), Duration.INFINITE) // Test time runs through any wait at once.
    private var getStatus = HttpStatusCode.OK
    private var writeStatus = HttpStatusCode.OK

    private fun viewModel(): RecurringViewModel {
        val api = testApi(recorded = recorded) { request ->
            when {
                request.method == HttpMethod.Patch ->
                    json("""{"data":${recurringJson(2, name = "Gym", amount = "8000", nextDueOn = "2026-10-11")}}""", writeStatus)
                "payment" in request.url.encodedPath -> json(listJson(paymentMethodJson(1, "Card")), getStatus)
                else -> json(
                    listJson(
                        recurringJson(1, name = "Netflix", amount = "1590", startDate = "2026-08-02", nextDueOn = "2026-09-02"),
                        recurringJson(2, name = "Gym", amount = "7800", nextDueOn = "2026-10-11"),
                        recurringJson(3, name = "Salary", amount = "280000", nextDueOn = "2026-10-25", type = "income"),
                        recurringJson(4, name = "Old plan", amount = "999", isActive = false, nextDueOn = "2026-08-01"),
                        recurringJson(5, name = "Old job", amount = "999", isActive = false, type = "income")
                    ),
                    getStatus
                )
            }
        }
        val payments = PaymentMethodRepository(api)
        return RecurringViewModel(RecurringRepository(api, TransactionRepository(api), payments), payments, undo) { today }
    }

    private suspend fun loaded() = viewModel().also { vm -> vm.state.awaitState { !it.loading && it.bills.isNotEmpty() } }

    private val writes get() = recorded.all.filter { it.method != HttpMethod.Get }

    @Test
    fun `bills and income are two lists with paused ones last`() = runTest {
        val state = loaded().state.value

        assertEquals(listOf("Netflix", "Gym", "Old plan"), state.bills.map { it.rule.name })
        assertEquals(listOf("Salary", "Old job"), state.income.map { it.rule.name })
        assertEquals(listOf(true, false, false), state.bills.map { it.isDue })
        assertEquals(1590L + 7800L, state.monthlyYen)
    }

    @Test
    fun `a new bill amount leaves paid ones alone`() = runTest {
        val vm = loaded()

        vm.setAmount("2", 8000)
        assertEquals(1590L + 8000L, vm.state.value.monthlyYen, "shown before the server answers")
        undo.flush()

        assertEquals("/api/recurring-transactions/2", writes.single().url.encodedPath)
        assertEquals("""{"amount":8000}""", writes.single().bodyText())
    }

    @Test
    fun `an amount of zero changes nothing`() = runTest {
        val vm = loaded()

        vm.setAmount("2", 0)
        undo.flush()

        assertTrue(writes.isEmpty())
        assertEquals(1590L + 7800L, vm.state.value.monthlyYen)
    }

    @Test
    fun `a failed amount puts the old one back`() = runTest {
        writeStatus = HttpStatusCode.UnprocessableEntity
        val vm = loaded()

        vm.setAmount("2", 8000)

        assertEquals(Res.string.err_generic, undo.message.awaitState { it != null }?.text)
        assertEquals(1590L + 7800L, vm.state.value.monthlyYen)
    }

    @Test
    fun `a failed load with nothing cached offers a retry`() = runTest {
        getStatus = HttpStatusCode.Forbidden

        assertEquals(Res.string.err_generic, viewModel().state.awaitState { it.error != null }.error)
    }
}
