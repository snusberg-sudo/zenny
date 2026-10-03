package com.faceentry.zenny.ui.transaction

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faceentry.zenny.LocalAppContainer
import kotlinx.coroutines.flow.merge
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

@Composable
fun TransactionListRoute(onAdd: () -> Unit, onOpen: (String) -> Unit) {
    val container = LocalAppContainer.current
    val viewModel: TransactionListViewModel = viewModel {
        TransactionListViewModel(container.transactionRepository, container.categoryRepository, container.paymentMethodRepository)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }

    LaunchedEffect(viewModel) {
        snapshotFlow { viewModel.search.text }
            .collect { viewModel.onSearchChanged() }
    }
    LaunchedEffect(viewModel) {
        merge(snapshotFlow { viewModel.minAmount.text }, snapshotFlow { viewModel.maxAmount.text })
            .collect { viewModel.onAmountsChanged() }
    }

    TransactionListScreen(
        state = state,
        search = viewModel.search,
        today = today,
        onRefresh = viewModel::refresh,
        onRetry = viewModel::retry,
        onAdd = onAdd,
        onOpen = onOpen,
        onSelectType = viewModel::selectType,
        onOpenFilters = viewModel::openFilters,
        onToggleCategory = viewModel::toggleCategory,
        onTogglePaymentMethod = viewModel::togglePaymentMethod,
        onClearDateRange = viewModel::clearDateRange,
        onClearAmounts = viewModel::clearAmounts,
        onResetFilters = viewModel::resetFilters
    )

    if (state.filterSheetOpen) {
        TransactionFilterSheet(
            filter = state.filter,
            categories = state.categories,
            paymentMethods = state.paymentMethods,
            minAmount = viewModel.minAmount,
            maxAmount = viewModel.maxAmount,
            shownCount = state.shownCount,
            onToggleCategory = viewModel::toggleCategory,
            onTogglePaymentMethod = viewModel::togglePaymentMethod,
            onSelectRange = viewModel::selectRange,
            onReset = viewModel::resetFilters,
            onDismiss = viewModel::closeFilters
        )
    }

    if (state.rangePickerOpen) {
        TransactionRangePicker(
            start = state.filter.customStart,
            end = state.filter.customEnd,
            today = today,
            onPick = viewModel::setCustomRange,
            onDismiss = viewModel::dismissRangePicker
        )
    }
}
