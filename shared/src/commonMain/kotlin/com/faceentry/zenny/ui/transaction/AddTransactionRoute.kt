package com.faceentry.zenny.ui.transaction

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalFocusManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.faceentry.zenny.LocalAppContainer
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/**
 * With [editId] the sheet edits that entry. [onSaving] gets the day and the button a new entry's row will come
 * out of, just before it is sent; [onFailed] means it won't.
 */
@Composable
fun AddTransactionRoute(
    editId: String?,
    income: Boolean,
    isOpen: Boolean,
    onClose: () -> Unit,
    onScan: (LayoutCoordinates) -> Unit,
    onSaving: (LocalDate, LayoutCoordinates?) -> Unit,
    onFailed: () -> Unit
) {
    val container = LocalAppContainer.current
    val vm = viewModel {
        AddTransactionViewModel(
            container.transactionRepository, container.categoryRepository, container.paymentMethodRepository, container.undoCenter,
            editingId = editId, startAsIncome = income
        )
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
    val focus = LocalFocusManager.current
    val button = remember { arrayOfNulls<LayoutCoordinates>(1) }

    LaunchedEffect(state.savedId) { if (state.savedId != null) onClose() }
    LaunchedEffect(state.saveError) { if (state.saveError != null) onFailed() }
    // Back leaves the details first, unless the sheet opened with them.
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = isOpen && state.detailsOpen && editId == null) { vm.openKeypad() }

    val actions = remember(vm, onClose, onScan, onSaving) {
        AddActions(
            onClose = onClose,
            onScan = onScan,
            onType = vm::selectType,
            onKey = vm::onKey,
            onAmount = {
                focus.clearFocus()
                vm.openKeypad()
            },
            onDetails = {
                focus.clearFocus()
                vm.toggleDetails()
            },
            onCategory = vm::selectCategory,
            onPayment = vm::selectPaymentMethod,
            onDate = {
                focus.clearFocus()
                vm.openDatePicker()
            },
            onAddItem = vm::addItem,
            onRemoveItem = vm::removeItem,
            onRetry = vm::retry,
            onSave = {
                focus.clearFocus()
                if (vm.save() && editId == null) onSaving(vm.state.value.occurredOn, button[0])
            },
            onButtonPlaced = { button[0] = it }
        )
    }
    AddSheet(state, today, vm.counterparty, vm.memo, vm.items, actions)

    if (state.datePickerOpen) TransactionDatePicker(state.occurredOn, today, vm::setDate, vm::dismissDatePicker)
}
