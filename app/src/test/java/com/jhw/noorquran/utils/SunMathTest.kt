package com.jhw.noorquran.utils

import com.jhw.noorquran.domain.entities.PrayerMonth
import com.jhw.noorquran.testutil.answer
import java.time.Instant
import java.time.OffsetDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SunMathTest {

    @Test
    fun `NREL's own example, Colorado on 17 October 2003`() {
        // Reda and Andreas, "Solar Position Algorithm": azimuth 194.34, zenith 50.11.
        val sun = SunMath.at(Instant.parse("2003-10-17T19:30:30Z"), 39.742476, -105.1786)
        assertEquals(194.34, sun.azimuth, 0.05)
        assertEquals(90 - 50.11, sun.elevation, 0.05)
    }

    @Test
    fun `it stands over the Kaaba at noon on 28 May, so it is the Qibla everywhere`() {
        // 12:18 in Makkah: the known days on which shadows point away from the Kaaba.
        val moment = Instant.parse("2027-05-28T09:18:00Z")
        assertTrue(SunMath.at(moment, QiblaMath.KAABA_LATITUDE, QiblaMath.KAABA_LONGITUDE).elevation > 89.5)
        listOf(51.5074 to -0.1278, 29.3956 to 71.6836, -6.2088 to 106.8456, -33.9249 to 18.4241).forEach { (latitude, longitude) ->
            val sun = SunMath.at(moment, latitude, longitude)
            assertTrue(sun.isUp)
            assertEquals(QiblaMath.bearing(latitude, longitude), sun.azimuth, 0.5)
        }
    }

    @Test
    fun `it rises and sets when the API says so`() {
        answer<PrayerMonth>("prayer_month").days.forEach { day ->
            fun elevation(time: String?) = SunMath.at(OffsetDateTime.parse(time).toInstant(), 29.40, 71.68).elevation
            assertEquals(-0.83, elevation(day.datetimes.sunrise), 0.4)
            assertEquals(-0.83, elevation(day.datetimes.maghrib), 0.4)
        }
    }

    @Test
    fun `south of the equator it goes through the north, and at night it is down`() {
        val noonInSydney = SunMath.at(Instant.parse("2026-12-17T02:00:00Z"), -33.8688, 151.2093)
        assertTrue(noonInSydney.azimuth < 30 || noonInSydney.azimuth > 330)
        assertTrue(noonInSydney.isUp)
        assertFalse(SunMath.at(Instant.parse("2026-12-17T14:00:00Z"), -33.8688, 151.2093).isUp)
    }
}
