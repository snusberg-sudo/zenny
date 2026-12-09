package com.faceentry.zenny.ui.main

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.faceentry.zenny.ui.components.quietClick
import com.faceentry.zenny.ui.stage.BlockKey
import com.faceentry.zenny.ui.stage.BlockRect
import com.faceentry.zenny.ui.stage.StageState
import com.faceentry.zenny.ui.theme.InkMotion
import com.faceentry.zenny.ui.theme.ZennyTheme
import com.faceentry.zenny.ui.theme.focusIn
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.pow

/** Gives each open screen its own ViewModels, which live until it has closed and survive rotation. */
internal class OverlayStores : ViewModel() {
    private val owners = mutableMapOf<Long, ViewModelStoreOwner>()

    fun owner(key: Long): ViewModelStoreOwner = owners.getOrPut(key) {
        object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }
    }

    fun clear(key: Long) {
        owners.remove(key)?.viewModelStore?.clear()
    }

    override fun onCleared() {
        owners.values.forEach { it.viewModelStore.clear() }
        owners.clear()
    }
}

/** The block a screen opens out of, if it is one. */
private fun Overlay.block(): BlockKey? = when (this) {
    is Overlay.Purchase -> BlockKey.Entry(id)
    is Overlay.Due -> BlockKey.Group("due:$ruleId:$on")
    Overlay.Categories -> BlockKey.Group("set:cats")
    Overlay.Payments -> BlockKey.Group("set:pays")
    Overlay.Bills -> BlockKey.Group("set:bills")
    Overlay.EditHome -> BlockKey.Group("set:home")
    Overlay.Left, Overlay.Scan, is Overlay.Add, is Overlay.BillForm -> null
}

/**
 * Draws the open screens over the tabs. One grows out of its block on the [stage], or out of the place [line]
 * gives, and shrinks back into wherever that is when it closes; without a place it fades. A closing screen
 * lets taps around it through.
 */
@Composable
fun OverlayHost(
    stack: OverlayStack,
    stage: StageState,
    line: (Overlay) -> BlockRect?,
    content: @Composable (OpenOverlay) -> Unit
) {
    fun block(open: OpenOverlay): BlockKey? =
        listOfNotNull(stack.landings[open.key], open.overlay.block()).firstOrNull { stage.rectInRoot(it) != null }

    val stores = viewModel { OverlayStores() }
    val saved = rememberSaveableStateHolder()
    // What is open, and what is still on its way out.
    val shown = remember { mutableStateListOf<OpenOverlay>() }
    stack.open.forEach { if (it !in shown) shown += it }

    // Screens grown far enough to stand in for their rows; the lowest one hides its row.
    val covering = remember { mutableStateSetOf<Long>() }
    // Read here so a change recomposes; the rows' places are read only in the side effect, never while composing.
    val coveringNow = covering.toSet()
    SideEffect { stage.hidden = hiddenRow(shown.map(::block), coveringNow, shown.map { it.key }) }

    shown.toList().forEach { open ->
        key(open.key) {
            val isOpen = open in stack.open
            val onGone = {
                shown -= open
                covering -= open.key
                stack.landings -= open.key
                stores.clear(open.key)
                saved.removeState(open.key)
            }
            CompositionLocalProvider(LocalViewModelStoreOwner provides stores.owner(open.key)) {
                val page = @Composable { saved.SaveableStateProvider(open.key) { content(open) } }
                // A screen reader only gets the one on top.
                Box(if (open == stack.open.lastOrNull()) Modifier else Modifier.clearAndSetSemantics { }) {
                    if (open.overlay is Overlay.Add) SheetLayer(isOpen, { stack.close(open.key) }, onGone, page)
                    else GrowingLayer(
                        isOpen,
                        { block(open)?.let(stage::rectInRoot) ?: line(open.overlay) },
                        onCovering = { if (it) covering += open.key else covering -= open.key },
                        onGone,
                        page
                    )
                }
            }
        }
    }
}

private fun <T> openSpring(response: Double, damping: Float) =
    spring<T>(dampingRatio = damping, stiffness = (2 * PI / response).pow(2).toFloat())

