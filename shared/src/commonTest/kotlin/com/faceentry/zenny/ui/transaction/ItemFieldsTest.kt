package com.faceentry.zenny.ui.transaction

import com.faceentry.zenny.data.domain.TransactionItem
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.items_err_quantity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ItemFieldsTest {
    @Test
    fun `a blank quantity counts once and zero is refused`() {
        assertEquals(1.0, ItemFields(0, "Milk", "218", "").quantityOrNull())
        assertEquals(0.5, ItemFields(0, "Pork", "980", "0.5").quantityOrNull())
        assertNull(ItemFields(0, "Milk", "218", "0").quantityOrNull())
        assertEquals(ItemResult.Invalid(Res.string.items_err_quantity), ItemFields(0, "Milk", "218", "0").toItem())
    }

    @Test
    fun `line totals round to whole yen and wait for a price`() {
        assertEquals(490L, ItemFields(0, "Pork", "980", "0.5").lineTotalYen())
        assertEquals(333L, ItemFields(0, "Tofu", "222", "1.5").lineTotalYen())
        assertNull(ItemFields(0, "Tofu", "", "2").lineTotalYen())
    }

    @Test
    fun `a saved item round trips through the row`() {
        val item = TransactionItem("Eggs", 298, 2.0, taxRate = 8)
        val row = ItemFields.from(3, item)

        assertEquals("2", row.quantity.text.toString())
        assertEquals(ItemResult.Valid(item), row.toItem())
        assertTrue(ItemFields(4).isBlank)
    }

    @Test
    fun `whole quantities read as counts`() {
        assertEquals("2", 2.0.quantityText())
        assertEquals("0.5", 0.5.quantityText())
    }
}
