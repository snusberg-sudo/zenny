package com.faceentry.zenny.ui.figure

import com.faceentry.zenny.ui.figure.FigureShape.Dot
import com.faceentry.zenny.ui.figure.FigureShape.Lines
import com.faceentry.zenny.ui.figure.FigureShape.Reflection
import kotlin.math.abs

/**
 * Gates, a port of hairline/gates.js: a stepped payday channel with four sliding bill-gate sluices
 * and five water-level basins stepping down from salary to what is left. Picking a gate lifts it
 * and ripples the levels downstream, staggered outward. [value] is how high the gate lifts (8 to 18).
 */
class GatesFigure(value: Double = 14.0) : FigureModel() {
    private companion object {
        const val N = 4
        const val W = 68.0
        const val D = 142.0
        const val WH = 22.0
        const val WR = 6.0
        const val WT = 4.6
        val GY = doubleArrayOf(28.0, 57.0, 86.0, 115.0)
        const val GT = 4.4
        const val GH = 22.0
        const val STAG = 50.0
        val REST_W = doubleArrayOf(19.0, 15.5, 12.5, 9.5, 7.0)
        val REST_G = doubleArrayOf(2.5, 10.0, 2.5, 2.5)
        const val REST_MARK = 1

        /** Left to right: reversed when it runs the other way. */
        fun lr(pts: List<Pt>): List<Pt> = if (pts[0].x <= pts[pts.size - 1].x) pts else pts.reversed()
    }

    /** One water basin: its span along the channel, its level and what it last drew. */
    private class Basin(val y0: Double, val y1: Double, val br: List<Sample>, val bi: List<Sample>, startH: Double) {
        val h = Tween(startH)
        var drawn = Double.NaN
        var sil: Outline = emptyList()
        var crease: Outline = emptyList()
        var ripple: Outline = emptyList()
    }

    /** One sluice gate: slab, handle and a dot, at a height. */
    private class Gate(
        val gy: Double,
        val gr: List<Sample>,
        val gi: List<Sample>,
        val hr: List<Sample>,
        val hi: List<Sample>,
        startZ: Double,
        var lit: Boolean,
    ) {
        val z = Tween(startZ)
        var drawn = Double.NaN
        var slabSil: Outline = emptyList()
        var slabCrease: Outline = emptyList()
        var handleSil: Outline = emptyList()
        var handleCrease: Outline = emptyList()
        var dot = Pt(0.0, 0.0)
    }

    private var liftMax = value

    private val cam = Cam(45.0, 0.5, 1.72).apply {
        fit(
            listOf(
                doubleArrayOf(0.0, 0.0, 0.0), doubleArrayOf(W, D, -8.0), doubleArrayOf(W, 0.0, 0.0),
                doubleArrayOf(0.0, D, 0.0), doubleArrayOf(0.0, 0.0, WH + 24), doubleArrayOf(W, 0.0, WH + 24),
            ),
            200.0, 168.0,
        )
    }
    private val p = cam.proj()
    private val front = cam.facing()

    // What never changes: the reflection and the channel's far and near walls.
    private val reflection: Reflection
    private val far: List<Lines>
    private val near: List<Lines>

    private val basins: List<Basin>
    private val gates: List<Gate>
    private var act = -1

    init {
        val outer = rrect(0.0, 0.0, W, D, WR, 6)
        val inner = rrect(WT, WT, W - WT, D - WT, WR - 2.5, 6)

        far = listOf(
            Lines(poly(hull(ringAt(p, outer, 0.0) + ringAt(p, outer, WH))), "sil"),
            Lines(poly(ringAt(p, inner, WH)), "nf"),
            Lines(open(ringAt(p, run(inner) { !front(it) }, 2.5)), "nf lo"),
        )
        val iF = lr(ringAt(p, run(inner, front), WH))
        val oT = lr(ringAt(p, run(outer, front), WH))
        val oB = lr(ringAt(p, run(outer, front), 0.0))
        near = listOf(
            Lines(poly(iF + oT[oT.size - 1] + oB.reversed() + oT[0]), "fo"),
            Lines(open(oT), "nf lo"),
            Lines(open(iF), "nf"),
            Lines(open(listOf(oT[0]) + oB + oT[oT.size - 1]), "nf sil"),
        )

        val g = ghost(p, front, outer, 0.0, 14.0)
        reflection = Reflection(g.outline, g.y0, g.y1)

        // Five water basins and four sluice gates interleaved strictly back-to-front (+y).
        val spans = listOf(
            (WT + 1) to (GY[0] - 0.6),
            (GY[0] + GT + 0.6) to (GY[1] - 0.6),
            (GY[1] + GT + 0.6) to (GY[2] - 0.6),
            (GY[2] + GT + 0.6) to (GY[3] - 0.6),
            (GY[3] + GT + 0.6) to (D - WT - 1),
        )
        val bs = ArrayList<Basin>()
        val gs = ArrayList<Gate>()
        for (k in 0 until 5) {
            val (y0, y1) = spans[k]
            val (br, bi) = rings(WT + 0.8, y0, W - WT - 0.8, y1, 2.2, 0.8)
            bs.add(Basin(y0, y1, br, bi, REST_W[k]))
            if (k < N) {
                val gy = GY[k]
                val (gr, gi) = rings(WT + 0.6, gy, W - WT - 0.6, gy + GT, 1.8, 0.65)
                val (hr, hi) = rings(W / 2 - 9, gy + 0.4, W / 2 + 9, gy + GT - 0.4, 1.4, 0.5)
                gs.add(Gate(gy, gr, gi, hr, hi, REST_G[k], lit = k == REST_MARK))
            }
        }
        basins = bs
        gates = gs
        // The JS draws at mount; so does this, and shapes() is valid before the first tick.
        for (b in basins) drawBasin(b, b.h.to)
        for (gt in gates) drawGate(gt, gt.z.to)
    }

