package com.jhw.noorquran.domain.view_models

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.jhw.noorquran.data.local.CityCatalog
import com.jhw.noorquran.data.repository.CalendarRepositoryImp
import com.jhw.noorquran.data.repository.PlaceRepositoryImp
import com.jhw.noorquran.domain.entities.CalendarDate
import com.jhw.noorquran.domain.entities.IslamicDay
import com.jhw.noorquran.domain.entities.Place
import com.jhw.noorquran.testutil.FakeApi
import com.jhw.noorquran.testutil.answer
import com.jhw.noorquran.utils.HijriDates
import com.jhw.noorquran.utils.SharedPref
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The calendar and the Qibla: both without any internet. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class CalendarViewModelTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val sharedPref = SharedPref(context)
    private val places = PlaceRepositoryImp(context, sharedPref, CityCatalog(context))
    private val api = FakeApi()
    private var now = OffsetDateTime.parse("2026-12-17T16:06:00+05:00").toInstant()
    private val clock = object : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = fixed(now, zone)
        override fun instant(): Instant = now
    }

    @Before
    fun setUp() = places.savePlace(Place("Bahawalpur", null, "PK", 29.3956, 71.6836, "Asia/Karachi"))

    private fun viewModel() = CalendarViewModel(CalendarRepositoryImp(api.client), places, sharedPref, clock)
    private fun day(text: String) = LocalDate.parse(text)

    @Test
    fun `every month of 1448 and 1449 begins and ends as in the API`() {
        val months = answer<List<CalendarDate>>("month_starts")
        assertEquals(25, months.size)
        val viewModel = viewModel()
        repeat(6) { viewModel.onMonthChanged(-1) } // Rajab back to Muharram
        months.dropLast(1).forEach { month ->
            val state = viewModel.state.value
            assertEquals(month.hijri.year to month.hijri.month, state.hijriYear to state.hijriMonth)
            assertEquals(month.gregorian.date, state.days.first().date.toString())
            assertEquals(month.hijri.monthLength, state.days.size)
            assertEquals((1..month.hijri.monthLength).toList(), state.days.map { it.hijri.day })
            viewModel.onMonthChanged(1)
        }
        assertEquals(setOf(29, 30), months.map { it.hijri.monthLength }.toSet())
        // The year has changed twice on the way.
        assertEquals(1450, viewModel.state.value.hijriYear)
        assertEquals(emptyList<String>(), api.requests)
    }

    @Test
    fun `it opens on today and comes back to it`() {
        val viewModel = viewModel()
        val state = viewModel.state.value
        assertTrue(state.isThisMonth)
        assertEquals(day("2026-12-17"), state.selected.date)
        assertEquals(8, state.selected.hijri.day)
        viewModel.onMonthChanged(1)
        assertFalse(viewModel.state.value.isThisMonth)
        assertEquals(1, viewModel.state.value.selected.hijri.day)
        viewModel.onTodayClicked()
        assertEquals(state, viewModel.state.value)
    }

    @Test
    fun `at midnight today moves on`() {
        val viewModel = viewModel()
        now = OffsetDateTime.parse("2026-12-18T00:00:00+05:00").toInstant()
        viewModel.refresh()
        assertEquals(day("2026-12-18"), viewModel.state.value.today)
        assertEquals(9, viewModel.state.value.selected.hijri.day)
    }

    @Test
    fun `the events of the year with the days left`() {
        val viewModel = viewModel()
        val events = viewModel.state.value.events.associateBy { it.event }
        assertEquals(11, events.size)
        assertEquals(53, events.getValue(IslamicDay.RAMADAN_START).daysLeft)
        assertTrue(events.getValue(IslamicDay.ASHURA).daysLeft < 0)
        viewModel.onDateOpened(events.getValue(IslamicDay.EID_AL_FITR).date)
        assertEquals(10, viewModel.state.value.hijriMonth)
        assertEquals(IslamicDay.EID_AL_FITR, viewModel.state.value.selected.event)
    }

    @Test
    fun `the adjustment is the shared setting and moves the grid`() {
        val viewModel = viewModel()
        viewModel.onAdjusted(-1)
        assertEquals(-1, sharedPref.hijriAdjustment)
        assertEquals(7, viewModel.state.value.selected.hijri.day)
        assertEquals(day("2026-12-11"), viewModel.state.value.days.first().date)
        repeat(5) { viewModel.onAdjusted(1) }
        assertEquals(2, sharedPref.hijriAdjustment)
        // Changed in Prayer settings meanwhile.
        sharedPref.hijriAdjustment = 0
        viewModel.refresh()
        assertEquals(0, viewModel.state.value.adjustment)
        assertEquals(8, viewModel.state.value.selected.hijri.day)
    }

    @Test
    fun `the converter goes both ways and shortens a day that does not exist`() {
        val viewModel = viewModel()
        viewModel.onConverterChanged(2027, 2, 8)
        assertEquals(listOf(1, 9, 1448), viewModel.state.value.converted.hijri.let { listOf(it.day, it.month, it.year) })
        viewModel.onConverterChanged(2027, 2, 31)
        assertEquals(day("2027-02-28"), viewModel.state.value.converted.date)
        viewModel.onConverterSwitched(true)
        viewModel.onConverterChanged(1448, 10, 1)
        assertEquals(day("2027-03-09"), viewModel.state.value.converted.date)
        viewModel.onConverterChanged(1448, 9, 30)
        assertEquals(29, viewModel.state.value.converted.hijri.day)
        // The ends of both ranges exist, with every adjustment.
        for (adjustment in HijriDates.ADJUSTMENTS) {
            sharedPref.hijriAdjustment = adjustment
            viewModel.onConverterSwitched(false)
            viewModel.onConverterChanged(CalendarViewModel.GREGORIAN_YEARS.first, 1, 1)
            viewModel.onConverterChanged(CalendarViewModel.GREGORIAN_YEARS.last, 12, 31)
            assertTrue(viewModel.state.value.converted.hijri.year in CalendarViewModel.HIJRI_YEARS)
            viewModel.onConverterSwitched(true)
            viewModel.onConverterChanged(CalendarViewModel.HIJRI_YEARS.first, 1, 1)
            viewModel.onConverterChanged(CalendarViewModel.HIJRI_YEARS.last, 12, 30)
        }
    }

    @Test
    fun `the weeks begin where the language has it`() {
        assertEquals(0, HijriDates.daysBefore(DayOfWeek.MONDAY, DayOfWeek.MONDAY))
        assertEquals(4, HijriDates.daysBefore(DayOfWeek.THURSDAY, DayOfWeek.SUNDAY))
        assertEquals(5, HijriDates.daysBefore(DayOfWeek.THURSDAY, DayOfWeek.SATURDAY))
        assertEquals(6, HijriDates.daysBefore(DayOfWeek.SUNDAY, DayOfWeek.MONDAY))
    }

    // ---- Qibla ----

    @Test
    fun `the sun is told against the Qibla, and only by day`() {
        val viewModel = QiblaViewModel(places, clock)
        // 16:06 in Bahawalpur in December: low in the south-west, left of west.
        val state = viewModel.state.value
        assertEquals(261.9, state.bearing, 0.05)
        assertEquals(231.0, state.sunAzimuth!!, 3.0)
        assertEquals(-31.0, state.sunFromQibla!!, 3.0)
        assertFalse(state.isTooClose)
        now = OffsetDateTime.parse("2026-12-17T20:00:00+05:00").toInstant()
        viewModel.refresh()
        assertNull(viewModel.state.value.sunAzimuth)
    }

    @Test
    fun `in the middle of Makkah no angle is claimed to be exact`() {
        places.savePlace(Place("Makkah", null, "SA", 21.43, 39.83, "Asia/Riyadh"))
        assertTrue(QiblaViewModel(places, clock).state.value.isTooClose)
    }
}
