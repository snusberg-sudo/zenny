package com.faceentry.zenny.ui.recurring

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import com.faceentry.zenny.ui.transaction.AmountKey
import com.faceentry.zenny.ui.transaction.withKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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
import zenny.shared.generated.resources.recurring_err_name
import zenny.shared.generated.resources.transaction_not_found
import kotlin.time.Clock

/** What the reminder switch saves; nothing sends it yet. */
private const val REMIND_DAYS_BEFORE = 2

@Immutable
data class RecurringEditUiState(
    /** New: the first occurrence. Editing: the next one; changing it re-anchors the schedule there. */
    val date: LocalDate,
    /** Picked on the form for a new one; fixed once saved. */
    val type: TransactionType = TransactionType.Expense,
    val editingId: String? = null,
    /** Editing only: the form holds the saved values. Saving waits for this. */
    val prefilled: Boolean = false,
    val amountDigits: String = "",
    val frequency: Frequency = Frequency.Monthly,
    /** Only [type]'s categories. */
    val categories: List<Category> = emptyList(),
    val paymentMethods: List<PaymentMethod> = emptyList(),
    val categoriesLoading: Boolean = true,
    val paymentMethodsLoading: Boolean = true,
    val loadError: StringResource? = null,
    val categoryId: String? = null,
    val paymentMethodId: String? = null,
    val remind: Boolean = false,
    val active: Boolean = true,
    val keypadOpen: Boolean = true,
    val datePickerOpen: Boolean = false,
    val deleteConfirmOpen: Boolean = false,
    val saving: Boolean = false,
    val saveError: StringResource? = null,
    /** One-shot: the route navigates away and calls [RecurringEditViewModel.onSavedHandled]. */
    val saved: Boolean = false
) {
    val amountYen: Long get() = amountDigits.toLongOrNull() ?: 0L
    val isEditing: Boolean get() = editingId != null
    val isIncome: Boolean get() = type == TransactionType.Income
}

