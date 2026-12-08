package com.faceentry.zenny.ui.stage

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SpringsTest {
    private val key = BlockKey.Entry("1")
    private val start = BlockRect(0f, 0f, 0f, 0f, 0f)
    private val target = BlockRect(100f, 100f, 100f, 100f, 100f)
    private val frame = 1f / 60

    private fun springs(delay: Float = 0f) = Springs().apply {
        place(key, start)
        aim(key, target, response = 0.5f, damping = 0.86f, delaySeconds = delay)
    }

    private fun Springs.x() = assertNotNull(this[key]).x

    @Test
    fun `a spring arrives and rests`() {
        val springs = springs()

        var frames = 0
        while (springs.step(frame)) assertTrue(++frames < 72, "still moving after 1.2 s: ${springs[key]}")

        assertEquals(target, springs[key])
        assertFalse(springs.step(frame))
    }

    @Test
    fun `a new aim keeps the speed`() {
        val springs = springs()
        repeat(6) { springs.step(frame) }
        val before = springs.x()
        springs.step(frame)
        val last = springs.x() - before

        springs.aim(key, target.copy(x = 130f), 0.5f, 0.86f, delaySeconds = 0.1f)
        val from = springs.x()
        springs.step(frame)
        val next = springs.x() - from

        assertTrue(next > 0 && abs(next - last) <= last * 0.15f, "moved $last, then $next")
    }

    @Test
    fun `a long pause does not explode`() {
        val springs = springs()

        springs.step(2f)

        assertTrue(springs.x() in -20f..120f)
    }

    @Test
    fun `a delayed block waits and then goes`() {
        val springs = springs(delay = 0.05f)

        assertTrue(springs.step(0.03f))
        assertEquals(0f, springs.x())
        springs.step(0.03f)
        springs.step(0.03f)
        assertTrue(springs.x() > 0f)
    }

    @Test
    fun `shifting moves where a block is and where it goes`() {
        val springs = springs()
        springs.shift(-40f)

        assertEquals(-40f, springs[key]?.y)
        repeat(90) { springs.step(frame) }
        assertEquals(60f, springs[key]?.y)
    }
}
