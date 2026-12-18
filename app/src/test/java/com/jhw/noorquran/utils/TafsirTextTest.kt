package com.jhw.noorquran.utils

import org.junit.Assert.assertEquals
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
}
