package com.faceentry.zenny.ui.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceentry.zenny.data.remote.errorOrNull
import com.faceentry.zenny.data.remote.toMessage
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.TransactionRepository
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import com.faceentry.zenny.data.repository.RecurringRepository
import com.faceentry.zenny.ui.transaction.TransactionRow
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
data class RecentTransaction(val row: TransactionRow, val occurredOn: LocalDate)

/** The Recurring row: how many are waiting to be logged, else the next one coming up. */
@Immutable
data class HomeRecurring(val dueCount: Int, val nextName: String?, val nextOn: LocalDate?)

@Immutable
data class HomeUiState(
    val today: LocalDate,
    val month: MonthSummary? = null,
    val recent: List<RecentTransaction> = emptyList(),
    /** False when nothing has been logged at all: the screen shows its welcome instead. */
    val hasTransactions: Boolean = false,
    /** `null` when nothing recurring is set up (or it couldn't be loaded): the row is left out. */
    val recurring: HomeRecurring? = null,
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val error: StringResource? = null
)

class HomeViewModel(
    private val transactions: TransactionRepository,
    private val categories: CategoryRepository,
    private val paymentMethods: PaymentMethodRepository,
    private val recurringRepository: RecurringRepository,
    /** Read on every rebuild: Home outlives tab switches, and may well outlive midnight. */
    private val today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
) : ViewModel() {
    private val _state = MutableStateFlow(HomeUiState(today = today()))
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            merge(transactions.transactions, categories.categories, paymentMethods.paymentMethods, recurringRepository.recurring)
                .collect { _state.update { it.rebuilt() } }
        }
        load(force = false)
    }

    fun retry() = load(force = true)

    fun refresh() = load(force = true, pulled = true)

    private fun load(force: Boolean, pulled: Boolean = false) {
        val current = _state.value
        if (current.loading || current.refreshing) return

        _state.update { it.copy(loading = transactions.transactions.value.isEmpty() && !pulled, refreshing = pulled, error = null) }
        viewModelScope.launch {
            // Its error is left out: a backend without the route yet must not hide the month.
            val recurringLoad = async { recurringRepository.refresh(force) }
            val error = listOf(
                async { transactions.refresh(force) },
                async { categories.refresh(force) },
                async { paymentMethods.refresh(force) }
            ).awaitAll().firstNotNullOfOrNull { it.errorOrNull() }
            recurringLoad.await()
            // Rebuild here too, so loading never turns off before the numbers are in.
            _state.update { it.rebuilt().copy(loading = false, refreshing = false, error = error?.toMessage()) }
        }
    }

    private fun HomeUiState.rebuilt(): HomeUiState {
        val all = transactions.transactions.value
        val categoryList = categories.categories.value
        val categoriesById = categoryList.associateBy { it.id }
        val paymentTypesById = paymentMethods.paymentMethods.value.associate { it.id to it.type }
        val day = today()

        return copy(
            today = day,
            // Home's month card is about spending; income only shows up in the recent list.
            month = summarizeMonth(all.filterNot { it.isIncome }, categoryList, day),
            // The repository keeps the list newest first.
            recent = all.take(RECENT_COUNT).map { transaction ->
                RecentTransaction(
                    row = TransactionRow(
                        id = transaction.id,
                        isIncome = transaction.isIncome,
                        amountYen = transaction.amountYen,
                        title = transaction.counterparty ?: transaction.memo,
                        category = categoriesById[transaction.categoryId],
                        paymentType = paymentTypesById[transaction.paymentMethodId]
                    ),
                    occurredOn = transaction.occurredOn
                )
            },
            hasTransactions = all.isNotEmpty(),
            recurring = recurringRepository.recurring.value.takeIf { it.isNotEmpty() }?.let { rules ->
                val active = rules.filter { it.isActive }
                val next = active.filter { it.nextDueOn > day }.minByOrNull { it.nextDueOn }
                HomeRecurring(active.count { it.dueOn(day).isNotEmpty() }, next?.name, next?.nextDueOn)
            }
        )
    }

    private companion object {
        const val RECENT_COUNT = 5
    }
}