class RecurringEditViewModel(
    private val recurring: RecurringRepository,
    private val categoryRepository: CategoryRepository,
    private val paymentMethodRepository: PaymentMethodRepository,
    /** Set to edit that one instead of adding one. */
    private val editingId: String? = null,
    private val today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
) : ViewModel() {
    val name = TextFieldState()

    private val _state = MutableStateFlow(
        RecurringEditUiState(date = today(), editingId = editingId, keypadOpen = editingId == null)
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
        load(force = false)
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
        name.setTextAndPlaceCursorAtEnd(rule.name)
        _state.update {
            it.copy(
                type = rule.type,
                amountDigits = rule.amountYen.toString(),
                frequency = rule.frequency,
                date = rule.nextDueOn,
                categoryId = rule.categoryId,
                paymentMethodId = rule.paymentMethodId,
                remind = rule.remindDaysBefore != null,
                active = rule.isActive,
                categories = categoryRepository.categories.value.filter { c -> c.type == rule.type },
                prefilled = true
            )
        }
    }

    fun onKey(key: AmountKey) = _state.update { it.copy(amountDigits = it.amountDigits.withKey(key), saveError = null) }

    fun openKeypad() = _state.update { it.copy(keypadOpen = true) }

    fun closeKeypad() = _state.update { it.copy(keypadOpen = false) }

    /** New ones only; switching starts the category and payment picks over for that type. */
    fun selectType(type: TransactionType) {
        if (_state.value.isEditing) return
        _state.update {
            it.copy(type = type, categoryId = null, paymentMethodId = null, saveError = null)
                .withCategories(categoryRepository.categories.value)
                .withPaymentMethods(paymentMethodRepository.paymentMethods.value)
        }
    }

    fun selectFrequency(frequency: Frequency) = _state.update { it.copy(frequency = frequency) }

    fun selectCategory(id: String) = _state.update { it.copy(categoryId = id, saveError = null) }

    fun selectPaymentMethod(id: String) = _state.update { it.copy(paymentMethodId = id, saveError = null) }

    fun setRemind(remind: Boolean) = _state.update { it.copy(remind = remind) }

    fun setActive(active: Boolean) = _state.update { it.copy(active = active) }

    fun openDatePicker() = _state.update { it.copy(datePickerOpen = true, keypadOpen = false) }

    fun dismissDatePicker() = _state.update { it.copy(datePickerOpen = false) }

    fun setDate(date: LocalDate) = _state.update { it.copy(date = date, datePickerOpen = false) }

    fun onNameEdited() {
        if (_state.value.saveError == Res.string.recurring_err_name) _state.update { it.copy(saveError = null) }
    }

    fun save() {
        val current = _state.value
        if (current.saving || current.saved) return
        if (current.isEditing && !current.prefilled) return

        val nameText = name.text.toString().trim()
        val categoryId = current.categoryId
        val paymentMethodId = current.paymentMethodId
        val error = when {
            current.amountYen <= 0 -> Res.string.expense_err_amount
            nameText.isEmpty() -> Res.string.recurring_err_name
            categoryId == null -> Res.string.expense_err_category
            paymentMethodId == null -> Res.string.expense_err_payment
            else -> null
        }
        if (error != null || categoryId == null || paymentMethodId == null) {
            _state.update { it.copy(saveError = error, keypadOpen = error == Res.string.expense_err_amount) }
            return
        }

        _state.update { it.copy(saving = true, saveError = null, keypadOpen = false) }
        val remindDays = REMIND_DAYS_BEFORE.takeIf { current.remind }
        viewModelScope.launch {
            val result = if (editingId == null) {
                val draft = RecurringTransaction(
                    id = "",
                    type = current.type,
                    name = nameText,
                    amountYen = current.amountYen,
                    categoryId = categoryId,
                    paymentMethodId = paymentMethodId,
                    frequency = current.frequency,
                    intervalCount = 1,
                    startDate = current.date,
                    endDate = null,
                    nextDueOn = current.date,
                    remindDaysBefore = remindDays,
                    isActive = true
                )
                // A start in the past describes the schedule; it doesn't ask to log what was already paid.
                val firstDue = draft.occurrenceAfter(today().minus(1, DateTimeUnit.DAY)) ?: current.date
                recurring.create(draft.copy(nextDueOn = firstDue)).map { }
            } else {
                val before = recurring.recurring.value.firstOrNull { it.id == editingId }
                if (before == null) {
                    ApiResult.Success(Unit)
                } else {
                    // A new date or frequency starts the schedule over from the date on the form.
                    val reanchor = current.date != before.nextDueOn || current.frequency != before.frequency
                    recurring.update(
                        before.copy(
                            name = nameText,
                            amountYen = current.amountYen,
                            categoryId = categoryId,
                            paymentMethodId = paymentMethodId,
                            frequency = current.frequency,
                            startDate = if (reanchor) current.date else before.startDate,
                            nextDueOn = if (reanchor) current.date else before.nextDueOn,
                            remindDaysBefore = remindDays,
                            isActive = current.active
                        )
                    )
                }
            }
            _state.update {
                when (result) {
                    is ApiResult.Success -> it.copy(saving = false, saved = true)
                    is ApiResult.Failure -> it.copy(saving = false, saveError = result.error.toMessage())
                }
            }
        }
    }

    fun openDeleteConfirm() = _state.update { it.copy(deleteConfirmOpen = true, keypadOpen = false) }

    fun dismissDeleteConfirm() = _state.update { it.copy(deleteConfirmOpen = false) }

    fun confirmDelete() {
        val id = editingId ?: return
        if (_state.value.saving) return
        _state.update { it.copy(deleteConfirmOpen = false, saving = true, saveError = null) }
        viewModelScope.launch {
            val result = recurring.delete(id)
            _state.update {
                when (result) {
                    is ApiResult.Success -> it.copy(saving = false, saved = true)
                    is ApiResult.Failure -> it.copy(saving = false, saveError = result.error.toMessage())
                }
            }
        }
    }

    fun onSavedHandled() = _state.update { it.copy(saved = false) }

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
