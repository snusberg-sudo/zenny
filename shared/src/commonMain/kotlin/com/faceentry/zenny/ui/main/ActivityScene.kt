package com.faceentry.zenny.ui.main

import androidx.compose.runtime.Immutable
import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.PaymentMethod
import com.faceentry.zenny.data.domain.Transaction
import com.faceentry.zenny.ui.figure.FigureKind
import com.faceentry.zenny.ui.stage.BlockKey
import com.faceentry.zenny.ui.stage.BlockLook
import com.faceentry.zenny.ui.stage.LabelStyle
import com.faceentry.zenny.ui.stage.StageLayout
import com.faceentry.zenny.ui.stats.monthStart
import kotlinx.datetime.LocalDate

/** What Activity is narrowed to. A category or payment method means everyday spending, like the block that opened it. */
sealed interface ActivityFilter {
    data object All : ActivityFilter

    /** [id] may be [OTHER_ID]. */
    data class OfCategory(val id: String) : ActivityFilter
    data class OfPayment(val id: String) : ActivityFilter
    data object Bills : ActivityFilter
    data object Income : ActivityFilter
}

/** [spentYen] leaves income out. */
@Immutable
data class ActivityDay(val date: LocalDate, val spentYen: Long, val entries: List<Transaction>)

/** Newest day first. With no search text only [month]; a search looks through every month. */
fun activityDays(
    transactions: List<Transaction>,
    categories: List<Category>,
    payments: List<PaymentMethod>,
    month: LocalDate,
    filter: ActivityFilter,
    query: String
): List<ActivityDay> {
    val start = month.monthStart()
    val text = query.trim()
    val categoryNames = categories.associate { it.id to it.name }
    val paymentNames = payments.associate { it.id to it.name }

    fun inFilter(entry: Transaction) = when (filter) {
        ActivityFilter.All -> true
        ActivityFilter.Bills -> entry.isBill
        ActivityFilter.Income -> entry.isIncome
        is ActivityFilter.OfCategory -> entry.isEveryday && entry.categoryId.orOther(categoryNames) == filter.id
        is ActivityFilter.OfPayment -> entry.isEveryday && entry.paymentMethodId.orOther(paymentNames) == filter.id
    }

    fun matches(entry: Transaction) =
        if (text.isEmpty()) entry.occurredOn.monthStart() == start
        else listOf(entry.counterparty, entry.memo, categoryNames[entry.categoryId], paymentNames[entry.paymentMethodId])
            .any { it != null && it.contains(text, ignoreCase = true) }

    return transactions.filter { inFilter(it) && matches(it) }
        .groupBy { it.occurredOn }
        .toList()
        .sortedByDescending { it.first }
        .map { (date, entries) -> ActivityDay(date, entries.filter { !it.isIncome }.sumOf { it.amountYen }, entries) }
}

/** Unpaid bills belong to All and to the bills filter, like the ones already paid. */
fun activityBills(
    upcoming: List<UpcomingBill>,
    categories: List<Category>,
    payments: List<PaymentMethod>,
    filter: ActivityFilter,
    query: String
): List<UpcomingBill> {
    if (filter != ActivityFilter.All && filter != ActivityFilter.Bills) return emptyList()
    val text = query.trim()
    if (text.isEmpty()) return upcoming
    return upcoming.filter { bill ->
        listOf(
            bill.rule.name,
            categories.firstOrNull { it.id == bill.rule.categoryId }?.name,
            payments.firstOrNull { it.id == bill.rule.paymentMethodId }?.name
        ).any { it != null && it.contains(text, ignoreCase = true) }
    }
}

private val Transaction.isEveryday: Boolean get() = !isIncome && !isBill

private fun String.orOther(known: Map<String, String>): String = if (this in known) this else OTHER_ID

/** A search can match years of entries; more rows than this can't be read anyway. */
const val SEARCH_ROWS = 300

fun activityScene(
    days: List<ActivityDay>,
    upcoming: List<UpcomingBill>,
    month: LocalDate,
    words: SceneWords,
    width: Float,
    /** By a filter or a search, so an empty list doesn't mean an empty month. */
    narrowed: Boolean = false,
    /** About how many entries to lay out, newest first and by whole days. */
    limit: Int = Int.MAX_VALUE
): StageLayout {
    val kit = SceneKit(words, width)
    var y = 8f

    if (upcoming.isNotEmpty()) {
        kit.label("soon", y, words.stillToCome, LabelStyle.Quiet, words.yen(upcoming.sumOf { it.rule.amountYen }))
        y += 22f
        upcoming.forEach { bill ->
            kit.row(
                key = BlockKey.Group("due:${bill.rule.id}:${bill.dueOn}"),
                y = y,
                icon = words.icon(bill.rule.categoryId),
                title = bill.rule.name,
                sub = words.join(words.due(bill.dueOn), words.paidWith(bill.rule.paymentMethodId)),
                amount = words.yen(bill.rule.amountYen),
                look = BlockLook.Outline
            )
            y += ROW
        }
        y += 14f
    }

    var rows = 0
    val shown = days.takeWhile { day -> (rows < limit).also { rows += day.entries.size } }
    shown.forEach { day ->
        val spent = words.yen(day.spentYen).takeIf { day.entries.any { !it.isIncome } }
        kit.label("day:${day.date}", y, words.day(day.date), LabelStyle.Quiet, spent)
        y += 22f
        day.entries.forEach {
            kit.entry(it, y, words.sub(it))
            y += ROW
        }
        y += 14f
    }

    if (shown.size < days.size) {
        kit.label("older", y, words.olderLeftOut, LabelStyle.Quiet)
        y += 22f
    }

    if (days.isEmpty() && upcoming.isEmpty()) {
        y = 20f
        y += kit.figure(if (narrowed) FigureKind.Loupe else FigureKind.Feed, y) + 8f
        kit.label("nothing", y, if (narrowed) words.noMatch else words.nothingIn(month.monthStart()), LabelStyle.Quiet)
        y += 40f
    }
    return kit.build(y)
}
