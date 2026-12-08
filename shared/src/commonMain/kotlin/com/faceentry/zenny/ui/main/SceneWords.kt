package com.faceentry.zenny.ui.main

import androidx.compose.runtime.Immutable
import com.faceentry.zenny.data.domain.Transaction
import kotlinx.datetime.LocalDate

/** The strings the scenes need, already in the right language, so laying out stays a plain function. */
@Immutable
data class SceneWords(
    val everyday: String,
    val bills: String,
    val latest: String,
    val byDay: String,
    val editHome: String,
    val editHomeSub: String,
    val allPaid: String,
    val stillToCome: String,
    val lastMonths: String,
    val other: String,
    val yen: (Long) -> String,
    /** "¥11,370 still to come", from a formatted amount. */
    val left: (String) -> String,
    val nothingIn: (LocalDate) -> String,
    /** "Due 15 Dec". */
    val due: (LocalDate) -> String,
    val join: (String, String) -> String,
    /** "Today", "Yesterday" or "Sat 5 Dec". */
    val day: (LocalDate) -> String,
    val month: (LocalDate) -> String,
    val monthShort: (LocalDate) -> String,
    val title: (Transaction) -> String,
    val sub: (Transaction) -> String,
    /** A `categoryIcon` name. */
    val icon: (Transaction) -> String,
    /** A payment method's name from its id; null is the default one. */
    val paidWith: (String?) -> String
)
