package com.jhw.noorquran.domain.view_models

import com.jhw.noorquran.domain.entities.DuaList
import com.jhw.noorquran.domain.entities.NameOfAllahList
import com.jhw.noorquran.testutil.answer
import java.text.Normalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** N7: duas and the 99 Names are searched on the phone, the Arabic also without its vowel marks. */
class ContentSearchTest {

    private val duas = answer<DuaList>("duas").duas
    private val names = answer<NameOfAllahList>("names").names

    /** Arabic as people type it: no harakat, no shadda, no tatweel. */
    private fun bare(text: String) = text.filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() && it != 'ـ' }

    @Test
    fun `a dua is found by its title, meaning and transliteration`() {
        val dua = duas.first { it.category == "travel" }
        val word = dua.translation.split(' ').maxBy { it.length }.trim(',', '.', ';')
        assertTrue(dua in DuasViewModel.filter(duas, word))
        assertTrue(dua in DuasViewModel.filter(duas, dua.title.uppercase()))
        assertTrue(dua in DuasViewModel.filter(duas, dua.transliteration.split(' ').first()))
        assertEquals(duas, DuasViewModel.filter(duas, "  "))
        assertEquals(emptyList<Any>(), DuasViewModel.filter(duas, "zzzqqx"))
    }

    @Test
    fun `a dua's Arabic is found without vowel marks`() {
        duas.forEach { dua ->
            // Two words next to each other, as someone would type them.
            val words = bare(dua.arabic).split(' ').filter { it.isNotBlank() }.windowed(2).first { pair -> pair.all { it.length >= 3 } }
            val typed = words.joinToString(" ").replace('ٱ', 'ا')
            assertTrue("${dua.id}: $typed", dua in DuasViewModel.filter(duas, typed))
        }
        // The dagger alef of إِلَـٰهَ is not typed.
        assertTrue(DuasViewModel.filter(duas, "لا إله إلا هو").isNotEmpty())
    }

    @Test
    fun `a name is found by Arabic without marks, transliteration, meaning and number`() {
        val rahman = names.first { it.number == 1 }
        assertTrue(Normalizer.normalize(rahman.arabic, Normalizer.Form.NFC) != bare(rahman.arabic))
        assertTrue(rahman in NamesViewModel.filter(names, bare(rahman.arabic)))
        assertTrue(rahman in NamesViewModel.filter(names, rahman.transliteration.lowercase()))
        assertTrue(rahman in NamesViewModel.filter(names, rahman.english))
        assertEquals(listOf(4), NamesViewModel.filter(names, "4").map { it.number })
        assertEquals(listOf(3), NamesViewModel.filter(names, "٣").map { it.number })
        names.forEach { name -> assertTrue(name.number.toString(), name in NamesViewModel.filter(names, bare(name.arabic))) }
    }
}
