package com.jhw.noorquran.domain.view_models

import android.content.Context
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.jhw.noorquran.data.local.CityCatalog
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.data.repository.BookmarkRepositoryImp
import com.jhw.noorquran.data.repository.CalendarRepositoryImp
import com.jhw.noorquran.data.repository.DailyContentRepositoryImp
import com.jhw.noorquran.data.repository.GoalRepositoryImp
import com.jhw.noorquran.data.repository.HadithRepositoryImp
import com.jhw.noorquran.data.repository.PlaceRepositoryImp
import com.jhw.noorquran.data.repository.PrayerRepositoryImp
import com.jhw.noorquran.data.repository.QuranRepositoryImp
import com.jhw.noorquran.domain.entities.Prayer
import com.jhw.noorquran.testutil.FakeApi
import com.jhw.noorquran.testutil.RoomTest
import com.jhw.noorquran.utils.SharedPref
import java.time.Clock
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest : RoomTest() {

    private fun month(month: Int, year: Int) = "/api/prayer-times/month?lat=29.40&lng=71.68&method=Karachi" +
        "&madhab=Hanafi&timezone=Asia%2FKarachi&highLatitudeRule=recommended&month=$month&year=$year"

    private val api = FakeApi(
        month(12, 2026) to "prayer_month",
        month(1, 2027) to "prayer_month_2027_01",
        "/api/quran/surahs" to "surahs",
        "/api/quran/surah/39/ayah/53" to "ayah_39_53",
        "/api/quran/surah/3/ayah/8" to "ayah_3_8",
        "/api/duas/random" to "dua_random",
        "/api/hadith/collections" to "collections",
        "/api/hadith/nawawi?page=1&limit=25" to "nawawi_page_1",
        "/api/hadith/nawawi?page=2&limit=25" to "nawawi_page",
    )
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val sharedPref = SharedPref(context)
    private val catalog = CityCatalog(context)
    private val places = PlaceRepositoryImp(context, sharedPref, catalog)
    private val quran = QuranRepositoryImp(api.client, db.quranDao())
    private val online = MutableStateFlow(true)
    private val clock = object : Clock() {
        var now: Instant = at("2026-12-17T16:06:00")
        override fun instant() = now
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId) = this
    }
    private val created = mutableListOf<HomeViewModel>()

    private fun at(time: String) = OffsetDateTime.parse("$time+05:00").toInstant()

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun stop() {
        // Waits for what is still being written: the database closes right after this.
        runBlocking { created.forEach { it.viewModelScope.coroutineContext.job.cancelAndJoin() } }
        Dispatchers.resetMain()
    }

    private fun home() = HomeViewModel(
        places, PrayerRepositoryImp(api.client, db.prayerDao()), CalendarRepositoryImp(api.client), quran,
        GoalRepositoryImp(db.goalDao()),
        DailyContentRepositoryImp(api.client, db.dailyContentDao(), db.quranDao(), db.duaDao(), db.nameDao(), HadithRepositoryImp(api.client, db.hadithDao())),
        BookmarkRepositoryImp(db.bookmarkDao()), sharedPref, online, clock,
    ).also { created += it }

    private fun pickBahawalpur() = places.saveCity(catalog.cities.first { it.name == "Bahawalpur" })

    private fun HomeViewModel.await(condition: (HomeUiState) -> Boolean): HomeUiState =
        runBlocking { withTimeout(10_000) { state.first(condition) } }

    private fun goOffline() {
        api.online = false
        online.value = false
    }

    @Test
    fun `nothing chosen - no city is made up and no times are asked for`() {
        val state = home().apply { refresh() }.await { it.isReady }
        assertNull(state.place)
        assertNull(state.times)
        assertNull(state.moment!!.nextAt)
        assertNull(state.continueReading)
        assertNotNull(state.daily)
        assertTrue(api.requests.none { "prayer-times" in it })
    }

    @Test
    fun `a city brings times, the current prayer and both dates`() {
        pickBahawalpur()
        val state = home().apply { refresh() }.await { it.isReady }
        assertEquals("Bahawalpur", state.place!!.name)
        assertEquals(Prayer.ASR, state.moment!!.current)
        assertEquals(at("2026-12-17T17:17:00"), state.moment.nextAt)
        assertEquals(8, state.hijri!!.day)
        assertEquals(4, state.desi!!.day)
        assertEquals(20, state.goal!!.target)
    }

    @Test
    fun `the next start without internet has everything from Room`() {
        pickBahawalpur()
        val first = home().apply { refresh() }.await { it.isReady }
        goOffline()
        val second = home().apply { refresh() }.await { it.isReady }
        assertEquals(first.times, second.times)
        assertEquals(first.daily, second.daily)
        assertNull(second.timesError)
        assertFalse(second.isOnline)
    }

    @Test
    fun `a first start without internet says so and recovers by itself`() {
        pickBahawalpur()
        goOffline()
        val viewModel = home().apply { refresh() }
        val state = viewModel.await { it.isReady }
        assertEquals(ApiError.NO_INTERNET, state.timesError)
        assertEquals(ApiError.NO_INTERNET, state.dailyError)
        api.online = true
        online.value = true
        val after = viewModel.await { it.times != null && it.daily != null }
        assertNull(after.timesError)
        assertNull(after.dailyError)
    }

    @Test
    fun `the screen moves on at a prayer and at midnight`() {
        pickBahawalpur()
        val viewModel = home().apply { refresh() }
        viewModel.await { it.isReady }
        clock.now = at("2026-12-17T17:17:00")
        viewModel.onTimePassed()
        assertEquals(Prayer.MAGHRIB, viewModel.state.value.moment!!.current)
        clock.now = at("2026-12-18T00:00:00")
        viewModel.onTimePassed()
        val state = viewModel.await { it.times != null && it.moment!!.date.dayOfMonth == 18 }
        assertEquals(9, state.hijri!!.day)
        assertEquals(Prayer.ISHA, state.moment!!.current)
    }

    @Test
    fun `31 December without January says after Isha that times are missing`() {
        pickBahawalpur()
        clock.now = at("2026-12-31T16:00:00")
        runBlocking { PrayerRepositoryImp(api.client, db.prayerDao()).getMonth(places.getPrayerQuery()!!, java.time.YearMonth.of(2026, 12)) }
        goOffline()
        val viewModel = home().apply { refresh() }
        val state = viewModel.await { it.isReady }
        assertEquals(ApiError.NO_INTERNET, state.timesError)
        assertEquals(Prayer.MAGHRIB, state.moment!!.next)
        clock.now = at("2026-12-31T20:00:00")
        viewModel.onTimePassed()
        assertNotNull(viewModel.state.value.times)
        assertNull(viewModel.state.value.moment!!.nextAt)
    }

    @Test
    fun `another city never shows the old city's times`() {
        pickBahawalpur()
        val viewModel = home().apply { refresh() }
        viewModel.await { it.isReady }
        goOffline()
        places.saveCity(catalog.cities.first { it.name == "Dubai" })
        viewModel.refresh()
        assertNull(viewModel.state.value.times)
        assertEquals("Dubai", viewModel.state.value.place!!.name)
        assertEquals(ApiError.NO_INTERNET, viewModel.await { it.timesError != null }.timesError)
    }

    @Test
    fun `reading appears after it was read, and the ayah can be saved`() {
        val viewModel = home().apply { refresh() }
        viewModel.await { it.isReady }
        runBlocking { quran.saveLastRead(18, 10) }
        assertEquals(10, viewModel.await { it.continueReading != null }.continueReading!!.ayah)
        viewModel.onSaveAyahClicked()
        viewModel.await { it.isAyahSaved }
        viewModel.onSaveAyahClicked()
        viewModel.await { !it.isAyahSaved }
    }
}
