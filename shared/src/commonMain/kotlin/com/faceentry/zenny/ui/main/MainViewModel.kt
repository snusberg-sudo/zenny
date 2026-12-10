package com.faceentry.zenny.ui.main

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceentry.zenny.data.domain.AppLanguage
import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.HomeConfig
import com.faceentry.zenny.data.domain.PaydayBudget
import com.faceentry.zenny.data.domain.PaymentMethod
import com.faceentry.zenny.data.domain.ZennyThemeMode
import com.faceentry.zenny.data.domain.paydayBudget
import com.faceentry.zenny.data.remote.errorOrNull
import com.faceentry.zenny.data.remote.toMessage
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import com.faceentry.zenny.data.repository.RecurringRepository
import com.faceentry.zenny.data.repository.SettingsRepository
import com.faceentry.zenny.data.repository.TransactionRepository
import com.faceentry.zenny.ui.components.MainTab
import com.faceentry.zenny.ui.stats.MonthTotal
import com.faceentry.zenny.ui.stats.monthStart
import com.faceentry.zenny.ui.stats.monthTotals
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.StringResource
import kotlin.time.Clock

@Immutable
data class MainUiState(
    val tab: MainTab = MainTab.Home,
    val ledger: MonthLedger,
    val categories: List<Category> = emptyList(),
    val payments: List<PaymentMethod> = emptyList(),
    /** Activity's list: [days], and above them the unpaid bills that match the filter and search. */
    val days: List<ActivityDay> = emptyList(),
    val soon: List<UpcomingBill> = emptyList(),
    val trend: List<MonthTotal> = emptyList(),
    val budget: PaydayBudget = PaydayBudget.NoSalary,
    val home: HomeConfig = HomeConfig(),
    /** What active bills come to in a month. */
    val billsPerMonth: Long = 0,
    /** `null` follows the phone. */
    val theme: ZennyThemeMode? = null,
    val email: String? = null,
    /** Animations in Settings; off moves nothing. */
    val animations: Boolean = true,
    val filter: ActivityFilter = ActivityFilter.All,
    val searching: Boolean = false,
    val statsMode: StatsMode = StatsMode.Category,
    val statsDay: LocalDate? = null,
    /** Earliest month with an entry (or this month when none exist yet); inclusive lower bound of month navigation. */
    val firstMonth: LocalDate = ledger.month,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    /** False when nothing has been logged at all. */
    val hasEntries: Boolean = false,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: StringResource? = null
)

