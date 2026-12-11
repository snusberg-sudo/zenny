package com.faceentry.zenny.ui.figure

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.faceentry.zenny.ui.theme.GraphiteColors
import com.faceentry.zenny.ui.theme.ZennyTheme
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlin.time.TimeSource

// A Hairline figure drawn on a canvas: the model says what is on show, this paints it. The frame
// loop bumps a counter and only the draw block reads it, so a figure never recomposes per frame.

/** The five greys a figure is drawn with, all taken from the graphite palette. */
@Immutable
data class FigurePalette(val plate: Color, val hi: Color, val edge: Color, val mid: Color, val lo: Color)

fun GraphiteColors.figurePalette() = FigurePalette(plate = paper, hi = ink, edge = rest, mid = lerp(rest, line, 0.5f), lo = line)

/** What moves a figure. */
sealed interface FigureDrive {
    /** A finger on the figure. */
    data object Touch : FigureDrive

    /** Something else: [point] is read every frame and gives the pointer in viewbox units, or null when there is none. */
    class Unseen(val point: () -> Pt?) : FigureDrive
}

private const val VIEW_WIDTH = 400f
private const val STROKE_DP = 0.9f
private const val DASH_ON_DP = 1f
private const val DASH_OFF_DP = 3f
private const val MAX_DT = 0.05

@Composable
fun HairlineFigure(kind: FigureKind, modifier: Modifier = Modifier, drive: FigureDrive = FigureDrive.Touch) {
    val live = remember(kind) { LiveFigure(kind) }
    val frame = remember(live) { mutableIntStateOf(0) }
    val reduced = ZennyTheme.reducedMotion
    SideEffect { live.runner.model.reduced = reduced }
    val graphite = ZennyTheme.graphite
    val palette = remember(graphite) { graphite.figurePalette() }

    // The effect is keyed on the kind of drive, not the instance: a caller that builds a new Unseen each
    // recomposition must not restart the loop, which would lose a pending up.
    val currentDrive by rememberUpdatedState(drive)
    val unseen = drive is FigureDrive.Unseen
    LaunchedEffect(live, unseen, reduced) {
        if (unseen) {
            launch {
                snapshotFlow { (currentDrive as? FigureDrive.Unseen)?.point() }
                    .collect { live.wake.trySend(Unit) }
            }
        }
        live.run({ currentDrive }) { frame.intValue++ }
    }

    val touch = Modifier.pointerInput(live) {
        awaitPointerEventScope {
            while (true) {
                // Watching, never consuming: a list or pager around the figure still scrolls.
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull() ?: continue
                if (live.unseenActive) continue
                val unit = (VIEW_WIDTH / size.width).toDouble()
                val at = Pt(change.position.x * unit, change.position.y * unit)
                val now = live.now()
                if (change.pressed) {
                    if (change.previousPressed) live.runner.move(at, now) else live.runner.down(at, now)
                } else if (change.previousPressed) {
                    live.runner.up(now)
                } else {
                    continue
                }
                live.touched = true
                live.wake.trySend(Unit)
            }
        }
    }

    Box(
        modifier
            .aspectRatio(1.25f)
            .then(touch)
            .drawBehind {
                frame.intValue
                drawFigure(live.runner.model.shapes(), palette, live.looks, live.painter)
            },
    )
}

/** A figure's model and the clock it runs on. */
private class LiveFigure(kind: FigureKind) {
    val runner = FigureRunner(kind.create())
    val wake = Channel<Unit>(Channel.CONFLATED)
    val looks = HashMap<String, Look>()
    val painter = FigurePainter()
    private val start = TimeSource.Monotonic.markNow()
    private var last = 0.0

    /** Milliseconds on this figure's own clock, which touches and frames both read. */
    fun now(): Double = start.elapsedNow().inWholeMicroseconds / 1000.0

    init {
        // The JS draws in its first frame; so that the first one here is not empty, tick once now.
        last = now()
        runner.step(0.0, last)
    }

    // Whether the last unseen poll found a point; kept here so it survives the loop being restarted.
    private var unseenPoint: Pt? = null
    val unseenActive: Boolean get() = unseenPoint != null
    var touched = false

    /**
     * Frames while something moves, then sleeps until a touch or a changed [FigureDrive.Unseen] point wakes it.
     */
    suspend fun run(drive: () -> FigureDrive, repaint: () -> Unit) {
        // The first pass always paints: the reason for the restart (reduced motion, a new theme) may show.
        var movedBefore = true
        while (true) {
            var busy = true
            while (busy) {
                var changed = false
                var moving = false
                var hadTouch = false
                withFrameNanos {
                    val now = now()
                    val dt = ((now - last) / 1000).coerceIn(0.0, MAX_DT)
                    last = now
                    hadTouch = touched
                    touched = false
                    val d = drive()
                    if (d is FigureDrive.Unseen) {
                        val at = d.point()
                        if (at != null) runner.move(at, now) else if (unseenPoint != null) runner.up(now)
                        changed = at != unseenPoint
                        unseenPoint = at
                    } else {
                        unseenPoint = null
                    }
                    moving = runner.step(dt, now)
                }
                busy = moving
                // The frame that settles still has to be drawn, so the one after a moving frame paints too.
                if (moving || movedBefore || changed || hadTouch) repaint()
                movedBefore = moving
            }
            wake.receive()
            last = now()
        }
    }
}

