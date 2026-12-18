package com.jhw.noorquran.utils

import java.math.BigDecimal
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** N7: amounts typed in the zakat calculator, in the app's eleven languages. */
class LocalNumbersTest {

    private val languages = listOf("en", "ur", "ar", "in", "tr", "bn", "fr", "de", "es", "ms", "bs").map { Locale(it) }

    @Test
    fun `every language groups and reads back its own numbers`() {
        languages.forEach { locale ->
            listOf("0", "7", "1234", "1234567.5", "999999999999999.99", "0.05", "118.05").forEach { value ->
                val shown = LocalNumbers.format(BigDecimal(value), locale)
                assertEquals("$locale $value as $shown", 0, BigDecimal(value).compareTo(LocalNumbers.parse(shown, locale)))
                // And typed again over what is shown, it stays the same.
                assertEquals("$locale $shown", shown, LocalNumbers.group(shown, locale))
            }
        }
    }

    @Test
    fun `the digits of every script are read`() {
        val all = mapOf("1234" to "en", "١٢٣٤" to "ar", "۱۲۳۴" to "ur", "১২৩৪" to "bn")
        all.forEach { (typed, language) ->
            languages.forEach { locale ->
                assertEquals("$typed in $locale ($language)", BigDecimal(1234), LocalNumbers.parse(typed, locale))
            }
        }
        assertEquals("1234", LocalNumbers.toAscii("١٢٣٤"))
        assertEquals("a5", LocalNumbers.toAscii("a৫"))
    }

    @Test
    fun `each language's separators`() {
        assertEquals("1,234,567.5", LocalNumbers.group("1234567.5", Locale.ENGLISH))
        assertEquals("1.234.567,5", LocalNumbers.group("1234567,5", Locale.GERMAN))
        assertEquals(BigDecimal("1234.5"), LocalNumbers.parse("1.234,5", Locale.GERMAN))
        assertEquals(BigDecimal("1234.5"), LocalNumbers.parse("1 234,5", Locale.FRENCH))
        assertEquals(BigDecimal("1234.5"), LocalNumbers.parse("1 234,5", Locale.FRENCH))
        assertEquals(BigDecimal("1234.5"), LocalNumbers.parse("١٬٢٣٤٫٥", Locale("ar")))
        // A '.' typed in French is the decimal point too.
        assertEquals(BigDecimal("12.5"), LocalNumbers.parse("12.5", Locale.FRENCH))
    }

    @Test
    fun `empty, signs only and very large numbers do not break anything`() {
        languages.forEach { locale ->
            assertNull(LocalNumbers.parse("", locale))
            assertNull(LocalNumbers.parse("abc", locale))
            assertEquals("", LocalNumbers.group("", locale))
            val huge = LocalNumbers.group("9".repeat(40), locale)
            assertEquals("$locale", 15, huge.count { it.isDigit() })
            assertTrue(LocalNumbers.parse(huge, locale)!! < BigDecimal.TEN.pow(15))
            // The language's decimal point just typed stays, so the next digit comes after it.
            val point = java.text.DecimalFormatSymbols.getInstance(locale).decimalSeparator
            assertEquals("$locale", LocalNumbers.group("12", locale) + point, LocalNumbers.group("12$point", locale))
        }
        assertEquals("0.12", LocalNumbers.group(".123", Locale.ENGLISH))
        // A price kept as 118.05 is not shown as 11.805 where '.' groups digits.
        assertEquals("118,05", LocalNumbers.format(BigDecimal("118.05"), Locale.GERMAN))
        assertEquals("118,05", LocalNumbers.format(BigDecimal("118.05"), Locale("in")))
        assertEquals("1.234", LocalNumbers.format(BigDecimal("1234.000"), Locale.GERMAN))
    }

    @Test
    fun `the cursor stays after the same digit`() {
        val grouped = LocalNumbers.group("12345", Locale.ENGLISH)
        assertEquals("12,345", grouped)
        assertEquals(3, LocalNumbers.digitsBefore("1234|5".replace("|", ""), 3))
        assertEquals(4, LocalNumbers.indexAfterDigits(grouped, 3))
        assertEquals(0, LocalNumbers.indexAfterDigits(grouped, 0))
        assertEquals(grouped.length, LocalNumbers.indexAfterDigits(grouped, 9))
    }

    @Test
    fun `a tola is 11,6638 grams`() {
        assertEquals(BigDecimal("11.6638"), ZakatMath.grams(BigDecimal.ONE, isTola = true))
        assertEquals(0, BigDecimal("87.4785").compareTo(ZakatMath.grams(BigDecimal("7.5"), isTola = true)))
        assertEquals(BigDecimal("85"), ZakatMath.grams(BigDecimal("85"), isTola = false))
        assertEquals(0, BigDecimal("2.5").compareTo(ZakatMath.RATE_PERCENT))
    }

    @Test
    fun `with the language's own digits, only digits change and the separators stay`() {
        listOf("bn-u-nu-beng", "ar-u-nu-arab", "ur-u-nu-arabext", "en-IN").map(Locale::forLanguageTag).forEach { locale ->
            val symbols = java.text.DecimalFormatSymbols.getInstance(locale)
            listOf("1234567.25", "999999999999999", "0.5", "12").forEach { value ->
                val shown = LocalNumbers.format(BigDecimal(value), locale)
                assertTrue(
                    "$locale $value as $shown",
                    shown.all { it.isDigit() || it == symbols.groupingSeparator || it == symbols.decimalSeparator },
                )
                assertEquals("$locale $value as $shown", 0, BigDecimal(value).compareTo(LocalNumbers.parse(shown, locale)))
                assertEquals("$locale $shown", shown, LocalNumbers.group(shown, locale))
            }
        }
    }
}
