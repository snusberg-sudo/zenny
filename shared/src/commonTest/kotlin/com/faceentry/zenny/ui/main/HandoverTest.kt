package com.faceentry.zenny.ui.main

import com.faceentry.zenny.ui.stage.BlockKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HandoverTest {

    @Test
    fun `a growing screen is see-through until it covers its row`() {
        assertEquals(0f, windowAlpha(0f))
        assertEquals(0.5f, windowAlpha(0.075f), 0.001f)
        assertEquals(1f, windowAlpha(0.15f))
        assertEquals(1f, windowAlpha(1.04f), "a spring going past the end")
        assertEquals(0f, windowAlpha(-0.02f), "or short of the start")
        assertFalse(covers(0.149f))
        assertTrue(covers(0.15f))
    }

    @Test
    fun `a screen with no row never hides one`() {
        assertNull(hiddenRow(rows = listOf(null), covering = setOf(7L), keys = listOf(7L)))
        assertEquals(BlockKey.Entry("a"), hiddenRow(listOf(null, BlockKey.Entry("a")), setOf(7L, 8L), listOf(7L, 8L)))
        assertNull(hiddenRow(listOf(BlockKey.Entry("a")), covering = emptySet(), keys = listOf(7L)))
    }
}
