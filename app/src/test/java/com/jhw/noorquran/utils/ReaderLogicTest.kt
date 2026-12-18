package com.jhw.noorquran.utils

import com.jhw.noorquran.domain.entities.AyahId
import com.jhw.noorquran.domain.entities.SurahList
import com.jhw.noorquran.domain.entities.TafsirAyah
import com.jhw.noorquran.testutil.answer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderLogicTest {

    private val one = AyahId(2, 1)
    private val two = AyahId(2, 2)

    @Test
    fun `an ayah is read after two seconds without a break, once`() {
        val timer = ReadTimer()
        assertEquals(emptyList<AyahId>(), timer.onVisible(setOf(one), 0))
        assertEquals(emptyList<AyahId>(), timer.onVisible(setOf(one, two), 1_900))
        assertEquals(listOf(one), timer.onVisible(setOf(one, two), 2_000))
        assertEquals(emptyList<AyahId>(), timer.onVisible(setOf(one), 3_000)) // two left after 1.1 s
        assertEquals(emptyList<AyahId>(), timer.onVisible(setOf(one, two), 4_500))
        assertEquals(listOf(two), timer.onVisible(setOf(one, two), 6_500))
    }

    @Test
    fun `time in the background does not count`() {
        val timer = ReadTimer()
        timer.onVisible(setOf(one), 0)
        timer.pause()
        assertEquals(emptyList<AyahId>(), timer.onVisible(setOf(one), 60_000))
        assertEquals(listOf(one), timer.onVisible(setOf(one), 62_000))
    }

    @Test
    fun `keys`() {
        assertEquals(AyahId(2, 255), AyahId.of("2:255"))
        assertEquals("2:255", AyahId(2, 255).key)
        listOf("", "2", "2:x", "1:2:3").forEach { assertNull(it, AyahId.of(it)) }
    }

    @Test
    fun `a tafsir in paragraphs is the same text`() {
        val text = answer<TafsirAyah>("tafsir_112_1").tafsir.text
        val paragraphs = TafsirText.paragraphs(text)
        assertEquals(text, paragraphs.joinToString(""))
        assertTrue(paragraphs.size > 1)
        assertEquals(emptyList<String>(), TafsirText.paragraphs(""))
        assertEquals(listOf("short."), TafsirText.paragraphs("short."))
        val arabic = "قال ابن كثير رحمه الله تعالى. ".repeat(60)
        assertEquals(arabic, TafsirText.paragraphs(arabic).joinToString(""))
    }

    // ---- finding ----

    private val surahs = answer<SurahList>("surahs").surahs

    private fun filter(query: String) = SearchText.filterSurahs(surahs, query).map { it.number }

    @Test
    fun `surahs by English name, Arabic name with or without marks, or number`() {
        assertEquals(surahs.map { it.number }, filter("  "))
        listOf("Al-Baqarah", "al baqarah", "BAQARAH", "البقرة", "ٱلْبَقَرَة", "البقره", "cow").forEach { assertTrue(it, 2 in filter(it)) }
        assertEquals(listOf(2), filter("baqarah"))
        assertTrue(3 in filter("ali imran"))
        assertTrue(3 in filter("آل عمران"))
        assertTrue(3 in filter("ال عمران"))
        listOf("36", "٣٦", "۳۶", "৩৬").forEach { assertEquals(it, listOf(36), filter(it)) }
        assertEquals(listOf(11, 110, 111, 112, 113, 114), filter("11"))
        listOf("115", "0", "xyz", "-").forEach { assertEquals(it, emptyList<Int>(), filter(it)) }
    }

    private fun marked(text: String, query: String) = SearchText.matches(text, query).map { text.substring(it) }

    @Test
    fun `matches keep the original's characters`() {
        assertEquals(listOf("Allāh", "Allāh"), marked("the favor of Allāh; Allāh is", "allah"))
        assertEquals(listOf("Mercy"), marked("His Mercy,", "mercy"))
        assertEquals(emptyList<String>(), marked("His Mercy", "  "))
        assertEquals(listOf("اے لوگو"), marked("کہو اے لوگو جو", "اے لوگ"))
    }

    @Test
    fun `an Arabic match is whole words, marks included`() {
        val ayah = "بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ"
        assertEquals(listOf("ٱلرَّحْمَـٰنِ"), marked(ayah, "الرحمن"))
        assertEquals(listOf("ٱلرَّحْمَـٰنِ", "ٱلرَّحِيمِ"), marked(ayah, "رح"))
        assertEquals(listOf("ٱللَّهِ ٱلرَّحْمَـٰنِ"), marked(ayah, "الله الرحمن"))
    }
}
