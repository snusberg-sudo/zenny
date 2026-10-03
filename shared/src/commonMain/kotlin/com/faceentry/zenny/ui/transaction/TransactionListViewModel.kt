package com.faceentry.zenny.ui.transaction

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.Transaction
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.data.domain.PaymentMethod
import com.faceentry.zenny.data.domain.PaymentType
import com.faceentry.zenny.data.remote.errorOrNull
import com.faceentry.zenny.data.remote.toMessage
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.TransactionRepository
import com.faceentry.zenny.data.repository.PaymentMethodRepository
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

/** One transaction as the list shows it. [category] and [paymentType] are null if they've since been removed. */
@Immutable
data class TransactionRow(
    val id: String,
    val isIncome: Boolean,
    val amountYen: Long,
    /** The counterparty, else the memo; the screen falls back to the category name. */
    val title: String?,
    val category: Category?,
    val paymentType: PaymentType?
)

@Immutable
data class TransactionDayGroup(
    val date: LocalDate,
    val incomeYen: Long,
    val expenseYen: Long,
    val rows: List<TransactionRow>
)

@Immutable
data class TransactionListUiState(
    val groups: List<TransactionDayGroup> = emptyList(),
    /** Count and totals of what is shown, so they follow the type, search and filters. */
    val shownCount: Int = 0,
    val shownIncomeYen: Long = 0,
    val shownExpenseYen: Long = 0,
    /** False when nothing has been logged at all, as opposed to nothing matching the search or filters. */
    val hasTransactions: Boolean = false,
    val filter: TransactionFilter = TransactionFilter(),
    /** For the filter sheet's chips: the selected type's categories, or every one (expenses first) under All. */
    val categories: List<Category> = emptyList(),
    val paymentMethods: List<PaymentMethod> = emptyList(),
    val filterSheetOpen: Boolean = false,
    val rangePickerOpen: Boolean = false,
    val loading: Boolean = false,
    /** A pull-to-refresh is in flight. */
    val refreshing: Boolean = false,
    val error: StringResource? = null
)

