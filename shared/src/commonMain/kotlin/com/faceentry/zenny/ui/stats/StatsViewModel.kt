package com.faceentry.zenny.ui.stats

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceentry.zenny.data.remote.errorOrNull
import com.faceentry.zenny.data.remote.toMessage
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.TransactionRepository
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
data class StatsUiState(
    /** First day of the month shown. */
    val month: LocalDate,
    val stats: MonthStats? = null,
    /** The last [TREND_MONTHS] months, ending with the current one. */
    val trend: List<MonthTotal> = emptyList(),
    /** Months go back to the first with spending (or the start of the trend chart) and up to the current one. */
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    /** False when nothing has been logged at all. */
    val hasTransactions: Boolean = false,
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val error: StringResource? = null
)

/** How many months the trend chart covers. */
const val TREND_MONTHS = 6

class StatsViewModel(
    private val transactions: TransactionRepository,
    private val categories: CategoryRepository,
    /** Read on every rebuild: Stats outlives tab switches, and may outlive the month. */
    private val today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
) : ViewModel() {
    private val _state = MutableStateFlow(StatsUiState(month = today().monthStart()))
    val state: StateFlow<StatsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            merge(transactions.transactions, categories.categories).collect { _state.update { it.rebuilt() } }
        }
        load(force = false)
    }

    fun retry() = load(force = true)

    fun refresh() = load(force = true, pulled = true)

    fun showPreviousMonth() = _state.update { if (it.canGoBack) it.copy(month = previousMonth(it.month)).rebuilt() else it }

    fun showNextMonth() = _state.update { if (it.canGoForward) it.copy(month = nextMonth(it.month)).rebuilt() else it }

    /** A tap on a bar in the trend chart. */
    fun showMonth(month: LocalDate) = _state.update { it.copy(month = month.monthStart()).rebuilt() }

    private fun load(force: Boolean, pulled: Boolean = false) {
        val current = _state.value
        if (current.loading || current.refreshing) return

        _state.update { it.copy(loading = transactions.transactions.value.isEmpty() && !pulled, refreshing = pulled, error = null) }
        viewModelScope.launch {
            val error = listOf(
                async { transactions.refresh(force) },
                async { categories.refresh(force) }
            ).awaitAll().firstNotNullOfOrNull { it.errorOrNull() }
            _state.update { it.rebuilt().copy(loading = false, refreshing = false, error = error?.toMessage()) }
        }
    }

    private fun StatsUiState.rebuilt(): StatsUiState {
        val all = transactions.transactions.value
        // Stats shows spending; income doesn't count towards any of it.
        val spending = all.filterNot { it.isIncome }
        val day = today()
        val currentMonth = day.monthStart()
        val trend = monthTotals(spending, currentMonth, TREND_MONTHS)
        // Every bar in the chart can be picked, even the empty months before the first expense.
        val firstMonth = minOf(spending.minOfOrNull { it.occurredOn }?.monthStart() ?: currentMonth, trend.first().month)
        // A month left over from before a list was emptied, say, is pulled back into range.
        val shown = month.coerceIn(firstMonth, currentMonth)

        return copy(
            month = shown,
            stats = monthStats(spending, categories.categories.value, shown, day),
            trend = trend,
            canGoBack = shown > firstMonth,
            canGoForward = shown < currentMonth,
            hasTransactions = all.isNotEmpty()
        )
    }
}
