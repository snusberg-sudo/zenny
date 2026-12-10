package com.faceentry.zenny.ui.figure

import com.faceentry.zenny.ui.figure.FigureShape.FlatDot
import com.faceentry.zenny.ui.figure.FigureShape.Lines
import com.faceentry.zenny.ui.figure.FigureShape.Reflection
import kotlin.math.hypot

/**
 * Blocks, a port of hairline/blocks.js: a recessed ledger plinth packed with seven proportional
 * category tiles in a treemap layout. At rest the largest tile stands proud and bright; picking any
 * tile lifts it cleanly while its neighbours settle in turn, staggered outward by distance.
 * [value] is how far the picked tile lifts (10 to 26).
 */
class BlocksFigure(value: Double = 18.0) : FigureModel() {
    private companion object {
        const val W = 124.0
        const val D = 104.0
        const val PAD = 6.0
        const val BH = 7.0
        const val STAG = 42.0
        const val REST_MARK = 0
    }

    /** One tile of the layout: its footprint [x0] [y0] [x1] [y1], resting height [h0] and weight dots. */
    private class Spec(val x0: Double, val y0: Double, val x1: Double, val y1: Double, val h0: Double, val dots: Int)

    // Binary-split treemap ordered strictly back-to-front for Cam(45, 0.5, S).
    private val spec = listOf(
        Spec(0.0, 0.0, 66.4, 56.4, 19.0, 3),
        Spec(0.0, 59.6, 32.4, 104.0, 11.0, 2),
        Spec(35.6, 59.6, 66.4, 104.0, 9.5, 2),
        Spec(69.6, 0.0, 124.0, 42.4, 15.0, 3),
        Spec(69.6, 45.6, 124.0, 76.4, 12.5, 2),
        Spec(69.6, 79.6, 96.4, 104.0, 8.0, 1),
        Spec(99.6, 79.6, 124.0, 104.0, 6.5, 1),
    )

    /** A tile with what it last drew. */
    private class Tile(
        val sp: Spec,
        val ring: List<Sample>,
        val inner: List<Sample>,
        var hi: Boolean,
    ) {
        val cx = (sp.x0 + sp.x1) / 2
        val cy = (sp.y0 + sp.y1) / 2
        val h = Tween(sp.h0)
        var drawn = Double.NaN
        var sil: Outline = emptyList()
        var crease: Outline = emptyList()
        val dots = Array(sp.dots) { Pt(0.0, 0.0) }
    }

    private var liftMax = value

    private val cam = Cam(45.0, 0.5, 1.54).apply {
        fit(
            listOf(
                doubleArrayOf(-PAD, -PAD, -BH), doubleArrayOf(W + PAD, D + PAD, -BH),
                doubleArrayOf(W + PAD, -PAD, 0.0), doubleArrayOf(-PAD, D + PAD, 0.0),
                doubleArrayOf(0.0, 0.0, 19.0 + 28), doubleArrayOf(W, 0.0, 15.0 + 26),
            ),
            200.0, 168.0,
        )
    }
    private val p = cam.proj()
    private val front = cam.facing()

    // What never changes: the plinth and its reflection.
    private val reflection: Reflection
    private val plinth: Prism

    private val tiles: List<Tile>
    private var act = -1

    init {
        val (pr, pi) = rings(-PAD, -PAD, W + PAD, D + PAD, 9.0, 2.2)
        val g = ghost(p, front, pr, -BH, 14.0)
        reflection = Reflection(g.outline, g.y0, g.y1)
        plinth = prism(p, front, pr, pi, -BH, 0.0)
        tiles = spec.mapIndexed { i, sp ->
            val (ring, inner) = rings(sp.x0, sp.y0, sp.x1, sp.y1, 4.0, 1.3)
            Tile(sp, ring, inner, hi = i == REST_MARK)
        }
        // The JS draws at mount; so does this, and shapes() is valid before the first tick.
        for (tl in tiles) drawTile(tl, tl.h.to)
    }

    private fun drawTile(tl: Tile, h: Double) {
        val q = jsRound(h * 40) / 40
        if (q == tl.drawn) return
        tl.drawn = q
        val pr = prism(p, front, tl.ring, tl.inner, 0.0, q)
        tl.sil = pr.sil
        tl.crease = pr.crease
        // Weight dots sit neatly near the tile's top-left inner corner.
        for (k in tl.dots.indices) {
            tl.dots[k] = p(tl.sp.x0 + 7.5 + k * 5.2, tl.sp.y0 + 7.5, q)
        }
    }

    override fun tick(dt: Double, now: Double): Boolean {
        var moving = false
        for (tl in tiles) {
            drawTile(tl, tval(tl.h, now))
            if (!tdone(tl.h, now)) moving = true
        }
        return moving
    }

    /** The tile under a screen point, or -1 off the plinth. */
    private fun hit(at: Pt): Int {
        val w = cam.unproj(at.x, at.y, 10.0)
        if (w.x < -3 || w.x > W + 3 || w.y < -3 || w.y > D + 3) return -1
        for ((i, tl) in tiles.withIndex()) {
            val sp = tl.sp
            if (w.x >= sp.x0 - 2 && w.x <= sp.x1 + 2 && w.y >= sp.y0 - 2 && w.y <= sp.y1 + 2) return i
        }
        return -1
    }

    private fun retarget(a: Int, immediate: Boolean, now: Double) {
        val ref = tiles[if (a >= 0) a else if (act >= 0) act else REST_MARK]
        act = a
        val hiIdx = if (a >= 0) a else REST_MARK
        tiles.forEachIndexed { i, tl ->
            val dist = hypot(tl.cx - ref.cx, tl.cy - ref.cy)
            val delay = if (immediate) 0.0 else jsRound(dist / 34) * STAG
            val h0 = tl.sp.h0
            val target = when {
                a < 0 -> h0
                i == a -> h0 + liftMax
                dist < 64 -> h0 * 0.65
                else -> h0 * 0.85
            }
            tl.h.set(target, now, delay)
            tl.hi = i == hiIdx
        }
    }

    override fun move(at: Pt, now: Double) {
        val a = hit(at)
        if (a != act) retarget(a, false, now)
    }

    override fun leave(now: Double) {
        if (act != -1) retarget(-1, false, now)
    }

    /** Changes how far the picked tile lifts. */
    fun set(value: Double, now: Double) {
        liftMax = value
        if (act >= 0) retarget(act, true, now)
    }

    override fun shapes(): List<FigureShape> {
        val out = ArrayList<FigureShape>()
        out.add(reflection)
        out.add(Lines(plinth.sil, "sil"))
        out.add(Lines(plinth.crease, "nf lo"))
        for (tl in tiles) {
            out.add(Lines(tl.sil, if (tl.hi) "sil hi" else "sil"))
            out.add(Lines(tl.crease, "nf lo"))
            for (c in tl.dots) out.add(FlatDot(c, 0.9 * cam.s, 0.9 * cam.s * cam.k, if (tl.hi) "dot" else "dot off"))
        }
        return out
    }
}
