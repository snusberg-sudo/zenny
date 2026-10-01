package com.faceentry.zenny.ui.expense

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faceentry.zenny.LocalAppContainer

/** [onBack] also runs after a delete. */
@Composable
fun ExpenseDetailRoute(expenseId: String, onBack: () -> Unit, onEdit: () -> Unit) {
    val container = LocalAppContainer.current
    val viewModel: ExpenseDetailViewModel = viewModel {
        ExpenseDetailViewModel(
            expenseId,
            container.expenseRepository,
            container.categoryRepository,
            container.paymentMethodRepository
        )
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.deleted) {
        if (state.deleted) {
            viewModel.onDeletedHandled()
            onBack()
        }
    }

    ExpenseDetailScreen(
        state = state,
        onBack = onBack,
        onEdit = onEdit,
        onDelete = viewModel::requestDelete,
        onConfirmDelete = viewModel::confirmDelete,
        onDismissDelete = viewModel::dismissDelete,
        onRetry = viewModel::retry
    )
}
