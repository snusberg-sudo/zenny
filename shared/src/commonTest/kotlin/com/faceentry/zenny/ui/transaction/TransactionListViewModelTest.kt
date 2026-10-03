package com.faceentry.zenny.ui.transaction

import com.faceentry.zenny.data.domain.TransactionType
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.faceentry.zenny.data.domain.PaymentType
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.TransactionRepository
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

class TransactionListViewModelTest : MainDispatcherTest() {
    private val today = LocalDate(2026, 9, 30)
    private val categories = listJson(categoryJson(1, "Food"), categoryJson(2, "Groceries"))
    private val methods = listJson(paymentMethodJson(1, "Cash", "cash"), paymentMethodJson(2, "Suica", "ic_card"))
    private val threeExpenses = listJson(
        expenseJson(3, amount = "\"1320.00\"", categoryId = 2, paymentMethodId = 2, occurredOn = "2026-09-30", counterparty = "Gyomu Super"),
        expenseJson(2, amount = "\"480.00\"", categoryId = 1, paymentMethodId = 1, occurredOn = "2026-09-30", memo = "Coffee with Ken"),
        expenseJson(1, amount = "\"860.00\"", categoryId = 1, paymentMethodId = 1, occurredOn = "2026-09-28", counterparty = "Lawson")
    )

    /** [transactions] answers `GET api/expenses`; it is read on each call, so a test can change it between loads. */
    private class Fixture(var transactions: () -> Pair<String, HttpStatusCode>)

    private fun viewModel(
        fixture: Fixture,
        recorded: RecordedRequests = RecordedRequests()
    ): TransactionListViewModel {
        val api = testApi(recorded = recorded) { request ->
            val path = request.url.encodedPath
            when {
                "payment-methods" in path -> json(methods)
                "categories" in path -> json(categories)
                else -> fixture.transactions().let { (body, status) -> json(body, status) }
            }
        }
        return TransactionListViewModel(TransactionRepository(api), CategoryRepository(api), PaymentMethodRepository(api)) { today }
    }

    private fun viewModel(expensesJson: String) = viewModel(Fixture { expensesJson to HttpStatusCode.OK })

    private suspend fun TransactionListViewModel.loaded() = state.awaitState { !it.loading && !it.refreshing }

    @Test
    fun `groups by day newest first with day totals`() = runTest {
        val vm = viewModel(threeExpenses)

        val state = vm.loaded()

        assertEquals(listOf(LocalDate(2026, 9, 30), LocalDate(2026, 9, 28)), state.groups.map { it.date })
        assertEquals(listOf(1800L, 860L), state.groups.map { it.expenseYen })
        assertEquals(listOf("3", "2"), state.groups.first().rows.map { it.id })
        assertEquals(3, state.shownCount)
        assertEquals(2660L, state.shownExpenseYen)
        assertTrue(state.hasTransactions)
        assertNull(state.error)
    }

    @Test
    fun `rows carry their category and payment type and fall back to the memo`() = runTest {
        val vm = viewModel(threeExpenses)

        val rows = vm.loaded().groups.first().rows

        assertEquals("Gyomu Super", rows[0].title)
        assertEquals("Groceries", rows[0].category?.name)
        assertEquals(PaymentType.IcCard, rows[0].paymentType)
        assertEquals("Coffee with Ken", rows[1].title)
    }

    @Test
    fun `a transaction whose category is gone still shows without one`() = runTest {
        val vm = viewModel(listJson(expenseJson(1, categoryId = 99, paymentMethodId = 99, counterparty = "Lawson")))

        val row = vm.loaded().groups.single().rows.single()

        assertNull(row.category)
        assertNull(row.paymentType)
    }

    @Test
    fun `search matches counterparty memo and category name ignoring case`() = runTest {
        val vm = viewModel(threeExpenses)
        vm.loaded()

        vm.search.setTextAndPlaceCursorAtEnd("lawson")
        vm.onSearchChanged()
        assertEquals(listOf("1"), vm.state.value.groups.flatMap { it.rows }.map { it.id })

        vm.search.setTextAndPlaceCursorAtEnd("COFFEE")
        vm.onSearchChanged()
        assertEquals(listOf("2"), vm.state.value.groups.flatMap { it.rows }.map { it.id })

        vm.search.setTextAndPlaceCursorAtEnd("groceries")
        vm.onSearchChanged()
        val state = vm.state.value
        assertEquals(listOf("3"), state.groups.flatMap { it.rows }.map { it.id })
        assertEquals(1, state.shownCount)
        assertEquals(1320L, state.shownExpenseYen)
    }

