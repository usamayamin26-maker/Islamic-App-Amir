package com.jhw.noorquran.utils

import com.jhw.noorquran.domain.entities.Prayer
import com.jhw.noorquran.domain.entities.PrayerDay
import com.jhw.noorquran.domain.entities.PrayerMonth
import com.jhw.noorquran.testutil.answer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.OffsetDateTime

/** Bahawalpur, Karachi, Hanafi, and two summers in the north. */
class PrayerClockTest {

    private val december = answer<PrayerMonth>("prayer_month").days
    private val january = answer<PrayerMonth>("prayer_month_2027_01").days
    private val february = answer<PrayerMonth>("prayer_month_2027_02").days
    private val all = december + january + february

    private fun time(text: String): Instant = OffsetDateTime.parse(text).toInstant()
    private fun around(date: String, days: List<PrayerDay> = all): List<PrayerDay> {
        val index = days.indexOfFirst { it.date == date }
        return days.subList((index - 1).coerceAtLeast(0), (index + 2).coerceAtMost(days.size))
    }

    private fun check(at: String, current: Prayer?, next: Prayer?, nextAt: String?, days: List<PrayerDay> = around(at.take(10))) {
        val now = PrayerClock.at(time(at), days)
        assertEquals(current, now.current?.prayer)
        assertEquals(next, now.next?.prayer)
        assertEquals(nextAt?.let(::time), now.next?.at)
    }

    @Test
    fun `before Fajr it is still yesterday's Isha`() {
        check("2026-12-17T03:00:00+05:00", Prayer.ISHA, Prayer.FAJR, "2026-12-17T05:36:00+05:00")
        assertEquals(
            time("2026-12-16T18:42:00+05:00"),
            PrayerClock.at(time("2026-12-17T03:00:00+05:00"), around("2026-12-17")).current?.at,
        )
    }

    @Test
    fun `a prayer begins on its minute`() {
        check("2026-12-17T05:35:59+05:00", Prayer.ISHA, Prayer.FAJR, "2026-12-17T05:36:00+05:00")
        check("2026-12-17T05:36:00+05:00", Prayer.FAJR, Prayer.DHUHR, "2026-12-17T12:10:00+05:00")
    }

    @Test
    fun `between sunrise and Dhuhr there is no prayer`() {
        check("2026-12-17T07:00:59+05:00", Prayer.FAJR, Prayer.DHUHR, "2026-12-17T12:10:00+05:00")
        check("2026-12-17T07:01:00+05:00", null, Prayer.DHUHR, "2026-12-17T12:10:00+05:00")
        check("2026-12-17T11:00:00+05:00", null, Prayer.DHUHR, "2026-12-17T12:10:00+05:00")
    }

    @Test
    fun `the rest of the day`() {
        check("2026-12-17T13:00:00+05:00", Prayer.DHUHR, Prayer.ASR, "2026-12-17T15:41:00+05:00")
        check("2026-12-17T16:00:00+05:00", Prayer.ASR, Prayer.MAGHRIB, "2026-12-17T17:17:00+05:00")
        check("2026-12-17T18:00:00+05:00", Prayer.MAGHRIB, Prayer.ISHA, "2026-12-17T18:42:00+05:00")
    }

    @Test
    fun `after Isha comes tomorrow's own Fajr`() {
        // 05:36 today, 05:37 tomorrow
        check("2026-12-17T22:00:00+05:00", Prayer.ISHA, Prayer.FAJR, "2026-12-18T05:37:00+05:00")
    }

    @Test
    fun `month end`() =
        check("2027-01-31T22:00:00+05:00", Prayer.ISHA, Prayer.FAJR, "2027-02-01T05:41:00+05:00")

    @Test
    fun `New Year, on both sides of midnight`() {
        check("2026-12-31T22:00:00+05:00", Prayer.ISHA, Prayer.FAJR, "2027-01-01T05:43:00+05:00")
        check("2027-01-01T01:00:00+05:00", Prayer.ISHA, Prayer.FAJR, "2027-01-01T05:43:00+05:00")
    }

    @Test
    fun `without tomorrow's row there is no next, not today's Fajr plus a day`() {
        check("2026-12-31T22:00:00+05:00", Prayer.ISHA, null, null, days = december)
        assertNull(PrayerClock.at(time("2026-12-01T02:00:00+05:00"), december).current)
    }

    @Test
    fun `the phone's own zone does not matter`() =
        check("2026-12-17T08:00:00Z", Prayer.DHUHR, Prayer.ASR, "2026-12-17T15:41:00+05:00")

    @Test
    fun `London in June, where Isha falls on the next day's Fajr`() {
        val june = answer<PrayerMonth>("prayer_month_london").days
        val days = around("2026-06-21", june)
        check("2026-06-21T23:00:00+01:00", Prayer.MAGHRIB, Prayer.ISHA, "2026-06-22T01:02:00+01:00", days)
        check("2026-06-21T01:02:00+01:00", Prayer.FAJR, Prayer.DHUHR, "2026-06-21T13:03:00+01:00", days)
    }

    @Test
    fun `Tromso in June has only Dhuhr and Asr`() {
        val june = answer<PrayerMonth>("prayer_month_tromso").days
        check("2026-06-02T10:00:00+02:00", Prayer.ASR, Prayer.DHUHR, "2026-06-02T12:43:00+02:00", around("2026-06-02", june))
    }
}
