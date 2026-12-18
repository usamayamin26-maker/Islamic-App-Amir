package com.jhw.noorquran.domain.entities

import com.jhw.noorquran.testutil.answer
import com.jhw.noorquran.testutil.decode
import com.jhw.noorquran.testutil.fixture
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** One real answer per endpoint of docs/api.md, decoded with the app's own Json. */
class EntityDecodingTest {

    // ---- Quran ----

    @Test
    fun `quran info names the same scripts and translations as the app`() {
        val info = answer<QuranInfo>("quran")
        assertEquals(6236, info.totalVerses)
        assertEquals(info.translations.toSet(), QuranTranslation.entries.map { it.key }.toSet())
        assertTrue(info.scripts.containsAll(QuranScript.entries.map { it.key }))
        assertTrue("Tanzil" in info.attribution)
    }

    @Test
    fun `all 114 surahs`() {
        val surahs = answer<SurahList>("surahs").surahs
        assertEquals((1..114).toList(), surahs.map { it.number })
        assertEquals(6236, surahs.sumOf { it.versesCount })
        assertEquals("madinah", surahs[1].revelationPlace)
        assertFalse(surahs[0].bismillahPre)
        assertTrue(surahs[1].bismillahPre)
        assertFalse(surahs[8].bismillahPre)
        assertEquals(2, surahs[1].pages.size)
    }

    @Test
    fun `surah 112 with reciter 12 has no ayah audio`() {
        val verses = answer<SurahDetail>("surah_112_r12").verses
        assertEquals(4, verses.size)
        verses.forEach {
            assertEquals(12, it.audio?.reciterId)
            assertNull(it.audio?.ayahAudio)
            assertNotNull(it.audio?.surahAudio)
        }
    }

    @Test
    fun `surah 112 with reciter 3 has the ayahs of reciter 3`() {
        val verse = answer<SurahDetail>("surah_112_r3").verses.first()
        assertEquals("112:1", verse.verseKey)
        assertEquals(112, verse.surah)
        assertEquals(3, verse.audio?.reciterId)
        assertEquals("https://everyayah.com/data/Abdul_Basit_Murattal_192kbps/112001.mp3", verse.audio?.ayahAudio)
        assertEquals("urdu", verse.translationSource)
    }

    @Test
    fun `a surah without a translation key carries all twelve`() {
        val verse = answer<SurahDetail>("surah_112_all").verses.first()
        assertNull(verse.translation)
        assertEquals(QuranTranslation.entries.map { it.key }.toSet(), verse.translations.keys)
    }

    @Test
    fun `surah 200 is an error body without data`() {
        val body = decode<SurahDetail>("surah_200")
        assertFalse(body.success)
        assertNull(body.data)
        assertEquals("Invalid surah number", body.error)
    }

    @Test
    fun `one ayah and the random ayah come with a short surah`() {
        val ayah = answer<AyahDetail>("ayah_2_255")
        assertEquals("2:255", ayah.verse.verseKey)
        assertEquals("Al-Baqarah", ayah.surah.nameEnglish)
        assertEquals(0, ayah.surah.versesCount)
        assertEquals(12, ayah.verse.translations.size)
        assertEquals(162, answer<AyahDetail>("random").verse.ayah)
    }

    @Test
    fun `juz mapping`() = assertEquals("1-40", answer<JuzDetail>("juz_30").versesMapping["78"])

    @Test
    fun `quran search, with and without results`() {
        val results = answer<QuranSearchResults>("qsearch").results
        assertEquals(3, results.size)
        assertEquals("2:64", results.first().verseKey)
        assertTrue(answer<QuranSearchResults>("qsearch_none").results.isEmpty())
    }

    @Test
    fun `words of a surah and of an ayah, the transliteration is an object`() {
        val surah = answer<SurahWords>("words_112")
        val ayah = answer<AyahWords>("words_112_1")
        assertEquals(4, surah.verses.size)
        assertEquals(surah.verses.first(), ayah)
        assertEquals("qul", ayah.words.first().transliteration?.text)
    }

    // ---- audio ----

    @Test
    fun `13 reciters`() {
        val reciters = answer<ReciterList>("reciters").reciters
        assertEquals((1..13).toList(), reciters.map { it.id })
        assertEquals("Mujawwad", reciters.first { it.id == 4 }.style)
    }

    @Test
    fun `13 reciters have 13 different links for a whole surah`() {
        val reciters = answer<ReciterList>("audio_112").reciters
        assertEquals(13, reciters.mapNotNull { it.fullSurahAudio }.toSet().size)
    }

    @Test
    fun `ayah audio is missing for reciters 12 and 13 only`() {
        val reciters = answer<ReciterList>("audio_112_1").reciters
        assertEquals(listOf(12, 13), reciters.filter { it.ayahAudioUrl == null }.map { it.id })
    }

    @Test
    fun `Abdul Basit and his Mujawwad are two recordings`() {
        val surah = answer<ReciterList>("audio_112").reciters.associateBy { it.id }
        val ayah = answer<ReciterList>("audio_112_1").reciters.associateBy { it.id }
        assertNotEquals(surah.getValue(3).fullSurahAudio, surah.getValue(4).fullSurahAudio)
        assertNotEquals(ayah.getValue(3).ayahAudioUrl, ayah.getValue(4).ayahAudioUrl)
    }

