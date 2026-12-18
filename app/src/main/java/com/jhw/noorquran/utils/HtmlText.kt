package com.jhw.noorquran.utils

/**
 * Hadith texts as plain text. Nawawi and Qudsi carry `<br>`, which becomes a line break; any other tag is
 * dropped and the usual entities are written out. Not for the Quran: its text is never changed.
 */
object HtmlText {

    private val BREAK = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)
    private val PARAGRAPH = Regex("</p\\s*>|<p(\\s[^>]*)?>", RegexOption.IGNORE_CASE)
    private val TAG = Regex("</?[a-zA-Z][^<>]*>")
    private val NUMERIC = Regex("&#(x[0-9a-fA-F]+|[0-9]+);")
    private val NAMED = mapOf(
        "&nbsp;" to "\u00A0", "&quot;" to "\"", "&apos;" to "'", "&#39;" to "'",
        "&lt;" to "<", "&gt;" to ">", "&ndash;" to "–", "&mdash;" to "—",
        "&lsquo;" to "‘", "&rsquo;" to "’", "&ldquo;" to "“", "&rdquo;" to "”", "&hellip;" to "…",
    )
    private val SPACE_BEFORE_BREAK = Regex("[ \\t]+\n")
    private val MANY_BREAKS = Regex("\n{3,}")

    fun clean(text: String): String {
        if ('<' !in text && '&' !in text) return text.trim()
        var result = text.replace(BREAK, "\n").replace(PARAGRAPH, "\n\n").replace(TAG, "")
        NAMED.forEach { (entity, char) -> result = result.replace(entity, char, ignoreCase = true) }
        result = result.replace(NUMERIC) { match ->
            val value = match.groupValues[1]
            val code = if (value.startsWith("x")) value.drop(1).toIntOrNull(16) else value.toIntOrNull()
            if (code == null || !Character.isValidCodePoint(code)) match.value else String(Character.toChars(code))
        }
        // Last, so "&amp;lt;" stays "&lt;" as written.
        result = result.replace("&amp;", "&", ignoreCase = true)
        return result.replace(SPACE_BEFORE_BREAK, "\n").replace(MANY_BREAKS, "\n\n").trim()
    }

    /** "-" or an empty text is no grade: nothing is shown, and nothing is put in its place. */
    fun grade(grade: String?): String? = grade?.trim()?.takeIf { text -> text.any { it.isLetter() } }
}
