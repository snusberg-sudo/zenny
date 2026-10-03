package com.faceentry.zenny.ui.stats

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faceentry.zenny.LocalAppContainer

@Composable
fun StatsRoute() {
    val container = LocalAppContainer.current
    val viewModel: StatsViewModel = viewModel {
        StatsViewModel(container.transactionRepository, container.categoryRepository)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    StatsScreen(
        state = state,
        onPreviousMonth = viewModel::showPreviousMonth,
        onNextMonth = viewModel::showNextMonth,
        onPickMonth = viewModel::showMonth,
        onRefresh = viewModel::refresh,
        onRetry = viewModel::retry
    )
}
