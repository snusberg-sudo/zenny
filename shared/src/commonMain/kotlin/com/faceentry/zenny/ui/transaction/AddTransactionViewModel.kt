package com.faceentry.zenny.ui.transaction

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.faceentry.zenny.data.UndoCenter
import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.Transaction
import com.faceentry.zenny.data.domain.PaymentMethod
import com.faceentry.zenny.data.domain.PaymentType
import com.faceentry.zenny.data.domain.TransactionItem
import com.faceentry.zenny.data.domain.TransactionType
import com.faceentry.zenny.data.remote.ApiResult
import com.faceentry.zenny.data.remote.errorOrNull
import com.faceentry.zenny.data.remote.map
import com.faceentry.zenny.data.remote.toMessage
import com.faceentry.zenny.data.repository.CategoryRepository
import com.faceentry.zenny.data.repository.TransactionRepository
import com.faceentry.zenny.data.repository.PaymentMethodRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.faceentry.zenny.data.receipt.ScannedReceipt
import com.faceentry.zenny.data.receipt.assembleLines
import com.faceentry.zenny.data.receipt.parseReceipt
import com.faceentry.zenny.ui.components.groupedDigits
import com.faceentry.zenny.ui.scan.ScanResult
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.StringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.expense_err_amount
import zenny.shared.generated.resources.expense_err_category
import zenny.shared.generated.resources.expense_err_payment
import zenny.shared.generated.resources.items_err_over
import zenny.shared.generated.resources.main_added
import zenny.shared.generated.resources.transaction_not_found
import kotlin.time.Clock

/** A key on the amount keypad. */
sealed interface AmountKey {
    data class Digits(val digits: String) : AmountKey
    data object Backspace : AmountKey
}

/** ¥99,999,999, as in the prototype: well above any personal transaction, and it fits the amount line. */
internal const val MAX_AMOUNT_DIGITS = 8

/** The keypad's digits after [key]. Leading zeros are meaningless, so 0 and 00 do nothing on an empty amount. */
internal fun String.withKey(key: AmountKey): String = when (key) {
    AmountKey.Backspace -> dropLast(1)
    is AmountKey.Digits -> (this + key.digits).trimStart('0').take(MAX_AMOUNT_DIGITS)
}

@Immutable
data class AddTransactionUiState(
    val occurredOn: LocalDate,
    /** Picked on the form for a new transaction; fixed once saved. */
    val type: TransactionType = TransactionType.Expense,
    /** The transaction being edited; `null` when adding a new one. */
    val editingId: String? = null,
    /** Editing only: the form holds the transaction's values. Saving waits for this. */
    val prefilled: Boolean = false,
    /** What was typed on the keypad, without leading zeros; empty means ¥0. */
    val amountDigits: String = "",
    /** Only [type]'s categories. */
    val categories: List<Category> = emptyList(),
    val paymentMethods: List<PaymentMethod> = emptyList(),
    val categoriesLoading: Boolean = true,
    val paymentMethodsLoading: Boolean = true,
    /** Either list failed to load; the screen offers a retry. */
    val loadError: StringResource? = null,
    val categoryId: String? = null,
    val paymentMethodId: String? = null,
    /** Shop, date, note and items, in the keypad's place. A new entry starts with the keypad, an edit with these. */
    val detailsOpen: Boolean = false,
    val datePickerOpen: Boolean = false,
    val saving: Boolean = false,
    val saveError: StringResource? = null,
    /** The entry, once it is saved. */
    val savedId: String? = null,
    /** A scanned page is being read. */
    val scanning: Boolean = false,
    /** What the last scan did, shown above the form until the next one. */
    val scanNote: ScanNote? = null
) {
    val amountYen: Long get() = amountDigits.toLongOrNull() ?: 0L
    val keypadOpen: Boolean get() = !detailsOpen
    val isEditing: Boolean get() = editingId != null
    val isIncome: Boolean get() = type == TransactionType.Income
}

