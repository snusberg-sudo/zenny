package com.faceentry.zenny.ui.main

import com.faceentry.zenny.ui.stage.BlockKey
import com.faceentry.zenny.ui.stage.StageLayout

/** [id] becomes the block `set:id`; [value], if any, reads on the right, where a total would. */
data class SettingsRow(val id: String, val icon: String, val title: String, val sub: String, val value: String? = null)

/** Every purchase gathers into Categories and every bill into Bills, and they come out again on the other tabs. */
fun settingsScene(rows: List<SettingsRow>, ledger: MonthLedger, words: SceneWords, width: Float): StageLayout {
    val kit = SceneKit(words, width)
    var y = 8f
    rows.forEach { row ->
        if (row.id == "csv") {
            kit.rule("end", y + 12f)
            y += 24f
        }
        val members = when (row.id) {
            "cats" -> ledger.byCategory.flatMap { it.entries }
            "bills" -> ledger.bills?.entries.orEmpty()
            else -> emptyList()
        }
        kit.row(BlockKey.Group("set:${row.id}"), y, row.icon, row.title, row.sub, amount = row.value, members = members.map { it.id })
        y += ROW
    }
    return kit.build(y + 10f)
}
