package com.jhw.noorquran.domain.view_models

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.core.content.getSystemService
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.jhw.noorquran.data.local.CityCatalog
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.data.repository.PlaceRepositoryImp
import com.jhw.noorquran.data.repository.PrayerRepositoryImp
import com.jhw.noorquran.domain.entities.HighLatitudeRule
import com.jhw.noorquran.domain.entities.Place
import com.jhw.noorquran.domain.entities.Prayer
import com.jhw.noorquran.domain.repository.PlaceRepository
import com.jhw.noorquran.presentation.service.PrayerAlarmReceiver
import com.jhw.noorquran.presentation.service.PrayerAlarmScheduler
import com.jhw.noorquran.testutil.FakeApi
import com.jhw.noorquran.testutil.RoomTest
import com.jhw.noorquran.utils.PrayerAlert
import com.jhw.noorquran.utils.SharedPref
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAlarmManager

/** The Prayer screens and the alarms, with the API's own months behind them. */
@OptIn(ExperimentalCoroutinesApi::class)
class PrayerViewModelsTest : RoomTest() {

    private fun month(month: Int, year: Int) = "/api/prayer-times/month?lat=29.40&lng=71.68&method=Karachi" +
        "&madhab=Hanafi&timezone=Asia%2FKarachi&highLatitudeRule=recommended&month=$month&year=$year"

    private val api = FakeApi(
        month(12, 2026) to "prayer_month",
        month(1, 2027) to "prayer_month_2027_01",
        month(2, 2027) to "prayer_month_2027_02",
        month(3, 2027) to "prayer_month_2027_03",
    )
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val sharedPref = SharedPref(context)
    private val catalog = CityCatalog(context)
    private val places = PlaceRepositoryImp(context, sharedPref, catalog)
    private val prayers = PrayerRepositoryImp(api.client, db.prayerDao())
    private val online = MutableStateFlow(true)
    private val clock = TestClock(at("2026-12-17T16:06:00"))
    private val created = mutableListOf<ViewModel>()
    private val phoneZone = TimeZone.getDefault()
    private val alarms = shadowOf(context.getSystemService<AlarmManager>())
    private val notifications = shadowOf(context.getSystemService<NotificationManager>())
    private val scheduler = PrayerAlarmScheduler(context, places, prayers, sharedPref, clock)

    private class TestClock(var now: Instant, private val zone: ZoneId = ZoneOffset.UTC, private val source: TestClock? = null) : Clock() {
        override fun instant(): Instant = source?.now ?: now
        override fun getZone() = zone
        override fun withZone(zone: ZoneId) = TestClock(now, zone, source ?: this)
    }

