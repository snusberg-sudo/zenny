package com.faceentry.zenny.ui.recurring

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.faceentry.zenny.data.UndoCenter
import com.faceentry.zenny.data.domain.Frequency
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import com.faceentry.zenny.data.repository.RecurringRepository
import com.faceentry.zenny.data.repository.TransactionRepository
import com.faceentry.zenny.testing.MainDispatcherTest
import com.faceentry.zenny.testing.RecordedRequests
import com.faceentry.zenny.testing.awaitState
import com.faceentry.zenny.testing.bodyText
import com.faceentry.zenny.testing.categoryJson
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
import zenny.shared.generated.resources.expense_err_amount
import zenny.shared.generated.resources.recurring_err_name
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration

class RecurringEditViewModelTest : MainDispatcherTest() {
    private val today = LocalDate(2026, 10, 4)

    private val undo = UndoCenter(CoroutineScope(Dispatchers.Main), Duration.INFINITE) // Test time runs through any wait at once.

    private class Fixture(val viewModel: RecurringEditViewModel, val recorded: RecordedRequests, val repo: RecurringRepository)

    private fun fixture(editingId: String? = null, existing: String = listJson(), income: Boolean = false): Fixture {
        val recorded = RecordedRequests()
        val api = testApi(recorded = recorded) { request ->
            val path = request.url.encodedPath
            when {
                path == "/api/categories" -> json(listJson(
                    categoryJson(1, "Subscriptions"),
                    categoryJson(2, "Salary", type = "income")
                ))
                path == "/api/payment-methods" -> json(listJson(
                    paymentMethodJson(1, "Card", "credit_card", isDefault = true),
                    paymentMethodJson(2, "Bank", "bank")
                ))
                path == "/api/recurring-transactions" && request.method == HttpMethod.Get -> json(existing)
                request.method == HttpMethod.Post -> json("""{"data":${recurringJson(9)}}""", HttpStatusCode.Created)
                request.method == HttpMethod.Delete -> json("", HttpStatusCode.NoContent)
                else -> json("""{"data":${recurringJson(1)}}""")
            }
        }
        val payments = PaymentMethodRepository(api)
        val repo = RecurringRepository(api, TransactionRepository(api), payments)
        val vm = RecurringEditViewModel(repo, CategoryRepository(api), payments, undo, editingId, income) { today }
        return Fixture(vm, recorded, repo)
    }

    private suspend fun RecurringEditViewModel.ready() =
        state.awaitState { !it.categoriesLoading && !it.paymentMethodsLoading && (!it.isEditing || it.prefilled) }

    private fun RecurringEditViewModel.type(amount: String) = this.amount.setTextAndPlaceCursorAtEnd(amount)

    @Test
    fun `a new one with a past start is first due on or after today`() = runTest {
        val f = fixture()
        val vm = f.viewModel
        vm.ready()
        vm.type("1590")
        vm.name.edit { append("Netflix") }
        vm.setDate(LocalDate(2026, 1, 2))

        vm.save()
        vm.state.awaitState { it.saved }

        assertEquals(
            """{"type":"expense","name":"Netflix","amount":1590,"category_id":"1","payment_method_id":"1",""" +
                """"frequency":"monthly","interval_count":1,"start_date":"2026-01-02","next_due_on":"2026-11-02",""" +
                """"is_active":true}""",
            f.recorded.all.single { it.method == HttpMethod.Post }.bodyText()
        )
    }

    @Test
    fun `income picks an income category and the bank account`() = runTest {
        val vm = fixture(income = true).viewModel
        vm.ready()

        assertEquals(TransactionType.Income, vm.state.value.type)
        assertEquals("2", vm.state.value.categoryId)
        assertEquals("2", vm.state.value.paymentMethodId)
    }

    @Test
    fun `a missing amount or name stops the save`() = runTest {
        val f = fixture()
        val vm = f.viewModel
        vm.ready()

        vm.save()
        assertEquals(Res.string.recurring_err_name, vm.state.value.saveError)

        vm.name.edit { append("Gym") }
        vm.save()
        assertEquals(Res.string.expense_err_amount, vm.state.value.saveError)
        assertTrue(f.recorded.all.none { it.method == HttpMethod.Post })
    }

    @Test
    fun `editing prefills and sends only what changed`() = runTest {
        val f = fixture(editingId = "1", existing = listJson(recurringJson(1, amount = "1590", nextDueOn = "2026-10-02")))
        val vm = f.viewModel
        vm.ready()
        assertEquals("1590", vm.amount.text.toString())
        assertEquals("Netflix", vm.name.text.toString())

        vm.type("1599")
        vm.save()
        vm.state.awaitState { it.saved }

        assertEquals("""{"amount":1599}""", f.recorded.last.bodyText())
    }

