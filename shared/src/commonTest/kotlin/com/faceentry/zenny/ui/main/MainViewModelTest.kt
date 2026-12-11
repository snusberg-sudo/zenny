package com.faceentry.zenny.ui.main

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.faceentry.zenny.data.domain.HomeConfig
import com.faceentry.zenny.data.domain.HomeSection
import com.faceentry.zenny.data.local.InMemoryPreferencesStore
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import com.faceentry.zenny.data.repository.RecurringRepository
import com.faceentry.zenny.data.repository.SettingsRepository
import com.faceentry.zenny.data.repository.TransactionRepository
import com.faceentry.zenny.testing.MainDispatcherTest
import com.faceentry.zenny.testing.awaitState
import com.faceentry.zenny.testing.categoryJson
import com.faceentry.zenny.testing.expenseJson
import com.faceentry.zenny.testing.json
import com.faceentry.zenny.testing.listJson
import com.faceentry.zenny.testing.paymentMethodJson
import com.faceentry.zenny.testing.recurringJson
import com.faceentry.zenny.testing.testApi
import com.faceentry.zenny.ui.components.MainTab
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

class MainViewModelTest : MainDispatcherTest() {
    private var today = Today
    private val settings = SettingsRepository(InMemoryPreferencesStore())

    private val entries = listJson(
        expenseJson(4, amount = "\"800.00\"", categoryId = 2, occurredOn = "2026-12-07"),
        expenseJson(3, amount = "\"1200.00\"", categoryId = 1, occurredOn = "2026-12-02"),
        expenseJson(2, amount = "\"500.00\"", categoryId = 1, occurredOn = "2026-11-20"),
        expenseJson(1, amount = "\"300.00\"", categoryId = 1, occurredOn = "2026-10-05")
    )

    private fun viewModel(
        expenses: String = entries,
        status: HttpStatusCode = HttpStatusCode.OK,
        recurring: String = listJson(),
        recurringStatus: HttpStatusCode = HttpStatusCode.OK
    ): MainViewModel {
        val api = testApi { request ->
            val path = request.url.encodedPath
            when {
                "payment-methods" in path -> json(listJson(paymentMethodJson(1, "Suica", "ic_card")))
                "categories" in path -> json(listJson(categoryJson(1, "Food"), categoryJson(2, "Coffee")))
                "recurring" in path -> json(recurring, recurringStatus)
                else -> json(expenses, status)
            }
        }
        val transactions = TransactionRepository(api)
        val payments = PaymentMethodRepository(api)
        return MainViewModel(
            transactions, CategoryRepository(api), payments, RecurringRepository(api, transactions, payments), settings
        ) { today }
    }

    private suspend fun MainViewModel.loaded() = state.awaitState { !it.loading }

    @Test
    fun `loads and shows this month`() = runTest {
        val state = viewModel().loaded()

        assertEquals(MainTab.Home, state.tab)
        assertEquals(dec(1), state.ledger.month)
        assertEquals(2_000, state.ledger.spentYen)
        assertEquals(listOf("Food", "Coffee"), state.ledger.byCategory.map { it.name })
        assertEquals(listOf(0L, 0L, 0L, 300L, 500L, 2_000L), state.trend.map { it.totalYen })
        assertTrue(state.hasEntries)
        assertNull(state.error)
    }

    @Test
    fun `turning animations off shows at once`() = runTest {
        val vm = viewModel()
        vm.loaded()

        vm.setAnimations(false)

        assertEquals(false, vm.state.awaitState { !it.animations }.animations)
    }

    @Test
    fun `a failed load shows an error`() = runTest {
        val state = viewModel("{}", HttpStatusCode.Forbidden).loaded()

        assertFalse(state.hasEntries)
        assertEquals(Res.string.err_generic, state.error)
    }

    @Test
    fun `a missing recurring route does not hide the month`() = runTest {
        val state = viewModel(recurring = "{}", recurringStatus = HttpStatusCode.NotFound).loaded()

        assertNull(state.error)
        assertEquals(2_000, state.ledger.spentYen)
    }

