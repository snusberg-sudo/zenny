package com.faceentry.zenny.ui.recurring

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceentry.zenny.data.UndoCenter
import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.PaymentMethod
import com.faceentry.zenny.data.domain.RecurringTransaction
import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.map
import com.faceentry.zenny.data.remote.toMessage
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import com.faceentry.zenny.data.repository.RecurringRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.StringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.main_paid_x
import zenny.shared.generated.resources.main_received_x
import kotlin.time.Clock

@Immutable
data class DueUiState(
    /** As it is now, until it has been paid and moved on. */
    val rule: RecurringTransaction? = null,
    val category: Category? = null,
    /** The default method when the bill names none. */
    val payment: PaymentMethod? = null,
    val canMark: Boolean = false,
    val busy: Boolean = false,
    val done: Boolean = false,
    /** The entry it became. */
    val loggedId: String? = null,
    val error: StringResource? = null
)

/** One bill or salary that is waiting to be marked as paid or received. */
class DueViewModel(
    private val ruleId: String,
    private val on: LocalDate,
    private val recurring: RecurringRepository,
    private val categories: CategoryRepository,
    private val payments: PaymentMethodRepository,
    private val undo: UndoCenter,
    private val today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
) : ViewModel() {
    private val _state = MutableStateFlow(DueUiState().rebuilt())
    val state: StateFlow<DueUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            merge(recurring.recurring, categories.categories, payments.paymentMethods).collect { _state.update { it.rebuilt() } }
        }
        // Only does something when the app was restored on this screen.
        viewModelScope.launch { recurring.refresh() }
        viewModelScope.launch { categories.refresh() }
        viewModelScope.launch { payments.refresh() }
    }

    fun mark() {
        val current = _state.value
        val rule = current.rule ?: return
        if (!current.canMark || current.busy || current.done) return

        _state.update { it.copy(busy = true, error = null) }
        // Not this screen's scope: cut off halfway, the entry would exist and the bill still be due.
        undo.work {
            val result = recurring.logDue(ruleId, on, today())
            when (result) {
                is ApiResult.Failure -> _state.update { it.copy(busy = false, error = result.error.toMessage()) }
                is ApiResult.Success -> {
                    val logged = result.value
                    if (logged != null) {
                        undo.offer(
                            if (rule.isIncome) Res.string.main_received_x else Res.string.main_paid_x,
                            listOf(rule.name),
                            undo = { recurring.undoLog(logged) }
                        )
                    }
                    _state.update { it.copy(busy = false, done = true, loggedId = logged?.transactionId) }
                }
            }
            // The screen shows its own error while it is there.
            if (viewModelScope.isActive) ApiResult.Success(Unit) else result.map { }
        }
    }

    private fun DueUiState.rebuilt(): DueUiState {
        val now = recurring.recurring.value.firstOrNull { it.id == ruleId }
        val shown = now?.takeIf { it.isActive && it.nextDueOn == on } ?: rule ?: now
        val methods = payments.paymentMethods.value
        return copy(
            rule = shown,
            category = categories.categories.value.firstOrNull { it.id == shown?.categoryId },
            payment = methods.firstOrNull { it.id == shown?.paymentMethodId }
                ?: if (shown != null && shown.paymentMethodId == null) methods.firstOrNull { it.isDefault } ?: methods.firstOrNull() else null,
            // Only the oldest unpaid one, and only once the one before it has passed.
            canMark = shown != null && shown.nextDueOn == on && shown.canLog(today())
        )
    }
}
