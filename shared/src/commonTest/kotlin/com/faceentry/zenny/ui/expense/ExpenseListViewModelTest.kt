package com.faceentry.zenny.ui.expense

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.faceentry.zenny.data.domain.PaymentType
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

class ExpenseListViewModelTest : MainDispatcherTest() {
    private val today = LocalDate(2026, 9, 30)
    private val categories = listJson(categoryJson(1, "Food"), categoryJson(2, "Groceries"))
    private val methods = listJson(paymentMethodJson(1, "Cash", "cash"), paymentMethodJson(2, "Suica", "ic_card"))
    private val threeExpenses = listJson(
        expenseJson(3, amount = "\"1320.00\"", categoryId = 2, paymentMethodId = 2, spentOn = "2026-09-30", merchant = "Gyomu Super"),
        expenseJson(2, amount = "\"480.00\"", categoryId = 1, paymentMethodId = 1, spentOn = "2026-09-30", memo = "Coffee with Ken"),
        expenseJson(1, amount = "\"860.00\"", categoryId = 1, paymentMethodId = 1, spentOn = "2026-09-28", merchant = "Lawson")
    )

    /** [expenses] answers `GET api/expenses`; it is read on each call, so a test can change it between loads. */
    private class Fixture(var expenses: () -> Pair<String, HttpStatusCode>)

    private fun viewModel(
        fixture: Fixture,
        recorded: RecordedRequests = RecordedRequests()
    ): ExpenseListViewModel {
        val api = testApi(recorded = recorded) { request ->
            val path = request.url.encodedPath
            when {
                "payment-methods" in path -> json(methods)
                "categories" in path -> json(categories)
                else -> fixture.expenses().let { (body, status) -> json(body, status) }
            }
        }
        return ExpenseListViewModel(ExpenseRepository(api), CategoryRepository(api), PaymentMethodRepository(api)) { today }
    }

    private fun viewModel(expensesJson: String) = viewModel(Fixture { expensesJson to HttpStatusCode.OK })

    private suspend fun ExpenseListViewModel.loaded() = state.awaitState { !it.loading && !it.refreshing }

    @Test
    fun `groups by day newest first with day totals`() = runTest {
        val vm = viewModel(threeExpenses)

        val state = vm.loaded()

        assertEquals(listOf(LocalDate(2026, 9, 30), LocalDate(2026, 9, 28)), state.groups.map { it.date })
        assertEquals(listOf(1800L, 860L), state.groups.map { it.totalYen })
        assertEquals(listOf("3", "2"), state.groups.first().rows.map { it.id })
        assertEquals(3, state.shownCount)
        assertEquals(2660L, state.shownTotalYen)
        assertTrue(state.hasExpenses)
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
    fun `an expense whose category is gone still shows without one`() = runTest {
        val vm = viewModel(listJson(expenseJson(1, categoryId = 99, paymentMethodId = 99, merchant = "Lawson")))

        val row = vm.loaded().groups.single().rows.single()

        assertNull(row.category)
        assertNull(row.paymentType)
    }

    @Test
    fun `search matches merchant memo and category name ignoring case`() = runTest {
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
        assertEquals(1320L, state.shownTotalYen)
    }

    @Test
    fun `a search with no matches keeps hasExpenses true`() = runTest {
        val vm = viewModel(threeExpenses)
        vm.loaded()

        vm.search.setTextAndPlaceCursorAtEnd("nothing like this")
        vm.onSearchChanged()

        val state = vm.state.value
        assertTrue(state.groups.isEmpty())
        assertEquals(0, state.shownCount)
        assertTrue(state.hasExpenses)
    }

    @Test
    fun `no expenses at all is the empty state with no error`() = runTest {
        val vm = viewModel(listJson())

        val state = vm.loaded()

        assertFalse(state.hasExpenses)
        assertTrue(state.groups.isEmpty())
        assertNull(state.error)
    }

    @Test
    fun `a failed load shows an error and retry recovers`() = runTest {
        val fixture = Fixture { "{}" to HttpStatusCode.Forbidden }
        val vm = viewModel(fixture)

        val failed = vm.loaded()
        assertEquals(Res.string.err_generic, failed.error)
        assertFalse(failed.hasExpenses)

        fixture.expenses = { threeExpenses to HttpStatusCode.OK }
        vm.retry()

        val recovered = vm.state.awaitState { it.hasExpenses && !it.loading }
        assertNull(recovered.error)
        assertEquals(3, recovered.shownCount)
    }

    @Test
    fun `pull to refresh reloads from the network`() = runTest {
        val recorded = RecordedRequests()
        val fixture = Fixture { listJson(expenseJson(1, merchant = "Lawson")) to HttpStatusCode.OK }
        val vm = viewModel(fixture, recorded)
        vm.loaded()

        fixture.expenses = { threeExpenses to HttpStatusCode.OK }
        vm.refresh()

        val state = vm.state.awaitState { !it.refreshing && it.shownCount == 3 }
        assertFalse(state.loading)
        assertEquals(2, recorded.all.count { it.url.encodedPath == "/api/expenses" })
    }

    private fun ExpenseListViewModel.shownIds() = state.value.groups.flatMap { it.rows }.map { it.id }

    @Test
    fun `filtering by category narrows the list and the totals`() = runTest {
        val vm = viewModel(threeExpenses)
        vm.loaded()

        vm.toggleCategory("1")

        assertEquals(listOf("2", "1"), vm.shownIds())
        assertEquals(1340L, vm.state.value.shownTotalYen)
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
    fun `this month leaves out older expenses`() = runTest {
        val vm = viewModel(listJson(
            expenseJson(2, spentOn = "2026-09-01"),
            expenseJson(1, spentOn = "2026-08-31")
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

        assertEquals(ExpenseFilter(), vm.state.value.filter)
        assertEquals("", vm.minAmount.text.toString())
        assertEquals(3, vm.state.value.shownCount)
    }

    @Test
    fun `filters that match nothing keep hasExpenses true`() = runTest {
        val vm = viewModel(threeExpenses)
        vm.loaded()

        vm.minAmount.setTextAndPlaceCursorAtEnd("99999")
        vm.onAmountsChanged()

        assertTrue(vm.state.value.groups.isEmpty())
        assertTrue(vm.state.value.hasExpenses)
        assertTrue(vm.state.value.filter.isActive)
    }

    @Test
    fun `the sheet lists the categories and payment methods`() = runTest {
        val vm = viewModel(threeExpenses)

        val state = vm.loaded()

        assertEquals(listOf("Food", "Groceries"), state.categories.map { it.name })
        assertEquals(listOf("Cash", "Suica"), state.paymentMethods.map { it.name })
    }
}
