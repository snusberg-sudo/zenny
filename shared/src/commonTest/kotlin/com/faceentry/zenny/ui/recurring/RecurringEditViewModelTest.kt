package com.faceentry.zenny.ui.recurring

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
import com.faceentry.zenny.ui.transaction.AmountKey
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.expense_err_amount
import zenny.shared.generated.resources.recurring_err_name
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RecurringEditViewModelTest : MainDispatcherTest() {
    private val today = LocalDate(2026, 10, 4)

    private class Fixture(val viewModel: RecurringEditViewModel, val recorded: RecordedRequests, val repo: RecurringRepository)

    private fun fixture(editingId: String? = null, existing: String = listJson()): Fixture {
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
        val vm = RecurringEditViewModel(repo, CategoryRepository(api), payments, editingId) { today }
        return Fixture(vm, recorded, repo)
    }

    private suspend fun RecurringEditViewModel.ready() =
        state.awaitState { !it.categoriesLoading && !it.paymentMethodsLoading && (!it.isEditing || it.prefilled) }

    private fun RecurringEditViewModel.type(amount: String) = amount.forEach { onKey(AmountKey.Digits(it.toString())) }

    @Test
    fun `a new one with a past start is first due on or after today`() = runTest {
        val f = fixture()
        val vm = f.viewModel
        vm.ready()
        vm.type("1590")
        vm.name.edit { append("Netflix") }
        vm.setDate(LocalDate(2026, 1, 2))
        vm.setRemind(true)

        vm.save()
        vm.state.awaitState { it.saved }

        assertEquals(
            """{"type":"expense","name":"Netflix","amount":1590,"category_id":"1","payment_method_id":"1",""" +
                """"frequency":"monthly","interval_count":1,"start_date":"2026-01-02","next_due_on":"2026-11-02",""" +
                """"remind_days_before":2,"is_active":true}""",
            f.recorded.all.single { it.method == HttpMethod.Post }.bodyText()
        )
    }

    @Test
    fun `income picks an income category and the bank account`() = runTest {
        val vm = fixture().viewModel
        vm.ready()

        vm.selectType(TransactionType.Income)

        assertEquals("2", vm.state.value.categoryId)
        assertEquals("2", vm.state.value.paymentMethodId)
    }

    @Test
    fun `a missing amount or name stops the save`() = runTest {
        val f = fixture()
        val vm = f.viewModel
        vm.ready()

        vm.save()
        assertEquals(Res.string.expense_err_amount, vm.state.value.saveError)

        vm.type("500")
        vm.save()
        assertEquals(Res.string.recurring_err_name, vm.state.value.saveError)
        assertTrue(f.recorded.all.none { it.method == HttpMethod.Post })
    }

    @Test
    fun `editing prefills and sends only what changed`() = runTest {
        val f = fixture(editingId = "1", existing = listJson(recurringJson(1, amount = "1590", nextDueOn = "2026-10-02")))
        val vm = f.viewModel
        val state = vm.ready()
        assertEquals("1590", state.amountDigits)
        assertEquals("Netflix", vm.name.text.toString())
        assertFalse(state.keypadOpen)

        vm.onKey(AmountKey.Backspace)
        vm.onKey(AmountKey.Digits("9"))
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
    fun `deleting asks first then removes it`() = runTest {
        val f = fixture(editingId = "1", existing = listJson(recurringJson(1)))
        val vm = f.viewModel
        vm.ready()

        vm.openDeleteConfirm()
        assertTrue(vm.state.value.deleteConfirmOpen)
        vm.confirmDelete()
        vm.state.awaitState { it.saved }

        assertEquals(HttpMethod.Delete, f.recorded.last.method)
        assertTrue(f.repo.recurring.value.isEmpty())
    }
}
