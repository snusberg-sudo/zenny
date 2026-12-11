package com.faceentry.zenny.ui.recurring

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceentry.zenny.data.UndoCenter
import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.Frequency
import com.faceentry.zenny.data.domain.PaymentMethod
import com.faceentry.zenny.data.domain.PaymentType
import com.faceentry.zenny.data.domain.RecurringTransaction
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.errorOrNull
import com.faceentry.zenny.data.remote.map
import com.faceentry.zenny.data.remote.toMessage
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import com.faceentry.zenny.data.repository.RecurringRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.StringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.expense_err_amount
import zenny.shared.generated.resources.expense_err_category
import zenny.shared.generated.resources.expense_err_payment
import zenny.shared.generated.resources.main_deleted
import zenny.shared.generated.resources.recurring_err_name
import zenny.shared.generated.resources.transaction_not_found
import kotlin.time.Clock

@Immutable
data class RecurringEditUiState(
    /** New: the first occurrence. Editing: the next one; changing it re-anchors the schedule there. */
    val date: LocalDate,
    /** Picked on the form for a new one; fixed once saved. */
    val type: TransactionType = TransactionType.Expense,
    val editingId: String? = null,
    /** Editing only: the form holds the saved values. Saving waits for this. */
    val prefilled: Boolean = false,
    val frequency: Frequency = Frequency.Monthly,
    /** Only [type]'s categories. */
    val categories: List<Category> = emptyList(),
    val paymentMethods: List<PaymentMethod> = emptyList(),
    val categoriesLoading: Boolean = true,
    val paymentMethodsLoading: Boolean = true,
    val loadError: StringResource? = null,
    val categoryId: String? = null,
    val paymentMethodId: String? = null,
    val active: Boolean = true,
    /** Editing only: the occurrence that can be marked as paid or received now. */
    val markOn: LocalDate? = null,
    val datePickerOpen: Boolean = false,
    val saving: Boolean = false,
    val saveError: StringResource? = null,
    /** Saved or deleted: the form closes. */
    val saved: Boolean = false,
    /** Set with [saved] when the form makes way for the Due page of this date. */
    val opensDue: LocalDate? = null
) {
    val isEditing: Boolean get() = editingId != null
    val isIncome: Boolean get() = type == TransactionType.Income
}