class AddTransactionViewModel(
    private val transactions: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val paymentMethodRepository: PaymentMethodRepository,
    private val undo: UndoCenter,
    /** Set to edit that transaction instead of adding one. */
    private val editingId: String? = null,
    startAsIncome: Boolean = false,
    private val today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
) : ViewModel() {
    val counterparty = TextFieldState()
    val memo = TextFieldState()

    /** The Items card's rows, in order; expenses only. Blank rows are dropped on save. */
    val items: SnapshotStateList<ItemFields> = mutableStateListOf()
    private var nextItemKey = 0L

    private val _state = MutableStateFlow(
        AddTransactionUiState(
            occurredOn = today(),
            type = if (startAsIncome) TransactionType.Income else TransactionType.Expense,
            editingId = editingId,
            detailsOpen = editingId != null
        )
    )
    val state: StateFlow<AddTransactionUiState> = _state.asStateFlow()

    init {
        // Normally the transaction is cached (we came from its detail screen), so the form opens filled in.
        editingId?.let { id -> transactions.transactions.value.firstOrNull { it.id == id }?.let(::prefill) }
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
        if (editingId != null && !_state.value.prefilled) {
            viewModelScope.launch { loadEditTarget(editingId, force) }
        }
    }

    /** Not cached, e.g. the app was restored on this screen: load the list and look again. */
    private suspend fun loadEditTarget(id: String, force: Boolean) {
        val error = transactions.refresh(force).errorOrNull()
        val found = transactions.transactions.value.firstOrNull { it.id == id }
        if (found != null) {
            prefill(found)
        } else {
            _state.update { it.copy(loadError = it.loadError ?: error?.toMessage() ?: Res.string.transaction_not_found) }
        }
    }

    private fun prefill(transaction: Transaction) {
        counterparty.setTextAndPlaceCursorAtEnd(transaction.counterparty.orEmpty())
        memo.setTextAndPlaceCursorAtEnd(transaction.memo.orEmpty())
        items.clear()
        transaction.items.forEach { items += ItemFields.from(nextItemKey++, it) }
        _state.update {
            it.copy(
                amountDigits = transaction.amountYen.toString(),
                categoryId = transaction.categoryId,
                paymentMethodId = transaction.paymentMethodId,
                occurredOn = transaction.occurredOn,
                type = transaction.type,
                // Only narrow the list here: the pick above must survive categories that haven't loaded yet.
                categories = categoryRepository.categories.value.filter { c -> c.type == transaction.type },
                prefilled = true
            )
        }
    }

    fun onKey(key: AmountKey) = _state.update { state ->
        state.copy(amountDigits = state.amountDigits.withKey(key), saveError = null)
    }

    fun openKeypad() = _state.update { it.copy(detailsOpen = false) }

    fun toggleDetails() = _state.update { it.copy(detailsOpen = !it.detailsOpen) }

    /** New transactions only; switching starts the category and payment picks over for that type. */
    fun selectType(type: TransactionType) {
        if (_state.value.isEditing) return
        _state.update {
            it.copy(type = type, categoryId = null, paymentMethodId = null, saveError = null)
                .withCategories(categoryRepository.categories.value)
                .withPaymentMethods(paymentMethodRepository.paymentMethods.value)
        }
    }

    fun selectCategory(id: String) = _state.update { it.copy(categoryId = id, saveError = null) }

    fun selectPaymentMethod(id: String) = _state.update { it.copy(paymentMethodId = id, saveError = null) }

    fun openDatePicker() = _state.update { it.copy(datePickerOpen = true) }

    fun dismissDatePicker() = _state.update { it.copy(datePickerOpen = false) }

    fun setDate(date: LocalDate) = _state.update { it.copy(occurredOn = date, datePickerOpen = false) }

    /** False when there is nothing to wait for: something is missing, or it is already being saved. */
    fun save(): Boolean {
        val current = _state.value
        if (current.saving || current.savedId != null) return false
        if (current.isEditing && !current.prefilled) return false

        val categoryId = current.categoryId
        val paymentMethodId = current.paymentMethodId
        val (itemList, itemError) = readItems(current.type, current.amountYen)
        val error = when {
            current.amountYen <= 0 -> Res.string.expense_err_amount
            categoryId == null -> Res.string.expense_err_category
            paymentMethodId == null -> Res.string.expense_err_payment
            else -> itemError
        }
        if (error != null || categoryId == null || paymentMethodId == null) {
            // Open the place where it gets fixed.
            _state.update {
                it.copy(saveError = error, detailsOpen = if (error == Res.string.expense_err_amount) false else it.detailsOpen || error == itemError)
            }
            return false
        }

        _state.update { it.copy(saving = true, saveError = null) }
        val merchantText = counterparty.text.toString().trim().ifEmpty { null }
        val memoText = memo.text.toString().trim().ifEmpty { null }
        viewModelScope.launch {
            val result = if (editingId != null) {
                transactions.update(editingId, current.amountYen, categoryId, paymentMethodId, current.occurredOn, merchantText, memoText, itemList)
                    .map { editingId }
            } else {
                transactions.create(current.type, current.amountYen, categoryId, paymentMethodId, current.occurredOn, merchantText, memoText, itemList)
                    .map { it.id.also { id -> offerUndo(id, current) } }
            }
            _state.update {
                when (result) {
                    is ApiResult.Success -> it.copy(saving = false, savedId = result.value)
                    is ApiResult.Failure -> it.copy(saving = false, saveError = result.error.toMessage())
                }
            }
        }
        return true
    }

    private fun offerUndo(id: String, saved: AddTransactionUiState) = undo.offer(
        Res.string.main_added,
        listOf("¥" + saved.amountYen.groupedDigits(), saved.categories.firstOrNull { it.id == saved.categoryId }?.name.orEmpty()),
        undo = {
            transactions.hide(id)
            transactions.commitDelete(id)
        }
    )

    fun addItem() {
        items += ItemFields(nextItemKey++)
        _state.update { it.copy(detailsOpen = true, saveError = null) }
    }

    fun removeItem(key: Long) {
        items.removeAll { it.key == key }
        _state.update { it.copy(saveError = null) }
    }

    /** The items to save, or the first reason they can't be. Income never has any. */
    private fun readItems(type: TransactionType, amountYen: Long): Pair<List<TransactionItem>, StringResource?> {
        if (type == TransactionType.Income) return emptyList<TransactionItem>() to null
        val read = items.filterNot { it.isBlank }.map { it.toItem() }
        read.filterIsInstance<ItemResult.Invalid>().firstOrNull()?.let { return emptyList<TransactionItem>() to it.error }
        val valid = read.map { (it as ItemResult.Valid).item }
        // The amount is what was paid; items may cover part of it, but not more than all of it.
        if (valid.sumOf { it.lineTotalYen } > amountYen) return emptyList<TransactionItem>() to Res.string.items_err_over
        return valid to null
    }

    fun onScanReading() = _state.update { it.copy(scanning = true, detailsOpen = true) }

    fun onScanResult(result: ScanResult) {
        when (result) {
            ScanResult.Cancelled -> _state.update { it.copy(scanning = false) }
            ScanResult.Failed -> _state.update { it.copy(scanning = false, scanNote = ScanNote.Failed) }
            is ScanResult.Read -> applyScan(parseReceipt(assembleLines(result.fragments), today()))
        }
    }

    /** Fills in what the receipt gave and keeps the rest; a receipt is always an expense. */
    private fun applyScan(receipt: ScannedReceipt) {
        if (receipt.isEmpty) {
            _state.update { it.copy(scanning = false, scanNote = ScanNote.NothingRead) }
            return
        }
        receipt.merchant?.let { counterparty.setTextAndPlaceCursorAtEnd(it) }
        if (receipt.items.isNotEmpty()) {
            items.clear()
            receipt.items.forEach { items += ItemFields.from(nextItemKey++, it) }
        }
        val total = receipt.totalYen?.toString()?.takeIf { it.length <= MAX_AMOUNT_DIGITS }
        _state.update {
            val switched = if (it.isIncome && !it.isEditing) {
                it.copy(type = TransactionType.Expense, categoryId = null, paymentMethodId = null)
                    .withCategories(categoryRepository.categories.value)
                    .withPaymentMethods(paymentMethodRepository.paymentMethods.value)
            } else {
                it
            }
            switched.copy(
                amountDigits = total ?: it.amountDigits,
                occurredOn = receipt.date ?: it.occurredOn,
                detailsOpen = true,
                scanning = false,
                saveError = null,
                scanNote = if (total == null) ScanNote.NoTotal else ScanNote.Filled
            )
        }
    }

    fun dismissScanNote() = _state.update { it.copy(scanNote = null) }

    /** Narrows to [AddTransactionUiState.type]'s categories; keeps the pick if it is among them, else the first. */
    private fun AddTransactionUiState.withCategories(list: List<Category>): AddTransactionUiState {
        val ofType = list.filter { it.type == type }
        return copy(
            categories = ofType,
            categoryId = categoryId?.takeIf { id -> ofType.any { it.id == id } } ?: ofType.firstOrNull()?.id
        )
    }

    /** Keeps the pick if it still exists; otherwise income lands in a bank account, then the default method, then the first. */
    private fun AddTransactionUiState.withPaymentMethods(list: List<PaymentMethod>) = copy(
        paymentMethods = list,
        paymentMethodId = paymentMethodId?.takeIf { id -> list.any { it.id == id } }
            ?: (list.firstOrNull { isIncome && it.type == PaymentType.Bank }
                ?: list.firstOrNull { it.isDefault }
                ?: list.firstOrNull())?.id
    )

}
