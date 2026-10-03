package com.faceentry.zenny.ui.transaction

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class TransactionDayLabelTest {
    private val today = LocalDate(2026, 9, 30)

    @Test
    fun `a day this year has no year`() {
        assertEquals("Fri, Sep 4", transactionDayLabel(LocalDate(2026, 9, 4), today))
    }

    @Test
    fun `a day in another year shows the year`() {
        assertEquals("Wed, Dec 31, 2025", transactionDayLabel(LocalDate(2025, 12, 31), today))
    }
}
