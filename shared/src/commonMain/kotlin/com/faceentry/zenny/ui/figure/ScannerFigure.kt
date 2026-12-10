package com.faceentry.zenny.ui.figure

import com.faceentry.zenny.ui.figure.FigureShape.Dot
import com.faceentry.zenny.ui.figure.FigureShape.Lines
import com.faceentry.zenny.ui.figure.FigureShape.Reflection
import kotlin.math.abs
import kotlin.math.exp

/**
 * Scanner, a port of hairline/scanner.js: a desk receipt scanner holding a scalloped receipt with
 * five line items and a total row beneath a sliding optical scan bar. Scrubbing along the receipt
 * glides the scan bar on twin rails while each line item rises in relief as the beam passes over
 * it. [value] is the falloff width (11 to 32).
 */
class ScannerFigure(value: Double = 20.0) : FigureModel() {
    private companion object {
        const val W = 108.0
        const val D = 124.0
        const val BH = 7.0
        const val SX0 = 18.0
        const val SX1 = 90.0
        const val SY0 = 12.0
        const val SY1 = 112.0
        const val REST_Y = 39.0
        const val H_BASE = 2.0
        const val H_MAX = 11.5
        const val BAR_Z = 18.0

        class Row(val y: Double, val lw: Double, val rw: Double)

        val ROWS = listOf(
            Row(24.0, 34.0, 14.0),
            Row(39.0, 26.0, 16.0),
            Row(54.0, 38.0, 14.0),
            Row(69.0, 22.0, 15.0),
            Row(84.0, 31.0, 14.0),
            Row(100.0, 38.0, 20.0),
        )
    }

    /** A line item: its rings, its rise spring and what it last drew. */
    private class Item(val row: Row, val h0: Double, val lRing: List<Sample>, val lIn: List<Sample>, val rRing: List<Sample>, val rIn: List<Sample>) {
        val sp = Spring(h0, eps = 0.03)
        var drawn = Double.NaN
        var left = Prism(emptyList(), emptyList())
        var right = Prism(emptyList(), emptyList())
    }

    private var sigma = value

    private val cam = Cam(45.0, 0.5, 1.62).apply {
        fit(
            listOf(
                doubleArrayOf(0.0, 0.0, -BH), doubleArrayOf(W, D, -BH), doubleArrayOf(W, 0.0, 0.0), doubleArrayOf(0.0, D, 0.0),
                doubleArrayOf(0.0, 0.0, BAR_Z + 8), doubleArrayOf(W, D, BAR_Z + 4),
            ),
            200.0, 166.0,
        )
    }
    private val p = cam.proj()
    private val front = cam.facing()

    // What never changes: the bed, its reflection, the twin rails and the receipt sheet.
    private val reflection: Reflection
    private val base: Prism
    private val railL: Prism
    private val railR: Prism
    private val sheet: Outline
    private val divider: Outline
    private val items: List<Item>

    // What the springs move.
    private val spY = Spring(REST_Y, eps = 0.04)
    private var dY = Double.NaN
    private var beam: Outline = emptyList()
    private var footL = Prism(emptyList(), emptyList())
    private var footR = Prism(emptyList(), emptyList())
    private var bar = Prism(emptyList(), emptyList())
    private var ledAt = Pt(0.0, 0.0)

    private var overY: Double? = null
    private var active = false
    private var best = -1

    init {
        val (br, bi) = rings(0.0, 0.0, W, D, 9.0, 2.0)
        val g = ghost(p, front, br, -BH, 14.0)
        reflection = Reflection(g.outline, g.y0, g.y1)
        base = prism(p, front, br, bi, -BH, 0.0)

        // Twin side guide rails along the scanner bed.
        val (lr, li) = rings(5.0, 8.0, 11.0, D - 8, 2.5, 0.8)
        val (rr, ri) = rings(W - 11, 8.0, W - 5, D - 8, 2.5, 0.8)
        railL = prism(p, front, lr, li, 0.0, 4.5)
        railR = prism(p, front, rr, ri, 0.0, 4.5)

        // Scalloped receipt sheet lying on the scan bed.
        val top = ArrayList<Pt>()
        val bot = ArrayList<Pt>()
        for (i in 0..12) {
            val x = lerp(SX0, SX1, i / 12.0)
            val bump = if (i % 2 == 1) 1.3 else 0.0
            top.add(p(x, SY0 - bump, 0.6))
            bot.add(p(x, SY1 + bump, 0.6))
        }
        sheet = poly(top + bot.reversed())
        divider = seg(p(SX0 + 5, 92.0, 0.7), p(SX1 - 5, 92.0, 0.7))

        // Six line-item relief rows (name pill + amount pill).
        items = ROWS.map { row ->
            val dy = row.y - REST_Y
            val h0 = H_BASE + (H_MAX - H_BASE) * exp(-(dy * dy) / (2 * 18 * 18)) * 0.55
            val (lRing, lIn) = rings(SX0 + 5, row.y - 3.2, SX0 + 5 + row.lw, row.y + 3.2, 2.2, 0.8)
            val (rRing, rIn) = rings(SX1 - 5 - row.rw, row.y - 3.2, SX1 - 5, row.y + 3.2, 2.2, 0.8)
            Item(row, h0, lRing, lIn, rRing, rIn)
        }
        items.forEach(::drawItem)
        drawBar()
    }

