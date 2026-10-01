package com.faceentry.zenny.ui.home

import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.ExpenseRepository
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import com.faceentry.zenny.testing.MainDispatcherTest
import com.faceentry.zenny.testing.awaitState
import com.faceentry.zenny.testing.categoryJson
import com.faceentry.zenny.testing.expenseJson
import com.faceentry.zenny.testing.json
import com.faceentry.zenny.testing.listJson
import com.faceentry.zenny.testing.paymentMethodJson
import com.faceentry.zenny.testing.testApi
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.err_generic
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HomeViewModelTest : MainDispatcherTest() {
    private val today = LocalDate(2026, 9, 8)

    private fun viewModel(expensesJson: String, status: HttpStatusCode = HttpStatusCode.OK): HomeViewModel {
        val api = testApi { request ->
            val path = request.url.encodedPath
            when {
                "payment-methods" in path -> json(listJson(paymentMethodJson(1, "Suica", "ic_card")))
                "categories" in path -> json(listJson(categoryJson(1, "Food"), categoryJson(2, "Groceries")))
                else -> json(expensesJson, status)
            }
        }
        return HomeViewModel(ExpenseRepository(api), CategoryRepository(api), PaymentMethodRepository(api)) { today }
    }

    private suspend fun HomeViewModel.loaded() = state.awaitState { !it.loading }

    @Test
    fun `summarises this month and lists the five newest`() = runTest {
        val thisMonth = (1..7).map { day ->
            expenseJson(day, amount = "\"${day * 100}.00\"", categoryId = if (day % 2 == 0) 2 else 1, spentOn = "2026-09-0$day")
        }
        val lastMonth = expenseJson(8, amount = "\"5000.00\"", spentOn = "2026-08-02")
        val vm = viewModel(listJson(*(thisMonth + lastMonth).toTypedArray()))

        val state = vm.loaded()

        val month = state.month!!
        assertEquals(2800L, month.totalYen)
        assertEquals(7, month.entries)
        assertEquals(5000L, month.previousSamePeriodYen)
        assertEquals("Food", month.topCategory?.name)
        assertEquals(listOf("7", "6", "5", "4", "3"), state.recent.map { it.row.id })
        assertEquals(LocalDate(2026, 9, 7), state.recent.first().spentOn)
        assertEquals("Food", state.recent.first().row.category?.name)
        assertTrue(state.hasExpenses)
    }

    @Test
    fun `nothing logged yet shows the welcome`() = runTest {
        val state = viewModel(listJson()).loaded()

        assertFalse(state.hasExpenses)
        assertTrue(state.recent.isEmpty())
        assertNull(state.error)
    }

    @Test
    fun `a failed load shows an error`() = runTest {
        val state = viewModel("{}", HttpStatusCode.Forbidden).loaded()

        assertFalse(state.hasExpenses)
        assertEquals(Res.string.err_generic, state.error)
    }
}
