package com.faceentry.zenny.ui.scan

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faceentry.zenny.LocalAppContainer
import com.faceentry.zenny.data.receipt.ScannedReceipt
import com.faceentry.zenny.ui.components.CloseButton
import com.faceentry.zenny.ui.components.MainButton
import com.faceentry.zenny.ui.components.QuietButton
import com.faceentry.zenny.ui.components.RollingYen
import com.faceentry.zenny.ui.components.Swap
import com.faceentry.zenny.ui.components.dateStyle
import com.faceentry.zenny.ui.components.fullDate
import com.faceentry.zenny.ui.components.quietClick
import com.faceentry.zenny.ui.components.withJapaneseLineBreaks
import com.faceentry.zenny.ui.figure.FigureKind
import com.faceentry.zenny.ui.figure.HairlineFigure
import com.faceentry.zenny.ui.theme.ZennyTheme
import com.faceentry.zenny.ui.theme.focusIn
import com.faceentry.zenny.ui.theme.inkTween
import com.faceentry.zenny.ui.transaction.AddActions
import com.faceentry.zenny.ui.transaction.AddTransactionUiState
import com.faceentry.zenny.ui.transaction.AddTransactionViewModel
import com.faceentry.zenny.ui.transaction.AmountKeys
import com.faceentry.zenny.ui.transaction.ItemFields
import com.faceentry.zenny.ui.transaction.ItemRows
import com.faceentry.zenny.ui.transaction.PickRows
import com.faceentry.zenny.ui.transaction.SaveButton
import com.faceentry.zenny.ui.transaction.TextAction
import com.faceentry.zenny.ui.transaction.TransactionDatePicker
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.expense_amount_edit
import zenny.shared.generated.resources.expense_date_pick
import zenny.shared.generated.resources.main_shop
import zenny.shared.generated.resources.scan_again
import zenny.shared.generated.resources.scan_check
import zenny.shared.generated.resources.scan_no_total
import zenny.shared.generated.resources.scan_nothing
import zenny.shared.generated.resources.scan_reading
import zenny.shared.generated.resources.scan_show_items
import zenny.shared.generated.resources.scan_type
import zenny.shared.generated.resources.scan_unavailable
import kotlin.math.PI
import kotlin.math.pow
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/** The quickest a receipt is read, so the sweep is seen rather than flashes. */
private val ShortestSweep = 600.milliseconds
private val FoundFor = 950.milliseconds

/** [onSaving] gets the day just before the entry is sent, [onDone] its id. */
@Composable
fun ScanRoute(onClose: () -> Unit, onSaving: (LocalDate) -> Unit, onDone: (String) -> Unit) {
    val container = LocalAppContainer.current
    val form = viewModel {
        AddTransactionViewModel(container.transactionRepository, container.categoryRepository, container.paymentMethodRepository, container.undoCenter)
    }
    val vm = viewModel { ScanViewModel(form::fill) }
    val state by vm.state.collectAsStateWithLifecycle()
    val entry by form.state.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
    val scanner = rememberReceiptScanner(onReading = vm::onReading, onResult = vm::onResult)

    LaunchedEffect(state.attempt) { if (vm.takeAttempt()) scanner.scan() }
    LaunchedEffect(state.stage) { if (state.stage == ScanStage.Closed) onClose() }
    LaunchedEffect(entry.savedId) {
        val id = entry.savedId ?: return@LaunchedEffect
        // The list behind lays its new row out first; this screen closes into it.
        repeat(2) { withFrameNanos { } }
        onDone(id)
    }

    val actions = remember(form, onClose, onSaving) {
        AddActions(
            onClose = onClose,
            onKey = form::onKey,
            onAmount = {
                focus.clearFocus()
                form.openKeypad()
            },
            onDetails = form::toggleDetails,
            onCategory = form::selectCategory,
            onPayment = form::selectPaymentMethod,
            onDate = {
                focus.clearFocus()
                form.openDatePicker()
            },
            onAddItem = form::addItem,
            onRemoveItem = form::removeItem,
            onRetry = form::retry,
            onSave = {
                focus.clearFocus()
                if (form.save()) onSaving(form.state.value.occurredOn)
            }
        )
    }
    ScanScreen(state, entry, form.counterparty, form.items, actions, vm::again)

    if (entry.datePickerOpen) TransactionDatePicker(entry.occurredOn, today, form::setDate, form::dismissDatePicker)
}

