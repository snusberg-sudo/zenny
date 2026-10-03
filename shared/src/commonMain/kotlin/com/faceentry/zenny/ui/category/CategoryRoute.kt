package com.faceentry.zenny.ui.category

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faceentry.zenny.LocalAppContainer

@Composable
fun CategoryRoute(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val viewModel: CategoryViewModel = viewModel { CategoryViewModel(container.categoryRepository) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        snapshotFlow { viewModel.draftName.text }
            .collect { viewModel.onNameEdited() }
    }

    CategoryScreen(
        state = state,
        onBack = onBack,
        onSelectType = viewModel::selectType,
        onAdd = viewModel::startNew,
        onEdit = viewModel::startEdit,
        onRetry = viewModel::retry
    )

    state.draft?.let { draft ->
        CategoryEditSheet(
            name = viewModel.draftName,
            draft = draft,
            saving = state.saving,
            error = state.saveError,
            onColorChange = viewModel::setDraftColor,
            onIconChange = viewModel::setDraftIcon,
            onDismiss = viewModel::dismissDraft,
            onSave = viewModel::save
        )
    }
}