    @Test
    fun `months stop at the first entry and at today`() = runTest {
        val vm = viewModel()
        val now = vm.loaded()
        assertFalse(now.canGoForward)
        assertTrue(now.canGoBack)
        assertEquals(LocalDate(2026, 10, 1), now.firstMonth)

        vm.showMonth(nov(1))
        assertTrue(vm.state.value.canGoForward)
        vm.showMonth(LocalDate(2026, 10, 1))
        assertFalse(vm.state.value.canGoBack)
        assertEquals(300, vm.state.value.ledger.spentYen)

        vm.showMonth(LocalDate(2026, 9, 1))
        assertEquals(LocalDate(2026, 10, 1), vm.state.value.ledger.month)
        vm.showMonth(LocalDate(2027, 1, 1))
        assertEquals(LocalDate(2026, 10, 1), vm.state.value.ledger.month)

        val empty = viewModel(expenses = listJson()).loaded()
        assertEquals(dec(1), empty.firstMonth)
        assertFalse(empty.canGoBack)
        assertFalse(empty.canGoForward)
    }

    @Test
    fun `tapping a category opens activity filtered to it`() = runTest {
        val vm = viewModel()
        vm.loaded()

        vm.openActivity(ActivityFilter.OfCategory("2"))
        assertEquals(MainTab.Activity, vm.state.value.tab)
        assertEquals(listOf("4"), vm.state.value.days.flatMap { it.entries }.map { it.id })

        vm.showTab(MainTab.Home)
        vm.showTab(MainTab.Activity)
        assertEquals(ActivityFilter.All, vm.state.value.filter)
        assertEquals(listOf("4", "3"), vm.state.value.days.flatMap { it.entries }.map { it.id })
    }

    @Test
    fun `search looks through every month and bills still to come`() = runTest {
        val vm = viewModel(recurring = listJson(recurringJson(1, name = "Foodbox", nextDueOn = "2026-12-15"), recurringJson(2, name = "Gym", nextDueOn = "2026-12-20")))
        assertEquals(2, vm.loaded().soon.size)

        vm.search.setTextAndPlaceCursorAtEnd("food")
        vm.onSearchChanged()

        assertEquals(listOf("3", "2", "1"), vm.state.value.days.flatMap { it.entries }.map { it.id })
        assertTrue(vm.state.value.searching)
        assertTrue("Foodbox" in vm.state.value.soon.map { it.rule.name })

        vm.setFilter(ActivityFilter.Income)
        assertTrue(vm.state.value.soon.isEmpty())
    }

    @Test
    fun `a day opens in stats`() = runTest {
        val vm = viewModel()
        vm.loaded()

        vm.showDay(dec(2))

        val state = vm.state.value
        assertEquals(Triple(MainTab.Stats, StatsMode.Day, dec(2)), Triple(state.tab, state.statsMode, state.statsDay))
        vm.showMonth(nov(1))
        assertNull(vm.state.value.statsDay)
    }

    @Test
    fun `coming back after midnight on the last day moves to the new month`() = runTest {
        today = nov(30)
        val vm = viewModel()
        assertEquals(nov(1), vm.loaded().ledger.month)

        today = dec(1)
        vm.onResume()

        assertEquals(dec(1), vm.state.value.ledger.month)
        assertEquals(dec(1), vm.state.value.ledger.today)
    }

    @Test
    fun `a past month the user chose stays after midnight`() = runTest {
        today = nov(30)
        val vm = viewModel()
        vm.loaded()
        vm.showMonth(LocalDate(2026, 10, 1))

        today = dec(1)
        vm.onResume()

        assertEquals(LocalDate(2026, 10, 1), vm.state.value.ledger.month)
    }

    @Test
    fun `a new home layout shows at once`() = runTest {
        val vm = viewModel()
        vm.loaded()
        val config = HomeConfig(hidden = setOf(HomeSection.Latest), showLeft = false)

        settings.setHomeConfig(config)

        assertEquals(config, vm.state.awaitState { it.home == config }.home)
    }

    @Test
    fun `a new entry is shown where it lands`() = runTest {
        val vm = viewModel()
        vm.loaded()
        vm.showTab(MainTab.Settings)
        vm.showMonth(nov(1))
        vm.setFilter(ActivityFilter.Bills)

        vm.reveal(dec(8))

        val state = vm.state.value
        assertEquals(MainTab.Home, state.tab)
        assertEquals(dec(1), state.ledger.month)
        assertEquals(ActivityFilter.All, state.filter)
    }

    @Test
    fun `an older entry does not change the month`() = runTest {
        val vm = viewModel()
        vm.loaded()
        vm.showTab(MainTab.Activity)
        vm.search.setTextAndPlaceCursorAtEnd("soba")
        vm.onSearchChanged()

        vm.reveal(nov(3))

        assertEquals(MainTab.Activity, vm.state.value.tab)
        assertEquals(dec(1), vm.state.value.ledger.month)
        assertFalse(vm.state.value.searching)
    }
}
