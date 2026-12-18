package com.jhw.noorquran.utils

import com.jhw.noorquran.domain.entities.Prayer
import com.jhw.noorquran.domain.entities.PrayerMonth
import com.jhw.noorquran.testutil.answer
import java.time.Instant
import java.time.OffsetDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertPlanTest {
    private val month = answer<PrayerMonth>("prayer_month").days + answer<PrayerMonth>("prayer_month_2027_01").days

    private fun at(time: String): Instant = OffsetDateTime.parse("$time+05:00").toInstant()

    private fun daysFrom(date: String, count: Int = AlertPlan.DAYS_AHEAD + 1) = month.filter { it.date >= date }.take(count)

    @Test
    fun `fourteen days give seventy alerts, each in a slot of its own`() {
        val alerts = AlertPlan.ahead(at("2026-12-17T00:00:00"), daysFrom("2026-12-16")) { true }
        assertEquals(70, alerts.size)
        assertEquals(70, alerts.map { it.slot }.toSet().size)
        assertTrue(alerts.all { it.slot in 0 until AlertPlan.SLOTS })
    }

    @Test
    fun `planning again gives the same slots, also after a change of city`() {
        val first = AlertPlan.ahead(at("2026-12-17T00:00:00"), daysFrom("2026-12-16")) { true }
        val later = AlertPlan.ahead(at("2026-12-18T13:00:00"), daysFrom("2026-12-17")) { true }
        val slots = first.associateBy { it.prayer to it.date }
        later.forEach { alert -> slots[alert.prayer to alert.date]?.let { assertEquals(it.slot, alert.slot) } }
    }

    @Test
    fun `only bells that are on, only what is still to come`() {
        val alerts = AlertPlan.ahead(at("2026-12-17T15:41:00"), daysFrom("2026-12-17", 1)) { it != Prayer.ISHA }
        assertEquals(listOf(Prayer.MAGHRIB), alerts.map { it.prayer })
        assertEquals(at("2026-12-17T17:17:00"), alerts.single().at)
    }

    @Test
    fun `an alarm due a moment ago is left alone`() {
        val days = daysFrom("2026-12-17", 1)
        assertEquals(listOf(Prayer.MAGHRIB), AlertPlan.due(at("2026-12-17T17:17:00"), days).map { it.prayer })
        assertEquals(listOf(Prayer.MAGHRIB), AlertPlan.due(at("2026-12-17T18:17:00"), days).map { it.prayer })
        assertEquals(emptyList<Prayer>(), AlertPlan.due(at("2026-12-17T18:17:01"), days).map { it.prayer })
    }

    @Test
    fun `an hour late is still shown, a second more is not`() {
        val maghrib = at("2026-12-17T17:17:00")
        val isha = at("2026-12-17T18:42:00")
        assertTrue(AlertPlan.isInTime(maghrib, isha, maghrib))
        assertTrue(AlertPlan.isInTime(maghrib, isha, at("2026-12-17T18:17:00")))
        assertFalse(AlertPlan.isInTime(maghrib, isha, at("2026-12-17T18:17:01")))
        assertFalse(AlertPlan.isInTime(maghrib, isha, at("2026-12-17T17:10:00")))
        // The next day is not on the phone: only the hour counts.
        assertTrue(AlertPlan.isInTime(isha, null, at("2026-12-17T19:42:00")))
        assertFalse(AlertPlan.isInTime(isha, null, at("2026-12-17T19:42:01")))
    }

    @Test
    fun `never after the prayer has ended`() {
        // London in December: Asr (Shafi) to Maghrib can be short, Fajr to sunrise in June shorter still.
        val fajr = at("2026-12-17T06:30:00")
        val sunrise = at("2026-12-17T07:02:00")
        assertTrue(AlertPlan.isInTime(fajr, sunrise, at("2026-12-17T07:01:59")))
        assertFalse(AlertPlan.isInTime(fajr, sunrise, sunrise))
    }

    @Test
    fun `Fajr ends at sunrise, the others at the next prayer, Isha at tomorrow's Fajr`() {
        val alerts = AlertPlan.ahead(at("2026-12-17T00:00:00"), daysFrom("2026-12-17", 2)) { true }
        val ends = alerts.take(5).associate { it.prayer to it.end }
        val today = month.first { it.date == "2026-12-17" }.datetimes
        assertEquals(OffsetDateTime.parse(today.sunrise).toInstant(), ends[Prayer.FAJR])
        assertEquals(alerts[2].at, ends[Prayer.DHUHR])
        assertEquals(alerts[4].at, ends[Prayer.MAGHRIB])
        assertEquals(alerts[5].at, ends[Prayer.ISHA])
        assertEquals(Prayer.FAJR, alerts[5].prayer)
        assertEquals(null, alerts.last().end)
    }

    @Test
    fun `from five minutes on the alert says when the prayer began`() {
        val dhuhr = at("2026-12-17T12:10:00")
        assertFalse(AlertPlan.isLate(dhuhr, at("2026-12-17T12:13:00")))
        assertFalse(AlertPlan.isLate(dhuhr, at("2026-12-17T12:15:00")))
        assertTrue(AlertPlan.isLate(dhuhr, at("2026-12-17T12:15:01")))
    }

    @Test
    fun `31 December goes on with 1 January`() {
        val alerts = AlertPlan.ahead(at("2026-12-31T18:00:00"), daysFrom("2026-12-30", 3)) { true }
        assertEquals(Prayer.ISHA, alerts[0].prayer)
        assertEquals("2026-12-31", alerts[0].date.toString())
        assertEquals(Prayer.FAJR, alerts[1].prayer)
        assertEquals("2027-01-01", alerts[1].date.toString())
    }
}