    @Test
    fun `a search with no matches keeps hasTransactions true`() = runTest {
        val vm = viewModel(threeExpenses)
        vm.loaded()

        vm.search.setTextAndPlaceCursorAtEnd("nothing like this")
        vm.onSearchChanged()

        val state = vm.state.value
        assertTrue(state.groups.isEmpty())
        assertEquals(0, state.shownCount)
        assertTrue(state.hasTransactions)
    }

    @Test
    fun `no transactions at all is the empty state with no error`() = runTest {
        val vm = viewModel(listJson())

        val state = vm.loaded()

        assertFalse(state.hasTransactions)
        assertTrue(state.groups.isEmpty())
        assertNull(state.error)
    }

    @Test
    fun `a failed load shows an error and retry recovers`() = runTest {
        val fixture = Fixture { "{}" to HttpStatusCode.Forbidden }
        val vm = viewModel(fixture)

        val failed = vm.loaded()
        assertEquals(Res.string.err_generic, failed.error)
        assertFalse(failed.hasTransactions)

        fixture.transactions = { threeExpenses to HttpStatusCode.OK }
        vm.retry()

        val recovered = vm.state.awaitState { it.hasTransactions && !it.loading }
        assertNull(recovered.error)
        assertEquals(3, recovered.shownCount)
    }

    @Test
    fun `pull to refresh reloads from the network`() = runTest {
        val recorded = RecordedRequests()
        val fixture = Fixture { listJson(expenseJson(1, counterparty = "Lawson")) to HttpStatusCode.OK }
        val vm = viewModel(fixture, recorded)
        vm.loaded()

        fixture.transactions = { threeExpenses to HttpStatusCode.OK }
        vm.refresh()

        val state = vm.state.awaitState { !it.refreshing && it.shownCount == 3 }
        assertFalse(state.loading)
        assertEquals(2, recorded.all.count { it.url.encodedPath == "/api/expenses" })
    }

    private fun TransactionListViewModel.shownIds() = state.value.groups.flatMap { it.rows }.map { it.id }

    @Test
    fun `filtering by category narrows the list and the totals`() = runTest {
        val vm = viewModel(threeExpenses)
        vm.loaded()

        vm.toggleCategory("1")

        assertEquals(listOf("2", "1"), vm.shownIds())
        assertEquals(1340L, vm.state.value.shownExpenseYen)
        assertEquals(1, vm.state.value.filter.activeCount)

        vm.toggleCategory("1")
        assertEquals(3, vm.state.value.shownCount)
    }

    @Test
    fun `filtering by payment method combines with search`() = runTest {
        val vm = viewModel(threeExpenses)
        vm.loaded()

        vm.togglePaymentMethod("1")
        assertEquals(listOf("2", "1"), vm.shownIds())

        vm.search.setTextAndPlaceCursorAtEnd("lawson")
        vm.onSearchChanged()
        assertEquals(listOf("1"), vm.shownIds())
    }

    @Test
    fun `typed amounts filter by range`() = runTest {
        val vm = viewModel(threeExpenses)
        vm.loaded()

        vm.minAmount.setTextAndPlaceCursorAtEnd("500")
        vm.maxAmount.setTextAndPlaceCursorAtEnd("1000")
        vm.onAmountsChanged()

        assertEquals(listOf("1"), vm.shownIds())
        assertEquals(500L, vm.state.value.filter.minYen)

        vm.clearAmounts()
        assertEquals(3, vm.state.value.shownCount)
        assertEquals("", vm.minAmount.text.toString())
    }

    @Test
    fun `this month leaves out older transactions`() = runTest {
        val vm = viewModel(listJson(
            expenseJson(2, occurredOn = "2026-09-01"),
            expenseJson(1, occurredOn = "2026-08-31")
        ))
        vm.loaded()

        vm.selectRange(DateRange.ThisMonth)

        assertEquals(listOf("2"), vm.shownIds())
    }

    @Test
    fun `custom asks for dates before it changes anything`() = runTest {
        val vm = viewModel(threeExpenses)
        vm.loaded()

        vm.selectRange(DateRange.Custom)
        assertTrue(vm.state.value.rangePickerOpen)
        assertEquals(DateRange.AllTime, vm.state.value.filter.range)

        vm.dismissRangePicker()
        assertFalse(vm.state.value.rangePickerOpen)
        assertEquals(3, vm.state.value.shownCount)
    }

