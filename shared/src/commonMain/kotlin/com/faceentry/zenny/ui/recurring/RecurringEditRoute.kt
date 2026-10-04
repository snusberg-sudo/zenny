package com.faceentry.zenny.ui.recurring

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faceentry.zenny.LocalAppContainer
import com.faceentry.zenny.ui.transaction.TransactionDatePicker
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** [onDone] leaves the screen, after a save or delete or when closed. With [recurringId] the form edits that one. */
@Composable
fun RecurringEditRoute(onDone: () -> Unit, recurringId: String? = null) {
    val container = LocalAppContainer.current
    val viewModel: RecurringEditViewModel = viewModel {
        RecurringEditViewModel(
            container.recurringRepository,
            container.categoryRepository,
            container.paymentMethodRepository,
            editingId = recurringId
        )
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }

    LaunchedEffect(state.saved) {
        if (state.saved) {
            viewModel.onSavedHandled()
            onDone()
        }
    }
    LaunchedEffect(viewModel) {
        snapshotFlow { viewModel.name.text }
            .collect { viewModel.onNameEdited() }
    }

    RecurringEditScreen(
        state = state,
        name = viewModel.name,
        onClose = onDone,
        onOpenKeypad = viewModel::openKeypad,
        onCloseKeypad = viewModel::closeKeypad,
        onKey = viewModel::onKey,
        onSelectType = viewModel::selectType,
        onSelectFrequency = viewModel::selectFrequency,
        onSelectCategory = viewModel::selectCategory,
        onSelectPaymentMethod = viewModel::selectPaymentMethod,
        onOpenDatePicker = viewModel::openDatePicker,
        onRemindChange = viewModel::setRemind,
        onActiveChange = viewModel::setActive,
        onDelete = viewModel::openDeleteConfirm,
        onDismissDelete = viewModel::dismissDeleteConfirm,
        onConfirmDelete = viewModel::confirmDelete,
        onRetry = viewModel::retry,
        onSave = viewModel::save
    )

    if (state.datePickerOpen) {
        TransactionDatePicker(
            selected = state.date,
            today = today,
            onPick = viewModel::setDate,
            onDismiss = viewModel::dismissDatePicker,
            allowFuture = true
        )
    }
}
