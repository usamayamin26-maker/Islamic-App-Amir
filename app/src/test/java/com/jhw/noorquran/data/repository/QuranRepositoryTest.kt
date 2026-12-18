package com.jhw.noorquran.data.repository

import com.jhw.noorquran.data.local.entities.LastReadEntity
import com.jhw.noorquran.data.mapper.trimAyahEnds
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.domain.entities.QuranScript
import com.jhw.noorquran.domain.entities.QuranTranslation
import com.jhw.noorquran.domain.entities.SurahDetail
import com.jhw.noorquran.domain.entities.SurahList
import com.jhw.noorquran.testutil.FakeApi
import com.jhw.noorquran.testutil.RoomTest
import com.jhw.noorquran.testutil.answer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuranRepositoryTest : RoomTest() {

    private fun link(surah: Int, script: String, translation: String) =
        "/api/quran/surah/$surah?script=$script&translation=$translation"

    private val api = FakeApi(
        "/api/quran/surahs" to "surahs",
        link(112, "uthmani", "urdu") to "surah_112_urdu",
        link(112, "uthmani", "sahih_international") to "surah_112_sahih",
        link(112, "indopak", "urdu") to "surah_112_indopak",
        link(36, "uthmani", "urdu") to "surah_36_uthmani",
        link(36, "indopak", "urdu") to "surah_36_indopak",
        link(78, "uthmani", "sahih_international") to "surah_78",
        link(200, "uthmani", "urdu") to "surah_200",
        link(111, "uthmani", "urdu") to "surah_112_urdu", // a wrong surah
        "/api/quran/words/112" to "words_112",
        "/api/quran/words/112/1" to "words_112_1",
    )
    private val repository = QuranRepositoryImp(api.client, db.quranDao())
    private val urdu = listOf(QuranTranslation.URDU)

    /** Space characters and invisible marks an ayah may lose at its ends, spelled out apart from the app's code. */
    private val ends = Regex("^[ \\u2002\\u2003\\u200B\\uFEFF]+|[ \\u2002\\u2003\\u200B\\uFEFF]+$")

    @Test
    fun `the text out of Room is the API's text apart from its ends`() = runTest {
        val samples = listOf(
            Triple(36, QuranScript.UTHMANI, "surah_36_uthmani"),
            Triple(36, QuranScript.INDOPAK, "surah_36_indopak"),
            Triple(112, QuranScript.UTHMANI, "surah_112_urdu"),
            Triple(112, QuranScript.INDOPAK, "surah_112_indopak"),
        )
        for ((surah, script, name) in samples) {
            val raw = answer<SurahDetail>(name).verses.map { it.arabic }
            repository.getAyahs(surah, script, urdu)
            val saved = requireNotNull(repository.getAyahs(surah, script, urdu).data).map { it.arabic }
            assertEquals(raw.size, saved.size)
            raw.zip(saved).forEach { (api, room) ->
                assertEquals(api.replace(ends, ""), room)
                assertTrue(room in api)
            }
        }
        assertEquals("one call each, the second read is Room's", 4, api.requests.size)
    }

    @Test
    fun `112-1 and 78-1 lose their leading space`() = runTest {
        assertTrue(answer<SurahDetail>("surah_78").verses.first().arabic.startsWith(" "))
        val ayah = repository.getAyahs(78, QuranScript.UTHMANI, listOf(QuranTranslation.SAHIH_INTERNATIONAL)).data!!.first()
        assertTrue(ayah.arabic.startsWith("ع"))
    }

    @Test
    fun `trimming touches nothing inside and keeps the right-to-left mark`() {
        assertEquals("ا​ بۚ‏", "﻿  ا​ بۚ‏﻿ ".trimAyahEnds())
        assertEquals("", " ".trimAyahEnds())
    }

    @Test
    fun `a second translation is one more call and both come back`() = runTest {
        repository.getAyahs(112, QuranScript.UTHMANI, urdu)
        val both = repository.getAyahs(
            112, QuranScript.UTHMANI, listOf(QuranTranslation.URDU, QuranTranslation.SAHIH_INTERNATIONAL),
        ).data!!
        assertEquals(setOf("urdu", "sahih_international"), both.first().translations.keys)
        assertEquals(2, api.requests.size)
        assertEquals("Qul huwa Allahu ahad", both.first().transliteration)
    }

    @Test
    fun `offline the saved surah is still there and another one is NO_INTERNET`() = runTest {
        repository.getAyahs(112, QuranScript.UTHMANI, urdu)
        api.online = false
        assertEquals(4, repository.getAyahs(112, QuranScript.UTHMANI, urdu).data?.size)
        assertEquals(ApiError.NO_INTERNET, repository.getAyahs(36, QuranScript.UTHMANI, urdu).message)
        assertEquals(ApiError.NO_INTERNET, repository.getAyahs(112, QuranScript.UTHMANI, urdu, refresh = true).message)
        assertEquals(4, repository.getAyahs(112, QuranScript.UTHMANI, urdu).data?.size)
    }

    @Test
    fun `surah 200 is NOT_FOUND and a surah that is not whole is not saved`() = runTest {
        assertEquals(ApiError.NOT_FOUND, repository.getAyahs(200, QuranScript.UTHMANI, urdu).message)
        assertEquals(ApiError.UNKNOWN, repository.getAyahs(111, QuranScript.UTHMANI, urdu).message)
        assertTrue(db.quranDao().ayahs(111, "uthmani").isEmpty())
        assertTrue(db.quranDao().ayahs(112, "uthmani").isEmpty())
    }

    @Test
    fun `surahs are asked for once and come back whole`() = runTest {
        val first = repository.getSurahs().data!!
        assertEquals(answer<SurahList>("surahs").surahs, first)
        assertEquals(first, repository.getSurahs().data)
        assertEquals(1, api.requests.size)
    }

    @Test
    fun `juz parts need the surah list only`() = runTest {
        val parts = repository.getJuzParts(30).data!!
        assertEquals(37, parts.size)
        assertEquals(listOf("/api/quran/surahs"), api.requests)
    }

    @Test
    fun `words of a surah are saved, words of one ayah are not`() = runTest {
        assertEquals("112:1", repository.getWords(112, 1).data!!.let { "${it.surah}:${it.ayah}" })
        assertTrue(db.quranDao().words(112).isEmpty())
        val surah = repository.getWords(112).data!!
        assertEquals(4, surah.size)
        api.online = false
        assertEquals(surah, repository.getWords(112).data)
        assertEquals(surah[2], repository.getWords(112, 3).data)
    }

    @Test
    fun `the newest place read is the one to continue`() = runTest {
        assertNull(repository.observeLastRead().first())
        db.quranDao().saveLastRead(LastReadEntity(2, 255, 10))
        repository.saveLastRead(18, 10)
        assertEquals(18 to 10, repository.observeLastRead().first()!!.let { it.surah to it.ayah })
        assertEquals(255, repository.getLastReadIn(2)?.ayah)
    }

    @Test
    fun `a missing translation leaves the saved Arabic readable`() = runTest {
        repository.getAyahs(112, QuranScript.UTHMANI, urdu)
        api.online = false
        val two = listOf(QuranTranslation.URDU, QuranTranslation.GERMAN)
        assertEquals(ApiError.NO_INTERNET, repository.getAyahs(112, QuranScript.UTHMANI, two).message)
        val saved = repository.getSavedAyahs(112, QuranScript.UTHMANI, two)
        assertEquals(4, saved.size)
        assertEquals(setOf("urdu"), saved.first().translations.keys)
        assertTrue(repository.getSavedAyahs(36, QuranScript.UTHMANI, two).isEmpty())
    }

    @Test
    fun `a surah counts as saved only with every chosen translation`() = runTest {
        val english = listOf(QuranTranslation.SAHIH_INTERNATIONAL)
        repository.getAyahs(112, QuranScript.UTHMANI, urdu)
        repository.getAyahs(78, QuranScript.UTHMANI, english)
        suspend fun saved(translations: List<QuranTranslation>, script: QuranScript = QuranScript.UTHMANI) =
            repository.observeSavedSurahs(script, translations).first()
        assertEquals(listOf(112), saved(urdu))
        assertEquals(listOf(78), saved(english))
        assertEquals(emptyList<Int>(), saved(urdu + english))
        assertEquals(listOf(78, 112), saved(emptyList()))
        assertEquals(emptyList<Int>(), saved(urdu, QuranScript.INDOPAK))
    }
}
