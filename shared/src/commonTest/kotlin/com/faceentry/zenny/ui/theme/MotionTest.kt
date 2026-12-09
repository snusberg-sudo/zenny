package com.faceentry.zenny.ui.theme

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MotionTest {

    @Test
    fun `the phone asking for less motion wins over the switch`() {
        assertEquals(true, reduceMotion(phoneAsks = true, animations = true))
        assertEquals(true, reduceMotion(phoneAsks = false, animations = false))
        assertEquals(false, reduceMotion(phoneAsks = false, animations = true))
    }

    @Test
    fun `the sheet comes up gradually and is nearly there by halfway`() {
        assertTrue(InkMotion.SheetIn.transform(0.15f) in 0.25f..0.40f)
        assertTrue(InkMotion.SheetIn.transform(0.5f) >= 0.9f)
    }
}
