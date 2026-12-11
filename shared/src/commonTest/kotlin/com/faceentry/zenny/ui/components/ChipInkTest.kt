package com.faceentry.zenny.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChipInkTest {
    private val a = Span(0f, 80f)
    private val far = Span(300f, 360f)

    @Test
    fun `the ink starts and ends on its chips`() {
        assertEquals(a, inkAt(a, far, 0f))
        assertEquals(far, inkAt(a, far, 1f))
    }

    @Test
    fun `the front edge leads and the back follows`() {
        val right = inkAt(a, far, 0.42f)
        assertEquals(80f + 0.82f * 280f, right.right, 0.5f)
        assertEquals(0.18f * 300f, right.left, 0.5f)
        val left = inkAt(far, a, 0.42f)
        assertEquals(300f - 0.82f * 300f, left.left, 0.5f)
        assertEquals(360f - 0.18f * 280f, left.right, 0.5f)
    }

    @Test
    fun `halfway it reaches over both chips`() {
        val mid = inkAt(a, far, 0.42f)
        assertTrue(mid.right - mid.left > far.right - far.left)
    }

    @Test
    fun `a move that starts from a stretched ink begins exactly there`() {
        val stretched = inkAt(a, far, 0.3f)
        assertEquals(stretched, inkAt(stretched, Span(100f, 180f), 0f))
    }
}
