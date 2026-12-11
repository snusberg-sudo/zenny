package com.faceentry.zenny.ui.figure

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FigureMotionTest {
    @Test
    fun `ease lift matches the kernel`() {
        for (t in listOf(0.1, 0.25, 0.5, 0.75, 0.9)) {
            assertEquals(FigureFixtures.kernel.getValue("ease:$t").toDouble(), EASE_LIFT(t), 1e-6, "t = $t")
        }
    }

    @Test
    fun `ease lift holds its ends`() {
        assertEquals(0.0, EASE_LIFT(0.0))
        assertEquals(1.0, EASE_LIFT(1.0))
        assertEquals(0.0, EASE_LIFT(-1.0))
        assertEquals(1.0, EASE_LIFT(2.0))
    }

    @Test
    fun `spring matches the kernel after 30 steps`() {
        val spring = Spring(0.0)
        spring.t = 10.0
        repeat(30) { spring.step(1.0 / 60, reduced = false) }
        assertEquals(FigureFixtures.kernel.getValue("spring").toDouble(), spring.x, 1e-9)
    }

    @Test
    fun `a spring comes to rest on its target`() {
        val spring = Spring(0.0)
        spring.t = 10.0
        var moving = true
        var steps = 0
        while (moving && steps < 1000) {
            moving = spring.step(1.0 / 60, reduced = false)
            steps++
        }
        assertFalse(moving)
        assertEquals(10.0, spring.x)
        assertEquals(0.0, spring.v)
    }

    @Test
    fun `a spring lands at once with reduced motion`() {
        val spring = Spring(0.0)
        spring.t = 10.0
        assertFalse(spring.step(1.0 / 60, reduced = true))
        assertEquals(spring.t, spring.x)
    }

    @Test
    fun `a tween lands at once with reduced motion`() {
        val tween = Tween(0.0)
        tween.set(5.0, now = 0.0, delay = 0.0)
        assertEquals(5.0, tween.value(1.0, reduced = true))
        assertTrue(tween.done(1.0, reduced = true))
    }

    @Test
    fun `a tween eases from where it is to its target`() {
        val tween = Tween(0.0)
        tween.set(10.0, now = 1000.0, delay = 100.0)
        assertEquals(0.0, tween.value(1050.0, reduced = false))
        assertFalse(tween.done(1500.0, reduced = false))
        assertEquals(10.0, tween.value(1800.0, reduced = false))
        assertTrue(tween.done(1800.0, reduced = false))
    }

    @Test
    fun `a tween set to its own target again does nothing`() {
        val tween = Tween(0.0)
        tween.set(5.0, now = 0.0, delay = 50.0)
        val t0 = tween.t0
        tween.set(5.0, now = 300.0, delay = 50.0)
        assertEquals(t0, tween.t0)
    }
}