/** Which grey, if any. */
private enum class Ink { None, Plate, Mid, Edge, Hi, Lo }

/** What a class string (`sil hi`, `nf lo`, `dot off`) means, worked out once per string. */
private class Look(val fill: Ink, val stroke: Ink, val dash: Boolean) {
    companion object {
        // The browser's rules, in its order: the later of sil, hi, lo wins the stroke.
        fun of(cls: String): Look {
            val words = cls.split(' ').filter { it.isNotEmpty() }.toSet()
            if ("dot" in words) {
                return Look(if ("off" in words) Ink.Lo else if ("m" in words) Ink.Edge else Ink.Hi, Ink.None, false)
            }
            var stroke = Ink.Mid
            if ("fo" in words) stroke = Ink.None
            if ("sil" in words) stroke = Ink.Edge
            if ("hi" in words) stroke = Ink.Hi
            if ("lo" in words) stroke = Ink.Lo
            return Look(if ("nf" in words) Ink.None else Ink.Plate, stroke, "dash" in words)
        }
    }
}

private fun FigurePalette.ink(ink: Ink): Color = when (ink) {
    Ink.None -> Color.Transparent
    Ink.Plate -> plate
    Ink.Mid -> mid
    Ink.Edge -> edge
    Ink.Hi -> hi
    Ink.Lo -> lo
}

private fun Path.addOutline(outline: Outline) {
    for (line in outline) {
        val pts = line.points
        if (pts.size < 2) continue
        moveTo(pts[0].x.toFloat(), pts[0].y.toFloat())
        for (i in 1 until pts.size) lineTo(pts[i].x.toFloat(), pts[i].y.toFloat())
        if (line.closed) close()
    }
}

/** Reuses the path and strokes across frames so drawing allocates nothing per tick. */
private class FigurePainter {
    val path = Path()
    private var cachedPx = Float.NaN
    var solid = Stroke(0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        private set
    var dashed = solid
        private set

    fun strokesFor(px: Float) {
        if (px == cachedPx) return
        cachedPx = px
        val width = STROKE_DP * px
        solid = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)
        dashed = Stroke(
            width, cap = StrokeCap.Round, join = StrokeJoin.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH_ON_DP * px, DASH_OFF_DP * px)),
        )
    }
}

private fun DrawScope.drawFigure(
    shapes: List<FigureShape>,
    palette: FigurePalette,
    looks: HashMap<String, Look>,
    painter: FigurePainter,
) {
    val s = size.width / VIEW_WIDTH
    if (s <= 0f) return
    // Everything is laid out in viewbox units; the strokes are sized back to screen pixels, like
    // the browser's non-scaling-stroke.
    painter.strokesFor(density / s)
    val solid = painter.solid
    val dashed = painter.dashed
    val path = painter.path
    scale(s, s, pivot = Offset.Zero) {
        for (shape in shapes) {
            if (shape is FigureShape.Reflection) {
                if (shape.outline.isEmpty() || shape.y1 <= shape.y0) continue
                path.rewind()
                path.addOutline(shape.outline)
                val fade = Brush.verticalGradient(
                    0f to palette.mid.copy(alpha = palette.mid.alpha * 0.7f),
                    1f to palette.mid.copy(alpha = 0f),
                    startY = shape.y0.toFloat(),
                    endY = shape.y1.toFloat(),
                )
                drawPath(path, fade, style = solid)
                continue
            }
            val look = looks.getOrPut(shape.cls) { Look.of(shape.cls) }
            val fill = palette.ink(look.fill)
            val line = palette.ink(look.stroke)
            val style = if (look.dash) dashed else solid
            when (shape) {
                is FigureShape.Lines -> {
                    if (shape.outline.isEmpty()) continue
                    path.rewind()
                    path.addOutline(shape.outline)
                    if (look.fill != Ink.None) drawPath(path, fill, style = Fill)
                    if (look.stroke != Ink.None) drawPath(path, line, style = style)
                }
                is FigureShape.Dot -> {
                    val c = Offset(shape.center.x.toFloat(), shape.center.y.toFloat())
                    if (look.fill != Ink.None) drawCircle(fill, shape.r.toFloat(), c, style = Fill)
                    if (look.stroke != Ink.None) drawCircle(line, shape.r.toFloat(), c, style = style)
                }
                is FigureShape.FlatDot -> {
                    val corner = Offset((shape.center.x - shape.rx).toFloat(), (shape.center.y - shape.ry).toFloat())
                    val box = Size((shape.rx * 2).toFloat(), (shape.ry * 2).toFloat())
                    if (look.fill != Ink.None) drawOval(fill, corner, box, style = Fill)
                    if (look.stroke != Ink.None) drawOval(line, corner, box, style = style)
                }
                is FigureShape.Reflection -> Unit
            }
        }
    }
}
