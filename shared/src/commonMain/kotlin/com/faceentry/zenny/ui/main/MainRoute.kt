package com.faceentry.zenny.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.faceentry.zenny.LocalAppContainer
import com.faceentry.zenny.ui.components.MainTab
import com.faceentry.zenny.ui.stage.BlockKey
import com.faceentry.zenny.ui.stage.rememberStageState
import kotlinx.datetime.LocalDate

@Composable
fun MainRoute(
    onAdd: () -> Unit,
    onOpen: (String) -> Unit,
    onBills: () -> Unit,
    settings: @Composable () -> Unit
) {
    val container = LocalAppContainer.current
    val vm = viewModel {
        MainViewModel(
            container.transactionRepository, container.categoryRepository, container.paymentMethodRepository,
            container.recurringRepository, container.settingsRepository
        )
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val stage = rememberStageState()

    LaunchedEffect(vm) { snapshotFlow { vm.search.text.toString() }.collect { vm.onSearchChanged() } }
    LifecycleResumeEffect(vm) {
        vm.onResume()
        onPauseOrDispose { }
    }
    // The app may not come back: what can still be undone becomes final now.
    LifecycleStartEffect(container) { onStopOrDispose { container.undoCenter.dismiss() } }
    // Back goes to Home first, then leaves.
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = state.tab != MainTab.Home) { vm.showTab(MainTab.Home) }

    val actions = remember(vm, onAdd, onOpen, onBills) {
        MainActions(
            onTab = vm::showTab,
            onAdd = onAdd,
            onBlock = { key ->
                when (key) {
                    is BlockKey.Entry -> onOpen(key.id)
                    is BlockKey.Group -> {
                        val value = key.id.substringAfter(':')
                        when (key.id.substringBefore(':')) {
                            "cat" -> vm.openActivity(ActivityFilter.OfCategory(value))
                            "pay" -> vm.openActivity(ActivityFilter.OfPayment(value))
                            "bills" -> vm.openActivity(ActivityFilter.Bills)
                            "day" -> vm.showDay(LocalDate.parse(value))
                            "month" -> vm.showMonth(LocalDate.parse("$value-01"))
                            "due" -> onBills()
                        }
                    }
                }
            },
            onMonth = vm::showMonth,
            onMode = vm::setStatsMode,
            onFilter = vm::setFilter,
            onLeft = onBills,
            onRefresh = vm::refresh,
            onRetry = vm::retry
        )
    }
    MainScreen(state, vm.search, stage, actions, settings = settings)
}