    private fun drawItem(it: Item) {
        val h = jsRound(it.sp.x * 40) / 40
        if (h == it.drawn) return
        it.drawn = h
        it.left = prism(p, front, it.lRing, it.lIn, 0.7, h)
        it.right = prism(p, front, it.rRing, it.rIn, 0.7, h)
    }

    private fun drawBar() {
        val y = jsRound(spY.x * 20) / 20
        if (y == dY) return
        dY = y
        val (fl, fli) = rings(4.0, y - 4.8, 12.0, y + 4.8, 2.6, 0.8)
        val (fr, fri) = rings(W - 12, y - 4.8, W - 4, y + 4.8, 2.6, 0.8)
        val (brg, bri) = rings(4.0, y - 3.8, W - 4, y + 3.8, 2.8, 0.9)
        footL = prism(p, front, fl, fli, 4.5, BAR_Z)
        bar = prism(p, front, brg, bri, BAR_Z, BAR_Z + 5.2)
        footR = prism(p, front, fr, fri, 4.5, BAR_Z)
        ledAt = p(W - 8, y, BAR_Z + 5.2)
        beam = seg(p(SX0 + 2, y, 0.8), p(SX1 - 2, y, 0.8))
    }

    override fun tick(dt: Double, now: Double): Boolean {
        var moving = false
        if (stepS(spY, dt)) moving = true
        for (it in items) {
            if (stepS(it.sp, dt)) moving = true
            drawItem(it)
        }
        drawBar()
        return moving
    }

    private fun retarget() {
        val o = overY
        active = o != null
        spY.t = o ?: REST_Y
        best = -1
        var bestD = 1e9
        items.forEachIndexed { i, it ->
            if (o != null) {
                val d = abs(it.row.y - o)
                if (d < bestD) {
                    bestD = d
                    best = i
                }
                it.sp.t = H_BASE + (H_MAX - H_BASE) * exp(-(d * d) / (2 * sigma * sigma))
            } else {
                it.sp.t = it.h0
            }
        }
    }

    override fun move(at: Pt, now: Double) {
        val w = cam.unproj(at.x, at.y, 0.0)
        overY = if (w.x >= -4 && w.x <= W + 4 && w.y >= -4 && w.y <= D + 4) clamp(w.y, 20.0, 102.0) else null
        retarget()
    }

    override fun leave(now: Double) {
        overY = null
        retarget()
    }

    /** Changes the falloff width. */
    fun set(value: Double) {
        sigma = value
        if (overY != null) retarget()
    }

    override fun shapes(): List<FigureShape> {
        val out = ArrayList<FigureShape>()
        out.add(reflection)
        out.add(Lines(base.sil, "sil"))
        out.add(Lines(base.crease, "nf lo"))
        out.add(Lines(railL.sil, "sil"))
        out.add(Lines(railL.crease, "nf lo"))
        out.add(Lines(railR.sil, "sil"))
        out.add(Lines(railR.crease, "nf lo"))
        out.add(Lines(sheet, "sil"))
        out.add(Lines(divider, "dash"))
        out.add(Lines(beam, "dash"))
        items.forEachIndexed { i, it ->
            val cls = if (active && i == best) "sil hi" else "sil"
            out.add(Lines(it.left.sil, cls))
            out.add(Lines(it.left.crease, "nf lo"))
            out.add(Lines(it.right.sil, cls))
            out.add(Lines(it.right.crease, "nf lo"))
        }
        out.add(Lines(footL.sil, "sil"))
        out.add(Lines(footL.crease, "nf lo"))
        out.add(Lines(footR.sil, "sil"))
        out.add(Lines(footR.crease, "nf lo"))
        out.add(Lines(bar.sil, if (active) "sil" else "sil hi"))
        out.add(Lines(bar.crease, "nf lo"))
        out.add(Dot(ledAt, 1.25, if (active) "dot off" else "dot"))
        return out
    }
}