    @Test
    fun `a custom range picked backwards is put in order`() = runTest {
        val vm = viewModel(threeExpenses)
        vm.loaded()

        vm.selectRange(DateRange.Custom)
        vm.setCustomRange(LocalDate(2026, 9, 29), LocalDate(2026, 9, 27))

        val filter = vm.state.value.filter
        assertEquals(DateRange.Custom, filter.range)
        assertEquals(LocalDate(2026, 9, 27), filter.customStart)
        assertEquals(LocalDate(2026, 9, 29), filter.customEnd)
        assertEquals(listOf("1"), vm.shownIds())
        assertFalse(vm.state.value.rangePickerOpen)
    }

    @Test
    fun `reset clears every filter and the amount boxes`() = runTest {
        val vm = viewModel(threeExpenses)
        vm.loaded()
        vm.toggleCategory("2")
        vm.togglePaymentMethod("2")
        vm.selectRange(DateRange.ThisMonth)
        vm.minAmount.setTextAndPlaceCursorAtEnd("100")
        vm.onAmountsChanged()

        vm.resetFilters()

        assertEquals(TransactionFilter(), vm.state.value.filter)
        assertEquals("", vm.minAmount.text.toString())
        assertEquals(3, vm.state.value.shownCount)
    }

    @Test
    fun `filters that match nothing keep hasTransactions true`() = runTest {
        val vm = viewModel(threeExpenses)
        vm.loaded()

        vm.minAmount.setTextAndPlaceCursorAtEnd("99999")
        vm.onAmountsChanged()

        assertTrue(vm.state.value.groups.isEmpty())
        assertTrue(vm.state.value.hasTransactions)
        assertTrue(vm.state.value.filter.isActive)
    }

    @Test
    fun `the sheet lists the categories and payment methods`() = runTest {
        val vm = viewModel(threeExpenses)

        val state = vm.loaded()

        assertEquals(listOf("Food", "Groceries"), state.categories.map { it.name })
        assertEquals(listOf("Cash", "Suica"), state.paymentMethods.map { it.name })
    }

    private val mixed = listJson(
        expenseJson(4, amount = "\"18000.00\"", categoryId = 3, paymentMethodId = 1, occurredOn = "2026-09-30", counterparty = "Coconala", type = "income"),
        expenseJson(3, amount = "\"1320.00\"", categoryId = 2, paymentMethodId = 2, occurredOn = "2026-09-30"),
        expenseJson(1, amount = "\"860.00\"", categoryId = 1, paymentMethodId = 1, occurredOn = "2026-09-28")
    )

    private fun mixedViewModel(): TransactionListViewModel {
        val api = testApi { request ->
            val path = request.url.encodedPath
            when {
                "payment-methods" in path -> json(methods)
                "categories" in path -> json(listJson(categoryJson(1, "Food"), categoryJson(2, "Groceries"), categoryJson(3, "Side job", type = "income")))
                else -> json(mixed)
            }
        }
        return TransactionListViewModel(TransactionRepository(api), CategoryRepository(api), PaymentMethodRepository(api)) { today }
    }

    @Test
    fun `income and spending are totalled apart by day and overall`() = runTest {
        val state = mixedViewModel().loaded()

        assertEquals(listOf(18_000L, 0L), state.groups.map { it.incomeYen })
        assertEquals(listOf(1_320L, 860L), state.groups.map { it.expenseYen })
        assertEquals(18_000L, state.shownIncomeYen)
        assertEquals(2_180L, state.shownExpenseYen)
        assertEquals(listOf(true, false, false), state.groups.flatMap { it.rows }.map { it.isIncome })
    }

    @Test
    fun `the type switch narrows the list and the sheet's categories`() = runTest {
        val vm = mixedViewModel()
        vm.loaded()

        vm.selectType(TransactionType.Income)
        assertEquals(listOf("4"), vm.shownIds())
        assertEquals(listOf("3"), vm.state.value.categories.map { it.id })
        assertEquals(0, vm.state.value.filter.activeCount)

        vm.selectType(TransactionType.Expense)
        assertEquals(listOf("3", "1"), vm.shownIds())
        assertEquals(0L, vm.state.value.shownIncomeYen)

        vm.selectType(null)
        assertEquals(listOf("1", "2", "3"), vm.state.value.categories.map { it.id })
    }

    @Test
    fun `switching type drops category picks of the other type and reset keeps the type`() = runTest {
        val vm = mixedViewModel()
        vm.loaded()
        vm.toggleCategory("1")

        vm.selectType(TransactionType.Income)
        assertTrue(vm.state.value.filter.categoryIds.isEmpty())

        vm.togglePaymentMethod("1")
        vm.resetFilters()
        assertEquals(TransactionType.Income, vm.state.value.filter.type)
        assertEquals(0, vm.state.value.filter.activeCount)
    }
}
