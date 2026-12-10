package com.faceentry.zenny.ui.main

import androidx.compose.runtime.Immutable
import com.faceentry.zenny.data.domain.Category
import com.faceentry.zenny.data.domain.PaymentMethod
import com.faceentry.zenny.data.domain.RecurringTransaction
import com.faceentry.zenny.data.domain.Transaction
import com.faceentry.zenny.ui.stage.BlockKey
import com.faceentry.zenny.ui.stats.monthStart
import com.faceentry.zenny.ui.stats.nextMonth
import com.faceentry.zenny.ui.stats.previousMonth
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

/** Stands in for a category or payment method that no longer exists. */
internal const val OTHER_ID = "other"
internal const val LATEST_COUNT = 4

/** [name] is null for entries whose category or payment method no longer exists: "Other". */
@Immutable
data class LedgerGroup(
    val key: BlockKey.Group,
    val name: String?,
    val icon: String?,
    val totalYen: Long,
    val entries: List<Transaction>
)

/** A bill not paid yet. Only the oldest of each can be marked as paid, see [RecurringTransaction.canLog]. */
@Immutable
data class UpcomingBill(val rule: RecurringTransaction, val dueOn: LocalDate, val canMark: Boolean)

/** [diffYen] above zero means more was spent than in [month]; [samePeriod] when only its first days were counted. */
@Immutable
data class MonthCompare(val diffYen: Long, val month: LocalDate, val samePeriod: Boolean)

/** Everything the tabs show about one calendar month. Groups hold everyday spending: no bills, no income. */
@Immutable
data class MonthLedger(
    /** Its first day. */
    val month: LocalDate,
    val today: LocalDate,
    val spentYen: Long,
    val everydayYen: Long,
    val billsYen: Long,
    val incomeYen: Long,
    /** Null when there is nothing to compare with. */
    val compare: MonthCompare?,
    /** Largest first. */
    val byCategory: List<LedgerGroup>,
    val byPayment: List<LedgerGroup>,
    /** In order; days without spending are left out. */
    val byDay: List<LedgerGroup>,
    val bills: LedgerGroup?,
    /** Empty for a past month. */
    val upcoming: List<UpcomingBill>,
    val latest: List<Transaction>,
    /** No entries of either type and nothing still to come. */
    val isEmpty: Boolean
) {
    val isCurrent: Boolean get() = month == today.monthStart()
}

/** A bill is an expense that was logged from a recurring one. */
internal val Transaction.isBill: Boolean get() = !isIncome && recurringId != null

fun monthLedger(
    transactions: List<Transaction>,
    categories: List<Category>,
    payments: List<PaymentMethod>,
    rules: List<RecurringTransaction>,
    month: LocalDate,
    today: LocalDate
): MonthLedger {
    val start = month.monthStart()
    val isCurrent = start == today.monthStart()
    val inMonth = transactions.filter { it.occurredOn.monthStart() == start }
    val expenses = inMonth.filter { !it.isIncome }
    val (bills, everyday) = expenses.partition { it.isBill }
    val spent = expenses.total()

    val categoryById = categories.associateBy { it.id }
    val paymentById = payments.associateBy { it.id }
    val upcoming = if (isCurrent) upcomingBills(rules, start, today) else emptyList()

    return MonthLedger(
        month = start,
        today = today,
        spentYen = spent,
        everydayYen = everyday.total(),
        billsYen = bills.total(),
        incomeYen = inMonth.filter { it.isIncome }.total(),
        compare = compare(transactions, spent, start, today, isCurrent),
        byCategory = everyday.groupBy { categoryById[it.categoryId] }
            .map { (category, list) -> group("cat:${category?.id ?: OTHER_ID}", category?.name, category?.iconName, list) }
            .sortedByDescending { it.totalYen },
        byPayment = everyday.groupBy { paymentById[it.paymentMethodId] }
            .map { (payment, list) -> group("pay:${payment?.id ?: OTHER_ID}", payment?.name, null, list) }
            .sortedByDescending { it.totalYen },
        byDay = everyday.groupBy { it.occurredOn }.toList().sortedBy { it.first }
            .map { (day, list) -> group("day:$day", null, null, list) },
        bills = bills.takeIf { it.isNotEmpty() }?.let { group("bills", null, null, it) },
        upcoming = upcoming,
        latest = expenses.sortedByDescending { it.occurredOn }.take(LATEST_COUNT),
        isEmpty = inMonth.isEmpty() && upcoming.isEmpty()
    )
}

/** The current month is only partly over, so it is held against the same days of the month before. */
private fun compare(transactions: List<Transaction>, spent: Long, start: LocalDate, today: LocalDate, isCurrent: Boolean): MonthCompare? {
    val previousStart = previousMonth(start)
    val previousEnd = if (isCurrent) today.minus(1, DateTimeUnit.MONTH) else start.minus(1, DateTimeUnit.DAY)
    val previous = transactions.filter { !it.isIncome && it.occurredOn in previousStart..previousEnd }.total()
    return if (previous == 0L) null else MonthCompare(spent - previous, previousStart, isCurrent)
}

/** This month's unpaid bills and anything overdue, oldest first. */
private fun upcomingBills(rules: List<RecurringTransaction>, start: LocalDate, today: LocalDate): List<UpcomingBill> {
    val monthEnd = nextMonth(start).minus(1, DateTimeUnit.DAY)
    return rules.filter { !it.isIncome }
        .flatMap { rule ->
            rule.dueOn(monthEnd).mapIndexed { index, date -> UpcomingBill(rule, date, canMark = index == 0 && rule.canLog(today)) }
        }
        .sortedBy { it.dueOn }
}

private fun List<Transaction>.total() = sumOf { it.amountYen }

private fun group(id: String, name: String?, icon: String?, entries: List<Transaction>) =
    LedgerGroup(BlockKey.Group(id), name, icon, entries.total(), entries)
