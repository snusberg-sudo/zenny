package com.faceentry.zenny.ui.expense

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faceentry.zenny.LocalAppContainer
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** [onDone] leaves the screen, after a save or when closed. With [expenseId] the form edits that expense. */
@Composable
fun AddExpenseRoute(onDone: () -> Unit, expenseId: String? = null) {
    val container = LocalAppContainer.current
    val viewModel: AddExpenseViewModel = viewModel {
        AddExpenseViewModel(
            container.expenseRepository,
            container.categoryRepository,
            container.paymentMethodRepository,
            editingId = expenseId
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

    AddExpenseScreen(
        state = state,
        today = today,
        merchant = viewModel.merchant,
        memo = viewModel.memo,
        onClose = onDone,
        onOpenKeypad = viewModel::openKeypad,
        onCloseKeypad = viewModel::closeKeypad,
        onKey = viewModel::onKey,
        onSelectCategory = viewModel::selectCategory,
        onSelectPaymentMethod = viewModel::selectPaymentMethod,
        onOpenDatePicker = viewModel::openDatePicker,
        onRetry = viewModel::retry,
        onSave = viewModel::save
    )

    if (state.datePickerOpen) {
        SpentOnDatePicker(
            selected = state.spentOn,
            today = today,
            onPick = viewModel::setDate,
            onDismiss = viewModel::dismissDatePicker
        )
    }
}
