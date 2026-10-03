package com.faceentry.zenny.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class LineBreaksTest {
    /** Shows each word joiner as `|`. */
    private fun String.joined() = withJapaneseLineBreaks().replace('⁠', '|')

    @Test
    fun `small kana and the long-vowel mark stay with the character before`() {
        assertEquals("記録しまし|ょう", "記録しましょう".joined())
        assertEquals("カ|ード", "カード".joined())
        assertEquals("使|っている", "使っている".joined())
    }

    @Test
    fun `punctuation and closing brackets never start a line`() {
        assertEquals("現金|、カ|ード|。", "現金、カード。".joined())
        assertEquals("「|コンビニ|」に一致", "「コンビニ」に一致".joined())
    }

    @Test
    fun `an opening bracket stays with what follows`() {
        assertEquals("「|東京", "「東京".joined())
        assertEquals("記録「", "記録「".joined())
    }

    @Test
    fun `a run of rule characters gets one joiner between each pair`() {
        assertEquals("ち|ょ|っと", "ちょっと".joined())
        assertEquals("（|ー|）", "（ー）".joined())
    }

    @Test
    fun `a rule character at the start needs no joiner`() {
        assertEquals("ー|ー", "ーー".joined())
        assertEquals("、あ", "、あ".joined())
    }

    @Test
    fun `text without Japanese rule characters comes back unchanged`() {
        val english = "No payment methods yet. Add the ones you use: cash, cards (IC), QR."
        assertSame(english, english.withJapaneseLineBreaks())
        assertSame("支払い方法", "支払い方法".withJapaneseLineBreaks())
    }

    @Test
    fun `running it twice adds nothing`() {
        val once = "「コンビニ」に一致する記録はありません。現金、カード".withJapaneseLineBreaks()
        assertEquals(once, once.withJapaneseLineBreaks())
    }
}
