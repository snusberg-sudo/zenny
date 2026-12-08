package com.faceentry.zenny.ui.transaction

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faceentry.zenny.LocalAppContainer

/** [onBack] also runs after a delete. */
@Composable
fun TransactionDetailRoute(transactionId: String, onBack: () -> Unit, onEdit: () -> Unit) {
    val container = LocalAppContainer.current
    val viewModel: TransactionDetailViewModel = viewModel {
        TransactionDetailViewModel(
            transactionId,
            container.transactionRepository,
            container.categoryRepository,
            container.paymentMethodRepository,
            container.undoCenter
        )
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.deleted) {
        if (state.deleted) {
            viewModel.onDeletedHandled()
            onBack()
        }
    }

    TransactionDetailScreen(state, onBack, onEdit, viewModel::delete, viewModel::retry)
}
