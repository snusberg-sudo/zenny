package com.faceentry.zenny.ui.main

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.faceentry.zenny.LocalAppContainer
import com.faceentry.zenny.data.domain.PaydayBudget
import com.faceentry.zenny.ui.components.MainTab
import com.faceentry.zenny.ui.components.UndoBar
import com.faceentry.zenny.ui.recurring.DueRoute
import com.faceentry.zenny.ui.scan.ScanRoute
import com.faceentry.zenny.ui.settings.EditHomeScreen
import com.faceentry.zenny.ui.stage.BlockKey
import com.faceentry.zenny.ui.stage.BlockRect
import com.faceentry.zenny.ui.stage.rememberStageState
import com.faceentry.zenny.ui.theme.ZennyTheme
import com.faceentry.zenny.ui.transaction.AddTransactionRoute
import com.faceentry.zenny.ui.transaction.TransactionDetailRoute
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

@Composable
fun MainRoute(
    onCategories: () -> Unit,
    onPayments: () -> Unit,
    onBills: () -> Unit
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
    val scope = rememberCoroutineScope()

    LaunchedEffect(vm) { snapshotFlow { vm.search.text.toString() }.collect { vm.onSearchChanged() } }
    LifecycleResumeEffect(vm) {
        vm.onResume()
        onPauseOrDispose { }
    }
    // The app may not come back: what can still be undone becomes final now.
    LifecycleStartEffect(container) { onStopOrDispose { container.undoCenter.dismiss() } }
    // Back goes to Home first, then leaves.
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = state.tab != MainTab.Home) { vm.showTab(MainTab.Home) }

    val overlays = rememberOverlayStack()
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = overlays.open.isNotEmpty()) { overlays.closeTop() }
    val undo = container.undoCenter
    val message by undo.message.collectAsStateWithLifecycle()
    // With nothing to show the screen says it; otherwise this does.
    LaunchedEffect(state.error) { state.error?.let { if (state.hasEntries) undo.say(it) } }
    val leftLine = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val scanButton = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val density = LocalDensity.current.density
    val ink = ZennyTheme.graphite.ink

    val actions = remember(vm, onBills) {
        MainActions(
            onTab = vm::showTab,
            onAdd = {
                undo.dismiss()
                overlays.push(Overlay.Add())
            },
            onBlock = { key ->
                when (key) {
                    is BlockKey.Entry -> overlays.push(Overlay.Purchase(key.id))
                    is BlockKey.Group -> {
                        val value = key.id.substringAfter(':')
                        when (key.id.substringBefore(':')) {
                            "cat" -> vm.openActivity(ActivityFilter.OfCategory(value))
                            "pay" -> vm.openActivity(ActivityFilter.OfPayment(value))
                            "bills" -> vm.openActivity(ActivityFilter.Bills)
                            "day" -> vm.showDay(LocalDate.parse(value))
                            "month" -> vm.showMonth(LocalDate.parse("$value-01"))
                            "set" -> when (value) {
                                "cats" -> onCategories()
                                "pays" -> onPayments()
                                "bills" -> onBills()
                                "home" -> overlays.push(Overlay.EditHome)
                                "out" -> scope.launch { container.authRepository.signOut() }
                            }
                            "due" -> overlays.push(Overlay.Due(value.substringBeforeLast(':'), LocalDate.parse(value.substringAfterLast(':'))))
                        }
                    }
                }
            },
            onMonth = vm::showMonth,
            onMode = vm::setStatsMode,
            onFilter = vm::setFilter,
            onLeft = {
                when (val budget = vm.state.value.budget) {
                    is PaydayBudget.Left -> overlays.push(Overlay.Left)
                    is PaydayBudget.AskReceived -> overlays.push(Overlay.Due(budget.ruleId, budget.dueOn))
                    else -> onBills()
                }
            },
            onLanguage = vm::setLanguage,
            onTheme = vm::setTheme,
            onLeftPlaced = { leftLine[0] = it },
            onRefresh = vm::refresh,
            onRetry = vm::retry
        )
    }
    Box(Modifier.fillMaxSize()) {
        // Out of reach for a screen reader while something covers it.
        Box(if (overlays.open.isEmpty()) Modifier else Modifier.clearAndSetSemantics { }) {
            MainScreen(state, vm.search, stage, actions, adding = overlays.open.any { it.overlay == Overlay.Add() })
        }
        OverlayHost(
            overlays,
            stage,
            line = {
                when (it) {
                    Overlay.Left, is Overlay.Due -> leftLine[0]?.rectInRoot(density)
                    Overlay.Scan -> scanButton[0]?.rectInRoot(density, corner = 12f)
                    else -> null
                }
            }
        ) { open ->
            val close = { overlays.close(open.key) }
            when (val page = open.overlay) {
                is Overlay.Purchase -> TransactionDetailRoute(page.id, onBack = close, onEdit = { overlays.push(Overlay.Add(editId = page.id)) })
                is Overlay.Due -> DueRoute(page.ruleId, page.on, close) { id -> overlays.close(open.key, id?.let { BlockKey.Entry(it) }) }
                Overlay.Left -> LeftScreen(state.budget, close)
                is Overlay.Add -> AddTransactionRoute(
                    page.editId, page.income,
                    isOpen = open in overlays.open,
                    onClose = close,
                    onScan = {
                        scanButton[0] = it
                        overlays.push(Overlay.Scan)
                    },
                    onSaving = { day, button ->
                        vm.reveal(day)
                        stage.growNextFrom(button?.rectInRoot(density, corner = 16f), ink)
                    },
                    onFailed = { stage.growNextFrom(null, ink) }
                )
                Overlay.EditHome -> EditHomeScreen(state.home, vm::setHome, close)
                Overlay.Scan -> ScanRoute(close, vm::reveal) { id -> overlays.closeAll(BlockKey.Entry(id)) }
                else -> Unit
            }
        }
        UndoBar(
            message,
            undo::undo,
            Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets(bottom = 18.dp)))
                .padding(start = 20.dp, end = 20.dp, bottom = 76.dp)
        )
    }
}

/** In dp, like [com.faceentry.zenny.ui.stage.StageState.rectInRoot]. */
internal fun LayoutCoordinates.rectInRoot(density: Float, corner: Float = 8f): BlockRect? {
    if (!isAttached) return null
    val at = positionInRoot()
    return BlockRect(at.x / density, at.y / density, size.width / density, size.height / density, corner)
}
