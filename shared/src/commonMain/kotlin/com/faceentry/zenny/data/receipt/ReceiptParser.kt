package com.faceentry.zenny.data.receipt

import com.faceentry.zenny.data.domain.TransactionItem
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

/** What could be read off a receipt. Anything not found is null (or empty); the form keeps what it had. */
data class ScannedReceipt(
    val totalYen: Long?,
    val date: LocalDate?,
    val merchant: String?,
    val items: List<TransactionItem>
) {
    val isEmpty: Boolean get() = totalYen == null && date == null && merchant == null && items.isEmpty()
}

/**
 * Reads a Japanese receipt's [lines] (top to bottom, as [assembleLines] gives them). [today] bounds the
 * date: a receipt can't be from the future, and one more than a few years old is more likely a misread.
 *
 * The layout this expects: a header (store, address, phone, date, register), then items, then 小計 /
 * tax / 合計, then payment (お預り, お釣り). The total is the 合計 line, never the cash handed over or the
 * change, which are often the largest numbers on the slip.
 */
fun parseReceipt(lines: List<String>, today: LocalDate): ScannedReceipt {
    val rows = lines.map { Row(normalizeReceiptText(it)) }.filter { it.text.isNotEmpty() }
    val total = findTotal(rows)
    val itemsEnd = rows.indexOfFirst { it.compact.contains("小計") || it.isTotalLabel }.takeIf { it >= 0 } ?: rows.size
    val items = findItems(rows, itemsEnd).takeUnless { list ->
        // Items that come to more than the total were misread somewhere; the total is the part that matters.
        total != null && list.sumOf { it.lineTotalYen } > total
    }.orEmpty()

    return ScannedReceipt(
        totalYen = total,
        date = rows.firstNotNullOfOrNull { it.date(today) },
        merchant = findMerchant(rows, itemsEnd),
        items = items
    )
}

// -- Rows ------------------------------------------------------------------------------------------

private class Row(val text: String) {
    /** Spaces removed (receipts print 合　計) and Latin upper-cased, for keyword checks. */
    val compact: String = text.replace(" ", "").uppercase()
    val amounts: List<Amount> = amountsIn(text)

    /** The money at the end of the line, where receipts print it. */
    val amount: Amount? get() = amounts.lastOrNull()

    val isTotalLabel: Boolean
        get() = TotalWords.any { it in compact } && NotTotal.none { it in compact }

    val isPaidLabel: Boolean
        get() = PaidWords.any { it in compact } && NotTotal.none { it in compact }

    val letters: Int get() = text.count { it.isLetter() }

    fun has(words: List<String>): Boolean = words.any { it in compact }

    fun date(today: LocalDate): LocalDate? = dateIn(text)?.takeIf { it <= today && it >= today.minus(5, DateTimeUnit.YEAR) }
}

private data class Amount(val yen: Long, val start: Int)

private val AmountPattern = Regex("""([-−△▲])?\s*¥?\s*(\d{1,3}(?:,\d{3})+|\d+)(\s*円)?""")

/**
 * Every number in [line] that reads as money. Skipped: counts (3点, 2個), percentages, times, dates,
 * addresses (1-2-3, 1丁目), phone numbers, sizes (1L, 500ml), quantities beside × or x, and anything
 * too long to be a price (barcodes, receipt numbers). A leading -, − or △/▲ (how discounts are printed)
 * makes it negative.
 */
private fun amountsIn(line: String): List<Amount> = AmountPattern.findAll(line).mapNotNull { match ->
    val digits = match.groupValues[2]
    val numberStart = match.groups[2]!!.range.first
    val end = match.range.last + 1
    val before = line.getOrNull(numberStart - 1)
    val immediatelyAfter = line.getOrNull(end)
    val after = line.substring(end).trimStart().firstOrNull()
    val signed = match.groupValues[1].isNotEmpty()
    val hasYenMark = match.groupValues[3].isNotEmpty() || match.value.contains('¥')

    val notMoney = when {
        !hasYenMark && after != null && after in NotMoneyAfter -> true
        before != null && before in NotMoneyBefore -> true
        // A piece of 03-1234-5678 or 1-2-3, not a discount.
        before == '-' && line.getOrNull(numberStart - 2)?.isDigit() == true -> true
        signed && line.getOrNull(match.range.first - 1)?.isDigit() == true -> true
        !hasYenMark && immediatelyAfter != null && immediatelyAfter.isLetter() -> true
        !digits.contains(',') && digits.length > 7 -> true
        else -> false
    }
    if (notMoney) null else {
        val yen = digits.replace(",", "").toLong()
        Amount(if (signed) -yen else yen, match.range.first)
    }
}.toList()

private const val NotMoneyAfter = "点個コ%:/年月日.-xX×*丁番号階"
private const val NotMoneyBefore = ":/.xX×*#"

// -- Total -----------------------------------------------------------------------------------------

