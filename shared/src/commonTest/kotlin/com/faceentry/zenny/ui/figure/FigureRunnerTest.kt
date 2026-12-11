package com.faceentry.zenny.ui.figure

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

private const val FRAME = 1000.0 / 60

/** Pegs behind a runner, stepped in 60 fps frames from a clock the tests move by hand. */
private class Rig {
    val runner = FigureRunner(PegsFigure())
    var now = 10000.0

    /** Frames until [until] (ms); true if the last one still wanted another. */
    fun stepTo(until: Double): Boolean {
        var busy = false
        while (now + FRAME <= until) {
            now += FRAME
            busy = runner.step(1.0 / 60, now)
        }
        return busy
    }

    fun settle() = stepTo(now + 3000)

    val shapes get() = runner.model.shapes()
}

private val tour = FigureKind.Pegs.tour

/** What pegs looks like once it has settled on its tour point [i], or at rest when null. */
private fun settled(i: Int?): List<FigureShape> {
    val r = Rig()
    r.settle()
    if (i != null) {
        r.runner.move(tour[i], r.now)
        r.settle()
    }
    return r.shapes
}

class FigureRunnerTest {
    @Test
    fun `lifting schedules a leave after 1400 ms`() {
        val r = Rig()
        r.settle()
        r.runner.move(tour[1], r.now)
        r.settle()
        val answered = settled(1)
        assertEquals(answered, r.shapes)
        val up = r.now
        r.runner.up(up)
        r.stepTo(up + 1399)
        assertEquals(answered, r.shapes)
        r.stepTo(up + 1400 + 3 * FRAME)
        r.settle()
        assertEquals(settled(null), r.shapes)
    }

    @Test
    fun `touching again within the pause keeps the answer`() {
        val r = Rig()
        r.settle()
        r.runner.move(tour[1], r.now)
        r.settle()
        val up = r.now
        r.runner.up(up)
        r.stepTo(up + 700)
        r.runner.move(tour[1], r.now)
        r.stepTo(up + 3000)
        assertEquals(settled(1), r.shapes)
        assertNotEquals(settled(null), r.shapes)
    }

    @Test
    fun `pressing down again within the pause keeps the answer`() {
        val r = Rig()
        r.settle()
        r.runner.move(tour[1], r.now)
        r.settle()
        val up = r.now
        r.runner.up(up)
        r.stepTo(up + 700)
        r.runner.down(tour[1], r.now)
        r.stepTo(up + 3000)
        assertEquals(settled(1), r.shapes)
        assertNotEquals(settled(null), r.shapes)
    }

    @Test
    fun `step keeps asking for frames while a leave is pending`() {
        val r = Rig()
        r.settle()
        r.runner.move(tour[1], r.now)
        r.settle()
        val up = r.now
        r.runner.up(up)
        assertTrue(r.stepTo(up + 1000))
        r.stepTo(up + 3000)
        assertFalse(r.runner.step(1.0 / 60, r.now + FRAME))
    }
}
