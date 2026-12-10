package com.faceentry.zenny.ui.stage

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.faceentry.zenny.ui.category.categoryIcon
import com.faceentry.zenny.ui.figure.HairlineFigure
import com.faceentry.zenny.ui.theme.GraphiteColors
import com.faceentry.zenny.ui.theme.ZennyTheme
import org.jetbrains.compose.resources.painterResource

/** Space left and right of the content. */
const val STAGE_EDGE = 20f

/** How far past the screen things are kept ready, and how often that is looked at again, in dp. */
private const val AHEAD = 240f
private const val CHUNK = 120f

/** Rows are a fixed 60dp, so their text only grows this much with the phone's font size. */
private const val MAX_FONT_SCALE = 1.3f

/** Where the blocks are, for screens that open out of one. */
@Stable
class StageState(closed: Boolean = false) {
    internal val engine = StageEngine()
    internal var scroll: ScrollState? = null
    internal var coordinates: LayoutCoordinates? = null
    internal var density = 1f

    /** Goes up on every animated frame. Only drawing reads it, so moving blocks never recompose. */
    internal var frame by mutableIntStateOf(0)

    /** Left out of the drawing while a screen that grew out of it stands in for it. */
    var hidden: BlockKey? by mutableStateOf(null)

    /** Nothing is on the stage until [burst], or since [gather]. */
    var closed by mutableStateOf(closed)
        private set

    val isPlaced: Boolean get() = coordinates?.isAttached == true

    /** The blocks come out of [from], which is given like [rectInRoot] gives it, in [fill]. */
    fun burst(from: BlockRect, fill: Color) {
        engine.buttonFill = fill
        engine.burstFrom = from.onStage()
        closed = false
    }

    /** Everything on the stage goes into [into] and is gone. */
    fun gather(into: BlockRect) {
        engine.gatherInto = into.onStage()
        closed = true
    }

    private fun BlockRect.onStage(): BlockRect? =
        coordinates?.takeIf { it.isAttached }?.positionInRoot()?.let { copy(x = x - STAGE_EDGE - it.x / density, y = y - it.y / density) }

    /** Where the block is heading, in dp from the top left of the window; null if it isn't in the layout. */
    fun rectInRoot(key: BlockKey): BlockRect? {
        val rect = engine.layout?.blocks?.firstOrNull { it.key == key }?.rect ?: return null
        val origin = coordinates?.takeIf { it.isAttached }?.positionInRoot() ?: return null
        return rect.copy(x = rect.x + STAGE_EDGE + origin.x / density, y = rect.y + origin.y / density)
    }

    /** The next new row comes out of [rect], given like [rectInRoot] gives it, in [fill]. Null takes that back. */
    fun growNextFrom(rect: BlockRect?, fill: Color) {
        engine.buttonFill = fill
        engine.growFrom = rect?.onStage()
    }
}

/**
 * Shows a [layout] and moves from the last one to it with springs. Blocks, icons and words are all drawn on a
 * canvas; the only children are invisible ones for screen readers. A new [sceneKey] starts at the top.
 */
@Composable
fun BlockStage(
    layout: StageLayout,
    sceneKey: Any,
    state: StageState,
    onTap: (BlockKey) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZennyTheme.graphite
    val fontFamily = MaterialTheme.typography.bodyLarge.fontFamily
    val phone = LocalDensity.current
    val density = remember(phone) { Density(phone.density, phone.fontScale.coerceAtMost(MAX_FONT_SCALE)) }
    val reducedMotion = ZennyTheme.reducedMotion
    val currentLayout by rememberUpdatedState(layout)
    val currentOnTap by rememberUpdatedState(onTap)

    CompositionLocalProvider(LocalDensity provides density) {
        BoxWithConstraints(modifier.fillMaxSize()) {
            val viewport = maxHeight.value
            // A new scene gets a new scroll state, so it is at the top from its very first frame.
            val scroll = remember(sceneKey) { ScrollState(0) }
            val engine = state.engine
            val oldScroll = (state.scroll ?: scroll).value / density.density
            state.scroll = scroll
            state.density = density.density
            // Has to happen before this frame is drawn: an effect would show the old blocks at the new scroll once.
            val shown = if (state.closed) remember(layout.height) { StageLayout(emptyList(), emptyList(), layout.height) } else layout
            engine.show(shown, sceneKey, oldScroll, scroll.value / density.density, viewport, reducedMotion)
            val generation = engine.generation
            val animating = remember(generation) { mutableStateOf(true) }

            LaunchedEffect(generation) {
                do {
                    val busy = withFrameNanos { engine.tick(it) }
                    state.frame++
                } while (busy)
                animating.value = false
            }

            val measurer = rememberTextMeasurer(cacheSize = 400)
            val text = remember(measurer, fontFamily, density) { StageText(measurer, fontFamily) }
            val icons = rememberIcons(layout, state)
            val chunk by remember(scroll, density) { derivedStateOf { (scroll.value / (CHUNK * density.density)).toInt() } }

            Box(Modifier.fillMaxSize().verticalScroll(scroll)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(maxOf(layout.height, viewport).dp)
                        .onGloballyPositioned { state.coordinates = it }
                        .pointerInput(Unit) {
                            detectTapGestures { tap ->
                                blockAt(currentLayout.blocks, tap.x / this.density - STAGE_EDGE, tap.y / this.density)
                                    ?.let { currentOnTap(it.key) }
                            }
                        }
                        .drawBehind {
                            // Read so this is drawn again for each frame and each new layout.
                            state.frame
                            generation
                            drawActors(engine, colors, text, icons, state.hidden, window(chunk, viewport))
                        }
                        .drawBehind {
                            state.frame
                            generation
                            drawLabels(engine.staying, colors, text, window(chunk, viewport)) { engine.rideOffset(it) }
                        }
                ) {
                    FadingWords({ engine.departing }, state, generation, { animating.value }, colors, text, viewport)
                    FadingWords({ engine.arriving }, state, generation, { animating.value }, colors, text, viewport)
                    StageFigures(state, generation) { animating.value }
                    Spoken(layout, window(chunk, viewport), onTap)
                }
            }
        }
    }
}

