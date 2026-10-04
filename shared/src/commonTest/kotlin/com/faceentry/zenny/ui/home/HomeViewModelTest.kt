package com.faceentry.zenny.ui.home

import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.TransactionRepository
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import com.faceentry.zenny.data.repository.RecurringRepository
import com.faceentry.zenny.testing.MainDispatcherTest
import com.faceentry.zenny.testing.awaitState
import com.faceentry.zenny.testing.categoryJson
import com.faceentry.zenny.testing.expenseJson
import com.faceentry.zenny.testing.json
import com.faceentry.zenny.testing.listJson
import com.faceentry.zenny.testing.paymentMethodJson
import com.faceentry.zenny.testing.recurringJson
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

    private fun viewModel(
        expensesJson: String,
        status: HttpStatusCode = HttpStatusCode.OK,
        recurringJson: String = listJson()
    ): HomeViewModel {
        val api = testApi { request ->
            val path = request.url.encodedPath
            when {
                "payment-methods" in path -> json(listJson(paymentMethodJson(1, "Suica", "ic_card")))
                "categories" in path -> json(listJson(categoryJson(1, "Food"), categoryJson(2, "Groceries")))
                "recurring" in path -> json(recurringJson)
                else -> json(expensesJson, status)
            }
        }
        val transactions = TransactionRepository(api)
        val paymentMethods = PaymentMethodRepository(api)
        return HomeViewModel(
            transactions,
            CategoryRepository(api),
            paymentMethods,
            RecurringRepository(api, transactions, paymentMethods)
        ) { today }
    }

    private suspend fun HomeViewModel.loaded() = state.awaitState { !it.loading }

    @Test
    fun `summarises this month and lists the five newest`() = runTest {
        val thisMonth = (1..7).map { day ->
            expenseJson(day, amount = "\"${day * 100}.00\"", categoryId = if (day % 2 == 0) 2 else 1, occurredOn = "2026-09-0$day")
        }
        val lastMonth = expenseJson(8, amount = "\"5000.00\"", occurredOn = "2026-08-02")
        val vm = viewModel(listJson(*(thisMonth + lastMonth).toTypedArray()))

        val state = vm.loaded()

        val month = state.month!!
        assertEquals(2800L, month.totalYen)
        assertEquals(7, month.entries)
        assertEquals(5000L, month.previousSamePeriodYen)
        assertEquals("Food", month.topCategory?.name)
        assertEquals(listOf("7", "6", "5", "4", "3"), state.recent.map { it.row.id })
        assertEquals(LocalDate(2026, 9, 7), state.recent.first().occurredOn)
        assertEquals("Food", state.recent.first().row.category?.name)
        assertTrue(state.hasTransactions)
    }

    @Test
    fun `nothing logged yet shows the welcome`() = runTest {
        val state = viewModel(listJson()).loaded()

        assertFalse(state.hasTransactions)
        assertTrue(state.recent.isEmpty())
        assertNull(state.error)
    }

    @Test
    fun `a failed load shows an error`() = runTest {
        val state = viewModel("{}", HttpStatusCode.Forbidden).loaded()

        assertFalse(state.hasTransactions)
        assertEquals(Res.string.err_generic, state.error)
    }

    @Test
    fun `income is in the recent list but not the month's spending`() = runTest {
        val vm = viewModel(
            listJson(
                expenseJson(2, amount = "\"280000.00\"", occurredOn = "2026-09-08", type = "income"),
                expenseJson(1, amount = "\"1200.00\"", occurredOn = "2026-09-07")
            )
        )

        val state = vm.loaded()

        assertEquals(1_200L, state.month?.totalYen)
        assertEquals(1, state.month?.entries)
        assertEquals(listOf(true, false), state.recent.map { it.row.isIncome })
    }

    @Test
    fun `the recurring row counts what is due and hides when there is nothing`() = runTest {
        val expenses = listJson(expenseJson(1, occurredOn = "2026-09-07"))
        val withRules = viewModel(
            expenses,
            recurringJson = listJson(
                recurringJson(1, name = "Netflix", nextDueOn = "2026-09-02"),
                recurringJson(2, name = "Gym", nextDueOn = "2026-09-15"),
                recurringJson(3, name = "Old", nextDueOn = "2026-01-01", isActive = false)
            )
        ).loaded()

        assertEquals(HomeRecurring(dueCount = 1, nextName = "Gym", nextOn = LocalDate(2026, 9, 15)), withRules.recurring)
        assertNull(viewModel(expenses).loaded().recurring)
    }

    @Test
    fun `a backend without the recurring route still shows the month`() = runTest {
        val api = testApi { request ->
            when {
                "recurring" in request.url.encodedPath -> json("{}", HttpStatusCode.NotFound)
                "expenses" in request.url.encodedPath -> json(listJson(expenseJson(1, occurredOn = "2026-09-07")))
                else -> json(listJson())
            }
        }
        val transactions = TransactionRepository(api)
        val paymentMethods = PaymentMethodRepository(api)
        val vm = HomeViewModel(transactions, CategoryRepository(api), paymentMethods, RecurringRepository(api, transactions, paymentMethods)) { today }

        val state = vm.loaded()

        assertNull(state.error)
        assertNull(state.recurring)
        assertTrue(state.hasTransactions)
    }
}