@Composable
fun ScanScreen(
    state: ScanUiState,
    entry: AddTransactionUiState,
    shop: TextFieldState,
    items: List<ItemFields>,
    actions: AddActions,
    onAgain: () -> Unit
) = Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets(bottom = 24.dp)))) {
    val still = ZennyTheme.reducedMotion
    Row(Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 20.dp), Arrangement.End) { CloseButton(actions.onClose, Modifier.offset(x = 12.dp)) }

    val stage = state.stage
    val review = stage as? ScanStage.Review
    // What was read shows on the receipt for a moment, then flies into the form.
    var found by remember { mutableStateOf<ScannedReceipt?>(null) }
    var checking by rememberSaveable { mutableStateOf(false) }
    val places = remember { mutableMapOf<String, Rect>() }
    val reading = stage == ScanStage.Camera || stage == ScanStage.Reading
    val since = remember(reading) { TimeSource.Monotonic.markNow() }
    LaunchedEffect(review != null) {
        if (review == null) {
            checking = false
            found = null
        } else if (!checking) {
            if (!still) {
                delay(ShortestSweep - since.elapsedNow())
                found = state.receipt
                delay(FoundFor)
            }
            checking = true
        }
    }

    when {
        stage == ScanStage.NothingRead || stage == ScanStage.Unavailable -> Sorry(stage == ScanStage.NothingRead, actions.onClose, onAgain)
        else -> Box(Modifier.fillMaxSize()) {
            val gone by animateFloatAsState(if (checking) 1f else 0f, inkTween(320, FastOutSlowInEasing))
            if (gone < 1f) {
                Column(
                    Modifier.align(Alignment.Center).padding(bottom = 44.dp).graphicsLayer { alpha = 1 - gone },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ReceiptDrawing(found, sweeping = found == null && stage != ScanStage.Camera, places)
                    Text(
                        if (stage == ScanStage.Camera) "" else stringResource(Res.string.scan_reading),
                        Modifier.padding(top = 28.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        ZennyTheme.graphite.soft,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
            if (review != null && checking) Review(review, entry, shop, items, actions, places)
        }
    }
}

@Composable
private fun Sorry(canRetry: Boolean, onType: () -> Unit, onAgain: () -> Unit) = Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), Arrangement.spacedBy(10.dp)) {
    Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            HairlineFigure(FigureKind.Scanner, Modifier.width(300.dp))
            Text(
                stringResource(if (canRetry) Res.string.scan_nothing else Res.string.scan_unavailable).withJapaneseLineBreaks(),
                Modifier.semantics { heading() },
                ZennyTheme.graphite.ink,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
        }
    }
    if (canRetry) {
        QuietButton(stringResource(Res.string.scan_type), onType)
        MainButton(stringResource(Res.string.scan_again), onAgain)
    } else {
        MainButton(stringResource(Res.string.scan_type), onType)
    }
}