    // ---- tafsir ----

    @Test
    fun `the app's tafsir editions are the API's`() {
        val fromApi = answer<TafsirEditionList>("tafsirs").tafasir.map { it.copy(author = "") }
        assertEquals(fromApi, TafsirEditions.ALL)
    }

    @Test
    fun `a tafsir text, and a wrong key whose error is a boolean`() {
        assertEquals("ibn_kathir", answer<TafsirAyah>("tafsir_112_1").tafsir.key)
        val body = decode<TafsirAyah>("tafsir_bad")
        assertFalse(body.success)
        assertEquals("true", body.error)
    }

    // ---- prayer ----

    @Test
    fun `prayer times of a day and of a month agree with docs`() {
        val day = answer<PrayerDay>("prayer_day")
        val expected = listOf("05:36", "07:01", "12:10", "15:41", "17:17", "18:42")
        assertEquals(expected, with(day.times) { listOf(fajr, sunrise, dhuhr, asr, maghrib, isha) })
        assertEquals("2026-12-17T05:36:00+05:00", day.datetimes.fajr)
        val month = answer<PrayerMonth>("prayer_month")
        assertEquals(31, month.days.size)
        assertEquals(day, month.days[16])
    }

    @Test
    fun `a day without sunset has null times`() {
        val day = answer<PrayerMonth>("prayer_month_tromso").days.first()
        assertNull(day.times.fajr)
        assertNull(day.times.isha)
        assertEquals("12:43", day.times.dhuhr)
    }

    @Test
    fun `every offered method is a key of the API`() {
        val list = answer<PrayerMethodList>("prayer_methods")
        val names = list.methods.associate { it.key to it.name }
        assertEquals(27, names.size)
        PrayerMethods.OFFERED.forEach { assertEquals(it.key, names[it.key], it.name) }
        assertTrue(list.madhabs.containsAll(PrayerMethods.MADHABS))
    }

    @Test
    fun `ramadan 2027, and 1448 is refused`() {
        val ramadan = answer<Ramadan>("ramadan")
        assertEquals(1448, ramadan.hijriYear)
        assertEquals("2027-02-08", ramadan.start)
        assertEquals(29, ramadan.days.size)
        assertEquals("17:57", ramadan.days.first().iftar)
        assertFalse(decode<Ramadan>("ramadan_bad").success)
    }

    // ---- calendar ----

    @Test
    fun `hijri dates both ways`() {
        assertEquals(HijriDate(8, 7, 1448, 30), answer<CalendarDate>("today_hijri").hijri)
        assertEquals("2027-02-08", answer<CalendarDate>("gregorian").gregorian.date)
        assertEquals(12, answer<IslamicMonthList>("months").months.size)
    }

    @Test
    fun `the app's events are the API's`() {
        val fromApi = answer<IslamicEventList>("events").events.map { it.month to it.day }
        assertEquals(fromApi, IslamicDay.entries.map { it.month to it.day })
    }

    // ---- duas, hadith, names ----

    @Test
    fun `duas with a missing reference, a note and a twin`() {
        val list = answer<DuaList>("duas")
        assertEquals(27, list.categories.size)
        val duas = list.duas.associateBy { it.id }
        assertNull(duas.getValue(13).reference)
        assertNotNull(duas.getValue(34).authenticityNote)
        assertEquals(JsonPrimitive(5), duas.getValue(52).sameAs)
        assertNull(duas.getValue(1).sameAs)
        assertEquals(95, answer<Dua>("dua_random").id)
    }

    @Test
    fun `hadith collections and a page`() {
        val collections = answer<HadithCollectionList>("collections").collections
        assertEquals(10, collections.size)
        assertEquals(36108, collections.sumOf { it.total })
        val page = answer<HadithPage>("hadith_page")
        assertEquals(7580, page.total)
        assertEquals("Sahih", page.hadiths.first().grade)
    }

    @Test
    fun `nawawi 7 has no grade`() {
        assertTrue("\"grade\":null" in fixture("nawawi_7"))
        val hadith = answer<Hadith>("nawawi_7")
        assertEquals("7", hadith.number)
        assertNull(hadith.grade)
        assertNull(answer<Hadith>("hadith_random").grade)
    }

    @Test
    fun `hadith search answers in hadiths, also when empty`() {
        assertEquals(3, answer<HadithSearchResults>("hsearch").hadiths.size)
        assertTrue(answer<HadithSearchResults>("hsearch_none").hadiths.isEmpty())
        assertFalse(decode<JsonElement>("hadith_missing").success)
    }

    @Test
    fun `names of Allah`() {
        assertEquals("Ar-Rahman", answer<NameOfAllahList>("names").names.first().transliteration)
        assertEquals(65, answer<RandomNameOfAllah>("name_random").name.number)
    }

    // ---- zakat ----

    @Test
    fun `nisab`() {
        val nisab = answer<Nisab>("nisab")
        assertEquals(32673.28, nisab.gold.pricePerGram, 0.0)
        assertEquals(228414.55, nisab.silver.value, 0.0)
        assertFalse(nisab.prices.isFallback)
        assertTrue(nisab.prices.asOf.orEmpty().startsWith("2026-12-17"))
    }
}
