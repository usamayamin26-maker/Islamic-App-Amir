package com.jhw.noorquran.data.repository

import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.domain.entities.DuaList
import com.jhw.noorquran.domain.entities.Hadith
import com.jhw.noorquran.domain.entities.HadithPage
import com.jhw.noorquran.domain.entities.QuranScript
import com.jhw.noorquran.domain.entities.QuranTranslation
import com.jhw.noorquran.domain.entities.QuranTranslation.SAHIH_INTERNATIONAL
import com.jhw.noorquran.testutil.FakeApi
import com.jhw.noorquran.testutil.RoomTest
import com.jhw.noorquran.testutil.answer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import com.jhw.noorquran.utils.HtmlText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Tafsir, search, duas, hadith, names, zakat, calendar and the daily choice. */
class ContentRepositoriesTest : RoomTest() {

    private val api = FakeApi(
        "/api/tafsir/ibn_kathir/surah/112/ayah/1" to "tafsir_112_1",
        "/api/tafsir/nope/surah/112/ayah/1" to "tafsir_bad",
        "/api/quran/search?q=mercy&translation=sahih_international&limit=50" to "qsearch",
        "/api/hadith/search?q=zzzxxqq&limit=50" to "hsearch_none",
        "/api/hadith/search?q=prayer&limit=3&collection=bukhari" to "hsearch",
        "/api/duas" to "duas",
        "/api/duas/random" to "dua_random",
        "/api/hadith/collections" to "collections",
        "/api/hadith/nawawi?page=2&limit=25" to "nawawi_page",
        "/api/hadith/muslim?page=1&limit=25" to "muslim_page",
        "/api/hadith/nawawi/6" to "nawawi_6",
        "/api/hadith/nawawi/7" to "nawawi_7",
        "/api/hadith/bukhari/999999" to "hadith_missing",
        "/api/hadith/nawawi?page=1&limit=25" to "nawawi_page_1",
        "/api/asma-ul-husna" to "names",
        "/api/asma-ul-husna/random" to "name_random",
        "/api/quran/surah/39/ayah/53" to "ayah_39_53",
        "/api/quran/surah/3/ayah/8" to "ayah_3_8",
        "/api/zakat/nisab?currency=PKR" to "nisab",
        "/api/zakat/nisab?currency=XYZ" to "nisab_xyz",
        "/api/today-hijri?timezone=Asia%2FKarachi" to "today_hijri",
    )
    private val today = LocalDate.of(2026, 12, 17)
    private val hadith = HadithRepositoryImp(api.client, db.hadithDao())
    private val daily = DailyContentRepositoryImp(api.client, db.dailyContentDao(), db.quranDao(), db.duaDao(), db.nameDao(), hadith)

    @Test
    fun `a tafsir is saved, a wrong key is NOT_FOUND`() = runTest {
        val repository = TafsirRepositoryImp(api.client, db.tafsirDao())
        val text = repository.getTafsir("ibn_kathir", 112, 1).data
        api.online = false
        assertEquals(text, repository.getTafsir("ibn_kathir", 112, 1).data)
        api.online = true
        assertEquals(ApiError.NOT_FOUND, repository.getTafsir("nope", 112, 1).message)
    }

    @Test
    fun `searches, the empty ones too`() = runTest {
        val repository = SearchRepositoryImp(api.client, db.recentSearchDao(), db.quranDao())
        assertEquals(3, repository.searchQuran(" mercy ", QuranTranslation.SAHIH_INTERNATIONAL).data?.size)
        assertEquals(3, repository.searchHadith("prayer", "bukhari", 3).data?.size)
        assertEquals(emptyList<Any>(), repository.searchHadith("zzzxxqq").data)
        val calls = api.requests.size
        assertEquals(emptyList<Any>(), repository.searchQuran("  ", QuranTranslation.URDU).data)
        assertEquals(calls, api.requests.size)
        assertTrue("a search is kept only when the screen says so", repository.observeRecent().first().isEmpty())
    }

