package com.faceentry.zenny.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.PaymentMethod
import com.faceentry.zenny.data.domain.Transaction
import com.faceentry.zenny.ui.components.dateStyle
import com.faceentry.zenny.ui.components.dayMonth
import com.faceentry.zenny.ui.components.groupedDigits
import com.faceentry.zenny.ui.components.monthName
import com.faceentry.zenny.ui.components.shortMonthName
import com.faceentry.zenny.ui.components.weekdayDayMonth
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import org.jetbrains.compose.resources.stringResource
import zenny.shared.generated.resources.Res
import zenny.shared.generated.resources.main_all_paid
import zenny.shared.generated.resources.main_bills
import zenny.shared.generated.resources.main_by_day
import zenny.shared.generated.resources.main_due
import zenny.shared.generated.resources.main_edit_home
import zenny.shared.generated.resources.main_edit_home_sub
import zenny.shared.generated.resources.main_everyday
import zenny.shared.generated.resources.main_join
import zenny.shared.generated.resources.main_last_months
import zenny.shared.generated.resources.main_latest
import zenny.shared.generated.resources.main_left_to_come
import zenny.shared.generated.resources.main_no_match
import zenny.shared.generated.resources.main_nothing_in
import zenny.shared.generated.resources.main_older_left_out
import zenny.shared.generated.resources.main_other
import zenny.shared.generated.resources.main_still_to_come
import zenny.shared.generated.resources.main_today
import zenny.shared.generated.resources.main_yesterday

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
    val noMatch: String,
    val olderLeftOut: String,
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
    /** A `categoryIcon` name, from a category id. */
    val icon: (String) -> String,
    /** A payment method's name from its id; null is the default one. */
    val paidWith: (String?) -> String
)

/** The same instance until the language, the day, or a name changes, so layouts can be remembered on it. */
@Composable
fun rememberSceneWords(categories: List<Category>, payments: List<PaymentMethod>, today: LocalDate): SceneWords {
    val style = dateStyle()
    val allPaid = stringResource(Res.string.main_all_paid)
    val bills = stringResource(Res.string.main_bills)
    val byDay = stringResource(Res.string.main_by_day)
    val due = stringResource(Res.string.main_due)
    val editHome = stringResource(Res.string.main_edit_home)
    val editHomeSub = stringResource(Res.string.main_edit_home_sub)
    val everyday = stringResource(Res.string.main_everyday)
    val joined = stringResource(Res.string.main_join)
    val lastMonths = stringResource(Res.string.main_last_months)
    val latest = stringResource(Res.string.main_latest)
    val leftToCome = stringResource(Res.string.main_left_to_come)
    val noMatch = stringResource(Res.string.main_no_match)
    val nothingIn = stringResource(Res.string.main_nothing_in)
    val olderLeftOut = stringResource(Res.string.main_older_left_out)
    val other = stringResource(Res.string.main_other)
    val stillToCome = stringResource(Res.string.main_still_to_come)
    val todayWord = stringResource(Res.string.main_today)
    val yesterday = stringResource(Res.string.main_yesterday)

    return remember(style, everyday, categories, payments, today) {
        val categoryById = categories.associateBy { it.id }
        val paymentById = payments.associateBy { it.id }
        val defaultPayment = payments.firstOrNull { it.isDefault } ?: payments.firstOrNull()
        fun fill(pattern: String, vararg values: String) =
            values.foldIndexed(pattern) { i, text, value -> text.replace("%${i + 1}\$s", value) }

        val join = { a: String, b: String -> fill(joined, a, b) }
        val categoryName = { id: String -> categoryById[id]?.name ?: other }
        val paidWith = { id: String? -> (if (id == null) defaultPayment else paymentById[id])?.name ?: other }

        SceneWords(
            everyday = everyday,
            bills = bills,
            latest = latest,
            byDay = byDay,
            editHome = editHome,
            editHomeSub = editHomeSub,
            allPaid = allPaid,
            stillToCome = stillToCome,
            lastMonths = lastMonths,
            other = other,
            noMatch = noMatch,
            olderLeftOut = olderLeftOut,
            yen = { "¥" + it.groupedDigits() },
            left = { fill(leftToCome, it) },
            nothingIn = { fill(nothingIn, it.monthName(style)) },
            due = { fill(due, it.dayMonth(style)) },
            join = join,
            day = {
                when (it) {
                    today -> todayWord
                    today.minus(1, DateTimeUnit.DAY) -> yesterday
                    else -> it.weekdayDayMonth(today, style)
                }
            },
            month = { it.monthName(style) },
            monthShort = { it.shortMonthName(style) },
            title = { it.counterparty ?: it.memo ?: categoryName(it.categoryId) },
            sub = { join(categoryName(it.categoryId), paidWith(it.paymentMethodId)) },
            icon = { categoryById[it]?.iconName ?: "sell" },
            paidWith = paidWith
        )
    }
}
