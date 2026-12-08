package com.faceentry.zenny.data.domain

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlin.math.roundToLong

/** [wire] is the backend's `frequency` string. Anything unknown reads as [Monthly], the common case. */
enum class Frequency(val wire: String) {
    Daily("daily"),
    Weekly("weekly"),
    Monthly("monthly"),
    Yearly("yearly");

    companion object {
        fun fromWire(value: String?): Frequency = entries.firstOrNull { it.wire == value } ?: Monthly
    }
}

/** A bill, subscription or salary that repeats. Logging one creates an ordinary [Transaction]. */
data class RecurringTransaction(
    val id: String,
    val type: TransactionType,
    /** "Netflix", "Salary"; also what a logged transaction shows as its counterparty. */
    val name: String,
    /** Whole yen, always positive, like [Transaction.amountYen]. */
    val amountYen: Long,
    /** A category of the same [type]. */
    val categoryId: String,
    /** `null` means the default method when it is logged. */
    val paymentMethodId: String?,
    val frequency: Frequency,
    /** Every N [frequency] periods; never below 1. */
    val intervalCount: Int,
    /** The first occurrence, and the anchor every later one is counted from. */
    val startDate: LocalDate,
    /** The last day an occurrence may fall on; `null` means it doesn't end. */
    val endDate: LocalDate?,
    /** The oldest occurrence not yet logged. */
    val nextDueOn: LocalDate,
    /** Saved for later: nothing sends a reminder yet. */
    val remindDaysBefore: Int?,
    /** False once cancelled or paused; it is then never due. */
    val isActive: Boolean
) {
    val isIncome: Boolean get() = type == TransactionType.Income

    /**
     * The first occurrence after [date]. Counted from [startDate], never stepped from the previous one,
     * so a bill on the 31st falls on Feb 28 and is back on Mar 31 rather than drifting to the 28th.
     * `null` when it falls after [endDate].
     */
    fun occurrenceAfter(date: LocalDate): LocalDate? {
        var n = 0
        var next = startDate
        while (next <= date) next = occurrence(++n)
        return next.takeIf { endDate == null || it <= endDate }
    }

    /** The occurrences from [nextDueOn] up to [today], oldest first; empty when paused or nothing is due. */
    fun dueOn(today: LocalDate): List<LocalDate> {
        if (!isActive) return emptyList()
        val due = mutableListOf<LocalDate>()
        var date: LocalDate? = nextDueOn.takeIf { endDate == null || it <= endDate }
        while (date != null && date <= today) {
            due += date
            date = occurrenceAfter(date)
        }
        return due
    }

    /** What it costs (or brings in) in an average month, to the nearest yen. */
    val monthlyYen: Long
        get() {
            val perYear = when (frequency) {
                Frequency.Daily -> 365.0
                Frequency.Weekly -> 52.0
                Frequency.Monthly -> 12.0
                Frequency.Yearly -> 1.0
            } / intervalCount.coerceAtLeast(1)
            return (amountYen * perYear / 12).roundToLong()
        }

    /** The occurrence before [nextDueOn]; for the very first one, the date one period earlier. */
    fun previousDue(): LocalDate {
        var n = 0
        while (occurrence(n) < nextDueOn) n++
        return occurrence(n - 1)
    }

    /** True once the occurrence before this one has passed, so a bill can be paid a little early but never twice ahead. */
    fun canLog(today: LocalDate): Boolean = isActive && today > previousDue()

    private fun occurrence(n: Int): LocalDate {
        val steps = n * intervalCount.coerceAtLeast(1)
        return when (frequency) {
            Frequency.Daily -> startDate.plus(steps, DateTimeUnit.DAY)
            Frequency.Weekly -> startDate.plus(steps, DateTimeUnit.WEEK)
            Frequency.Monthly -> startDate.plus(steps, DateTimeUnit.MONTH)
            Frequency.Yearly -> startDate.plus(steps, DateTimeUnit.YEAR)
        }
    }
}
