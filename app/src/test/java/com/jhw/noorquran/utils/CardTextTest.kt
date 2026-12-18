package com.jhw.noorquran.utils

import com.jhw.noorquran.domain.entities.AyahDetail
import com.jhw.noorquran.domain.entities.Hadith
import com.jhw.noorquran.testutil.answer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * N7: long texts on share pictures. The longest ayah (2:282) and the longest hadith found (Bukhari 4418, Ka'b bin
 * Malik's story: 13,080 Arabic and 14,744 English letters) are cut between words only, and the parts joined are the
 * text again, letter for letter.
 */
class CardTextTest {

    private val ayah = answer<AyahDetail>("ayah_2_282").verse
    private val quran = AyahText.of(ayah).text
    private val meaning = ayah.translations.getValue("sahih_international")
    private val hadith = answer<Hadith>("bukhari_4418")

    private val texts = listOf(quran, meaning, ayah.translations.getValue("urdu"), hadith.arabic, hadith.english)

    @Test
    fun `the parts joined are the text, for every number of parts`() {
        texts.forEach { text ->
            (1..CardText.MOST_PARTS).forEach { parts ->
                val pieces = CardText.split(text, parts)
                assertEquals(parts, pieces.size)
                assertEquals("${text.take(20)} in $parts", text, pieces.joinToString(""))
            }
        }
    }

    @Test
    fun `a text is cut only after a space or a line break, never inside a word`() {
        texts.forEach { text ->
            (2..12).forEach { parts ->
                CardText.split(text, parts).filter { it.isNotEmpty() }.dropLast(1).forEach { piece ->
                    assertTrue("'${piece.takeLast(10)}'", piece.last() == ' ' || piece.last() == '\n' || piece.last() == '\t')
                }
            }
        }
    }

    @Test
    fun `the ayah's number stays with its last word`() {
        val end = quran.lastIndexOf(' ')
        assertTrue("AyahText joins the number with a no-break space", end > 0)
        (2..CardText.MOST_PARTS).forEach { parts ->
            val last = CardText.split(quran, parts).last { it.isNotEmpty() }
            assertTrue(last.contains(' '))
        }
    }

    @Test
    fun `pieces are of about one length`() {
        val pieces = CardText.split(hadith.english, 5)
        val lengths = pieces.map { it.length }
        assertTrue("$lengths", lengths.max() < hadith.english.length / 5 * 1.5)
    }

    /** A picture holds 900 Arabic and 1,000 other letters at full size, more when smaller. */
    private fun fits(arabic: String, meaning: String, scale: Float) =
        arabic.length * scale * scale <= 900 && meaning.length * scale * scale <= 1000

    @Test
    fun `smaller first, then more pictures, never below a readable size`() {
        val ayahPlan = CardText.plan(quran, meaning, ::fits)
        assertEquals(1, ayahPlan.size)
        assertEquals(CardText.SCALES.first { fits(quran, meaning, it) }, ayahPlan.scale)
        assertTrue(ayahPlan.scale < CardText.SCALES.first())

        val hadithPlan = CardText.plan(hadith.arabic, hadith.english, ::fits)
        assertTrue(hadithPlan.size > 1)
        assertTrue(hadithPlan.scale >= CardText.SCALES.last())
        assertEquals(hadith.arabic, hadithPlan.arabic.joinToString(""))
        assertEquals(hadith.english, hadithPlan.meaning.joinToString(""))
        hadithPlan.arabic.indices.forEach { assertTrue(fits(hadithPlan.arabic[it], hadithPlan.meaning[it], hadithPlan.scale)) }
        // One picture fewer would not do at the smallest size.
        val fewer = hadithPlan.size - 1
        val a = CardText.split(hadith.arabic, fewer)
        val m = CardText.split(hadith.english, fewer)
        assertTrue(a.indices.any { !fits(a[it], m[it], CardText.SCALES.last()) })
    }

    @Test
    fun `however long the text, every picture fits, with the fewest pictures that do`() {
        // Room for 300 characters a picture: Bukhari 4418 then needs far more than 40.
        val tight = { arabic: String, meaning: String, scale: Float -> (arabic.length + meaning.length) * scale <= 300f * 0.72f }
        val plan = CardText.plan(hadith.arabic, hadith.english, tight)
        assertTrue(plan.size > 40)
        (0 until plan.size).forEach { assertTrue(tight(plan.arabic[it], plan.meaning[it], plan.scale)) }
        assertEquals(hadith.arabic, plan.arabic.joinToString(""))
        assertEquals(hadith.english, plan.meaning.joinToString(""))
        val fewer = plan.size - 1
        val arabicParts = CardText.split(hadith.arabic, fewer)
        val meaningParts = CardText.split(hadith.english, fewer)
        assertTrue(arabicParts.indices.any { !tight(arabicParts[it], meaningParts[it], CardText.SCALES.last()) })
    }

    @Test
    fun `a short text is one picture at the largest size, an empty side stays empty`() {
        val plan = CardText.plan("بِسْمِ اللَّهِ", "", ::fits)
        assertEquals(1, plan.size)
        assertEquals(CardText.SCALES.first(), plan.scale)
        assertEquals(listOf(""), plan.meaning)
    }
}
