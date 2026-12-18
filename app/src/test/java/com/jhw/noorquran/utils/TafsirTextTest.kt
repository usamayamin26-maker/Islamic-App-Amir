package com.jhw.noorquran.utils

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TafsirTextTest {

    @Test
    fun `a heading glued to the next word becomes its own paragraph`() {
        assertEquals(
            "Introduction to Fatihah\n\nWhich was revealed in Makkah\n\nThe Meaning of Al-Fatihah",
            TafsirText.readable("Introduction to FatihahWhich was revealed in MakkahThe Meaning of Al-Fatihah"),
        )
    }

    @Test
    fun `a sentence glued to the next one starts a paragraph, also after a bracket`() {
        assertEquals(
            "according to the scholars.\n\nIn an authentic Hadith (the Throne.)\n\nThis is",
            TafsirText.readable("according to the scholars.In an authentic Hadith (the Throne.)This is"),
        )
    }

    @Test
    fun `ordinary text, names with hyphens, references and Arabic stay as they are`() {
        listOf(
            "Al-Fatihah, that is, the Opener of the Book. It is also called Umm Al-Kitab.",
            "Ar-Rahman and Ar-Rahim (1:554). Al-Bukhari said, \"Allah's Messenger\"",
            "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
            "Ibn Kathir (Abridged) 2:255.",
        ).forEach { assertEquals(it, TafsirText.readable(it)) }
    }

    @Test
    fun `an Arabic quotation glued to the English gets a space on each side`() {
        assertEquals("the Messenger of Allah ﷺ said, الْحَمْدُ للهِ", TafsirText.readable("the Messenger of Allah ﷺ said,الْحَمْدُ للهِ"))
        assertEquals("الْقُرْآنُ الْعَظِيمُ Al-Hamdu lillahi", TafsirText.readable("الْقُرْآنُ الْعَظِيمُAl-Hamdu lillahi"))
        assertEquals("الْحَيُّ الْقَيُّومُ (Allah! None has", TafsirText.readable("الْحَيُّ الْقَيُّومُ(Allah! None has"))
        assertEquals("the Prophet ﷺ said", TafsirText.readable("the Prophet&nbsp;ﷺ said"))
    }

    @Test
    fun `the four tafsirs checked in N8 only gain spaces and breaks, and no Arabic touches a Latin letter`() {
        val touching = Regex("[\\u0600-\\u06FF](?:[A-Za-z]|[(][A-Za-z0-9\"])|[A-Za-z][,.;:!?)]?[\\u0600-\\u06FF]")
        listOf("ibn_kathir_1_1", "ibn_kathir_2_255", "ibn_kathir_36_1", "maarif_2_255").forEach { name ->
            val text = tafsir(name)
            assertTrue(name, touching.containsMatchIn(text))
            val shown = TafsirText.readable(text)
            assertFalse(name, touching.containsMatchIn(shown))
            assertEquals(name, text.replace("&nbsp;", "").filterNot(Char::isWhitespace), shown.filterNot(Char::isWhitespace))
        }
    }

    @Test
    fun `Arabic tafsir passes unchanged`() {
        val arabic = "قَالَ ابْنُ كَثِيرٍ: الْحَمْدُ لِلَّهِ رَبِّ الْعَالَمِينَ، (١) وَهُوَ الْحَمْدُ."
        assertEquals(arabic, TafsirText.readable(arabic))
    }

    private fun tafsir(name: String): String {
        val json = requireNotNull(javaClass.getResource("/api/tafsir_$name.json")).readText()
        val data = Json.parseToJsonElement(json).jsonObject.getValue("data").jsonObject
        return data.getValue("tafsir").jsonObject.getValue("text").jsonPrimitive.content
    }
}
