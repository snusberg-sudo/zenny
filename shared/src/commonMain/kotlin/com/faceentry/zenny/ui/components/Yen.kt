package com.faceentry.zenny.ui.components

/** 1320 → "1,320". Grouping is always a comma: amounts are yen and the UI is English. */
fun Long.groupedDigits(): String {
    val digits = kotlin.math.abs(this).toString()
    val grouped = digits.reversed().chunked(3).joinToString(",").reversed()
    return if (this < 0) "-$grouped" else grouped
}
