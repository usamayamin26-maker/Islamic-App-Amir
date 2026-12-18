package com.jhw.noorquran.utils

import java.math.BigDecimal
import java.math.BigInteger
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.util.Locale

/**
 * Numbers as people type them in the app's eleven languages: Western, Arabic-Indic (٣), Persian-Urdu (۳)
 * and Bengali (৩) digits, and the language's own separators. Pure Java, so it is unit tested.
 */
object LocalNumbers {

    /** Digits of every script become 0 to 9; anything else stays as it is. */
    fun toAscii(text: String): String = buildString(text.length) {
        for (char in text) append(if (char.isDigit()) '0' + Character.digit(char, 10) else char)
    }

    /**
     * What was typed, as a number; null for an empty field or one without a digit. The language's decimal
     * separator is the decimal point. Another '.', ',' or '٫' that is not the language's grouping separator is
     * one too (a "." typed in French, a "," in Arabic): the last one counts. Grouping separators and spaces
     * are dropped.
     */
    fun parse(text: String, locale: Locale): BigDecimal? {
        val (whole, fraction) = split(text, locale) ?: return null
        val digits = whole.ifEmpty { "0" } + if (fraction == null) "" else ".${fraction.ifEmpty { "0" }}"
        return digits.toBigDecimalOrNull()
    }

    /**
     * The same text grouped as the language writes it, in its digits: "1234567.5" is "1,234,567.5" in
     * English, "1.234.567,5" in German, "١٬٢٣٤٬٥٦٧٫٥" in Arabic. A decimal point just typed stays. At most
     * [maxWholeDigits] and [maxFractionDigits]: more is cut, so no field grows past what can be counted.
     */
    fun group(text: String, locale: Locale, maxWholeDigits: Int = MAX_WHOLE_DIGITS, maxFractionDigits: Int = 2): String {
        val (whole, fraction) = split(text, locale) ?: return ""
        val symbols = DecimalFormatSymbols.getInstance(locale)
        val zero = symbols.zeroDigit
        // Only the ASCII digits become the language's own; separators stay as they are.
        val native = { digits: String -> digits.map { if (it in '0'..'9') zero + (it - '0') else it }.joinToString("") }
        val trimmed = whole.trimStart('0').ifEmpty { if (whole.isNotEmpty() || fraction != null) "0" else "" }.take(maxWholeDigits)
        // The whole part as the results show it: the same digits and the same grouping (2,2,3 in Bengali).
        val grouped = if (trimmed.isEmpty()) "" else {
            (NumberFormat.getIntegerInstance(locale) as DecimalFormat).apply { isGroupingUsed = true }.format(BigInteger(trimmed))
        }
        val result = StringBuilder(grouped)
        if (fraction != null && maxFractionDigits > 0) {
            result.append(symbols.decimalSeparator).append(native(fraction.take(maxFractionDigits)))
        }
        return result.toString()
    }

    /**
     * A number the app keeps ([value], with '.' as its point) as the language writes it. Not [group] on its
     * plain text: in German or Indonesian that '.' would be read as grouping.
     */
    fun format(value: BigDecimal, locale: Locale, maxFractionDigits: Int = 2): String {
        val plain = value.abs().stripTrailingZeros().toPlainString()
        val decimal = DecimalFormatSymbols.getInstance(locale).decimalSeparator
        return group(plain.replace('.', decimal), locale, maxFractionDigits = maxFractionDigits).let { text ->
            // "12" and not "12," when the fraction digits were cut away.
            if (text.endsWith(decimal) && '.' in plain) text.dropLast(1) else text
        }
    }

    /** How many digits come before [index] in [text]: where the cursor belongs after grouping. */
    fun digitsBefore(text: CharSequence, index: Int): Int = (0 until index.coerceIn(0, text.length)).count { text[it].isDigit() }

    /** The index after the [count]th digit of [text]. */
    fun indexAfterDigits(text: CharSequence, count: Int): Int {
        if (count <= 0) return text.indexOfFirst { it.isDigit() }.let { if (it < 0) text.length else it }
        var seen = 0
        text.forEachIndexed { index, char ->
            if (char.isDigit() && ++seen == count) return index + 1
        }
        return text.length
    }

    /** The whole and the fraction digits, both ASCII; the fraction is null without a decimal point. */
    private fun split(text: String, locale: Locale): Pair<String, String?>? {
        if (text.none { it.isDigit() } && text.none { it in POINTS }) return null
        val symbols = DecimalFormatSymbols.getInstance(locale)
        val decimal = symbols.decimalSeparator
        val grouping = symbols.groupingSeparator
        val ascii = toAscii(text)
        val point = if (decimal in ascii) ascii.lastIndexOf(decimal) else {
            ascii.indices.lastOrNull { ascii[it] in POINTS && ascii[it] != grouping }
        }
        val whole = (if (point == null) ascii else ascii.substring(0, point)).filter { it in '0'..'9' }
        val fraction = point?.let { ascii.substring(it + 1).filter { char -> char in '0'..'9' } }
        if (whole.isEmpty() && fraction == null) return null
        return whole to fraction
    }

    /** Up to a thousand trillion: more than any wealth, less than what overflows a layout. */
    const val MAX_WHOLE_DIGITS = 15
    private const val POINTS = ".,٫"
}