@Composable
private fun GrowingLayer(
    isOpen: Boolean,
    origin: () -> BlockRect?,
    onCovering: (Boolean) -> Unit,
    onGone: () -> Unit,
    content: @Composable () -> Unit
) {
    val colors = ZennyTheme.graphite
    val still = ZennyTheme.reducedMotion
    var from by remember { mutableStateOf(origin()) }
    // Turning the phone starts this over; a screen that was open is simply there.
    var opened by rememberSaveable { mutableStateOf(false) }
    val grown = remember { Animatable(if (opened) 1f else 0f) }
    val words = remember { Animatable(if (opened) 1f else 0f) }

    // Until it covers its row, the row itself shows through.
    LaunchedEffect(Unit) {
        snapshotFlow { covers(grown.value) }.distinctUntilChanged().collect(onCovering)
    }

    LaunchedEffect(isOpen) {
        if (isOpen) {
            opened = true
            if (still) {
                grown.snapTo(1f)
                words.snapTo(1f)
            } else {
                launch { words.animateTo(1f, tween(380, 140, FastOutSlowInEasing)) }
                grown.animateTo(1f, openSpring(.44, .94f))
            }
        } else {
            // The row may have moved, or be gone.
            from = origin()
            if (!still) {
                launch { words.animateTo(0f, tween(140, easing = FastOutSlowInEasing)) }
                grown.animateTo(0f, if (from == null) tween(200) else openSpring(.40, .95f))
            }
            onGone()
        }
    }

    Box(Modifier.fillMaxSize().then(if (isOpen) Modifier.pointerInput(Unit) { } else Modifier)) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val t = grown.value
                    val start = from
                    if (start == null) {
                        alpha = t.coerceIn(0f, 1f)
                        return@graphicsLayer
                    }
                    alpha = windowAlpha(t)
                    val x = between(start.x * density, 0f, t)
                    val y = between(start.y * density, 0f, t)
                    translationX = x
                    translationY = y
                    shape = Window(
                        between(start.w * density, size.width, t),
                        between(start.h * density, size.height, t),
                        between(start.r * density, 0f, t)
                    )
                    clip = true
                }
                .drawBehind { drawRect(if (from == null) colors.paper else lerp(colors.tile, colors.paper, grown.value.coerceIn(0f, 1f))) }
        ) {
            Box(Modifier.fillMaxSize().focusIn { words.value }) { content() }
        }
    }
}

/** Unlike a fade, a spring may go a little past the end. */
private fun between(from: Float, to: Float, t: Float) = from + (to - from) * t

/** The part of the screen that can be seen while it grows. */
private class Window(private val width: Float, private val height: Float, private val corner: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) =
        Outline.Rounded(RoundRect(0f, 0f, max(0f, width), max(0f, height), CornerRadius(max(0f, corner))))
}

@Composable
private fun SheetLayer(isOpen: Boolean, onClose: () -> Unit, onGone: () -> Unit, content: @Composable () -> Unit) {
    val colors = ZennyTheme.graphite
    val still = ZennyTheme.reducedMotion
    var opened by rememberSaveable { mutableStateOf(false) }
    val up = remember { Animatable(if (opened) 1f else 0f) }
    LaunchedEffect(isOpen) {
        opened = true
        if (still) up.snapTo(if (isOpen) 1f else 0f)
        else {
            // The sheet's first frames go on composing it; start the clock once it can move.
            if (isOpen && up.value < 1f) repeat(2) { withFrameNanos { } }
            up.animateTo(if (isOpen) 1f else 0f, if (isOpen) tween(460, easing = InkMotion.SheetIn) else tween(340, easing = InkMotion.SheetOut))
        }
        if (!isOpen) onGone()
    }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                // The sheet has its own Close button for a screen reader.
                .clearAndSetSemantics { }
                .then(if (isOpen) Modifier.quietClick(onClick = onClose) else Modifier)
                .graphicsLayer { alpha = up.value }
                .background(colors.dim)
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 8.dp)
                .fillMaxWidth()
                .graphicsLayer { translationY = (1 - up.value) * size.height * 1.02f }
                .background(colors.paper, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .pointerInput(Unit) { }
        ) { content() }
    }
}
