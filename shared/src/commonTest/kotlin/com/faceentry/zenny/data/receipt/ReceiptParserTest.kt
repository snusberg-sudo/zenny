package com.faceentry.zenny.data.receipt

import com.faceentry.zenny.data.domain.TransactionItem
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReceiptParserTest {
    private val today = LocalDate(2026, 9, 8)

    private val konbini = """
        セブン-イレブン
        中目黒1丁目店
        東京都目黒区中目黒1-2-3
        TEL 03-1234-5678
        領収書
        2026年9月7日(月) 12:34
        レジ2 責No.035
        おにぎり 紅しゃけ ※ ¥158
        サラダチキン ※ ¥498
        やさいジュース ※
          3個 × 単198   ¥594
        ポリ袋 ¥3
        小計 (8点) ¥1,253
        (8%対象 ¥1,250 内消費税 ¥92)
        (10%対象 ¥3 内消費税 ¥0)
        合　計 ¥1,253
        お預り ¥2,000
        お釣り ¥747
        ※印は軽減税率対象商品です
    """.trimIndent().lines()

    // Half-width katakana, as many supermarket printers still print; tax added at the till (外税).
    private val supermarket = """
        イオンスタイル目黒
        電話:03-5555-1234
        令和8年9月3日(木) 18:05
        *ｷﾞｭｳﾆｭｳ 1L
         2ｺX単218           436
        *ﾀﾏｺﾞ 10ｺ          298
        *ﾍﾞｰｺﾝ             348
         値引              -50
        ﾄｲﾚｯﾄﾍﾟｰﾊﾟｰ        598
        小計              1,630
        外税8%対象額      1,032
        外税10%対象額       598
        外税               141
        合計              1,771
        お預り           2,000
        お釣り             229
        *印は軽減税率対象です
    """.trimIndent().lines()

    private val cafe = """
        Starbucks Coffee
        渋谷店
        26/09/08 08:15
        Tall Latte        490
        Scone             320
        --------------------
        TOTAL
        ¥810
        VISA              810
    """.trimIndent().lines()

    @Test
    fun `a konbini receipt gives its total date shop and items`() {
        val receipt = parseReceipt(konbini, today)

        assertEquals(1_253L, receipt.totalYen)
        assertEquals(LocalDate(2026, 9, 7), receipt.date)
        assertEquals("セブン-イレブン", receipt.merchant)
        assertEquals(
            listOf(
                TransactionItem("おにぎり 紅しゃけ", 158, 1.0, taxRate = 8),
                TransactionItem("サラダチキン", 498, 1.0, taxRate = 8),
                TransactionItem("やさいジュース", 198, 3.0, taxRate = 8),
                TransactionItem("ポリ袋", 3, 1.0, taxRate = 10)
            ),
            receipt.items
        )
    }

    @Test
    fun `a supermarket receipt reads katakana quantities discounts and a Reiwa date`() {
        val receipt = parseReceipt(supermarket, today)

        // 合計, not the cash handed over or the change.
        assertEquals(1_771L, receipt.totalYen)
        assertEquals(LocalDate(2026, 9, 3), receipt.date)
        assertEquals("イオンスタイル目黒", receipt.merchant)
        assertEquals(
            listOf(
                TransactionItem("ギュウニュウ 1L", 218, 2.0, taxRate = 8),
                TransactionItem("タマゴ 10コ", 298, 1.0, taxRate = 8),
                // 348 less the 50 off printed under it.
                TransactionItem("ベーコン", 298, 1.0, taxRate = 8),
                TransactionItem("トイレットペーパー", 598, 1.0, taxRate = 10)
            ),
            receipt.items
        )
        // Tax was added on top, so the items cover less than the total.
        assertEquals(1_630L, receipt.items.sumOf { it.lineTotalYen })
    }

    @Test
    fun `a total printed under its label and a two digit year are read`() {
        val receipt = parseReceipt(cafe, today)

        assertEquals(810L, receipt.totalYen)
        assertEquals(LocalDate(2026, 9, 8), receipt.date)
        assertEquals("Starbucks Coffee", receipt.merchant)
        assertEquals(listOf(TransactionItem("Tall Latte", 490), TransactionItem("Scone", 320)), receipt.items)
    }

    @Test
    fun `without a total line the amount paid is used`() {
        val receipt = parseReceipt(listOf("ラーメン一蘭", "ラーメン 980", "お支払い金額 ¥980", "お預り ¥1,000", "お釣り ¥20"), today)

        assertEquals(980L, receipt.totalYen)
    }

    @Test
    fun `items that come to more than the total are dropped`() {
        val receipt = parseReceipt(listOf("Shop", "Thing 900", "Other 500", "合計 ¥1,000"), today)

        assertEquals(1_000L, receipt.totalYen)
        assertTrue(receipt.items.isEmpty())
    }

    @Test
    fun `future and implausible dates are ignored`() {
        assertNull(parseReceipt(listOf("2026/10/01 合計 ¥500"), today).date)
        assertNull(parseReceipt(listOf("2026/02/30 合計 ¥500"), today).date)
        assertNull(parseReceipt(listOf("2015/09/01 合計 ¥500"), today).date)
    }

    @Test
    fun `a photo with no receipt on it reads as empty`() {
        val receipt = parseReceipt(listOf("12:34", "0120-123-456"), today)
        assertTrue(receipt.isEmpty, receipt.toString())
    }

    @Test
    fun `a 軽 inside a word is part of the name`() {
        val receipt = parseReceipt(listOf("Cafe", "軽食セット 軽 ¥650", "合計 ¥650"), today)

        assertEquals(listOf(TransactionItem("軽食セット", 650, 1.0, taxRate = 8)), receipt.items)
    }
}
