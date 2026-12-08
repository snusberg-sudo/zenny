package com.faceentry.zenny.ui.recurring

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.RecurringTransaction
import com.faceentry.zenny.data.remote.errorOrNull
import com.faceentry.zenny.data.remote.toMessage
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.RecurringRepository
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
import kotlinx.datetime.daysUntil
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.StringResource
import kotlin.time.Clock

@Immutable
data class RecurringRow(val rule: RecurringTransaction, val category: Category?)

/** [dueOn] is the oldest occurrence not yet logged; [more] counts the ones after it, up to today. */
@Immutable
data class DueRow(val row: RecurringRow, val dueOn: LocalDate, val more: Int)

/** The next bill that isn't due yet. */
@Immutable
data class NextUp(val name: String, val amountYen: Long, val inDays: Int)

@Immutable
data class RecurringUiState(
    val due: List<DueRow> = emptyList(),
    val income: List<RecurringRow> = emptyList(),
    val bills: List<RecurringRow> = emptyList(),
    val paused: List<RecurringRow> = emptyList(),
    /** Active expenses, spread over a month. */
    val monthlyYen: Long = 0,
    val activeBills: Int = 0,
    val nextUp: NextUp? = null,
    val loading: Boolean = false,
    val error: StringResource? = null,
    /** The rule being logged; its button shows progress and the others wait. */
    val loggingId: String? = null,
    val logError: StringResource? = null
) {
    val isEmpty: Boolean get() = income.isEmpty() && bills.isEmpty() && paused.isEmpty()
}

/** Splits [rules] into what the screen shows. Pure, so Settings and Home can't disagree with it. */
fun recurringOverview(rules: List<RecurringTransaction>, categories: List<Category>, today: LocalDate): RecurringUiState {
    val categoriesById = categories.associateBy { it.id }
    fun row(rule: RecurringTransaction) = RecurringRow(rule, categoriesById[rule.categoryId])
    val active = rules.filter { it.isActive }
    val activeBills = active.filterNot { it.isIncome }

    return RecurringUiState(
        due = active.mapNotNull { rule ->
            val due = rule.dueOn(today)
            due.firstOrNull()?.let { DueRow(row(rule), it, due.size - 1) }
        }.sortedBy { it.dueOn },
        income = active.filter { it.isIncome }.map(::row),
        bills = activeBills.map(::row),
        paused = rules.filterNot { it.isActive }.map(::row),
        monthlyYen = activeBills.sumOf { it.monthlyYen },
        activeBills = activeBills.size,
        nextUp = activeBills.filter { it.nextDueOn > today }.minByOrNull { it.nextDueOn }
            ?.let { NextUp(it.name, it.amountYen, today.daysUntil(it.nextDueOn)) }
    )
}

class RecurringViewModel(
    private val recurring: RecurringRepository,
    private val categories: CategoryRepository,
    private val today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
) : ViewModel() {
    private val _state = MutableStateFlow(RecurringUiState())
    val state: StateFlow<RecurringUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            merge(recurring.recurring, categories.categories).collect { _state.update { it.rebuilt() } }
        }
        load(force = false)
    }

    fun retry() = load(force = true)

    private fun load(force: Boolean) {
        _state.update { it.copy(loading = recurring.recurring.value.isEmpty(), error = null) }
        viewModelScope.launch {
            val error = listOf(
                async { recurring.refresh(force) },
                async { categories.refresh(force) }
            ).awaitAll().firstNotNullOfOrNull { it.errorOrNull() }
            _state.update { it.rebuilt().copy(loading = false, error = error?.toMessage()) }
        }
    }

    /** Logs the oldest occurrence of [id] that is due; one at a time. */
    fun log(id: String) {
        val current = _state.value
        if (current.loggingId != null) return
        val due = current.due.firstOrNull { it.row.rule.id == id } ?: return

        _state.update { it.copy(loggingId = id, logError = null) }
        viewModelScope.launch {
            val error = recurring.logDue(id, due.dueOn, today()).errorOrNull()
            _state.update { it.copy(loggingId = null, logError = error?.toMessage()) }
        }
    }

    private fun RecurringUiState.rebuilt(): RecurringUiState =
        recurringOverview(recurring.recurring.value, categories.categories.value, today())
            .copy(loading = loading, error = error, loggingId = loggingId, logError = logError)
}
