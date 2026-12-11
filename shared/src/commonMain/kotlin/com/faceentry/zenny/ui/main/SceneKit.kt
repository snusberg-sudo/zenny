package com.faceentry.zenny.ui.main

import com.faceentry.zenny.data.domain.Transaction
import com.faceentry.zenny.ui.figure.FigureKind
import com.faceentry.zenny.ui.stage.BlockKey
import com.faceentry.zenny.ui.stage.BlockLook
import com.faceentry.zenny.ui.stage.BlockRect
import com.faceentry.zenny.ui.stage.BlockSpec
import com.faceentry.zenny.ui.stage.LabelSpec
import com.faceentry.zenny.ui.stage.LabelStyle
import com.faceentry.zenny.ui.stage.StageLayout
import com.faceentry.zenny.ui.stats.nextMonth
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlin.math.max
import kotlin.math.min

internal const val ROW = 60f
private const val TILE = 40f
private const val TILE_CORNER = 12f
private const val TEXT_X = 54f
internal const val BILLS_ICON = "home"

/** An empty place's figure, in dp: 400 by 320 like its drawing. */
internal const val FIGURE_W = 300f
internal const val FIGURE_H = 240f

/** Collects blocks and labels for one scene. Sizes are the mockup's, in dp. */
internal class SceneKit(val words: SceneWords, val width: Float) {
    val blocks = mutableListOf<BlockSpec>()
    val labels = mutableListOf<LabelSpec>()

    fun build(height: Float) = StageLayout(blocks, labels, height)

    fun label(id: String, y: Float, text: String, style: LabelStyle, amount: String? = null) {
        labels += LabelSpec(id, 0f, y, width, text, amount = amount, style = style)
    }

    fun rule(id: String, y: Float) {
        labels += LabelSpec(id, 0f, y, width, style = LabelStyle.Rule)
    }

    /** A line figure, centred. Returns its height. */
    fun figure(kind: FigureKind, y: Float): Float {
        labels += LabelSpec("figure:${kind.name}", (width - FIGURE_W) / 2, y, FIGURE_W, style = LabelStyle.Figure, figure = kind)
        return FIGURE_H
    }

    /** An icon tile with two lines and an amount, 60dp high. */
    fun row(
        key: BlockKey,
        y: Float,
        icon: String,
        title: String,
        sub: String,
        amount: String?,
        look: BlockLook = BlockLook.Tile,
        members: List<String> = emptyList(),
        spokenExtra: String? = null
    ) {
        blocks += BlockSpec(
            key = key,
            rect = BlockRect(0f, y + (ROW - TILE) / 2, TILE, TILE, TILE_CORNER),
            look = look,
            icon = icon,
            spoken = listOfNotNull(title, amount, sub, spokenExtra).reduce(words.join),
            members = members,
            rowWidth = width
        )
        labels += LabelSpec("row:$key", TEXT_X, y + 9f, width - TEXT_X, title, sub, amount, rides = key)
    }

    fun entry(transaction: Transaction, y: Float, sub: String) = row(
        key = BlockKey.Entry(transaction.id),
        y = y,
        icon = words.icon(transaction.categoryId),
        title = words.title(transaction),
        sub = sub,
        amount = (if (transaction.isIncome) "+" else "") + words.yen(transaction.amountYen)
    )

    /** One row for every bill. False when the month has none, paid or not. */
    fun bills(ledger: MonthLedger, y: Float): Boolean {
        if (!ledger.hasBills) return false
        val due = ledger.upcoming.sumOf { it.rule.amountYen }
        row(
            key = BlockKey.Group("bills"),
            y = y,
            icon = BILLS_ICON,
            title = words.bills,
            sub = if (due > 0) words.left(words.yen(due)) else words.allPaid,
            amount = words.yen(ledger.billsYen),
            members = ledger.bills?.entries.orEmpty().map { it.id }
        )
        return true
    }

    /** One bar per day, [height] dp tall, with an axis under it. [chosen] stands out; with none, all do. */
    fun dayBars(ledger: MonthLedger, y: Float, height: Float, chosen: LocalDate?) {
        val lastDay = nextMonth(ledger.month).minus(1, DateTimeUnit.DAY).day
        val column = width / lastDay
        val bar = min(9f, column - 2.5f)
        val most = ledger.byDay.maxOfOrNull { it.totalYen } ?: 1L

        ledger.byDay.forEach { group ->
            val day = group.entries.first().occurredOn
            val tall = max(4f, height * group.totalYen / most)
            val left = (day.day - 1) * column
            blocks += BlockSpec(
                key = group.key,
                rect = BlockRect(left + (column - bar) / 2, y + height - tall, bar, tall, 3f),
                look = if (chosen == null || day == chosen) BlockLook.Solid else BlockLook.Rest,
                spoken = words.join(words.day(day), words.yen(group.totalYen)),
                members = group.entries.map { it.id },
                weights = group.entries.map { it.amountYen },
                touch = BlockRect(left, y, column, height + 4f, 0f)
            )
        }
        rule("axis", y + height + 4f)
        for (day in 1..lastDay step 7) {
            labels += LabelSpec("axis:$day", (day - 0.5f) * column - 15f, y + height + 10f, 30f, "$day", style = LabelStyle.Centered)
        }
    }
}

internal val MonthLedger.hasBills: Boolean get() = bills != null || upcoming.isNotEmpty()

/** The biggest block is ink, the smallest old, the rest step between. */
internal fun shade(index: Int, count: Int): Float = if (count < 2) 0f else index.toFloat() / (count - 1)
