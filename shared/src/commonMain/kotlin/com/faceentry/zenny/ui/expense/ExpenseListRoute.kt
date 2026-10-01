package com.faceentry.zenny.ui.expense

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faceentry.zenny.LocalAppContainer
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

@Composable
fun ExpenseListRoute(onAdd: () -> Unit, onOpen: (String) -> Unit) {
    val container = LocalAppContainer.current
    val viewModel: ExpenseListViewModel = viewModel {
        ExpenseListViewModel(container.expenseRepository, container.categoryRepository, container.paymentMethodRepository)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }

    LaunchedEffect(viewModel) {
        snapshotFlow { viewModel.search.text }
            .collect { viewModel.onSearchChanged() }
    }

    ExpenseListScreen(
        state = state,
        search = viewModel.search,
        today = today,
        onRefresh = viewModel::refresh,
        onRetry = viewModel::retry,
        onAdd = onAdd,
        onOpen = onOpen
    )
}