    @Test
    fun `duas and topics are one call, and come back whole`() = runTest {
        val repository = DuaRepositoryImp(api.client, db.duaDao())
        val sent = answer<DuaList>("duas")
        assertEquals(sent.categories, repository.getCategories().data)
        assertEquals(sent.duas.filter { it.category == "morning" }, repository.getDuas("morning").data)
        sent.duas.forEach { assertEquals(it, repository.getDua(it.id).data) }
        assertEquals(ApiError.NOT_FOUND, repository.getDua(9999).message)
        assertEquals(1, api.requests.size)
    }

    @Test
    fun `a hadith without a grade keeps none, in Room too`() = runTest {
        assertNull(hadith.getHadith("nawawi", "7").data!!.grade)
        api.online = false
        assertNull(hadith.getHadith("nawawi", "7").data!!.grade)
        api.online = true
        assertEquals(ApiError.NOT_FOUND, hadith.getHadith("bukhari", "999999").message)
    }

    @Test
    fun `line breaks are breaks, not tags`() = runTest {
        val sent = answer<Hadith>("nawawi_6").arabic
        val saved = hadith.getHadith("nawawi", "6").data!!.arabic
        assertTrue("<br>" in sent)
        assertEquals(HtmlText.clean(sent), saved)
        assertTrue("\n" in saved && '<' !in saved)
    }

    @Test
    fun `pages keep their order although the numbers have gaps`() = runTest {
        hadith.getCollections()
        val sent = answer<HadithPage>("muslim_page").hadiths.map { it.number }
        assertEquals(sent, hadith.getPage("muslim", 1).data!!.hadiths.map { it.number })
        assertNotEquals((1..25).toList(), sent)
        api.online = false
        val saved = hadith.getPage("muslim", 1).data!!
        assertEquals(sent, saved.hadiths.map { it.number })
        assertEquals(295, saved.totalPages)
        assertEquals(ApiError.NO_INTERNET, hadith.getPage("muslim", 2).message)
    }

    @Test
    fun `the short last page is complete, and after it comes nothing`() = runTest {
        hadith.getCollections()
        assertEquals(17, hadith.getPage("nawawi", 2).data!!.hadiths.size)
        hadith.getHadith("nawawi", "7") // opened on its own: part of no page
        api.online = false
        assertEquals(17, hadith.getPage("nawawi", 2).data!!.hadiths.size)
        assertEquals(0, hadith.getPage("nawawi", 3).data!!.hadiths.size)
        assertEquals(ApiError.NO_INTERNET, hadith.getPage("nawawi", 1).message)
    }

    @Test
    fun `the hadith of the day goes through Nawawi's 42, loaded once`() = runTest {
        val shown = (0L until 42).map { daily.getHadith(today.plusDays(it)).data!! }
        assertEquals((1..42).map { it.toString() }.toSet(), shown.map { it.number }.toSet())
        assertEquals(3, api.requests.size)
        api.online = false
        assertEquals(shown.first(), daily.getHadith(today).data)
        assertEquals("after 42 days it starts over", shown.first(), daily.getHadith(today.plusDays(42)).data)
        assertEquals(3, api.requests.size)
    }

    @Test
    fun `half of Nawawi chooses nothing`() = runTest {
        hadith.getPage("nawawi", 1)
        api.online = false
        assertEquals(ApiError.NO_INTERNET, daily.getHadith(today).message)
    }

