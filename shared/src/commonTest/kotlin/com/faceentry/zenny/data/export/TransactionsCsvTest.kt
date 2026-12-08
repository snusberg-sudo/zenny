package com.faceentry.zenny.data.export

import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.PaymentMethod
import com.faceentry.zenny.data.domain.PaymentType
import com.faceentry.zenny.data.domain.Transaction
import com.faceentry.zenny.data.domain.TransactionItem
import com.faceentry.zenny.data.domain.TransactionType
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TransactionsCsvTest {
    private val categories = listOf(Category("1", TransactionType.Expense, "食費", 0, "restaurant", false, 0))
    private val payments = listOf(PaymentMethod("1", "Suica", PaymentType.IcCard, null, true))

    private fun entry(
        id: String = "1", day: Int = 8, shop: String? = null, memo: String? = null, categoryId: String = "1",
        type: TransactionType = TransactionType.Expense, items: List<TransactionItem> = emptyList()
    ) = Transaction(
        id = id, type = type, amountYen = 1234, categoryId = categoryId, paymentMethodId = "1",
        occurredOn = LocalDate(2026, 12, day), counterparty = shop, memo = memo, items = items
    )

    private fun rows(vararg entries: Transaction) =
        transactionsCsv(entries.toList(), categories, payments).removeSuffix("\r\n").split("\r\n").drop(1)

    @Test
    fun `starts with a byte order mark and the columns`() {
        assertEquals("﻿date,type,amount,category,payment method,shop,note,items\r\n", transactionsCsv(emptyList(), categories, payments))
    }

    @Test
    fun `commas quotes and new lines are quoted`() {
        val row = rows(entry(shop = "A, B", memo = "He said \"hi\", ok")).single()
        assertEquals("2026-12-08,expense,1234,食費,Suica,\"A, B\",\"He said \"\"hi\"\", ok\",", row)
        assertTrue("\"one\ntwo\"" in transactionsCsv(listOf(entry(memo = "one\ntwo")), categories, payments))
    }

    @Test
    fun `japanese stays as it is`() = assertEquals("2026-12-08,income,1234,食費,Suica,ローソン,給料,", rows(entry(shop = "ローソン", memo = "給料", type = TransactionType.Income)).single())

    @Test
    fun `items are listed in one cell`() {
        val items = listOf(TransactionItem("牛乳", 238), TransactionItem("卵", 298, quantity = 2.0), TransactionItem("肉", 1000, quantity = 0.5))
        assertEquals("牛乳 ¥238; 卵 x2 ¥596; 肉 x0.5 ¥500", rows(entry(items = items)).single().substringAfterLast(','))
    }

    @Test
    fun `oldest first with CRLF line ends`() {
        assertEquals(listOf("2026-12-01", "2026-12-05", "2026-12-08"), rows(entry("3", 8), entry("2", 5), entry("1", 1)).map { it.substringBefore(',') })
    }

    @Test
    fun `a missing category is empty`() = assertEquals("2026-12-08,expense,1234,,Suica,,,", rows(entry(categoryId = "99")).single())
}
