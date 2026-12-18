package com.jhw.noorquran.utils

import com.jhw.noorquran.data.mapper.trimAyahEnds
import com.jhw.noorquran.domain.entities.Ayah
import com.jhw.noorquran.domain.entities.SurahDetail
import com.jhw.noorquran.testutil.answer
import java.io.DataInputStream
import java.io.File
import java.nio.ByteBuffer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Quran's text on its way to the screen. uthmani_characters.txt lists the 70 characters that all 6,236
 * ayahs use (taken from the API on 17 Dec 2026), uthmani_samples.json is eight ayahs as the API sent them.
 */
class AyahTextTest {

    private fun resource(name: String) = requireNotNull(javaClass.getResource("/$name")).readText()

    private val samples: List<Ayah> = Json.decodeFromString<Map<String, String>>(resource("uthmani_samples.json"))
        .map { (key, text) -> Ayah(key, key.substringAfter(':').toInt(), text.trimAyahEnds()) }
    private val characters = resource("uthmani_characters.txt").trim().lines().map { it.toInt(16) }.toSet()

    private fun font(name: String): Set<Int> =
        fontCharacters(listOf(File("src/main/res/font/$name.ttf"), File("app/src/main/res/font/$name.ttf")).first { it.exists() })

    @Test
    fun `the font of the ayahs has every character of the Uthmani text, and the number's`() {
        assertEquals(70, characters.size)
        val font = font("amiri_quran")
        val marks = (0..9).flatMap { digit -> AyahText.mark(digit).map { it.code } } + 0xA0
        val missing = (characters + marks).filter { it !in font }.map { "U+%04X".format(it) }
        assertEquals(emptyList<String>(), missing)
    }

    @Test
    fun `the check would see a missing character`() {
        assertTrue("U+E022, an IndoPak sign", 0xE022 !in font("amiri_quran"))
    }

    @Test
    fun `no sample has a character that is not on the list`() {
        val texts = samples.map { it.arabic } + answer<SurahDetail>("surah_36_uthmani").verses.map { it.arabic.trimAyahEnds() }
        texts.forEach { text -> assertEquals(emptySet<Int>(), text.map { it.code }.toSet() - characters) }
    }

    @Test
    fun `an ayah reaches the TextView character by character, then its number`() {
        assertEquals(8, samples.size)
        samples.forEach { ayah ->
            val flow = AyahText.of(ayah)
            val span = flow.spans.single()
            assertEquals(ayah.arabic, flow.text.substring(0, ayah.arabic.length))
            assertEquals("\u00A0" + AyahText.mark(ayah.ayah), flow.text.substring(ayah.arabic.length))
            assertEquals(AyahText.mark(ayah.ayah), flow.text.substring(span.markStart, span.end))
        }
    }

    @Test
    fun `the page view has every ayah whole and in order`() {
        val surah = answer<SurahDetail>("surah_36_uthmani").verses.map { it.copy(arabic = it.arabic.trimAyahEnds()) }
        val pieces = AyahText.pieces(surah)
        assertEquals(surah, pieces.flatten())
        assertTrue(pieces.size > 1)
        pieces.forEach { piece ->
            val flow = AyahText.flow(piece)
            flow.spans.zip(piece).forEach { (span, ayah) ->
                assertEquals(ayah.id, span.id)
                assertEquals(ayah.arabic, flow.text.substring(span.start, span.markStart - 1))
            }
        }
    }

    @Test
    fun `the number is in Arabic digits between the ornate brackets`() {
        assertEquals("\uFD3F\u0662\u0668\u0666\uFD3E", AyahText.mark(286))
    }

    /** The characters of a TrueType file's cmap, format 4 or 12. */
    private fun fontCharacters(file: File): Set<Int> {
        val bytes = ByteBuffer.wrap(DataInputStream(file.inputStream()).use { it.readBytes() })
        fun u16(at: Int) = bytes.getShort(at).toInt() and 0xFFFF
        val cmap = (0 until u16(4)).map { 12 + it * 16 }
            .first { String(bytes.array(), it, 4) == "cmap" }.let { bytes.getInt(it + 8) }
        val found = mutableSetOf<Int>()
        for (index in 0 until u16(cmap + 2)) {
            val table = cmap + bytes.getInt(cmap + 4 + index * 8 + 4)
            when (u16(table)) {
                4 -> {
                    val segments = u16(table + 6) / 2
                    for (segment in 0 until segments) {
                        val end = u16(table + 14 + segment * 2)
                        val startAt = table + 16 + segments * 2 + segment * 2
                        val start = u16(startAt)
                        val delta = u16(startAt + segments * 2)
                        val offsetAt = startAt + segments * 4
                        val offset = u16(offsetAt)
                        for (char in start..minOf(end, 0xFFFE)) {
                            val glyph = if (offset == 0) (char + delta) and 0xFFFF else u16(offsetAt + offset + (char - start) * 2)
                            if (glyph != 0) found += char
                        }
                    }
                }
                12 -> for (group in 0 until bytes.getInt(table + 12)) {
                    val at = table + 16 + group * 12
                    found += bytes.getInt(at)..bytes.getInt(at + 4)
                }
            }
        }
        return found
    }
}