private val TotalWords = listOf("総合計", "合計", "お買上計", "お買上げ計", "お買い上げ計", "御買上計", "TOTAL")
private val PaidWords = listOf("ご請求額", "ご請求金額", "お支払金額", "お支払い金額", "お支払合計", "支払合計", "お支払い", "お支払")
/** Lines that mention a total but aren't the one: subtotals, per-rate tax lines, payment, item counts. */
private val NotTotal = listOf("小計", "対象", "消費税", "内税", "外税", "%", "預", "釣", "点数", "ポイント", "SUBTOTAL", "値引", "割引")

/**
 * The 合計 amount; failing that, the amount paid. Receipts sometimes print the amount on the line below
 * the label, so an amount-only next line counts too. Of several 合計 lines, the largest is the grand total.
 */
private fun findTotal(rows: List<Row>): Long? {
    fun labelled(isLabel: (Row) -> Boolean): List<Long> = rows.indices.filter { isLabel(rows[it]) }.mapNotNull { i ->
        rows[i].amount?.yen ?: rows.getOrNull(i + 1)?.takeIf { it.letters == 0 }?.amount?.yen
    }.filter { it > 0 }

    return labelled { it.isTotalLabel }.maxOrNull() ?: labelled { it.isPaidLabel }.firstOrNull()
}

// -- Date ------------------------------------------------------------------------------------------

private val WesternDate = Regex("""(?<!\d)(20\d{2})\s*[年/.\-]\s*(\d{1,2})\s*[月/.\-]\s*(\d{1,2})(?!\d)""")
private val ReiwaDate = Regex("""(?:令和|R)\s*(\d{1,2}|元)\s*[年./]\s*(\d{1,2})\s*[月./]\s*(\d{1,2})(?!\d)""")
private val ShortDate = Regex("""(?<![\d/])(\d{2})/(\d{1,2})/(\d{1,2})(?![\d/])""")

private fun dateIn(text: String): LocalDate? {
    WesternDate.find(text)?.let { m -> return dateOf(m.groupValues[1].toInt(), m.groupValues[2], m.groupValues[3]) }
    ReiwaDate.find(text)?.let { m ->
        // Reiwa 1 (元年) is 2019.
        val year = if (m.groupValues[1] == "元") 1 else m.groupValues[1].toInt()
        return dateOf(2018 + year, m.groupValues[2], m.groupValues[3])
    }
    ShortDate.find(text)?.let { m -> return dateOf(2000 + m.groupValues[1].toInt(), m.groupValues[2], m.groupValues[3]) }
    return null
}

private fun dateOf(year: Int, month: String, day: String): LocalDate? =
    runCatching { LocalDate(year, month.toInt(), day.toInt()) }.getOrNull()

// -- Merchant --------------------------------------------------------------------------------------

/** Header lines that are about the slip or the shop's contact details, not its name. */
private val HeaderNoise = listOf(
    "領収", "レシート", "RECEIPT", "いらっしゃいませ", "ありがとう", "毎度", "〒", "TEL", "電話", "℡", "FAX",
    "登録番号", "レジ", "責", "担当", "NO.", "営業時間", "WWW", "HTTP", ".COM", ".JP"
)
private val AddressWords = listOf("都", "道", "府", "県", "市", "区", "町", "村", "丁目", "番地")

/** The first header line that reads like a name: letters, not a date, address, phone number or greeting. */
private fun findMerchant(rows: List<Row>, itemsEnd: Int): String? = rows.take(minOf(6, itemsEnd)).firstOrNull { row ->
    row.letters >= 2 &&
        !row.has(HeaderNoise) &&
        dateIn(row.text) == null &&
        !(row.has(AddressWords) && row.text.any { it.isDigit() }) &&
        row.text.count { it.isDigit() } < 4 &&
        '¥' !in row.text && '円' !in row.text
}?.text?.let { name ->
    name.replace("株式会社", "").replace("(株)", "").replace("㈱", "").trim().ifEmpty { null }
}

// -- Items -----------------------------------------------------------------------------------------

/** Lines between the header and the totals that aren't goods. */
private val NotItem = listOf(
    "小計", "合計", "対象", "税", "預", "釣", "ポイント", "点数", "レジ", "責", "担当", "TEL", "電話", "登録番号",
    "領収", "NO.", "クレジット", "VISA", "MASTER", "JCB", "AMEX", "PAYPAY", "SUICA", "PASMO", "交通系", "電子マネー"
)
private val DiscountWords = listOf("値引", "割引", "引き", "クーポン", "OFF")
/**
 * What marks a reduced-rate (8%) line: ※, * or ★ beside it, or 軽 standing alone (not inside 軽食),
 * explained by a legend like ※は軽減税率対象.
 */
private val ReducedMarks = listOf('※', '*', '★')
private val ReducedWord = Regex("""(?<!\S)軽(?!\S)""")

