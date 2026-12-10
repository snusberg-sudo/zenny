package com.faceentry.zenny.ui.main

import com.faceentry.zenny.data.domain.HomeConfig
import com.faceentry.zenny.data.domain.HomeSection
import com.faceentry.zenny.ui.figure.FigureKind
import com.faceentry.zenny.ui.stage.BlockKey
import com.faceentry.zenny.ui.stage.BlockLook
import com.faceentry.zenny.ui.stage.BlockSpec
import com.faceentry.zenny.ui.stage.LabelStyle
import com.faceentry.zenny.ui.stage.StageLayout
import com.faceentry.zenny.ui.stage.packBlocks

private const val BLOCKS_HEIGHT = 200f
private const val DAYS_HEIGHT = 110f
private const val SECTION_GAP = 14f
private const val HEADING = 30f

fun homeScene(ledger: MonthLedger, config: HomeConfig, words: SceneWords, width: Float): StageLayout {
    val kit = SceneKit(words, width)
    var y = 0f

    /** Space above a section that opens with a heading, unless it is the first. */
    fun gap() {
        if (y > 0f) y += SECTION_GAP
    }

    // A month with nothing at all shows the feed in place of every section, whichever are hidden.
    val sections = if (ledger.isEmpty) emptyList() else config.order.filter { it !in config.hidden }
    if (ledger.isEmpty) {
        y = 8f
        y += kit.figure(FigureKind.Feed, y) + 8f
        kit.label("nothing", y, words.nothingIn(ledger.month), LabelStyle.Quiet)
        y += HEADING
    }

    sections.forEach { section ->
        when (section) {
            HomeSection.Everyday -> {
                gap()
                kit.label("everyday", y, words.everyday, LabelStyle.Heading, words.yen(ledger.everydayYen))
                y += HEADING
                if (ledger.byCategory.isEmpty()) {
                    kit.label("nothing", y, words.nothingIn(ledger.month), LabelStyle.Quiet)
                    y += HEADING
                } else {
                    kit.categoryBlocks(ledger, y)
                    y += BLOCKS_HEIGHT + 10f
                }
            }

            HomeSection.Bills -> if (kit.bills(ledger, y)) y += ROW

            HomeSection.Latest -> if (ledger.latest.isNotEmpty()) {
                gap()
                kit.label("latest", y, words.latest, LabelStyle.Heading)
                y += 24f
                ledger.latest.forEach {
                    kit.entry(it, y, words.join(words.day(it.occurredOn), words.paidWith(it.paymentMethodId)))
                    y += ROW
                }
            }

            HomeSection.Days -> if (ledger.byDay.isNotEmpty()) {
                gap()
                kit.label("days", y, words.byDay, LabelStyle.Heading)
                y += HEADING
                kit.dayBars(ledger, y, DAYS_HEIGHT, chosen = ledger.today.takeIf { ledger.isCurrent })
                y += DAYS_HEIGHT + 38f
            }
        }
    }

    kit.rule("end", y + 12f)
    kit.row(BlockKey.Group("set:home"), y + 18f, "tune", words.editHome, words.editHomeSub, amount = null)
    return kit.build(y + 18f + ROW + 10f)
}

private fun SceneKit.categoryBlocks(ledger: MonthLedger, y: Float) {
    val rects = packBlocks(ledger.byCategory.map { it.key to it.totalYen }, 0f, y, width, BLOCKS_HEIGHT)
    ledger.byCategory.forEachIndexed { index, group ->
        val name = group.name ?: words.other
        val amount = words.yen(group.totalYen)
        blocks += BlockSpec(
            key = group.key,
            rect = rects[group.key] ?: return@forEachIndexed,
            look = BlockLook.Solid,
            shade = shade(index, ledger.byCategory.size),
            icon = group.icon,
            label = name,
            amount = amount,
            spoken = words.join(name, amount),
            members = group.entries.map { it.id },
            weights = group.entries.map { it.amountYen }
        )
    }
}