    @Test
    fun `Arabic without vowel marks is found in the saved surahs`() = runTest {
        val api = FakeApi(
            "/api/quran/search?q=%D8%A7%D9%84%D8%B5%D9%85%D8%AF&translation=urdu&limit=50" to "qsearch_none",
            "/api/quran/surahs" to "surahs",
            "/api/quran/surah/112?script=uthmani&translation=urdu" to "surah_112_urdu",
        )
        val quran = QuranRepositoryImp(api.client, db.quranDao())
        val search = SearchRepositoryImp(api.client, db.recentSearchDao(), db.quranDao())
        assertEquals(emptyList<Any>(), search.searchQuran("الصمد", QuranTranslation.URDU).data)
        quran.getSurahs()
        val ayahs = quran.getAyahs(112, QuranScript.UTHMANI, listOf(QuranTranslation.URDU)).data!!
        val found = search.searchQuran("الصمد", QuranTranslation.URDU).data!!.single()
        assertEquals("112:2", found.verseKey)
        assertEquals(ayahs[1].arabic, found.arabic)
        assertEquals(ayahs[1].translations["urdu"], found.translation)
    }

    @Test
    fun `names`() = runTest {
        val repository = NamesRepositoryImp(api.client, db.nameDao())
        val names = repository.getNames().data
        api.online = false
        assertEquals(names, repository.getNames().data)
        assertEquals(4, names?.size)
    }

    @Test
    fun `the day's choice is made once`() = runTest {
        val ayah = daily.getAyah(today, SAHIH_INTERNATIONAL).data!!
        assertEquals("39:53", ayah.verse.verseKey)
        val dua = daily.getDua(today).data!!
        val name = daily.getName(today).data!!
        assertEquals(3, api.requests.size)
        // The whole list arrives in between: today's choice stays.
        DuaRepositoryImp(api.client, db.duaDao()).getCategories()
        api.online = false
        assertEquals(ayah, daily.getAyah(today, SAHIH_INTERNATIONAL).data)
        assertEquals(dua, daily.getDua(today).data)
        assertEquals(name, daily.getName(today).data)
        // Tomorrow: the dua comes from Room, the ayah needs the API. Without it today's stays on show,
        // and tomorrow still gets its own as soon as there is an answer.
        assertTrue(daily.getDua(today.plusDays(1)).data!!.id in answer<DuaList>("duas").duas.map { it.id })
        assertEquals(ayah, daily.getAyah(today.plusDays(1), SAHIH_INTERNATIONAL).data)
        assertNull(db.dailyContentDao().find("DAILY_AYAH", today.plusDays(1).toString()))
        api.online = true
        daily.getAyah(today.plusDays(1), SAHIH_INTERNATIONAL)
        assertTrue(db.dailyContentDao().find("DAILY_AYAH", today.plusDays(1).toString()) != null)
    }

    @Test
    fun `without internet and without an earlier choice there is an error`() = runTest {
        api.online = false
        assertEquals(ApiError.NO_INTERNET, daily.getAyah(today, SAHIH_INTERNATIONAL).message)
    }

    @Test
    fun `nisab once a day, and the last prices offline`() = runTest {
        val repository = ZakatRepositoryImp(api.client, db.dailyContentDao())
        assertEquals(ApiError.NO_INTERNET, api.run { online = false; repository.getNisab("PKR", today) }.message)
        api.online = true
        val nisab = repository.getNisab("PKR", today).data
        repository.getNisab("PKR", today)
        assertEquals(2, api.requests.size)
        api.online = false
        assertEquals(nisab, repository.getNisab("PKR", today.plusDays(3)).data)
        assertEquals(ApiError.NO_INTERNET, repository.getNisab("USD", today).message)
    }

    @Test
    fun `a currency the API does not know is not answered with dollars`() = runTest {
        // The API answers XYZ with USD prices and a warning: those are no XYZ prices.
        val repository = ZakatRepositoryImp(api.client, db.dailyContentDao())
        assertEquals(ApiError.NOT_FOUND, repository.getNisab("XYZ", today).message)
        api.online = false
        assertEquals(ApiError.NO_INTERNET, repository.getNisab("XYZ", today).message)
    }

    @Test
    fun `the phone's Hijri date is the API's`() = runTest {
        val repository = CalendarRepositoryImp(api.client)
        assertEquals(repository.getTodayHijri("Asia/Karachi").data!!.hijri, repository.getHijri(today))
    }
}
