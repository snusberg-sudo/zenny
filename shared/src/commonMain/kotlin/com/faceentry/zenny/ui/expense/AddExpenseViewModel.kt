package com.faceentry.zenny.ui.expense

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.PaymentMethod
import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.errorOrNull
import com.faceentry.zenny.data.remote.toMessage
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.ExpenseRepository
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.StringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.expense_err_amount
import zenny.shared.generated.resources.expense_err_category
import zenny.shared.generated.resources.expense_err_payment
import kotlin.time.Clock

/** A key on the amount keypad. */
sealed interface AmountKey {
    data class Digits(val digits: String) : AmountKey
    data object Backspace : AmountKey
}

@Immutable
data class AddExpenseUiState(
    val spentOn: LocalDate,
    /** What was typed on the keypad, without leading zeros; empty means ¥0. */
    val amountDigits: String = "",
    val categories: List<Category> = emptyList(),
    val paymentMethods: List<PaymentMethod> = emptyList(),
    val categoriesLoading: Boolean = true,
    val paymentMethodsLoading: Boolean = true,
    /** Either list failed to load; the screen offers a retry. */
    val loadError: StringResource? = null,
    val categoryId: String? = null,
    val paymentMethodId: String? = null,
    /** New expenses start with the keypad up, since the amount is the one thing always entered. */
    val keypadOpen: Boolean = true,
    val datePickerOpen: Boolean = false,
    val saving: Boolean = false,
    val saveError: StringResource? = null,
    /** One-shot: the route navigates away and calls [AddExpenseViewModel.onSavedHandled]. */
    val saved: Boolean = false
) {
    val amountYen: Long get() = amountDigits.toLongOrNull() ?: 0L
}

class AddExpenseViewModel(
    private val expenses: ExpenseRepository,
    private val categoryRepository: CategoryRepository,
    private val paymentMethodRepository: PaymentMethodRepository,
    today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
) : ViewModel() {
    val merchant = TextFieldState()
    val memo = TextFieldState()

    private val _state = MutableStateFlow(AddExpenseUiState(spentOn = today()))
    val state: StateFlow<AddExpenseUiState> = _state.asStateFlow()

    init {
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
            // Take the list here too: the collector may not have seen it yet, and the loading flag
            // must not turn off first, or the screen flashes "No categories yet".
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
    }

    fun onKey(key: AmountKey) = _state.update { state ->
        val digits = when (key) {
            AmountKey.Backspace -> state.amountDigits.dropLast(1)
            // Leading zeros are meaningless, so 0 and 00 do nothing on an empty amount.
            is AmountKey.Digits -> (state.amountDigits + key.digits).trimStart('0').take(MAX_DIGITS)
        }
        state.copy(amountDigits = digits, saveError = null)
    }

    fun openKeypad() = _state.update { it.copy(keypadOpen = true) }

    fun closeKeypad() = _state.update { it.copy(keypadOpen = false) }

    fun selectCategory(id: String) = _state.update { it.copy(categoryId = id, saveError = null) }

    fun selectPaymentMethod(id: String) = _state.update { it.copy(paymentMethodId = id, saveError = null) }

    fun openDatePicker() = _state.update { it.copy(datePickerOpen = true, keypadOpen = false) }

    fun dismissDatePicker() = _state.update { it.copy(datePickerOpen = false) }

    fun setDate(date: LocalDate) = _state.update { it.copy(spentOn = date, datePickerOpen = false) }

    fun save() {
        val current = _state.value
        if (current.saving || current.saved) return

        val categoryId = current.categoryId
        val paymentMethodId = current.paymentMethodId
        val error = when {
            current.amountYen <= 0 -> Res.string.expense_err_amount
            categoryId == null -> Res.string.expense_err_category
            paymentMethodId == null -> Res.string.expense_err_payment
            else -> null
        }
        if (error != null || categoryId == null || paymentMethodId == null) {
            // A missing amount reopens the keypad, which is where it gets fixed.
            _state.update { it.copy(saveError = error, keypadOpen = error == Res.string.expense_err_amount) }
            return
        }

        _state.update { it.copy(saving = true, saveError = null, keypadOpen = false) }
        viewModelScope.launch {
            val result = expenses.create(
                amountYen = current.amountYen,
                categoryId = categoryId,
                paymentMethodId = paymentMethodId,
                spentOn = current.spentOn,
                merchant = merchant.text.toString().trim().ifEmpty { null },
                memo = memo.text.toString().trim().ifEmpty { null }
            )
            _state.update {
                when (result) {
                    is ApiResult.Success -> it.copy(saving = false, saved = true)
                    is ApiResult.Failure -> it.copy(saving = false, saveError = result.error.toMessage())
                }
            }
        }
    }

    fun onSavedHandled() = _state.update { it.copy(saved = false) }

    /** Keeps the pick if it still exists; otherwise starts on the first category. */
    private fun AddExpenseUiState.withCategories(list: List<Category>) = copy(
        categories = list,
        categoryId = categoryId?.takeIf { id -> list.any { it.id == id } } ?: list.firstOrNull()?.id
    )

    /** Keeps the pick if it still exists; otherwise the default method, or the first one. */
    private fun AddExpenseUiState.withPaymentMethods(list: List<PaymentMethod>) = copy(
        paymentMethods = list,
        paymentMethodId = paymentMethodId?.takeIf { id -> list.any { it.id == id } }
            ?: (list.firstOrNull { it.isDefault } ?: list.firstOrNull())?.id
    )

    private companion object {
        /** ¥99,999,999, as in the prototype: well above any personal expense, and it fits the amount line. */
        const val MAX_DIGITS = 8
    }
}