    private fun at(time: String): Instant = OffsetDateTime.parse("$time+05:00").toInstant()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Karachi"))
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        pick("Bahawalpur")
    }

    @After
    fun tearDown() {
        // Waits for what is still being written: the database closes right after this.
        runBlocking { created.forEach { it.viewModelScope.coroutineContext.job.cancelAndJoin() } }
        TimeZone.setDefault(phoneZone)
        Dispatchers.resetMain()
        stopKoin()
    }

    private fun pick(name: String) = places.saveCity(catalog.cities.first { it.name == name })
    private fun <T : ViewModel> T.kept(): T = also { created += it }
    private fun <S> StateFlow<S>.await(condition: (S) -> Boolean): S = runBlocking { withTimeout(10_000) { first(condition) } }
    private fun prayer() = PrayerViewModel(places, prayers, sharedPref, online, clock).kept().apply { refresh() }
    private fun save(month: Int, year: Int) = runBlocking { prayers.getMonth(places.getPrayerQuery()!!, YearMonth.of(year, month)) }
    private fun goOffline() {
        api.online = false
        online.value = false
    }

    // ---- Prayer tab ----

    @Test
    fun `today with its current prayer, and the days beside it`() {
        val viewModel = prayer()
        val state = viewModel.state.await { it.day != null && it.moment?.current != null }
        assertEquals("17:17", state.day!!.times.maghrib)
        assertEquals(Prayer.ASR, state.moment!!.current)
        assertTrue(state.isToday)
        assertEquals(262.0, state.qibla!!, 0.5)
        assertEquals(LocalDate.of(2027, 2, 8), state.ramadan!!.start)
        viewModel.onDayChanged(1)
        assertEquals("2026-12-18", viewModel.state.value.day!!.date)
        assertEquals(9, viewModel.state.value.hijri!!.day)
        assertFalse(viewModel.state.value.isToday)
        viewModel.onTodayClicked()
        assertTrue(viewModel.state.value.isToday)
    }

    @Test
    fun `the day after 31 December is 1 January, and midnight moves today on`() {
        clock.now = at("2026-12-31T23:59:30")
        val viewModel = prayer()
        viewModel.state.await { it.day?.date == "2026-12-31" }
        clock.now = at("2027-01-01T00:00:01")
        viewModel.onTimePassed()
        val state = viewModel.state.await { it.day?.date == "2027-01-01" }
        assertTrue(state.isToday)
        assertEquals(Prayer.ISHA, state.moment!!.current)
    }

    @Test
    fun `fewer than three saved days without internet is said`() {
        save(12, 2026)
        goOffline()
        clock.now = at("2026-12-29T12:30:00")
        assertNull(prayer().state.await { it.day != null }.savedUntil)
        clock.now = at("2026-12-30T12:30:00")
        assertEquals(LocalDate.of(2026, 12, 31), prayer().state.await { it.savedUntil != null }.savedUntil)
    }

    @Test
    fun `a day that cannot be loaded is an error, and it comes back with the internet`() {
        goOffline()
        val viewModel = prayer()
        assertEquals(ApiError.NO_INTERNET, viewModel.state.await { it.error != null }.error)
        api.online = true
        online.value = true
        assertNull(viewModel.state.await { it.day != null }.error)
    }

    @Test
    fun `only a GPS place can have moved`() {
        assertFalse(prayer().state.value.hasMoved)
        places.savePlace(Place("Bahawalpur", null, "PK", 29.4, 71.68, "Asia/Karachi", isFromGps = true))
        assertFalse(prayer().state.value.hasMoved)
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Dubai"))
        assertTrue(prayer().state.value.hasMoved)
        pick("Bahawalpur")
        assertFalse(prayer().state.value.hasMoved)
    }

    // ---- settings ----

    @Test
    fun `the method of one's own stays, the usual one follows the country`() {
        val viewModel = PrayerSettingsViewModel(places, prayers, sharedPref, clock).kept()
        assertEquals("Karachi", viewModel.state.value.usualMethod)
        assertNull(viewModel.state.value.highLatitudeRule)
        viewModel.onMethodSelected("Turkey")
        pick("Dubai")
        assertEquals("Turkey", sharedPref.prayerMethod)
        viewModel.onMethodSelected("Dubai")
        viewModel.onMadhabSelected(isHanafi = false)
        pick("Istanbul")
        assertEquals("Turkey", sharedPref.prayerMethod)
        pick("Bahawalpur")
        assertEquals("Karachi", sharedPref.prayerMethod)
        assertEquals("Hanafi", sharedPref.asrMadhab)
    }

    @Test
    fun `the Hijri date moves at once`() {
        val viewModel = PrayerSettingsViewModel(places, prayers, sharedPref, clock).kept()
        assertEquals(8, viewModel.state.value.hijriToday.day)
        viewModel.onHijriAdjusted(-1)
        assertEquals(7, viewModel.state.value.hijriToday.day)
        assertEquals(-1, sharedPref.hijriAdjustment)
    }

    @Test
    fun `the summer rule is offered in London and used only there`() {
        pick("London")
        val viewModel = PrayerSettingsViewModel(places, prayers, sharedPref, clock).kept()
        assertEquals(HighLatitudeRule.RECOMMENDED, viewModel.state.value.highLatitudeRule)
        viewModel.onRuleSelected(HighLatitudeRule.TWILIGHT_ANGLE)
        assertEquals("TwilightAngle", places.getPrayerQuery()!!.highLatitudeRule)
        pick("Bahawalpur")
        assertEquals("recommended", places.getPrayerQuery()!!.highLatitudeRule)
    }

    // ---- month and Ramadan ----

    @Test
    fun `a month has every day, today marked, and goes on over New Year`() {
        val viewModel = MonthTimesViewModel(places, prayers, sharedPref, online, clock).kept()
        val rows = viewModel.state.await { it.rows != null }.rows!!
        assertEquals(31, rows.size)
        assertEquals(17, rows.single { it.isToday }.date.dayOfMonth)
        assertEquals(8, rows[16].hijri.day)
        viewModel.onMonthChanged(1)
        val january = viewModel.state.await { it.rows != null }
        assertEquals(YearMonth.of(2027, 1), january.month)
        assertTrue(january.rows!!.none { it.isToday })
        goOffline()
        viewModel.onMonthChanged(-2)
        assertEquals(ApiError.NO_INTERNET, viewModel.state.await { it.error != null }.error)
    }

    private fun ramadan(time: String): RamadanUiState {
        clock.now = at(time)
        val viewModel = RamadanViewModel(places, prayers, sharedPref, online, clock).kept().apply { refresh() }
        return viewModel.state.await { state -> !state.isLoading }
    }

    @Test
    fun `Ramadan before, on its first and last day, and after Eid`() {
        val before = ramadan("2026-12-17T12:00:00")
        assertEquals(53, before.daysUntil)
        assertEquals(29, before.rows.size)
        assertEquals(29, before.loadedDays)
        assertEquals(1, ramadan("2027-02-07T12:00:00").daysUntil)
        val first = ramadan("2027-02-08T12:00:00")
        assertNull(first.daysUntil)
        assertEquals(1, first.rows.single { it.isToday }.day)
        assertEquals(29, ramadan("2027-03-08T12:00:00").rows.single { it.isToday }.day)
        assertEquals(1449, ramadan("2027-03-10T12:00:00").period.hijriYear)
    }

    @Test
    fun `the Hijri adjustment moves the whole of Ramadan`() {
        sharedPref.hijriAdjustment = -1
        val state = ramadan("2026-12-17T12:00:00")
        assertEquals(54, state.daysUntil)
        assertEquals(LocalDate.of(2027, 2, 9), state.rows.first().date)
    }

    @Test
    fun `Ramadan without its second month says how many days it has`() {
        save(2, 2027)
        goOffline()
        val state = ramadan("2026-12-17T12:00:00")
        assertEquals(21, state.loadedDays)
        assertEquals(29, state.rows.size)
        assertEquals(ApiError.NO_INTERNET, state.error)
    }

    // ---- alarms ----

    private fun planned(): List<Long> = alarms.scheduledAlarms.map { it.triggerAtMs }.sorted()

    @Test
    fun `planning twice gives the same seventy alarms once`() = runBlocking {
        scheduler.plan()
        val first = planned()
        // 17 Dec has Maghrib and Isha left, then thirteen whole days.
        assertEquals(67, first.size)
        assertEquals(at("2026-12-17T17:17:00").toEpochMilli(), first.first())
        scheduler.plan()
        assertEquals(first, planned())
    }

    @Test
    fun `a bell that goes off and another city take their alarms away`() = runBlocking {
        scheduler.plan()
        sharedPref.alertMaghrib = false
        scheduler.plan()
        assertEquals(67 - 14, planned().size)
        goOffline()
        pick("Dubai")
        scheduler.planSaved()
        assertEquals(emptyList<Long>(), planned())
    }

    @Test
    fun `without exact alarms each alert has two inexact ones, and only one once they are allowed`() = runBlocking {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        scheduler.plan()
        assertEquals(2 * 67, planned().size)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        scheduler.plan()
        assertEquals(67, planned().size)
    }

    @Test
    fun `the first of a month is planned without yesterday`() = runBlocking {
        save(1, 2027)
        goOffline()
        clock.now = at("2027-01-01T00:10:00")
        scheduler.planSaved()
        assertEquals(70, planned().size)
    }

    private fun receive(at: Instant, end: Instant? = null, change: () -> Unit = {}) {
        stopKoin()
        startKoin {
            modules(
                module {
                    single { sharedPref }
                    single<PlaceRepository> { places }
                }
            )
        }
        val intent: Intent = PrayerAlarmReceiver.intent(
            context, PrayerAlert(Prayer.MAGHRIB, LocalDate.now(), at, end), places.getPrayerQuery()!!,
        )
        change()
        PrayerAlarmReceiver().onReceive(context, intent)
    }

    @Test
    fun `an alarm on time shows its prayer, city and time once`() {
        val now = Instant.now()
        receive(now)
        val shown = notifications.allNotifications.single()
        assertTrue(shown.extras.getString("android.title")!!.startsWith("Maghrib, "))
        assertEquals("It is time for Maghrib in Bahawalpur", shown.extras.getCharSequence("android.text").toString())
        context.getSystemService<NotificationManager>()!!.cancelAll()
        receive(now)
        assertEquals(0, notifications.size())
    }

    @Test
    fun `an alert is in the app's language`() {
        sharedPref.languageTag = "ur"
        receive(Instant.now())
        assertTrue(notifications.allNotifications.single().extras.getString("android.title")!!.startsWith("مغرب"))
    }

    @Test
    fun `nothing is shown when the bell is off, the city changed or it is late`() {
        receive(Instant.now()) { sharedPref.alertMaghrib = false }
        sharedPref.alertMaghrib = true
        receive(Instant.now()) { pick("Dubai") }
        receive(Instant.now().minusSeconds(61 * 60))
        assertEquals(0, notifications.size())
        receive(Instant.now().minusSeconds(59 * 60))
        assertNotNull(notifications.allNotifications.single())
    }

    @Test
    fun `a late alert says when the prayer began, and none comes after its end`() {
        val began = Instant.now().minusSeconds(25 * 60)
        receive(began, end = Instant.now().minusSeconds(1))
        assertEquals(0, notifications.size())
        receive(began, end = Instant.now().plusSeconds(600))
        val text = notifications.allNotifications.single().extras.getCharSequence("android.text").toString()
        assertTrue(text, Regex("Maghrib began at \u200E?\\d{1,2}:\\d{2}.[AP]M").matches(text))
    }
}
