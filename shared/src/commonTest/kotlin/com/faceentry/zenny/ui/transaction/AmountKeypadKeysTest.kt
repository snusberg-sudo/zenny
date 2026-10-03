package com.faceentry.zenny.ui.transaction

import androidx.compose.ui.input.key.Key
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AmountKeypadKeysTest {

    @Test
    fun `top row and numpad digits both type`() {
        assertEquals(AmountKey.Digits("7"), amountKeyFor(Key.Seven))
        assertEquals(AmountKey.Digits("7"), amountKeyFor(Key.NumPad7))
        assertEquals(AmountKey.Digits("0"), amountKeyFor(Key.NumPad0))
    }

    @Test
    fun `backspace deletes a digit`() {
        assertEquals(AmountKey.Backspace, amountKeyFor(Key.Backspace))
    }

    @Test
    fun `letters and separators are ignored`() {
        assertNull(amountKeyFor(Key.A))
        assertNull(amountKeyFor(Key.Period))
        assertNull(amountKeyFor(Key.Minus))
    }
}
