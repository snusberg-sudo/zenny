package com.faceentry.zenny.data.receipt

import kotlin.test.Test
import kotlin.test.assertEquals

class ReceiptTextTest {
    @Test
    fun `full width letters and digits become ASCII and the yen sign is unified`() {
        assertEquals("¥1,234 TOTAL", normalizeReceiptText("￥１，２３４　ＴＯＴＡＬ"))
    }

    @Test
    fun `half width katakana becomes full width with its voicing marks`() {
        assertEquals("ギュウニュウ", normalizeReceiptText("ｷﾞｭｳﾆｭｳ"))
        assertEquals("パン ヴ", normalizeReceiptText("ﾊﾟﾝ ｳﾞ"))
        assertEquals("トイレットペーパー", normalizeReceiptText("ﾄｲﾚｯﾄﾍﾟｰﾊﾟｰ"))
    }

    @Test
    fun `runs of spaces collapse`() {
        assertEquals("合 計 ¥810", normalizeReceiptText("合　　計     ¥810  "))
    }

    @Test
    fun `fragments on the same row join left to right`() {
        val fragments = listOf(
            TextFragment("¥158", 0.80f, 0.300f, 0.95f, 0.330f),
            TextFragment("おにぎり", 0.05f, 0.302f, 0.40f, 0.332f),
            TextFragment("セブン-イレブン", 0.20f, 0.050f, 0.80f, 0.090f),
            // Slightly lower, as on a page that isn't quite level.
            TextFragment("¥498", 0.80f, 0.352f, 0.95f, 0.382f),
            TextFragment("サラダチキン", 0.05f, 0.345f, 0.45f, 0.375f)
        )

        assertEquals(listOf("セブン-イレブン", "おにぎり ¥158", "サラダチキン ¥498"), assembleLines(fragments))
    }
}
