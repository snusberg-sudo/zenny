package com.faceentry.zenny.ui.expense

import androidx.compose.foundation.text.input.clearText
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.ExpenseRepository
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import com.faceentry.zenny.testing.MainDispatcherTest
import com.faceentry.zenny.testing.RecordedRequests
import com.faceentry.zenny.testing.awaitState
import com.faceentry.zenny.testing.bodyText
import com.faceentry.zenny.testing.categoryJson
import com.faceentry.zenny.testing.expenseJson
import com.faceentry.zenny.testing.json
import com.faceentry.zenny.testing.listJson
import com.faceentry.zenny.testing.paymentMethodJson
import com.faceentry.zenny.testing.testApi
import io.ktor.http.HttpMethod
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.expense_not_found
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** [AddExpenseViewModel] given an expense to edit. */
class EditExpenseViewModelTest : MainDispatcherTest() {
    private val today = LocalDate(2026, 9, 30)
    private val expense = expenseJson(
        7, amount = "\"3480.00\"", categoryId = 2, paymentMethodId = 2,
        spentOn = "2026-09-07", merchant = "Gyomu Super", memo = "Weekly shop"
    )

    private class Setup(val vm: AddExpenseViewModel, val expenses: ExpenseRepository, val recorded: RecordedRequests)

    private fun setup(id: String = "7"): Setup {
        val recorded = RecordedRequests()
        val api = testApi(recorded = recorded) { request ->
            val path = request.url.encodedPath
            when {
                request.method == HttpMethod.Patch -> json("""{"data":${expenseJson(7, amount = "\"3480.00\"", categoryId = 1, paymentMethodId = 2, spentOn = "2026-09-07", merchant = "Gyomu Super")}}""")
                "payment-methods" in path -> json(listJson(paymentMethodJson(1, "Cash"), paymentMethodJson(2, "Card", "credit_card", isDefault = true)))
                "categories" in path -> json(listJson(categoryJson(1, "Food"), categoryJson(2, "Groceries")))
                else -> json(listJson(expense))
            }
        }
        val repo = ExpenseRepository(api)
        val vm = AddExpenseViewModel(repo, CategoryRepository(api), PaymentMethodRepository(api), editingId = id) { today }
        return Setup(vm, repo, recorded)
    }

    private suspend fun AddExpenseViewModel.loaded() =
        state.awaitState { !it.categoriesLoading && !it.paymentMethodsLoading && (it.prefilled || it.loadError != null) }

    @Test
    fun `loads the expense into the form with the keypad down`() = runTest {
        val s = setup()

        val state = s.vm.loaded()

        assertTrue(state.isEditing)
        assertFalse(state.keypadOpen)
        assertEquals(3480L, state.amountYen)
        assertEquals("2", state.categoryId)
        assertEquals("2", state.paymentMethodId)
        assertEquals(LocalDate(2026, 9, 7), state.spentOn)
        assertEquals("Gyomu Super", s.vm.merchant.text.toString())
        assertEquals("Weekly shop", s.vm.memo.text.toString())
    }

    @Test
    fun `an expense already cached fills the form straight away`() = runTest {
        val s = setup()
        s.vm.loaded()

        val again = AddExpenseViewModel(s.expenses, CategoryRepository(testApi { json(listJson()) }),
            PaymentMethodRepository(testApi { json(listJson()) }), editingId = "7") { today }

        assertTrue(again.state.value.prefilled)
        assertEquals(3480L, again.state.value.amountYen)
        again.loaded()
    }

    @Test
    fun `saving patches only what changed`() = runTest {
        val s = setup()
        s.vm.loaded()

        s.vm.selectCategory("1")
        s.vm.memo.clearText()
        s.vm.save()

        s.vm.state.awaitState { it.saved }
        val patch = s.recorded.all.single { it.method == HttpMethod.Patch }
        assertEquals("/api/expenses/7", patch.url.encodedPath)
        assertEquals("""{"category_id":"1","memo":""}""", patch.bodyText())
        assertTrue(s.recorded.all.none { it.method == HttpMethod.Post })
        assertEquals("1", s.expenses.expenses.value.single().categoryId)
    }

    @Test
    fun `an expense that no longer exists cannot be saved`() = runTest {
        val s = setup(id = "404")

        val state = s.vm.loaded()
        s.vm.save()

        assertEquals(Res.string.expense_not_found, state.loadError)
        assertFalse(state.prefilled)
        assertTrue(s.recorded.all.none { it.method == HttpMethod.Patch || it.method == HttpMethod.Post })
    }
}
