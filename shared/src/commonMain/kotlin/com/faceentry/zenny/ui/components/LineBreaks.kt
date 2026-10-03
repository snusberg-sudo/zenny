package com.faceentry.zenny.ui.components

/** U+2060 WORD JOINER: invisible, and forbids a line break on either side of it. */
private const val WordJoiner = '⁠'

/** Small kana, the long-vowel mark, iteration marks, and closing punctuation: never the first thing on a line. */
private const val NoLineStart =
    "ぁぃぅぇぉっゃゅょゎゕゖァィゥェォッャュョヮヵヶㇰㇱㇲㇳㇴㇵㇶㇷㇸㇹㇺㇻㇼㇽㇾㇿｧｨｩｪｫｯｬｭｮ" +
        "ーｰゝゞヽヾ々〻" +
        "、。，．・：；？！｡､･" +
        "）」』】〕〉》｝］〙〗｣"

/** Opening brackets: never the last thing on a line. */
private const val NoLineEnd = "（「『【〔〈《｛［〘〖｢"

/**
 * Japanese line-breaking rules (禁則) for text that may wrap. On iOS, Compose wraps Japanese by
 * the default rules, which allow a break before ょ or ー ("カ / ード"), and it ignores both the
 * text's locale and `LineBreak` strictness. Word joiners rule those breaks out on both platforms.
 *
 * Use it on copy that can run to two lines; short labels don't need it. Text without these
 * characters, English included, comes back unchanged.
 */
fun String.withJapaneseLineBreaks(): String {
    if (none { it in NoLineStart || it in NoLineEnd }) return this
    val text = this
    return buildString(length + 8) {
        text.forEachIndexed { i, c ->
            if (i > 0 && c in NoLineStart && last() != WordJoiner) append(WordJoiner)
            append(c)
            if (c in NoLineEnd && i < text.lastIndex && text[i + 1] != WordJoiner) append(WordJoiner)
        }
    }
}
