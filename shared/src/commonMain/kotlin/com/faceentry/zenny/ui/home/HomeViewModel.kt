package com.faceentry.zenny.ui.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceentry.zenny.data.remote.errorOrNull
import com.faceentry.zenny.data.remote.toMessage
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.ExpenseRepository
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import com.faceentry.zenny.ui.expense.ExpenseRow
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

/** A row in "Recent": the list's row plus its date, which Home shows on the right. */
@Immutable
data class RecentExpense(val row: ExpenseRow, val spentOn: LocalDate)

@Immutable
data class HomeUiState(
    val today: LocalDate,
    val month: MonthSummary? = null,
    val recent: List<RecentExpense> = emptyList(),
    /** False when nothing has been logged at all: the screen shows its welcome instead. */
    val hasExpenses: Boolean = false,
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val error: StringResource? = null
)

class HomeViewModel(
    private val expenses: ExpenseRepository,
    private val categories: CategoryRepository,
    private val paymentMethods: PaymentMethodRepository,
    /** Read on every rebuild: Home outlives tab switches, and may well outlive midnight. */
    private val today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
) : ViewModel() {
    private val _state = MutableStateFlow(HomeUiState(today = today()))
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            merge(expenses.expenses, categories.categories, paymentMethods.paymentMethods)
                .collect { _state.update { it.rebuilt() } }
        }
        load(force = false)
    }

    fun retry() = load(force = true)

    fun refresh() = load(force = true, pulled = true)

    private fun load(force: Boolean, pulled: Boolean = false) {
        val current = _state.value
        if (current.loading || current.refreshing) return

        _state.update { it.copy(loading = expenses.expenses.value.isEmpty() && !pulled, refreshing = pulled, error = null) }
        viewModelScope.launch {
            val error = listOf(
                async { expenses.refresh(force) },
                async { categories.refresh(force) },
                async { paymentMethods.refresh(force) }
            ).awaitAll().firstNotNullOfOrNull { it.errorOrNull() }
            // Rebuild here too, so loading never turns off before the numbers are in.
            _state.update { it.rebuilt().copy(loading = false, refreshing = false, error = error?.toMessage()) }
        }
    }

    private fun HomeUiState.rebuilt(): HomeUiState {
        val all = expenses.expenses.value
        val categoryList = categories.categories.value
        val categoriesById = categoryList.associateBy { it.id }
        val paymentTypesById = paymentMethods.paymentMethods.value.associate { it.id to it.type }
        val day = today()

        return copy(
            today = day,
            month = summarizeMonth(all, categoryList, day),
            // The repository keeps the list newest first.
            recent = all.take(RECENT_COUNT).map { expense ->
                RecentExpense(
                    row = ExpenseRow(
                        id = expense.id,
                        amountYen = expense.amountYen,
                        title = expense.merchant ?: expense.memo,
                        category = categoriesById[expense.categoryId],
                        paymentType = paymentTypesById[expense.paymentMethodId]
                    ),
                    spentOn = expense.spentOn
                )
            },
            hasExpenses = all.isNotEmpty()
        )
    }

    private companion object {
        const val RECENT_COUNT = 5
    }
}
