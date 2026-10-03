package com.faceentry.zenny.ui.transaction

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faceentry.zenny.LocalAppContainer
import com.faceentry.zenny.ui.scan.rememberReceiptScanner
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** [onDone] leaves the screen, after a save or when closed. With [transactionId] the form edits that transaction. */
@Composable
fun AddTransactionRoute(onDone: () -> Unit, transactionId: String? = null) {
    val container = LocalAppContainer.current
    val viewModel: AddTransactionViewModel = viewModel {
        AddTransactionViewModel(
            container.transactionRepository,
            container.categoryRepository,
            container.paymentMethodRepository,
            editingId = transactionId
        )
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
    val scanner = rememberReceiptScanner(onReading = viewModel::onScanReading, onResult = viewModel::onScanResult)

    LaunchedEffect(state.saved) {
        if (state.saved) {
            viewModel.onSavedHandled()
            onDone()
        }
    }

    AddTransactionScreen(
        state = state,
        today = today,
        counterparty = viewModel.counterparty,
        memo = viewModel.memo,
        items = viewModel.items,
        onClose = onDone,
        onOpenKeypad = viewModel::openKeypad,
        onCloseKeypad = viewModel::closeKeypad,
        onKey = viewModel::onKey,
        onSelectType = viewModel::selectType,
        onSelectCategory = viewModel::selectCategory,
        onSelectPaymentMethod = viewModel::selectPaymentMethod,
        onOpenDatePicker = viewModel::openDatePicker,
        onAddItem = viewModel::addItem,
        onRemoveItem = viewModel::removeItem,
        onScan = scanner::scan,
        onDismissScanNote = viewModel::dismissScanNote,
        onRetry = viewModel::retry,
        onSave = viewModel::save
    )

    if (state.datePickerOpen) {
        TransactionDatePicker(
            selected = state.occurredOn,
            today = today,
            onPick = viewModel::setDate,
            onDismiss = viewModel::dismissDatePicker
        )
    }
}