class RecurringEditViewModel(
    private val recurring: RecurringRepository,
    private val categoryRepository: CategoryRepository,
    private val paymentMethodRepository: PaymentMethodRepository,
    private val undo: UndoCenter,
    /** Set to edit that one instead of adding one. */
    private val editingId: String? = null,
    startAsIncome: Boolean = false,
    private val today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
) : ViewModel() {
    val name = TextFieldState()
    val amount = TextFieldState()

    /** Editing: the saved values the form was filled with. */
    private var filledFrom: RecurringTransaction? = null

    /** Something other than the two texts was changed. */
    private var picked = false

    private val _state = MutableStateFlow(
        RecurringEditUiState(today(), if (startAsIncome) TransactionType.Income else TransactionType.Expense, editingId)
    )
    val state: StateFlow<RecurringEditUiState> = _state.asStateFlow()

    init {
        editingId?.let { id -> recurring.recurring.value.firstOrNull { it.id == id }?.let(::prefill) }
        viewModelScope.launch {
            categoryRepository.categories.collect { list -> _state.update { it.withCategories(list) } }
        }
        viewModelScope.launch {
            paymentMethodRepository.paymentMethods.collect { list -> _state.update { it.withPaymentMethods(list) } }
        }
        viewModelScope.launch { recurring.recurring.collect(::followAmount) }
        load(force = false)
    }

    /** One typed in the list just before the form opened may still be on its way to the server. */
    private fun followAmount(rules: List<RecurringTransaction>) {
        val old = filledFrom ?: return
        val now = rules.firstOrNull { it.id == old.id } ?: return
        if (now.amountYen != old.amountYen && amount.text.toString() == old.amountYen.toString()) {
            amount.setTextAndPlaceCursorAtEnd(now.amountYen.toString())
        }
        filledFrom = old.copy(amountYen = now.amountYen)
    }

    fun retry() = load(force = true)

    private fun load(force: Boolean) {
        _state.update {
            it.copy(
                categoriesLoading = categoryRepository.categories.value.isEmpty(),
                paymentMethodsLoading = paymentMethodRepository.paymentMethods.value.isEmpty(),
                loadError = null
            )
        }
        viewModelScope.launch {
            val error = categoryRepository.refresh(force).errorOrNull()
            _state.update {
                it.withCategories(categoryRepository.categories.value)
                    .copy(categoriesLoading = false, loadError = it.loadError ?: error?.toMessage())
            }
        }
        viewModelScope.launch {
            val error = paymentMethodRepository.refresh(force).errorOrNull()
            _state.update {
                it.withPaymentMethods(paymentMethodRepository.paymentMethods.value)
                    .copy(paymentMethodsLoading = false, loadError = it.loadError ?: error?.toMessage())
            }
        }
        if (editingId != null && !_state.value.prefilled) {
            viewModelScope.launch {
                val error = recurring.refresh(force).errorOrNull()
                val found = recurring.recurring.value.firstOrNull { it.id == editingId }
                if (found != null) prefill(found)
                else _state.update { it.copy(loadError = it.loadError ?: error?.toMessage() ?: Res.string.transaction_not_found) }
            }
        }
    }

    private fun prefill(rule: RecurringTransaction) {
        filledFrom = rule
        name.setTextAndPlaceCursorAtEnd(rule.name)
        amount.setTextAndPlaceCursorAtEnd(rule.amountYen.toString())
        _state.update {
            it.copy(
                type = rule.type,
                frequency = rule.frequency,
                date = rule.nextDueOn,
                categoryId = rule.categoryId,
                paymentMethodId = rule.paymentMethodId,
                active = rule.isActive,
                categories = categoryRepository.categories.value.filter { c -> c.type == rule.type },
                prefilled = true
            ).withMark()
        }
    }

    /** Not while the schedule on the form differs from the saved one: which date would be paid? */
    private fun RecurringEditUiState.withMark(): RecurringEditUiState {
        val rule = filledFrom
        val same = rule != null && date == rule.nextDueOn && frequency == rule.frequency && active == rule.isActive
        return copy(markOn = rule?.nextDueOn?.takeIf { same && rule.canLog(today()) })
    }

    /** New ones only; switching starts the category and payment picks over for that type. */
    fun selectType(type: TransactionType) {
        if (_state.value.isEditing) return
        _state.update {
            it.copy(type = type, categoryId = null, paymentMethodId = null, saveError = null)
                .withCategories(categoryRepository.categories.value)
                .withPaymentMethods(paymentMethodRepository.paymentMethods.value)
        }
    }

    fun selectFrequency(frequency: Frequency) = _state.update { it.copy(frequency = frequency).withMark() }

    fun selectCategory(id: String) {
        picked = true
        _state.update { it.copy(categoryId = id, saveError = null) }
    }

    fun selectPaymentMethod(id: String) {
        picked = true
        _state.update { it.copy(paymentMethodId = id, saveError = null) }
    }

    fun setActive(active: Boolean) = _state.update { it.copy(active = active).withMark() }

    fun openDatePicker() = _state.update { it.copy(datePickerOpen = true) }

    fun dismissDatePicker() = _state.update { it.copy(datePickerOpen = false) }

    fun setDate(date: LocalDate) = _state.update { it.copy(date = date, datePickerOpen = false).withMark() }

    /** Typing puts the message about what was missing away. */
    fun onTyped() {
        if (_state.value.saveError != null) _state.update { it.copy(saveError = null) }
    }

    fun save() = save(thenMark = null)

    private fun save(thenMark: LocalDate?) {
        val current = _state.value
        if (current.saving || current.saved) return
        if (current.isEditing && !current.prefilled) return

        val yen = amount.text.toString().toLongOrNull() ?: 0L
        val nameText = name.text.toString().trim()
        val categoryId = current.categoryId
        val paymentMethodId = current.paymentMethodId
        val error = when {
            nameText.isEmpty() -> Res.string.recurring_err_name
            yen <= 0 -> Res.string.expense_err_amount
            categoryId == null -> Res.string.expense_err_category
            paymentMethodId == null -> Res.string.expense_err_payment
            else -> null
        }
        if (error != null || categoryId == null || paymentMethodId == null) {
            _state.update { it.copy(saveError = error) }
            return
        }

        _state.update { it.copy(saving = true, saveError = null) }
        // Not this screen's scope: closing the form must not cut a save off halfway.
        undo.work {
            val result = if (editingId == null) {
                val draft = RecurringTransaction(
                    id = "",
                    type = current.type,
                    name = nameText,
                    amountYen = yen,
                    categoryId = categoryId,
                    paymentMethodId = paymentMethodId,
                    frequency = current.frequency,
                    intervalCount = 1,
                    startDate = current.date,
                    endDate = null,
                    nextDueOn = current.date,
                    remindDaysBefore = null,
                    isActive = true
                )
                // A start in the past describes the schedule; it doesn't ask to log what was already paid.
                val firstDue = draft.occurrenceAfter(today().minus(1, DateTimeUnit.DAY)) ?: current.date
                recurring.create(draft.copy(nextDueOn = firstDue)).map { }
            } else {
                recurring.update(editingId) { before ->
                    // A new date or frequency starts the schedule over from the date on the form.
                    val reanchor = current.date != before.nextDueOn || current.frequency != before.frequency
                    before.copy(
                        name = nameText,
                        amountYen = yen,
                        categoryId = categoryId,
                        paymentMethodId = paymentMethodId,
                        frequency = current.frequency,
                        startDate = if (reanchor) current.date else before.startDate,
                        nextDueOn = if (reanchor) current.date else before.nextDueOn,
                        isActive = current.active
                    )
                }
            }
            _state.update {
                when (result) {
                    is ApiResult.Success -> it.copy(saving = false, saved = true, opensDue = thenMark)
                    is ApiResult.Failure -> it.copy(saving = false, saveError = result.error.toMessage())
                }
            }
            // The form shows its own error while it is there.
            if (viewModelScope.isActive) ApiResult.Success(Unit) else result
        }
    }

    /** On to the Due page, after saving what was changed here: that is what should be recorded. */
    fun mark() {
        val current = _state.value
        val on = current.markOn ?: return
        if (current.saving || current.saved) return
        val changed = picked || name.text.toString().trim() != filledFrom?.name || amount.text.toString() != filledFrom?.amountYen.toString()
        if (changed) save(thenMark = on) else _state.update { it.copy(saved = true, opensDue = on) }
    }

    /** Gone at once, with a way back; what was already logged from it stays. */
    fun delete() {
        val rule = recurring.recurring.value.firstOrNull { it.id == editingId } ?: return
        if (_state.value.saving) return
        recurring.hide(rule.id)
        undo.offer(
            Res.string.main_deleted,
            listOf(rule.name),
            undo = {
                recurring.unhide(rule.id)
                ApiResult.Success(Unit)
            },
            commit = { recurring.commitDelete(rule.id) }
        )
        _state.update { it.copy(saved = true) }
    }

    /** Narrows to [RecurringEditUiState.type]'s categories; keeps the pick if it is among them, else the first. */
    private fun RecurringEditUiState.withCategories(list: List<Category>): RecurringEditUiState {
        val ofType = list.filter { it.type == type }
        return copy(
            categories = ofType,
            categoryId = categoryId?.takeIf { id -> ofType.any { it.id == id } } ?: ofType.firstOrNull()?.id
        )
    }

    /** Keeps the pick if it still exists; otherwise income lands in a bank account, then the default method, then the first. */
    private fun RecurringEditUiState.withPaymentMethods(list: List<PaymentMethod>) = copy(
        paymentMethods = list,
        paymentMethodId = paymentMethodId?.takeIf { id -> list.any { it.id == id } }
            ?: (list.firstOrNull { isIncome && it.type == PaymentType.Bank }
                ?: list.firstOrNull { it.isDefault }
                ?: list.firstOrNull())?.id
    )
}