class TransactionListViewModel(
    private val transactions: TransactionRepository,
    private val categories: CategoryRepository,
    private val paymentMethods: PaymentMethodRepository,
    private val today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
) : ViewModel() {
    val search = TextFieldState()
    /** The filter sheet's amount boxes; digits only. Read into [TransactionFilter] by [onAmountsChanged]. */
    val minAmount = TextFieldState()
    val maxAmount = TextFieldState()

    private val _state = MutableStateFlow(TransactionListUiState())
    val state: StateFlow<TransactionListUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            merge(transactions.transactions, categories.categories, paymentMethods.paymentMethods)
                .collect { _state.update { it.rebuilt() } }
        }
        load(force = false)
    }

    fun retry() = load(force = true)

    fun refresh() = load(force = true, pulled = true)

    /** The route calls this as [search] changes. */
    fun onSearchChanged() = _state.update { it.rebuilt() }

    /** Category picks of the other type would match nothing, so they go. */
    fun selectType(type: TransactionType?) = updateFilter { filter ->
        val keep = this.categories.categories.value.filter { type == null || it.type == type }.map { it.id }.toSet()
        filter.copy(type = type, categoryIds = filter.categoryIds intersect keep)
    }

    fun openFilters() = _state.update { it.copy(filterSheetOpen = true) }

    fun closeFilters() = _state.update { it.copy(filterSheetOpen = false) }

    fun toggleCategory(id: String) = updateFilter { it.copy(categoryIds = it.categoryIds.toggled(id)) }

    fun togglePaymentMethod(id: String) = updateFilter { it.copy(paymentMethodIds = it.paymentMethodIds.toggled(id)) }

    /** Custom asks for the dates first; the range only changes once they're picked. */
    fun selectRange(range: DateRange) {
        if (range == DateRange.Custom) _state.update { it.copy(rangePickerOpen = true) }
        else updateFilter { it.copy(range = range, customStart = null, customEnd = null) }
    }

    fun setCustomRange(start: LocalDate, end: LocalDate) {
        _state.update { it.copy(rangePickerOpen = false) }
        updateFilter { it.copy(range = DateRange.Custom, customStart = minOf(start, end), customEnd = maxOf(start, end)) }
    }

    fun dismissRangePicker() = _state.update { it.copy(rangePickerOpen = false) }

    /** The route calls this as [minAmount] or [maxAmount] changes. */
    fun onAmountsChanged() = updateFilter {
        it.copy(minYen = minAmount.text.toString().toYenBound(), maxYen = maxAmount.text.toString().toYenBound())
    }

    fun clearDateRange() = selectRange(DateRange.AllTime)

    fun clearAmounts() {
        minAmount.clearText()
        maxAmount.clearText()
        onAmountsChanged()
    }

    fun resetFilters() {
        minAmount.clearText()
        maxAmount.clearText()
        // The type has its own switch above the list; Reset in the sheet leaves it.
        updateFilter { TransactionFilter(type = it.type) }
    }

    private fun updateFilter(change: (TransactionFilter) -> TransactionFilter) =
        _state.update { it.copy(filter = change(it.filter)).rebuilt() }

    private fun Set<String>.toggled(id: String): Set<String> = if (id in this) this - id else this + id

    private fun load(force: Boolean, pulled: Boolean = false) {
        val current = _state.value
        if (current.loading || current.refreshing) return

        _state.update { it.copy(loading = transactions.transactions.value.isEmpty() && !pulled, refreshing = pulled, error = null) }
        viewModelScope.launch {
            // Rows need the category and payment method behind them, so all three load together.
            val error = listOf(
                async { transactions.refresh(force) },
                async { categories.refresh(force) },
                async { paymentMethods.refresh(force) }
            ).awaitAll().firstNotNullOfOrNull { it.errorOrNull() }
            // Rebuild here too: the collector may not have seen the new lists yet, and the loading
            // flag must not turn off first, or the screen flashes the empty state.
            _state.update { it.rebuilt().copy(loading = false, refreshing = false, error = error?.toMessage()) }
        }
    }

    private fun TransactionListUiState.rebuilt(): TransactionListUiState {
        val all = transactions.transactions.value
        // The state has `categories` and `paymentMethods` too; these are the repositories.
        val categoryList = this@TransactionListViewModel.categories.categories.value
        val methodList = this@TransactionListViewModel.paymentMethods.paymentMethods.value
        val day = today()
        val groups = groupByDay(
            transactions = all.filter { filter.matches(it, day) },
            categories = categoryList,
            paymentMethods = methodList,
            query = search.text.toString()
        )
        return copy(
            groups = groups,
            shownCount = groups.sumOf { it.rows.size },
            shownIncomeYen = groups.sumOf { it.incomeYen },
            shownExpenseYen = groups.sumOf { it.expenseYen },
            hasTransactions = all.isNotEmpty(),
            categories = categoryList
                .filter { filter.type == null || it.type == filter.type }
                .sortedBy { it.type.ordinal },
            paymentMethods = methodList
        )
    }
}

/**
 * Groups [transactions] (already newest first) by day, keeping those whose counterparty, memo or category
 * name contains [query], ignoring case.
 */
internal fun groupByDay(
    transactions: List<Transaction>,
    categories: List<Category>,
    paymentMethods: List<PaymentMethod>,
    query: String
): List<TransactionDayGroup> {
    val categoriesById = categories.associateBy { it.id }
    val paymentTypesById = paymentMethods.associate { it.id to it.type }
    val needle = query.trim()

    return transactions
        .mapNotNull { transaction ->
            val category = categoriesById[transaction.categoryId]
            val matches = needle.isEmpty() ||
                listOfNotNull(transaction.counterparty, transaction.memo, category?.name).any { it.contains(needle, ignoreCase = true) }
            if (!matches) return@mapNotNull null

            transaction.occurredOn to TransactionRow(
                id = transaction.id,
                isIncome = transaction.isIncome,
                amountYen = transaction.amountYen,
                title = transaction.counterparty ?: transaction.memo,
                category = category,
                paymentType = paymentTypesById[transaction.paymentMethodId]
            )
        }
        .groupBy({ it.first }, { it.second })
        .map { (date, rows) ->
            val (income, spent) = rows.partition { it.isIncome }
            TransactionDayGroup(date, income.sumOf { it.amountYen }, spent.sumOf { it.amountYen }, rows)
        }
}
