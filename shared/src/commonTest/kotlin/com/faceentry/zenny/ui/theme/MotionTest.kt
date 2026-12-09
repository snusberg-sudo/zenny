package com.faceentry.zenny.ui.theme

import kotlin.test.Test
import kotlin.test.assertEquals

class MotionTest {

    @Test
    fun `the phone asking for less motion wins over the switch`() {
        assertEquals(true, reduceMotion(phoneAsks = true, animations = true))
        assertEquals(true, reduceMotion(phoneAsks = false, animations = false))
        assertEquals(false, reduceMotion(phoneAsks = false, animations = true))
    }
}