private fun window(chunk: Int, viewport: Float): ClosedFloatingPointRange<Float> =
    chunk * CHUNK - AHEAD..(chunk + 1) * CHUNK + viewport + AHEAD

/** How far a row's tile still is from its place; its words are drawn the same distance away. */
private fun StageEngine.rideOffset(label: LabelSpec): Float {
    val key = label.rides ?: return 0f
    val actor = this[key] ?: return 0f
    return if (springs.isMoving(key)) (springs[key]?.y ?: actor.spec.rect.y) + (springs[key]?.h ?: 0f) / 2 - actor.spec.rect.y - actor.spec.rect.h / 2 else 0f
}

/** One layer, as big as the screen, for all the words coming or going. It is only drawn again when they change. */
@Composable
private fun FadingWords(
    group: () -> LabelGroup?,
    state: StageState,
    generation: Int,
    animating: () -> Boolean,
    colors: GraphiteColors,
    text: StageText,
    viewport: Float
) {
    if (!animating()) return
    val words = remember(generation) { group() } ?: return
    val blurs = ZennyTheme.blur
    Spacer(
        Modifier
            .absoluteOffset(y = words.top.dp)
            .fillMaxWidth()
            .height(viewport.dp)
            .graphicsLayer {
                state.frame
                val current = group() === words
                alpha = if (current) words.alpha(state.engine.clock) else 0f
                val blur = if (current && blurs) words.blur(state.engine.clock) * density else 0f
                renderEffect = if (blur > 0f) BlurEffect(blur, blur, TileMode.Decal) else null
            }
            .drawBehind {
                drawContext.transform.translate(0f, -words.top * density)
                drawLabels(words.labels, colors, text, words.top - AHEAD..words.top + viewport + AHEAD) { words.shift }
                drawContext.transform.translate(0f, words.top * density)
            }
    )
}

/**
 * The figures among the labels, placed where their words would be drawn and fading and blurring with them. Composed
 * again only for a new layout and once its words have settled; the fade is read while drawing.
 */
@Composable
private fun StageFigures(state: StageState, generation: Int, animating: () -> Boolean) {
    val engine = state.engine
    val settled = !animating()
    val shown = remember(generation, settled) {
        val groups = if (settled) emptyList() else listOfNotNull(engine.arriving, engine.departing)
        (engine.staying.map { it to null } + groups.flatMap { group -> group.labels.map { it to group } })
            .filter { (label, _) -> label.style == LabelStyle.Figure }
    }
    val blurs = ZennyTheme.blur
    shown.forEach { (label, group: LabelGroup?) ->
        val kind = label.figure ?: return@forEach
        // Arriving and staying figures are both the new layout's: one that lands keeps its place and its springs.
        key(if (group?.arriving == false) "out" else "in", label.id) {
            HairlineFigure(
                kind,
                Modifier
                    .absoluteOffset((label.x + STAGE_EDGE).dp, (label.y + (group?.shift ?: 0f)).dp)
                    .width(label.w.dp)
                    .graphicsLayer {
                        if (group == null) return@graphicsLayer
                        state.frame
                        val current = group === (if (group.arriving) engine.arriving else engine.departing)
                        // A group that is no longer the engine's has finished: arrived and staying, or gone.
                        alpha = if (current) group.alpha(engine.clock) else if (group.arriving) 1f else 0f
                        val blur = if (current && blurs) group.blur(engine.clock) * density else 0f
                        renderEffect = if (blur > 0f) BlurEffect(blur, blur, TileMode.Decal) else null
                    }
            )
        }
    }
}

/** Every icon the stage has needed so far, so one that is leaving can still be drawn. */
@Composable
private fun rememberIcons(layout: StageLayout, state: StageState): Map<String, Painter> {
    val names = remember(state) { mutableSetOf<String>() }
    remember(layout) { layout.blocks.forEach { block -> block.icon?.let { names += it } } }
    val icons = remember(state) { mutableMapOf<String, Painter>() }
    names.forEach { name -> key(name) { icons[name] = painterResource(categoryIcon(name)) } }
    return icons
}

/** What a screen reader finds: each block where it can be tapped, and the headings between them. */
@Composable
private fun Spoken(layout: StageLayout, window: ClosedFloatingPointRange<Float>, onTap: (BlockKey) -> Unit) {
    layout.blocks.forEach { block ->
        val area = block.touchArea()
        if (area.y + area.h < window.start || area.y > window.endInclusive) return@forEach
        key(block.key) {
            Spacer(
                Modifier
                    .absoluteOffset((area.x + STAGE_EDGE).dp, area.y.dp)
                    .size(area.w.dp, area.h.dp)
                    .semantics {
                        contentDescription = block.spoken
                        role = Role.Button
                        onClick { onTap(block.key); true }
                    }
            )
        }
    }
    layout.labels.forEach { label ->
        if (label.style != LabelStyle.Heading && label.style != LabelStyle.Quiet) return@forEach
        if (label.y < window.start || label.y > window.endInclusive) return@forEach
        key(label.id) {
            Spacer(
                Modifier
                    .absoluteOffset((label.x + STAGE_EDGE).dp, label.y.dp)
                    .size(label.w.dp, 22.dp)
                    .semantics {
                        contentDescription = listOfNotNull(label.text, label.amount).joinToString(", ")
                        heading()
                    }
            )
        }
    }
}
