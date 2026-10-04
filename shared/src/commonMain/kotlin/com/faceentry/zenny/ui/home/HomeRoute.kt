package com.faceentry.zenny.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faceentry.zenny.LocalAppContainer

@Composable
fun HomeRoute(
    onAdd: () -> Unit,
    onOpen: (String) -> Unit,
    onSeeAllTransactions: () -> Unit,
    onOpenRecurring: () -> Unit
) {
    val container = LocalAppContainer.current
    val viewModel: HomeViewModel = viewModel {
        HomeViewModel(
            container.transactionRepository,
            container.categoryRepository,
            container.paymentMethodRepository,
            container.recurringRepository
        )
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    HomeScreen(
        state = state,
        onRefresh = viewModel::refresh,
        onRetry = viewModel::retry,
        onAdd = onAdd,
        onOpen = onOpen,
        onSeeAllTransactions = onSeeAllTransactions,
        onOpenRecurring = onOpenRecurring
    )
}
