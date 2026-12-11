package com.faceentry.zenny.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals

class RollingYenTest {

    @Test
    fun `digits keep their place from the right`() {
        val before = rollSlots(114_720)
        val after = rollSlots(98_000)

        assertEquals("¥114,720", before.joinToString(""))
        assertEquals("¥98,000", after.joinToString(""))
        fun kinds(slots: List<Char>) = slots.takeLast(4).map { if (it.isDigit()) 'd' else it }
        assertEquals(listOf(',', 'd', 'd', 'd'), kinds(before))
        assertEquals(kinds(before), kinds(after))
    }

    @Test
    fun `nothing yet is a single zero`() {
        assertEquals("¥0", rollSlots(0).joinToString(""))
    }
}
