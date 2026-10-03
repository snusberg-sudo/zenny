package com.faceentry.zenny.data.receipt

/**
 * A piece of text the platform recogniser found, with its box in page coordinates: 0..1, origin top left.
 * ML Kit and Vision both split a receipt line when there's a gap in it, so an item and its price often
 * arrive as two fragments; [assembleLines] puts them back together.
 */
data class TextFragment(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val height: Float get() = bottom - top
    val centerY: Float get() = (top + bottom) / 2
}

/**
 * The receipt's rows, top to bottom: fragments that share most of their height are one row, read left
 * to right. A slight tilt is tolerated; the document scanners flatten the page before this runs.
 */
fun assembleLines(fragments: List<TextFragment>): List<String> {
    val rows = mutableListOf<MutableList<TextFragment>>()
    fragments.filter { it.text.isNotBlank() }.sortedBy { it.centerY }.forEach { fragment ->
        val row = rows.lastOrNull { row -> row.any { it.overlapsVertically(fragment) } }
        if (row != null) row += fragment else rows += mutableListOf(fragment)
    }
    return rows
        .sortedBy { row -> row.minOf { it.top } }
        .map { row -> row.sortedBy { it.left }.joinToString(" ") { it.text.trim() } }
}

/** Same row when the overlap covers more than half of the shorter fragment's height. */
private fun TextFragment.overlapsVertically(other: TextFragment): Boolean {
    val overlap = minOf(bottom, other.bottom) - maxOf(top, other.top)
    return overlap > 0.5f * minOf(height, other.height)
}

private const val HALF_WIDTH_KANA =
    "。「」、・ヲァィゥェォャュョッーアイウエオカキクケコサシスセソタチツテトナニヌネノハヒフヘホマミムメモヤユヨラリルレロワン"
private const val VOICEABLE = "カキクケコサシスセソタチツテトハヒフヘホ"
private const val SEMI_VOICEABLE = "ハヒフヘホ"

/**
 * What a receipt prints, made comparable: full-width letters and digits become ASCII (`１２３` → `123`),
 * half-width katakana becomes full-width (`ｾﾌﾞﾝ` → `セブン`), `￥` becomes `¥`, and runs of spaces
 * (including the ideographic one) collapse to one.
 */
fun normalizeReceiptText(text: String): String {
    val out = StringBuilder(text.length)
    for (c in text) {
        when (c) {
            in '！'..'～' -> out.append((c.code - 0xFEE0).toChar())
            '　' -> out.append(' ')
            '￥' -> out.append('¥')
            in '｡'..'ﾝ' -> out.append(HALF_WIDTH_KANA[c.code - 0xFF61])
            // Half-width (semi-)voiced marks combine with the kana before them: ｶﾞ → ガ, ﾊﾟ → パ.
            'ﾞ' -> combine(out, '゛') { prev ->
                when (prev) {
                    'ウ' -> 'ヴ'
                    in VOICEABLE -> prev + 1
                    else -> null
                }
            }
            'ﾟ' -> combine(out, '゜') { prev -> if (prev in SEMI_VOICEABLE) prev + 2 else null }
            else -> out.append(c)
        }
    }
    return out.toString().replace(Spaces, " ").trim()
}

private inline fun combine(out: StringBuilder, standalone: Char, mark: (Char) -> Char?) {
    val combined = out.lastOrNull()?.let(mark)
    if (combined != null) out[out.length - 1] = combined else out.append(standalone)
}

private val Spaces = Regex("\\s+")
