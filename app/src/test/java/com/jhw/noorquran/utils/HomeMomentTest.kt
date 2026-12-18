package com.jhw.noorquran.utils

import com.jhw.noorquran.domain.entities.Prayer
import com.jhw.noorquran.domain.entities.PrayerDay
import com.jhw.noorquran.domain.entities.PrayerTimes
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Bahawalpur around 17 Dec 2026, the prototype's own five moments. */
class HomeMomentTest {
    private val zone = ZoneId.of("Asia/Karachi")

    private fun day(date: String, vararg times: String?): PrayerDay {
        fun times(values: List<String?>) =
            PrayerTimes(null, values[0], values[1], values[2], values[3], values[4], values[5])
        return PrayerDay(date, times(times.toList()), times(times.map { time -> time?.let { "${date}T$it:00+05:00" } }))
    }

    private val days = listOf(
        day("2026-12-16", "05:36", "07:01", "12:10", "15:40", "17:17", "18:42"),
        day("2026-12-17", "05:36", "07:01", "12:10", "15:41", "17:17", "18:42"),
        day("2026-12-18", "05:37", "07:02", "12:11", "15:41", "17:18", "18:43"),
    )

    private fun instant(time: String, date: String = "2026-12-17") =
        LocalDateTime.parse("${date}T$time").atZone(zone).toInstant()

    private fun at(time: String, days: List<PrayerDay> = this.days) = HomeMoment.at(instant(time), zone, days)

    private fun check(time: String, sky: Prayer, current: Prayer?, next: Prayer?, nextAt: String, nextDate: String = "2026-12-17") {
        val moment = at(time)
        assertEquals("$time sky", sky, moment.sky)
        assertEquals("$time current", current, moment.current)
        assertEquals("$time next", next, moment.next)
        assertEquals("$time at", instant(nextAt, nextDate), moment.nextAt)
    }

    @Test
    fun `every part of the day has its sky, its prayer and what comes next`() {
        check("01:00", Prayer.ISHA, Prayer.ISHA, Prayer.FAJR, "05:36")
        check("05:36", Prayer.FAJR, Prayer.FAJR, null, "07:01") // sunrise
        check("07:01", Prayer.DHUHR, null, Prayer.DHUHR, "12:10")
        check("12:10", Prayer.DHUHR, Prayer.DHUHR, Prayer.ASR, "15:41")
        check("16:06", Prayer.ASR, Prayer.ASR, Prayer.MAGHRIB, "17:17")
        check("17:31", Prayer.MAGHRIB, Prayer.MAGHRIB, Prayer.ISHA, "18:42")
        check("23:59", Prayer.ISHA, Prayer.ISHA, Prayer.FAJR, "05:37", "2026-12-18")
    }

    private fun fast(time: String, date: String = "2026-12-17", isFast: (String) -> Boolean) =
        HomeMoment.at(instant(time, date), zone, days) { isFast(it.toString()) }.let { it.fast to it.nextAt }

    @Test
    fun `in Ramadan it is the end of suhoor, then iftar, then the next suhoor`() {
        assertEquals(FastMoment.SUHOOR_ENDS to instant("05:36"), fast("04:00") { true })
        assertEquals(FastMoment.IFTAR to instant("17:17"), fast("05:36") { true })
        assertEquals(FastMoment.IFTAR to instant("17:17"), fast("15:00") { true })
        assertEquals(FastMoment.SUHOOR_ENDS to instant("05:37", "2026-12-18"), fast("17:17") { true })
    }

    @Test
    fun `it begins on the evening before the first fast and ends with the last iftar`() {
        val firstIs18 = { date: String -> date == "2026-12-18" }
        assertEquals(null to instant("17:17"), fast("16:00", isFast = firstIs18))
        assertEquals(FastMoment.SUHOOR_ENDS to instant("05:37", "2026-12-18"), fast("20:00", isFast = firstIs18))
        val lastIs17 = { date: String -> date == "2026-12-17" }
        assertEquals(FastMoment.IFTAR to instant("17:17"), fast("17:00", isFast = lastIs17))
        assertEquals(null to instant("18:42"), fast("17:17", isFast = lastIs17))
    }

    @Test
    fun `the sun goes from sunrise to Maghrib`() {
        assertEquals(0f, at("05:48").sunProgress)
        assertEquals(0f, at("07:01").sunProgress)
        assertEquals(0.5f, at("12:09").sunProgress, 0.001f)
        assertEquals(1f, at("17:17").sunProgress)
        assertEquals(1f, at("21:20").sunProgress)
    }

    @Test
    fun `a moment ends with the minute, the prayer or the day`() {
        assertEquals(instant("16:07"), at("16:06:20").validUntil)
        assertEquals(instant("17:17"), at("17:16:30").validUntil)
        assertEquals(instant("00:00", "2026-12-18"), at("23:59:59").validUntil)
    }

    @Test
    fun `without yesterday the hours before Fajr are night and claim no prayer`() {
        val moment = at("01:00", days.drop(1))
        assertEquals(Prayer.ISHA, moment.sky)
        assertNull(moment.current)
        assertEquals(Prayer.FAJR, moment.next)
    }

    @Test
    fun `without times there is a sky and nothing is claimed`() {
        val moment = at("16:06", emptyList())
        assertEquals(LocalDate.of(2026, 12, 17), moment.date)
        assertEquals(Prayer.ASR, moment.sky)
        assertNull(moment.current)
        assertNull(moment.next)
        assertNull(moment.nextAt)
    }

    @Test
    fun `a day without sunset is survived`() {
        val polar = listOf(day("2026-12-17", null, null, "12:10", "15:41", null, null))
        val moment = at("13:00", polar)
        assertEquals(Prayer.DHUHR, moment.current)
        assertEquals(Prayer.ASR, moment.next)
        assertNull(at("16:00", polar).nextAt)
        assertEquals(0.5f, moment.sunProgress)
    }
}