    @Test
    fun `a new date or frequency re-anchors the schedule`() = runTest {
        val f = fixture(editingId = "1", existing = listJson(recurringJson(1, startDate = "2026-01-02", nextDueOn = "2026-10-02")))
        val vm = f.viewModel
        vm.ready()

        vm.selectFrequency(Frequency.Yearly)
        vm.save()
        vm.state.awaitState { it.saved }

        assertEquals(
            """{"frequency":"yearly","start_date":"2026-10-02"}""",
            f.recorded.last.bodyText()
        )
    }

    @Test
    fun `pausing sends is_active false`() = runTest {
        val f = fixture(editingId = "1", existing = listJson(recurringJson(1)))
        val vm = f.viewModel
        vm.ready()

        vm.setActive(false)
        vm.save()
        vm.state.awaitState { it.saved }

        assertEquals("""{"is_active":false}""", f.recorded.last.bodyText())
    }

    @Test
    fun `saving the form keeps the stored reminder`() = runTest {
        val stored = recurringJson(1).replace("\"remind_days_before\":null", "\"remind_days_before\":2")
        val f = fixture(editingId = "1", existing = listJson(stored))
        f.viewModel.ready()

        f.viewModel.type("1600")
        f.viewModel.save()
        f.viewModel.state.awaitState { it.saved }

        assertEquals("""{"amount":1600}""", f.recorded.last.bodyText())
    }

    @Test
    fun `deleting a bill needs no dialog and keeps its entries`() = runTest {
        val f = fixture(editingId = "1", existing = listJson(recurringJson(1)))
        f.viewModel.ready()

        f.viewModel.delete()
        assertTrue(f.viewModel.state.value.saved)
        assertTrue(f.repo.recurring.value.isEmpty())
        assertTrue(f.recorded.all.all { it.method == HttpMethod.Get }, "waits for the undo window")
        undo.flush()

        assertEquals(listOf("/api/recurring-transactions/1"), f.recorded.all.filter { it.method != HttpMethod.Get }.map { it.url.encodedPath })
    }

    @Test
    fun `undo brings a deleted bill back without a request`() = runTest {
        val f = fixture(editingId = "1", existing = listJson(recurringJson(1)))
        f.viewModel.ready()

        f.viewModel.delete()
        undo.undo()
        undo.flush()

        assertEquals(listOf("1"), f.repo.recurring.value.map { it.id })
        assertTrue(f.recorded.all.all { it.method == HttpMethod.Get })
    }

    private val dueNow = listJson(recurringJson(1, amount = "1590", nextDueOn = "2026-10-02"))

    @Test
    fun `marking as paid saves what was typed first`() = runTest {
        val f = fixture(editingId = "1", existing = dueNow)
        f.viewModel.ready()
        f.viewModel.type("8420")

        f.viewModel.mark()

        assertEquals(LocalDate(2026, 10, 2), f.viewModel.state.awaitState { it.saved }.opensDue)
        assertEquals("""{"amount":8420}""", f.recorded.all.single { it.method == HttpMethod.Patch }.bodyText())
    }

    @Test
    fun `marking with nothing typed sends nothing`() = runTest {
        val f = fixture(editingId = "1", existing = listJson(recurringJson(1, paymentMethodId = null, nextDueOn = "2026-10-02")))
        f.viewModel.ready()

        f.viewModel.mark()

        assertEquals(LocalDate(2026, 10, 2), f.viewModel.state.awaitState { it.saved }.opensDue)
        assertTrue(f.recorded.all.none { it.method == HttpMethod.Patch })
    }

    @Test
    fun `a changed schedule has to be saved before marking`() = runTest {
        val vm = fixture(editingId = "1", existing = dueNow).viewModel
        vm.ready()

        vm.setActive(false)
        assertNull(vm.state.value.markOn)
        vm.setActive(true)
        assertEquals(LocalDate(2026, 10, 2), vm.state.value.markOn)
        vm.setDate(LocalDate(2026, 10, 20))
        assertNull(vm.state.value.markOn)
    }

    @Test
    fun `an amount saved while the form opens is shown on it`() = runTest {
        val f = fixture(editingId = "1", existing = listJson(recurringJson(1, amount = "1200", nextDueOn = "2026-10-02")))
        f.viewModel.ready()

        f.repo.update("1") { it.copy(amountYen = 1590) } // The server answers with 1590.

        assertEquals("1590", f.viewModel.amount.text.toString())
    }
}