@Composable
private fun Review(
    review: ScanStage.Review,
    entry: AddTransactionUiState,
    shop: TextFieldState,
    items: List<ItemFields>,
    actions: AddActions,
    places: Map<String, Rect>
) = Column(Modifier.fillMaxSize()) {
    val colors = ZennyTheme.graphite
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
        val shopLabel = stringResource(Res.string.main_shop)
        val shopStyle = MaterialTheme.typography.titleLarge.copy(color = colors.ink)
        BasicTextField(
            shop,
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).land(places[SHOP], 0).heightIn(min = 44.dp).semantics { contentDescription = shopLabel },
            textStyle = shopStyle,
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(colors.ink),
            decorator = { inner ->
                Box(Modifier.fillMaxWidth(), Alignment.CenterStart) {
                    if (shop.text.isEmpty()) Text(shopLabel, style = shopStyle, color = colors.soft)
                    inner()
                }
            }
        )
        Box(Modifier.padding(horizontal = 20.dp).land(places[TOTAL], 60).quietClick(stringResource(Res.string.expense_amount_edit), onClick = actions.onAmount)) {
            RollingYen(entry.amountYen)
        }
        Box(
            Modifier.padding(horizontal = 20.dp).land(places[DATE], 30).heightIn(min = 44.dp)
                .quietClick(stringResource(Res.string.expense_date_pick), onClick = actions.onDate),
            Alignment.CenterStart
        ) { Text(entry.occurredOn.fullDate(dateStyle()), color = colors.soft, style = MaterialTheme.typography.bodyLarge) }

        Box(Modifier.settle(260)) { PickRows(entry, actions.onCategory, actions.onPayment, actions.onRetry) }
        Spacer(Modifier.height(10.dp))
        Swap(entry.detailsOpen, Modifier.fillMaxWidth(), Alignment.TopCenter) { open ->
            if (open) {
                Box(Modifier.padding(horizontal = 20.dp).land(places[itemLine(0)], 90)) { ItemRows(items, entry.amountYen, actions.onAddItem, actions.onRemoveItem) }
            } else {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    if (items.isNotEmpty()) TextAction(stringResource(Res.string.scan_show_items), actions.onDetails, Modifier.offset(x = (-12).dp))
                    AmountKeys(actions.onKey, actions.onSave)
                }
            }
        }
    }
    Column(Modifier.settle(360)) {
        if (entry.saveError == null) {
            Text(
                stringResource(if (review.needsTotal && entry.amountYen == 0L) Res.string.scan_no_total else Res.string.scan_check).withJapaneseLineBreaks(),
                Modifier.padding(horizontal = 20.dp, vertical = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                colors.soft,
                style = MaterialTheme.typography.bodySmall
            )
        }
        SaveButton(entry, actions.onSave, Modifier.padding(horizontal = 20.dp))
    }
}

/** Comes into focus after [wait] milliseconds. */
@Composable
private fun Modifier.settle(wait: Int): Modifier {
    val shown = remember { Animatable(0f) }
    val spec = inkTween<Float>(400, FastOutSlowInEasing, wait)
    LaunchedEffect(Unit) { shown.animateTo(1f, spec) }
    return focusIn { shown.value }
}

/** Flies here from the line it was on the receipt, [from] in the root; without one it just comes into focus. */
@Composable
private fun Modifier.land(from: Rect?, wait: Int): Modifier {
    if (from == null || ZennyTheme.reducedMotion) return settle(wait)
    val flown = rememberSaveable { mutableStateOf(false) }
    val t = remember { Animatable(if (flown.value) 1f else 0f) }
    var home by remember { mutableStateOf<Rect?>(null) }
    LaunchedEffect(Unit) {
        flown.value = true
        delay(wait.milliseconds)
        t.animateTo(1f, spring(.86f, (2 * PI / .56).pow(2).toFloat()))
    }
    return onGloballyPositioned { if (home == null) home = Rect(it.positionInRoot(), it.size.toSize()) }
        .graphicsLayer {
            val to = home
            if (to == null) {
                alpha = 0f
                return@graphicsLayer
            }
            val left = 1 - t.value
            transformOrigin = TransformOrigin(0f, 0f)
            translationX = (from.left - to.left) * left
            translationY = (from.top - to.top) * left
            // Only as far as the first line's height: a list keeps its shape.
            val scale = 1 + ((from.height / to.height).coerceIn(.5f, 1f) - 1) * left
            scaleX = scale
            scaleY = scale
        }
}
