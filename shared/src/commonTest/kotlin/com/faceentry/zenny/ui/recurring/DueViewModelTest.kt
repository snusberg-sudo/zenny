package com.faceentry.zenny.ui.recurring

import androidx.lifecycle.ViewModelStore
import com.faceentry.zenny.data.UndoCenter
import com.faceentry.zenny.data.UndoMessage
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import com.faceentry.zenny.data.repository.RecurringRepository
import com.faceentry.zenny.data.repository.TransactionRepository
import com.faceentry.zenny.testing.MainDispatcherTest
import com.faceentry.zenny.testing.RecordedRequests
import com.faceentry.zenny.testing.awaitState
import com.faceentry.zenny.testing.bodyText
import com.faceentry.zenny.testing.categoryJson
import com.faceentry.zenny.testing.expenseJson
import com.faceentry.zenny.testing.json
import com.faceentry.zenny.testing.listJson
import com.faceentry.zenny.testing.paymentMethodJson
import com.faceentry.zenny.testing.recurringJson
import com.faceentry.zenny.testing.testApi
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.err_generic
import zenny.shared.generated.resources.main_paid_x
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration

class DueViewModelTest : MainDispatcherTest() {
    private val recorded = RecordedRequests()
    private val undo = UndoCenter(CoroutineScope(Dispatchers.Main), Duration.INFINITE) // Test time runs through any wait at once.

    private lateinit var recurring: RecurringRepository
    private var amount = "1590"
    private val amountAnswer = CompletableDeferred<Unit>()

    private fun viewModel(today: LocalDate, postStatus: HttpStatusCode = HttpStatusCode.Created): DueViewModel {
        val api = testApi(recorded = recorded) { request ->
            val path = request.url.encodedPath
            when {
                request.method == HttpMethod.Post -> json("""{"data":${expenseJson(9)}}""", postStatus)
                request.method == HttpMethod.Patch && "amount" in request.bodyText() -> {
                    amountAnswer.await()
                    amount = "8420"
                    json("""{"data":${recurringJson(4, amount = amount, nextDueOn = "2026-12-15", startDate = "2026-01-15")}}""")
                }
                request.method == HttpMethod.Patch -> json("""{"data":${recurringJson(4, amount = amount, nextDueOn = "2027-01-15", startDate = "2026-01-15")}}""")
                "recurring" in path -> json(listJson(recurringJson(4, nextDueOn = "2026-12-15", startDate = "2026-01-15")))
                "payment" in path -> json(listJson(paymentMethodJson(1, "Suica")))
                "categories" in path -> json(listJson(categoryJson(1, "Fun")))
                else -> json(listJson())
            }
        }
        val payments = PaymentMethodRepository(api)
        recurring = RecurringRepository(api, TransactionRepository(api), payments)
        return DueViewModel("4", LocalDate(2026, 12, 15), recurring, CategoryRepository(api), payments, undo) { today }
    }

    @Test
    fun `marking logs it and offers undo`() = runTest {
        val vm = viewModel(LocalDate(2026, 12, 8))
        val shown = vm.state.awaitState { it.rule != null && it.category != null && it.payment != null }
        assertEquals(listOf("Netflix", "Fun", "Suica"), listOf(shown.rule?.name, shown.category?.name, shown.payment?.name))

        vm.mark()
        vm.mark()

        val state = vm.state.awaitState { it.done }
        assertEquals("9", state.loggedId)
        assertEquals(LocalDate(2026, 12, 15), state.rule?.nextDueOn, "keeps showing the one that was paid")
        assertEquals(1, recorded.all.count { it.method == HttpMethod.Post })
        assertEquals(UndoMessage(Res.string.main_paid_x, listOf("Netflix"), canUndo = true), undo.message.value)
    }

    @Test
    fun `an amount still being saved is the one recorded`() = runTest {
        val vm = viewModel(LocalDate(2026, 12, 8))
        vm.state.awaitState { it.rule != null }
        undo.work { recurring.update("4") { it.copy(amountYen = 8420) } }

        vm.mark()
        amountAnswer.complete(Unit)

        assertEquals(8420, vm.state.awaitState { it.done }.rule?.amountYen)
        assertTrue(""""amount":8420""" in recorded.all.single { it.method == HttpMethod.Post }.bodyText())
    }

    @Test
    fun `a failure says why and can be tried again`() = runTest {
        val vm = viewModel(LocalDate(2026, 12, 8), HttpStatusCode.Forbidden)
        vm.state.awaitState { it.rule != null }

        vm.mark()

        val state = vm.state.awaitState { it.error != null }
        assertEquals(Res.string.err_generic, state.error)
        assertFalse(state.busy || state.done)
        assertNull(undo.message.value)
    }

    @Test
    fun `it cannot be paid before the last one has passed`() = runTest {
        val vm = viewModel(LocalDate(2026, 11, 15))

        assertFalse(vm.state.awaitState { it.rule != null }.canMark)
        vm.mark()

        assertFalse(vm.state.value.busy)
    }

    @Test
    fun `closing the screen while it is being paid still finishes it`() = runTest {
        val vm = viewModel(LocalDate(2026, 12, 8))
        vm.state.awaitState { it.rule != null }
        val store = ViewModelStore().apply { put("due", vm) }

        vm.mark()
        store.clear()
        undo.message.awaitState { it != null }

        assertEquals(listOf(HttpMethod.Post, HttpMethod.Patch), recorded.all.map { it.method }.filter { it != HttpMethod.Get })
    }
}
