package com.faceentry.zenny.ui.figure

import kotlin.math.floor

// What a figure draws, with no Compose in it. The JS figures write into SVG elements; here each
// element is one FigureShape, and shapes() lists them in the order the SVG holds them, which is
// paint order. The viewbox is 400 x 320.

/** One drawn element. [cls] is the JS class string as the element carries it, e.g. `sil hi`, `nf lo`, `dot off`. */
sealed interface FigureShape {
    val cls: String

    /** A path: a silhouette, a crease, a socket. */
    data class Lines(val outline: Outline, override val cls: String) : FigureShape

    /** A circle. */
    data class Dot(val center: Pt, val r: Double, override val cls: String) : FigureShape

    /** An ellipse lying flat on the ground plane. */
    data class FlatDot(val center: Pt, val rx: Double, val ry: Double, override val cls: String) : FigureShape

    /** A reflection under a solid; it fades out between the screen heights [y0] and [y1]. */
    data class Reflection(val outline: Outline, val y0: Double, val y1: Double) : FigureShape {
        override val cls: String = "ghost"
    }
}

/** A figure: the pointer moves it, a clock steps it, [shapes] says what is on show. */
abstract class FigureModel {
    /** Set when the phone asks for less motion: springs and tweens land at once. */
    var reduced: Boolean = false

    /** The pointer is at [at], in viewbox coordinates. */
    abstract fun move(at: Pt, now: Double)

    /** A press at [at]. Most figures treat it as a move. */
    open fun down(at: Pt, now: Double) = move(at, now)

    /** The pointer has gone. */
    abstract fun leave(now: Double)

    /** Advances by [dt] seconds at time [now] in ms; true while it is still moving and wants another frame. */
    abstract fun tick(dt: Double, now: Double): Boolean

    /** Everything drawn, in paint order. */
    abstract fun shapes(): List<FigureShape>

    protected fun tval(t: Tween, now: Double): Double = t.value(now, reduced)

    protected fun tdone(t: Tween, now: Double): Boolean = t.done(now, reduced)

    protected fun stepS(s: Spring, dt: Double): Boolean = s.step(dt, reduced)
}

/** JavaScript's Math.round: halves go up. The figures quantise with it, so the numbers must agree. */
internal fun jsRound(x: Double): Double = floor(x + 0.5)

/** The six figures, each with the points its tour visits (the JS `tour` without its trailing `null`). */
enum class FigureKind(val tour: List<Pt>) {
    Blocks(listOf(Pt(195.0, 149.0), Pt(228.0, 202.0), Pt(211.0, 227.0))),
    Feed(listOf(Pt(208.0, 188.0), Pt(156.0, 214.0), Pt(112.0, 236.0))),
    Gates(listOf(Pt(250.0, 158.0), Pt(180.0, 193.0), Pt(144.0, 211.0))),
    Loupe(listOf(Pt(212.0, 146.0), Pt(188.0, 192.0), Pt(182.0, 212.0))),
    Pegs(listOf(Pt(231.0, 150.0), Pt(174.0, 179.0), Pt(146.0, 193.0))),
    Scanner(listOf(Pt(244.0, 158.0), Pt(192.0, 183.0), Pt(156.0, 201.0))),
    ;

    fun create(): FigureModel = when (this) {
        Blocks -> BlocksFigure()
        Pegs -> PegsFigure()
        Feed -> FeedFigure()
        Loupe -> LoupeFigure()
        Scanner -> ScannerFigure()
        else -> throw NotImplementedError("The $name figure is not ported yet")
    }
}

/**
 * Drives a [model] from a finger. A finger has no "pointer left" the way a mouse has, so lifting
 * it ([up]) lets the figure rest only after [leaveDelay] ms, and touching again before then keeps
 * the answer. The frame loop calls [step] and stops when it returns false.
 */
class FigureRunner(val model: FigureModel, val leaveDelay: Double = 1400.0) {
    private var leaveAt = Double.NaN

    fun down(at: Pt, now: Double) {
        leaveAt = Double.NaN
        model.down(at, now)
    }

    fun move(at: Pt, now: Double) {
        leaveAt = Double.NaN
        model.move(at, now)
    }

    fun up(now: Double) {
        leaveAt = now + leaveDelay
    }

    /** One frame: a due leave happens, then the model advances. True while it moves or a leave is waiting. */
    fun step(dt: Double, now: Double): Boolean {
        if (!leaveAt.isNaN() && now >= leaveAt) {
            leaveAt = Double.NaN
            model.leave(now)
        }
        val moving = model.tick(dt, now)
        return moving || !leaveAt.isNaN()
    }
}
