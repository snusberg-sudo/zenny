package com.faceentry.zenny.ui.recurring

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faceentry.zenny.LocalAppContainer

@Composable
fun RecurringRoute(onBack: () -> Unit, onAdd: () -> Unit, onOpen: (String) -> Unit) {
    val container = LocalAppContainer.current
    val viewModel: RecurringViewModel = viewModel {
        RecurringViewModel(container.recurringRepository, container.categoryRepository)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    RecurringScreen(
        state = state,
        onBack = onBack,
        onAdd = onAdd,
        onOpen = onOpen,
        onLog = viewModel::log,
        onRetry = viewModel::retry
    )
}
