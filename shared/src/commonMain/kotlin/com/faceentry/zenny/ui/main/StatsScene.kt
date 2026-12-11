package com.faceentry.zenny.ui.main

import com.faceentry.zenny.ui.figure.FigureKind
import com.faceentry.zenny.ui.stage.BlockKey
import com.faceentry.zenny.ui.stage.BlockLook
import com.faceentry.zenny.ui.stage.BlockRect
import com.faceentry.zenny.ui.stage.BlockSpec
import com.faceentry.zenny.ui.stage.LabelSpec
import com.faceentry.zenny.ui.stage.LabelStyle
import com.faceentry.zenny.ui.stage.StageLayout
import com.faceentry.zenny.ui.stats.MonthTotal
import kotlinx.datetime.LocalDate
import kotlin.math.max
import kotlin.math.min

enum class StatsMode { Category, Day, Paid }

private const val BAR_STEP = 58f
private const val DAY_CHART = 170f
private const val TREND_CHART = 110f

/** [day] is the one picked in [StatsMode.Day]; without spending on it, the biggest day is shown. */
fun statsScene(
    ledger: MonthLedger,
    trend: List<MonthTotal>,
    mode: StatsMode,
    day: LocalDate?,
    words: SceneWords,
    width: Float
): StageLayout {
    val kit = SceneKit(words, width)
    val height = when (mode) {
        StatsMode.Category -> kit.trend(ledger, trend, kit.bars(ledger, ledger.byCategory))
        StatsMode.Paid -> kit.bars(ledger, ledger.byPayment)
        StatsMode.Day -> kit.days(ledger, day)
    }
    return kit.build(height + 10f)
}

/** The line, under the feed when the month has nothing at all. */
private fun SceneKit.nothing(ledger: MonthLedger): Float {
    var y = 20f
    if (ledger.isEmpty) y += figure(FigureKind.Feed, y) + 8f
    label("nothing", y, words.nothingIn(ledger.month), LabelStyle.Quiet)
    return y + 40f
}

/** One bar per group, then the bills. Returns where it ends, like the functions below. */
private fun SceneKit.bars(ledger: MonthLedger, groups: List<LedgerGroup>): Float {
    if (groups.isEmpty() && !ledger.hasBills) return nothing(ledger)

    var y = 4f
    val most = groups.firstOrNull()?.totalYen ?: 1L
    groups.forEachIndexed { index, group ->
        val name = group.name ?: words.other
        val amount = words.yen(group.totalYen)
        labels += LabelSpec("bar:${group.key.id}", 0f, y, width, name, amount = amount)
        blocks += BlockSpec(
            key = group.key,
            rect = BlockRect(0f, y + 27f, max(8f, width * group.totalYen / most), 12f, 4f),
            look = BlockLook.Solid,
            shade = shade(index, groups.size),
            spoken = words.join(name, amount),
            members = group.entries.map { it.id },
            weights = group.entries.map { it.amountYen },
            touch = BlockRect(0f, y - 4f, width, BAR_STEP, 0f)
        )
        y += BAR_STEP
    }
    return if (bills(ledger, y + 4f)) y + 4f + ROW else y
}

private fun SceneKit.days(ledger: MonthLedger, day: LocalDate?): Float {
    val biggest = ledger.byDay.maxByOrNull { it.totalYen } ?: return nothing(ledger)
    val chosen = ledger.byDay.firstOrNull { it.entries.first().occurredOn == day } ?: biggest
    val date = chosen.entries.first().occurredOn

    dayBars(ledger, 4f, DAY_CHART, date)
    var y = 4f + DAY_CHART + 48f
    label("chosen", y, words.day(date), LabelStyle.Heading, words.yen(chosen.totalYen))
    y += 26f
    chosen.entries.forEach {
        entry(it, y, words.sub(it))
        y += ROW
    }
    return y
}

/** All spending, month by month. Tapping a bar goes to that month. */
private fun SceneKit.trend(ledger: MonthLedger, trend: List<MonthTotal>, top: Float): Float {
    val most = trend.maxOfOrNull { it.totalYen } ?: 0L
    if (most == 0L) return top

    var y = top + 20f
    label("trend", y, words.lastMonths, LabelStyle.Heading)
    y += 34f
    val column = width / trend.size
    val bar = min(36f, column - 12f)
    trend.forEachIndexed { index, total ->
        val left = index * column
        val tall = max(2f, TREND_CHART * total.totalYen / most)
        blocks += BlockSpec(
            key = BlockKey.Group("month:${total.month.toString().take(7)}"),
            rect = BlockRect(left + (column - bar) / 2, y + TREND_CHART - tall, bar, tall, min(6f, tall / 2)),
            look = if (total.month == ledger.month) BlockLook.Solid else BlockLook.Rest,
            spoken = words.join(words.month(total.month), words.yen(total.totalYen)),
            touch = BlockRect(left, y, column, TREND_CHART + 28f, 0f)
        )
        labels += LabelSpec(
            "trend:$index", left, y + TREND_CHART + 10f, column, words.monthShort(total.month), style = LabelStyle.Centered
        )
    }
    rule("trend:axis", y + TREND_CHART + 4f)
    return y + TREND_CHART + 34f
}
