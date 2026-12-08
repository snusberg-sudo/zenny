package com.faceentry.zenny.ui.recurring

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceentry.zenny.data.UndoCenter
import com.faceentry.zenny.data.WaitingEdits
import com.faceentry.zenny.data.domain.PaymentMethod
import com.faceentry.zenny.data.domain.RecurringTransaction
import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.errorOrNull
import com.faceentry.zenny.data.remote.toMessage
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import com.faceentry.zenny.data.repository.RecurringRepository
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

/** [isDue] today or since before. */
@Immutable
data class BillRow(val rule: RecurringTransaction, val payment: PaymentMethod?, val isDue: Boolean)

@Immutable
data class RecurringUiState(
    /** Paused ones last, as in [income]. */
    val bills: List<BillRow> = emptyList(),
    val income: List<BillRow> = emptyList(),
    /** Active bills, spread over a month. */
    val monthlyYen: Long = 0,
    val loading: Boolean = false,
    val error: StringResource? = null
) {
    val isEmpty: Boolean get() = income.isEmpty() && bills.isEmpty()
}

/** Bills and salary. */
class RecurringViewModel(
    private val recurring: RecurringRepository,
    private val payments: PaymentMethodRepository,
    undo: UndoCenter,
    private val today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
) : ViewModel() {
    private val _state = MutableStateFlow(RecurringUiState())
    val state: StateFlow<RecurringUiState> = _state.asStateFlow()

    private val edits = WaitingEdits<List<RecurringTransaction>>(undo) { _state.update { it.rebuilt() } }

    init {
        viewModelScope.launch { merge(recurring.recurring, payments.paymentMethods).collect { _state.update { it.rebuilt() } } }
        viewModelScope.launch { payments.refresh() }
        load(force = false)
    }

    fun retry() = load(force = true)

    private fun load(force: Boolean) {
        _state.update { it.copy(loading = recurring.recurring.value.isEmpty(), error = null) }
        viewModelScope.launch {
            val error = recurring.refresh(force).errorOrNull()
            _state.update { it.rebuilt().copy(loading = false, error = error?.toMessage()) }
        }
    }

    /** From the next unpaid one on; what was already paid keeps its amount. */
    fun setAmount(id: String, yen: Long) {
        val shown = (_state.value.bills + _state.value.income).firstOrNull { it.rule.id == id }?.rule
        if (yen <= 0 || shown == null || shown.amountYen == yen) return
        edits.send({ list -> list.map { if (it.id == id) it.copy(amountYen = yen) else it } }) {
            val rule = recurring.recurring.value.firstOrNull { it.id == id }
            if (rule == null) ApiResult.Success(Unit) else recurring.update(rule.copy(amountYen = yen))
        }
    }

    private fun RecurringUiState.rebuilt(): RecurringUiState {
        val rules = edits.on(recurring.recurring.value)
        val methods = payments.paymentMethods.value.associateBy { it.id }
        val now = today()
        val (income, bills) = rules.sortedByDescending { it.isActive }
            .map { BillRow(it, methods[it.paymentMethodId], it.dueOn(now).isNotEmpty()) }
            .partition { it.rule.isIncome }
        return copy(bills = bills, income = income, monthlyYen = bills.filter { it.rule.isActive }.sumOf { it.rule.monthlyYen })
    }
}
