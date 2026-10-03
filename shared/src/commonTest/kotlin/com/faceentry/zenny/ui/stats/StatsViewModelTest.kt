package com.faceentry.zenny.ui.stats

import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.TransactionRepository
import com.faceentry.zenny.testing.MainDispatcherTest
import com.faceentry.zenny.testing.awaitState
import com.faceentry.zenny.testing.categoryJson
import com.faceentry.zenny.testing.expenseJson
import com.faceentry.zenny.testing.json
import com.faceentry.zenny.testing.listJson
import com.faceentry.zenny.testing.testApi
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.err_generic
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StatsViewModelTest : MainDispatcherTest() {
    private val today = LocalDate(2026, 9, 8)

    private fun viewModel(expensesJson: String, status: HttpStatusCode = HttpStatusCode.OK): StatsViewModel {
        val api = testApi { request ->
            if ("categories" in request.url.encodedPath) json(listJson(categoryJson(1, "Food"), categoryJson(2, "Groceries")))
            else json(expensesJson, status)
        }
        return StatsViewModel(TransactionRepository(api), CategoryRepository(api)) { today }
    }

    private val history = listJson(
        expenseJson(1, amount = "\"1000.00\"", categoryId = 1, occurredOn = "2026-09-02"),
        expenseJson(2, amount = "\"3000.00\"", categoryId = 2, occurredOn = "2026-09-05"),
        expenseJson(3, amount = "\"2000.00\"", categoryId = 1, occurredOn = "2026-07-10"),
        expenseJson(4, amount = "\"500.00\"", categoryId = 1, occurredOn = "2025-12-24")
    )

    private suspend fun StatsViewModel.loaded() = state.awaitState { !it.loading && it.stats != null }

    @Test
    fun `opens on the current month with a six month trend`() = runTest {
        val state = viewModel(history).loaded()

        assertEquals(LocalDate(2026, 9, 1), state.month)
        assertEquals(4000L, state.stats?.totalYen)
        assertEquals("Groceries", state.stats?.shares?.first()?.category?.name)
        assertEquals(
            listOf(0L, 0L, 0L, 2000L, 0L, 4000L),
            state.trend.map { it.totalYen }
        )
        assertEquals(LocalDate(2026, 4, 1), state.trend.first().month)
        assertTrue(state.canGoBack)
        assertFalse(state.canGoForward)
    }

    @Test
    fun `stepping back and forward changes the month shown`() = runTest {
        val vm = viewModel(history)
        vm.loaded()

        vm.showPreviousMonth()
        vm.showPreviousMonth()
        assertEquals(LocalDate(2026, 7, 1), vm.state.value.month)
        assertEquals(2000L, vm.state.value.stats?.totalYen)
        assertTrue(vm.state.value.canGoForward)

        vm.showNextMonth()
        assertEquals(LocalDate(2026, 8, 1), vm.state.value.month)
        assertEquals(0L, vm.state.value.stats?.totalYen)
    }

    @Test
    fun `cannot go past the current month or before the first transaction`() = runTest {
        val vm = viewModel(history)
        vm.loaded()

        vm.showNextMonth()
        assertEquals(LocalDate(2026, 9, 1), vm.state.value.month)

        repeat(20) { vm.showPreviousMonth() }
        assertEquals(LocalDate(2025, 12, 1), vm.state.value.month)
        assertFalse(vm.state.value.canGoBack)
    }

    @Test
    fun `with little history the trend months can still be stepped through`() = runTest {
        val vm = viewModel(listJson(expenseJson(1, occurredOn = "2026-09-01")))
        vm.loaded()

        repeat(20) { vm.showPreviousMonth() }

        assertEquals(LocalDate(2026, 4, 1), vm.state.value.month)
    }

    @Test
    fun `picking a trend bar shows that month`() = runTest {
        val vm = viewModel(history)
        vm.loaded()

        vm.showMonth(LocalDate(2026, 7, 20))

        assertEquals(LocalDate(2026, 7, 1), vm.state.value.month)
        assertEquals(2000L, vm.state.value.stats?.totalYen)
    }

    @Test
    fun `a failed load with nothing cached shows an error`() = runTest {
        val state = viewModel("{}", HttpStatusCode.Forbidden).loaded()

        assertFalse(state.hasTransactions)
        assertEquals(Res.string.err_generic, state.error)
    }

    @Test
    fun `income is left out of the month and the trend`() = runTest {
        val state = viewModel(
            listJson(
                expenseJson(1, amount = "\"1000.00\"", occurredOn = "2026-09-02"),
                expenseJson(2, amount = "\"280000.00\"", occurredOn = "2026-09-01", type = "income"),
                expenseJson(3, amount = "\"280000.00\"", occurredOn = "2026-08-01", type = "income")
            )
        ).loaded()

        assertEquals(1_000L, state.stats?.totalYen)
        assertEquals(1, state.stats?.entries)
        assertEquals(listOf(0L, 0L, 0L, 0L, 0L, 1_000L), state.trend.map { it.totalYen })
    }
}