    private fun drawBasin(bs: Basin, h: Double) {
        val q = jsRound(h * 40) / 40
        if (q == bs.drawn) return
        bs.drawn = q
        val pr = prism(p, front, bs.br, bs.bi, 2.0, q)
        bs.sil = pr.sil
        bs.crease = pr.crease
        val ym = (bs.y0 + bs.y1) / 2
        bs.ripple = seg(p(WT + 10, ym, q), p(W - WT - 10, ym, q))
    }

    private fun drawGate(gt: Gate, z0: Double) {
        val q = jsRound(z0 * 40) / 40
        if (q == gt.drawn) return
        gt.drawn = q
        val slab = prism(p, front, gt.gr, gt.gi, q, q + GH)
        val handle = prism(p, front, gt.hr, gt.hi, q + GH, q + GH + 4.5)
        gt.slabSil = slab.sil
        gt.slabCrease = slab.crease
        gt.handleSil = handle.sil
        gt.handleCrease = handle.crease
        gt.dot = p(W / 2, gt.gy + GT / 2, q + GH + 4.5)
    }

    override fun tick(dt: Double, now: Double): Boolean {
        var moving = false
        for (bs in basins) {
            drawBasin(bs, tval(bs.h, now))
            if (!tdone(bs.h, now)) moving = true
        }
        for (gt in gates) {
            drawGate(gt, tval(gt.z, now))
            if (!tdone(gt.z, now)) moving = true
        }
        return moving
    }

    /** The gate nearest a screen point, or -1 off the channel. */
    private fun hit(at: Pt): Int {
        val w = cam.unproj(at.x, at.y, 14.0)
        if (w.x < -6 || w.x > W + 6 || w.y < -4 || w.y > D + 4) return -1
        var best = 0
        var bestD = 1e9
        GY.forEachIndexed { i, gy ->
            val d = abs(w.y - (gy + GT / 2))
            if (d < bestD) {
                bestD = d
                best = i
            }
        }
        return best
    }

    private fun retarget(a: Int, immediate: Boolean, now: Double) {
        val from = if (a >= 0) a else if (act >= 0) act else REST_MARK
        act = a
        val hiIdx = if (a >= 0) a else REST_MARK
        gates.forEachIndexed { i, gt ->
            val dist = if (a < 0) 0 else abs(i - a)
            val target = when {
                a < 0 -> REST_G[i]
                dist == 0 -> 2.5 + liftMax
                dist == 1 -> 2.5 + liftMax * 0.28
                else -> 2.5
            }
            gt.z.set(target, now, if (immediate) 0.0 else abs(i - from) * STAG)
            gt.lit = i == hiIdx
        }
        basins.forEachIndexed { k, bs ->
            val delta = when {
                a < 0 -> 0.0
                k == a -> -3.2
                k == a + 1 -> 3.8
                k > a + 1 -> 2.0
                else -> -0.8
            }
            val dist = if (a < 0) 0 else abs(k - a)
            bs.h.set(clamp(REST_W[k] + delta, 4.5, WH - 2), now, if (immediate) 0.0 else dist * STAG)
        }
    }

    override fun move(at: Pt, now: Double) {
        val a = hit(at)
        if (a != act) retarget(a, false, now)
    }

    override fun leave(now: Double) {
        if (act != -1) retarget(-1, false, now)
    }

    /** Changes how high the picked gate lifts. */
    fun set(value: Double, now: Double) {
        liftMax = value
        if (act >= 0) retarget(act, true, now)
    }

    override fun shapes(): List<FigureShape> {
        val out = ArrayList<FigureShape>()
        out.add(reflection)
        out.addAll(far)
        for (k in basins.indices) {
            val bs = basins[k]
            out.add(Lines(bs.sil, "sil"))
            out.add(Lines(bs.crease, "nf lo"))
            out.add(Lines(bs.ripple, "nf lo"))
            if (k < N) {
                val gt = gates[k]
                val sil = if (gt.lit) "sil hi" else "sil"
                out.add(Lines(gt.slabSil, sil))
                out.add(Lines(gt.slabCrease, "nf lo"))
                out.add(Lines(gt.handleSil, sil))
                out.add(Lines(gt.handleCrease, "nf lo"))
                out.add(Dot(gt.dot, 1.1, if (gt.lit) "dot" else "dot off"))
            }
        }
        out.addAll(near)
        return out
    }
}