// 2個×218, 2コX単218, 2点@218
private val QuantityFirst = Regex("""(\d+(?:\.\d+)?)\s*(?:個|点|コ|袋|本|パック|P)\s*(?:[x×X*@]\s*単?|単)\s*@?\s*¥?\s*(\d{1,3}(?:,\d{3})+|\d+)""")
// @218×2, 218円x2個, 単価218×2
private val PriceFirst = Regex("""(?:単価?\s*)?@?\s*¥?\s*(\d{1,3}(?:,\d{3})+|\d+)\s*円?\s*[x×X*]\s*(\d+(?:\.\d+)?)\s*(?:個|点|コ)?""")

private data class Quantity(val unitPriceYen: Long, val quantity: Double, val range: IntRange)

private fun quantityIn(text: String): Quantity? {
    QuantityFirst.find(text)?.let { m ->
        val qty = m.groupValues[1].toDoubleOrNull()
        val unit = m.groupValues[2].replace(",", "").toLongOrNull()
        if (qty != null && qty > 0 && unit != null) return Quantity(unit, qty, m.range)
    }
    PriceFirst.find(text)?.let { m ->
        val unit = m.groupValues[1].replace(",", "").toLongOrNull()
        val qty = m.groupValues[2].toDoubleOrNull()
        if (qty != null && qty > 0 && unit != null) return Quantity(unit, qty, m.range)
    }
    return null
}

private class Draft(var name: String, var unitPriceYen: Long, var quantity: Double, val reduced: Boolean)

private fun findItems(rows: List<Row>, end: Int): List<TransactionItem> {
    // Items start after the last header line (date, phone, register number...) above the totals.
    val start = (0 until end).lastOrNull { i ->
        val row = rows[i]
        dateIn(row.text) != null || row.has(HeaderNoise) || (row.has(AddressWords) && row.text.any { it.isDigit() })
    }?.plus(1) ?: 0

    val drafts = mutableListOf<Draft>()
    // A name printed on its own line, waiting for the quantity line under it to give its price.
    var pendingName: String? = null

    for (row in rows.subList(start, end)) {
        if (row.has(NotItem)) { pendingName = null; continue }
        val amount = row.amount
        val quantity = quantityIn(row.text)
        val beforeAmount = if (amount != null) row.text.substring(0, amount.start) else row.text
        val nameText = quantity?.let { beforeAmount.removeRange(it.range.first, minOf(it.range.last + 1, beforeAmount.length)) } ?: beforeAmount
        val name = cleanName(nameText)

        when {
            // 値引 -50 under an item: take it off that item, if it was a single one.
            amount != null && (amount.yen < 0 || row.has(DiscountWords)) -> {
                val discount = -kotlin.math.abs(amount.yen)
                drafts.lastOrNull()?.takeIf { it.quantity == 1.0 }?.let { last ->
                    last.unitPriceYen += discount
                    if (last.unitPriceYen <= 0) drafts.removeAt(drafts.lastIndex)
                }
            }

            // "  2コX単218   436" under an item (or under a bare name): the quantity line.
            quantity != null && name.isEmpty() -> {
                val target = pendingName?.let { pending ->
                    Draft(pending, quantity.unitPriceYen, quantity.quantity, reducedMarked(pending)).also { drafts += it }
                } ?: drafts.lastOrNull()
                target?.apply {
                    unitPriceYen = quantity.unitPriceYen
                    this.quantity = quantity.quantity
                }
                pendingName = null
            }

            name.isEmpty() -> Unit

            amount != null && amount.yen > 0 -> {
                val reduced = reducedMarked(row.text)
                drafts += if (quantity != null) {
                    Draft(name, quantity.unitPriceYen, quantity.quantity, reduced)
                } else {
                    Draft(name, amount.yen, 1.0, reduced)
                }
                pendingName = null
            }

            else -> pendingName = row.text
        }
    }

    val hasLegend = rows.any { it.compact.contains("軽減") }
    return drafts.map { draft ->
        TransactionItem(
            name = cleanName(draft.name),
            unitPriceYen = draft.unitPriceYen,
            quantity = draft.quantity,
            taxRate = when {
                draft.reduced -> 8
                hasLegend -> 10
                else -> null
            }
        )
    }
}

private fun reducedMarked(text: String): Boolean = ReducedMarks.any { it in text } || ReducedWord.containsMatchIn(text)

private val LeadingCode = Regex("""^\d{4,}\s*""")

/** The item's name without reduced-rate marks, yen signs, stray @ or ×, or a leading product code. */
private fun cleanName(text: String): String =
    text.filterNot { it in ReducedMarks || it == '¥' || it == '@' || it == '×' }
        .replace(ReducedWord, "")
        .replace(LeadingCode, "")
        .trim(' ', '-', ':', '.', '(', ')', '（', '）')
        .let { if (it.count { c -> c.isLetter() } == 0) "" else it }
