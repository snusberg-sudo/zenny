package com.faceentry.zenny.ui.transaction

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Stable
import com.faceentry.zenny.data.domain.TransactionItem
import kotlin.math.roundToLong
import org.jetbrains.compose.resources.StringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.items_err_name
import zenny.shared.generated.resources.items_err_price
import zenny.shared.generated.resources.items_err_quantity

/**
 * One editable line in the form's Items card. Its fields are text-field state, so the rows live on the
 * ViewModel beside the other fields rather than in the UI state. [taxRate] isn't edited on the form; it
 * rides along so a scanned or saved rate survives an edit.
 */
@Stable
class ItemFields(
    val key: Long,
    name: String = "",
    unitPrice: String = "",
    quantity: String = "1",
    val taxRate: Int? = null
) {
    val name = TextFieldState(name)
    val unitPrice = TextFieldState(unitPrice)
    val quantity = TextFieldState(quantity)

    /** Neither a name nor a price: an untouched row, left out on save. */
    val isBlank: Boolean get() = name.text.isBlank() && unitPrice.text.isBlank()

    /** A blank quantity counts once; null when it isn't a number above zero. */
    fun quantityOrNull(): Double? {
        val text = quantity.text.toString().trim()
        if (text.isEmpty()) return 1.0
        return text.toDoubleOrNull()?.takeIf { it > 0 }
    }

    /** For the running totals: null until there's a price and a usable quantity. */
    fun lineTotalYen(): Long? {
        val price = unitPrice.text.toString().toLongOrNull() ?: return null
        val qty = quantityOrNull() ?: return null
        return (price * qty).roundToLong()
    }

    /** The item this row describes, or why it can't be saved. Only call on a row that isn't [isBlank]. */
    fun toItem(): ItemResult {
        val trimmedName = name.text.toString().trim()
        val price = unitPrice.text.toString().toLongOrNull()
        val qty = quantityOrNull()
        return when {
            trimmedName.isEmpty() -> ItemResult.Invalid(Res.string.items_err_name)
            price == null -> ItemResult.Invalid(Res.string.items_err_price)
            qty == null -> ItemResult.Invalid(Res.string.items_err_quantity)
            else -> ItemResult.Valid(TransactionItem(trimmedName, price, qty, taxRate))
        }
    }

    companion object {
        fun from(key: Long, item: TransactionItem) = ItemFields(
            key = key,
            name = item.name,
            unitPrice = item.unitPriceYen.toString(),
            quantity = item.quantity.quantityText(),
            taxRate = item.taxRate
        )
    }
}

sealed interface ItemResult {
    data class Valid(val item: TransactionItem) : ItemResult
    data class Invalid(val error: StringResource) : ItemResult
}

/** 2.0 → "2", 0.5 → "0.5": whole quantities read as counts. */
fun Double.quantityText(): String =
    if (this % 1.0 == 0.0) toLong().toString() else toString()
