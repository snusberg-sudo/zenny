package com.faceentry.zenny.ui.expense

import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.ExpenseRepository
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import com.faceentry.zenny.testing.MainDispatcherTest
import com.faceentry.zenny.testing.RecordedRequests
import com.faceentry.zenny.testing.awaitState
import com.faceentry.zenny.testing.categoryJson
import com.faceentry.zenny.testing.expenseJson
import com.faceentry.zenny.testing.json
import com.faceentry.zenny.testing.listJson
import com.faceentry.zenny.testing.paymentMethodJson
import com.faceentry.zenny.testing.testApi
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.err_generic
import zenny.shared.generated.resources.expense_not_found
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExpenseDetailViewModelTest : MainDispatcherTest() {
    private val expenses = listJson(
        expenseJson(1, amount = "\"3480.00\"", categoryId = 2, paymentMethodId = 1, merchant = "Gyomu Super"),
        expenseJson(2, categoryId = 99, paymentMethodId = 99)
    )

    private class Setup(val vm: ExpenseDetailViewModel, val expenses: ExpenseRepository, val recorded: RecordedRequests)

    private fun setup(id: String, deleteStatus: HttpStatusCode = HttpStatusCode.NoContent): Setup {
        val recorded = RecordedRequests()
        val api = testApi(recorded = recorded) { request ->
            val path = request.url.encodedPath
            when {
                request.method == HttpMethod.Delete -> json(if (deleteStatus.value < 300) "" else "{}", deleteStatus)
                "payment-methods" in path -> json(listJson(paymentMethodJson(1, "JCB card", "credit_card")))
                "categories" in path -> json(listJson(categoryJson(1, "Food"), categoryJson(2, "Groceries")))
                else -> json(expenses)
            }
        }
        val repo = ExpenseRepository(api)
        return Setup(ExpenseDetailViewModel(id, repo, CategoryRepository(api), PaymentMethodRepository(api)), repo, recorded)
    }

    private suspend fun ExpenseDetailViewModel.loaded() = state.awaitState { !it.loading }

    @Test
    fun `shows the expense with its category and payment method`() = runTest {
        val state = setup("1").vm.loaded()

        assertEquals(3480L, state.expense?.amountYen)
        assertEquals("Gyomu Super", state.expense?.merchant)
        assertEquals("Groceries", state.category?.name)
        assertEquals("JCB card", state.paymentMethod?.name)
        assertNull(state.error)
    }

    @Test
    fun `a removed category or payment method shows as missing`() = runTest {
        val state = setup("2").vm.loaded()

        assertEquals("2", state.expense?.id)
        assertNull(state.category)
        assertNull(state.paymentMethod)
    }

    @Test
    fun `an id that does not exist is not found`() = runTest {
        val state = setup("404").vm.loaded()

        assertNull(state.expense)
        assertEquals(Res.string.expense_not_found, state.error)
    }

    @Test
    fun `delete asks first and cancelling sends nothing`() = runTest {
        val s = setup("1")
        s.vm.loaded()

        s.vm.requestDelete()
        assertTrue(s.vm.state.value.confirmingDelete)
        s.vm.dismissDelete()

        assertFalse(s.vm.state.value.confirmingDelete)
        assertTrue(s.recorded.all.none { it.method == HttpMethod.Delete })
    }

    @Test
    fun `confirming deletes and keeps showing the expense while the screen closes`() = runTest {
        val s = setup("1")
        s.vm.loaded()

        s.vm.requestDelete()
        s.vm.confirmDelete()

        val state = s.vm.state.awaitState { it.deleted }
        assertEquals("1", state.expense?.id)
        assertEquals(listOf("2"), s.expenses.expenses.value.map { it.id })

        s.vm.onDeletedHandled()
        assertEquals("1", s.vm.state.value.expense?.id)
    }

    @Test
    fun `a failed delete shows an error and keeps the expense`() = runTest {
        val s = setup("1", deleteStatus = HttpStatusCode.Forbidden)
        s.vm.loaded()

        s.vm.confirmDelete()

        val state = s.vm.state.awaitState { !it.deleting && it.deleteError != null }
        assertEquals(Res.string.err_generic, state.deleteError)
        assertFalse(state.deleted)
        assertEquals("1", state.expense?.id)
    }
}
