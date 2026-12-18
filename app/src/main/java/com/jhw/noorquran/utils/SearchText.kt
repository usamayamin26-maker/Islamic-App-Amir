package com.jhw.noorquran.utils

import com.jhw.noorquran.domain.entities.Surah
import java.text.Normalizer

/**
 * Comparing what is typed with what is shown: without case, accents, vowel marks and the different
 * shapes of one Arabic letter. Only for finding: the folded text is never shown or saved.
 */
object SearchText {

    /** A folded text and, for each of its characters, the index it has in the original. */
    class Folded(val text: String, val origin: IntArray)

    fun fold(original: String): Folded {
        val text = StringBuilder(original.length)
        val origin = ArrayList<Int>(original.length)
        original.forEachIndexed { index, char ->
            val parts = if (char.code < 0x80) char.toString() else Normalizer.normalize(char.toString(), Normalizer.Form.NFD)
            for (part in parts) {
                val folded = foldChar(part) ?: continue
                text.append(folded)
                origin += index
            }
        }
        return Folded(text.toString(), origin.toIntArray())
    }

    /** Null for what has no weight: marks, apostrophes, the tatweel. */
    private fun foldChar(char: Char): Char? = when {
        char.category in MARKS || char in IGNORED -> null
        char == 'ٱ' -> 'ا'
        char == 'ى' || char == 'ی' -> 'ي'
        char == 'ة' || char == 'ہ' || char == 'ۀ' -> 'ه'
        char == 'ک' -> 'ك'
        char == 'ı' -> 'i'
        else -> char.lowercaseChar()
    }

    /** Where [query] stands in [text]; in Arabic the whole words around it, so no letter loses its neighbour. */
    fun matches(text: String, query: String): List<IntRange> {
        val needle = fold(query.trim()).text
        if (needle.isBlank()) return emptyList()
        val folded = fold(text)
        val found = mutableListOf<IntRange>()
        var at = folded.text.indexOf(needle)
        while (at >= 0) {
            val from = folded.origin[at]
            // Up to the next letter: the marks after the last one belong to it.
            val until = folded.origin.getOrElse(at + needle.length) { text.length }
            val range = if (isArabic(needle)) text.wordsAround(from, until) else from until until
            if (found.lastOrNull()?.let { range.first <= it.last } != true) found += range
            at = folded.text.indexOf(needle, at + needle.length)
        }
        return found
    }

    fun contains(text: String, query: String): Boolean = fold(query.trim()).text.let { it.isNotBlank() && it in fold(text).text }

    fun isArabic(text: String): Boolean = text.any { it in '\u0600'..'\u06FF' }

    private fun String.wordsAround(from: Int, until: Int): IntRange {
        var start = from
        var end = until
        while (start > 0 && !this[start - 1].isWhitespace()) start--
        while (end > start && this[end - 1].isWhitespace()) end--
        while (end < length && !this[end].isWhitespace()) end++
        return start until end
    }

    /** By number ("2" also finds 20 to 29), by the English name and its meaning, or by the Arabic name. */
    fun filterSurahs(surahs: List<Surah>, query: String): List<Surah> {
        val text = query.trim()
        if (text.isEmpty()) return surahs
        val digits = text.map { Character.digit(it, 10) }
        if (digits.all { it >= 0 }) {
            val number = digits.joinToString("")
            return surahs.filter { it.number.toString().startsWith(number) }
        }
        val needle = compact(text)
        if (needle.isEmpty()) return emptyList()
        return surahs.filter { surah ->
            listOf(surah.nameEnglish, surah.nameArabic, surah.nameTranslation).any { needle in compact(it) }
        }
    }

    /**
     * The items with [query] in one of their [fields], on the phone: without case, accents or vowel marks, so
     * "باسمك اللهم" finds "بِاسْمِكَ اللَّهُمَّ". A number finds the item of that number.
     */
    fun <T> filter(items: List<T>, query: String, number: (T) -> Int? = { null }, fields: (T) -> List<String>): List<T> {
        val text = query.trim()
        if (text.isEmpty()) return items
        val digits = LocalNumbers.toAscii(text)
        if (digits.all { it in '0'..'9' }) {
            val byNumber = items.filter { number(it)?.toString() == digits }
            if (byNumber.isNotEmpty()) return byNumber
        }
        val needle = fold(text).text
        if (needle.isBlank()) return emptyList()
        return items.filter { item -> fields(item).any { needle in fold(it).text } }
    }

    /** "Al-Baqarah", "al baqarah" and "albaqarah" are one name. */
    private fun compact(text: String) = fold(text).text.filter { it.isLetterOrDigit() }

    private val MARKS = setOf(CharCategory.NON_SPACING_MARK, CharCategory.ENCLOSING_MARK, CharCategory.FORMAT)
    private const val IGNORED = "\u0640'’‘`ʿʾʼ"
}
