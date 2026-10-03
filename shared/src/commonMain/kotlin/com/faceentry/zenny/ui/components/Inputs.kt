package com.faceentry.zenny.ui.components

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.then

/** Whole yen typed into a box: digits only, and no more than the Add transaction keypad allows. */
val YenInput: InputTransformation = InputTransformation.maxLength(8).then {
    if (!asCharSequence().all { it.isDigit() }) revertAllChanges()
}

/** A quantity: digits with at most one decimal point, e.g. "2" or "0.5". */
val QuantityInput: InputTransformation = InputTransformation.maxLength(5).then {
    val text = asCharSequence()
    if (!text.all { it.isDigit() || it == '.' } || text.count { it == '.' } > 1) revertAllChanges()
}