/** Home, Activity and Stats: one month, seen three ways. */
class MainViewModel(
    private val transactions: TransactionRepository,
    private val categories: CategoryRepository,
    private val paymentMethods: PaymentMethodRepository,
    private val recurring: RecurringRepository,
    private val settings: SettingsRepository,
    /** Read again on every rebuild: the app may well be left open over midnight. */
    private val today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
) : ViewModel() {
    val search = TextFieldState()

    private val _state = MutableStateFlow(today().let { MainUiState(ledger = monthLedger(emptyList(), emptyList(), emptyList(), emptyList(), it, it)) })
    val state: StateFlow<MainUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            merge(
                transactions.transactions, categories.categories, paymentMethods.paymentMethods,
                recurring.recurring, settings.homeConfig, settings.themeMode, settings.accountEmail,
                settings.animations
            ).collect { rebuild() }
        }
        load(force = false)
    }

    fun showTab(tab: MainTab) {
        if (tab == MainTab.Activity) search.clearText()
        rebuild { it.copy(tab = tab, filter = if (tab == MainTab.Activity) ActivityFilter.All else it.filter) }
    }

    fun openActivity(filter: ActivityFilter) {
        search.clearText()
        rebuild { it.copy(tab = MainTab.Activity, filter = filter) }
    }

    fun showDay(day: LocalDate) = rebuild { it.copy(tab = MainTab.Stats, statsMode = StatsMode.Day, statsDay = day) }

    /** Ignored outside the months the arrows reach. */
    fun showMonth(month: LocalDate) = rebuild {
        val start = month.monthStart()
        if (start < firstMonth() || start > today().monthStart()) it
        else it.copy(ledger = it.ledger.copy(month = start), statsDay = null)
    }

    fun setTheme(mode: ZennyThemeMode?) = settings.setThemeMode(mode)

    fun setLanguage(language: AppLanguage) = settings.setLanguage(language)

    fun setAnimations(on: Boolean) = settings.setAnimations(on)

    fun setHome(config: HomeConfig) = settings.setHomeConfig(config)

    fun setStatsMode(mode: StatsMode) = rebuild { it.copy(statsMode = mode) }

    fun setFilter(filter: ActivityFilter) = rebuild { it.copy(filter = filter) }

    /** Makes sure something added on [day] will be seen: nothing filtered out, and this month if that is where it goes. */
    fun reveal(day: LocalDate) {
        search.clearText()
        rebuild {
            val here = today().monthStart()
            val month = if (day.monthStart() == here) here else it.ledger.month
            it.copy(
                tab = if (it.tab == MainTab.Settings) MainTab.Home else it.tab,
                ledger = it.ledger.copy(month = month),
                filter = ActivityFilter.All,
                statsDay = if (day.monthStart() == month) day else it.statsDay
            )
        }
    }

    fun onSearchChanged() = rebuild()

    fun onResume() = rebuild()

    fun refresh() = load(force = true, pulled = true)

    fun retry() = load(force = true)

    private var busy = false

    private fun load(force: Boolean, pulled: Boolean = false) {
        if (busy) return
        busy = true
        _state.update { it.copy(loading = !it.hasEntries && !pulled, refreshing = pulled, error = null) }
        viewModelScope.launch {
            // Its error is left out: a backend without the route yet must not hide the month.
            val rules = async { recurring.refresh(force) }
            val error = listOf(
                async { transactions.refresh(force) },
                async { categories.refresh(force) },
                async { paymentMethods.refresh(force) }
            ).awaitAll().firstNotNullOfOrNull { it.errorOrNull() }
            rules.await()
            busy = false
            // Rebuilt in the same step, so loading never ends before the numbers are in.
            rebuild { it.copy(loading = false, refreshing = false, error = error?.toMessage()) }
        }
    }

    private fun firstMonth(): LocalDate =
        (transactions.transactions.value.minOfOrNull { it.occurredOn } ?: today()).coerceAtMost(today()).monthStart()

    private fun rebuild(change: (MainUiState) -> MainUiState = { it }) = _state.update { old ->
        val wasCurrent = old.ledger.isCurrent
        val next = change(old)
        val day = today()
        // Whoever was looking at this month still is once it has become the next one.
        val month = if (wasCurrent && next.ledger.month == old.ledger.month) day.monthStart() else next.ledger.month

        val all = transactions.transactions.value
        val categoryList = categories.categories.value
        val paymentList = paymentMethods.paymentMethods.value
        val rules = recurring.recurring.value
        val query = search.text.toString()
        val ledger = monthLedger(all, categoryList, paymentList, rules, month, day)

        val first = firstMonth()
        val current = day.monthStart()
        next.copy(
            ledger = ledger,
            categories = categoryList,
            payments = paymentList,
            days = activityDays(all, categoryList, paymentList, month, next.filter, query),
            soon = activityBills(ledger.upcoming, categoryList, paymentList, next.filter, query),
            trend = monthTotals(all.filter { !it.isIncome }, day, TREND_MONTHS),
            budget = paydayBudget(all, rules, day),
            home = settings.homeConfig.value,
            billsPerMonth = rules.filter { it.isActive && !it.isIncome }.sumOf { it.monthlyYen },
            theme = settings.themeMode.value,
            email = settings.accountEmail.value,
            animations = settings.animations.value,
            searching = query.isNotBlank(),
            firstMonth = first,
            canGoBack = month > first,
            canGoForward = month < current,
            hasEntries = all.isNotEmpty()
        )
    }

    private companion object {
        const val TREND_MONTHS = 6
    }
}
