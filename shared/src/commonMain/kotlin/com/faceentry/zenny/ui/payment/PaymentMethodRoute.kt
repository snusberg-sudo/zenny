package com.faceentry.zenny.ui.payment

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faceentry.zenny.LocalAppContainer

@Composable
fun PaymentMethodRoute(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val viewModel: PaymentMethodViewModel = viewModel { PaymentMethodViewModel(container.paymentMethodRepository) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        snapshotFlow { viewModel.draftName.text }
            .collect { viewModel.onNameEdited() }
    }

    PaymentMethodScreen(
        state = state,
        onBack = onBack,
        onAdd = viewModel::startNew,
        onEdit = viewModel::startEdit,
        onRetry = viewModel::retry
    )

    state.draft?.let { draft ->
        PaymentMethodEditSheet(
            name = viewModel.draftName,
            note = viewModel.draftNote,
            draft = draft,
            saving = state.saving,
            error = state.saveError,
            onTypeChange = viewModel::setDraftType,
            onDefaultChange = viewModel::setDraftDefault,
            onDismiss = viewModel::dismissDraft,
            onSave = viewModel::save
        )
    }
}
