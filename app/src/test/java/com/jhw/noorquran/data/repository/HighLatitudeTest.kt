package com.jhw.noorquran.data.repository

import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.domain.entities.HighLatitudeRule
import com.jhw.noorquran.domain.entities.Prayer
import com.jhw.noorquran.domain.entities.PrayerMonth
import com.jhw.noorquran.domain.entities.PrayerQuery
import com.jhw.noorquran.testutil.FakeApi
import com.jhw.noorquran.testutil.RoomTest
import com.jhw.noorquran.testutil.answer
import com.jhw.noorquran.utils.AlertPlan
import java.time.Instant
import java.time.YearMonth
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checklist 13, with the API's real answers of 17 Dec 2026. `_rec` is highLatitudeRule=recommended. */
class HighLatitudeTest : RoomTest() {

    private fun link(rule: String) = "/api/prayer-times/month?lat=51.51&lng=-0.13&method=MuslimWorldLeague&madhab=Shafi" +
        "&timezone=Europe%2FLondon&highLatitudeRule=$rule&month=6&year=2026"

    private fun london(rule: HighLatitudeRule = HighLatitudeRule.RECOMMENDED) =
        PrayerQuery(51.5074, -0.1278, "Europe/London", "MuslimWorldLeague", "Shafi", rule.key)

    @Test
    fun `London on 21 June has usable times by default`() = runTest {
        val repository = PrayerRepositoryImp(FakeApi(link("recommended") to "highlat/london_06_rec").client, db.prayerDao())
        val query = PrayerQuery(51.5074, -0.1278, "Europe/London", "MuslimWorldLeague", "Shafi")
        val day = repository.getMonth(query, YearMonth.of(2026, 6)).data!!.first { it.date == "2026-06-21" }
        assertEquals("22:25", day.times.isha)
        assertEquals("03:40", day.times.fajr)
        assertEquals("2026-06-21T22:25:00+01:00", day.datetimes.isha)
    }

    @Test
    fun `another rule is another key in Room`() = runTest {
        val api = FakeApi(link("recommended") to "highlat/london_06_rec", link("MiddleOfNight") to "highlat/london_06")
        val repository = PrayerRepositoryImp(api.client, db.prayerDao())
        val june = YearMonth.of(2026, 6)
        val recommended = repository.getMonth(london(), june).data!!
        assertNotEquals(recommended, repository.getMonth(london(HighLatitudeRule.MIDDLE_OF_NIGHT), june).data)
        api.online = false
        assertEquals(recommended, repository.getMonth(london(), june).data)
        assertEquals(ApiError.NO_INTERNET, repository.getMonth(london(HighLatitudeRule.TWILIGHT_ANGLE), june).message)
    }

    @Test
    fun `below 48 degrees the rule changes nothing, in June and in December`() {
        listOf("bwp", "makkah", "istanbul", "jakarta").forEach { city ->
            listOf("06", "12").forEach { month ->
                val without = answer<PrayerMonth>("highlat/${city}_$month")
                assertEquals("$city $month", without, answer<PrayerMonth>("highlat/${city}_${month}_rec"))
                assertTrue(without.days.size >= 30)
            }
        }
        assertEquals(answer<PrayerMonth>("highlat/london_12"), answer<PrayerMonth>("highlat/london_12_rec"))
    }

    @Test
    fun `a time that does not exist is null and has no alert`() {
        val day = answer<PrayerMonth>("highlat/tromso_06_rec").days.first { it.date == "2026-06-21" }
        assertNull(day.times.fajr)
        assertNull(day.times.sunrise)
        assertNull(day.times.maghrib)
        assertNull(day.times.isha)
        val alerts = AlertPlan.ahead(Instant.parse("2026-06-20T22:00:00Z"), listOf(day)) { true }
        assertEquals(listOf(Prayer.DHUHR, Prayer.ASR), alerts.map { it.prayer })
    }

    @Test
    fun `the choice is offered only above 48 degrees, north or south`() {
        assertTrue(HighLatitudeRule.isNeededAt(51.5))
        assertTrue(HighLatitudeRule.isNeededAt(-54.8))
        assertFalse(HighLatitudeRule.isNeededAt(48.0))
        assertFalse(HighLatitudeRule.isNeededAt(41.0))
        assertEquals(
            listOf("recommended", "MiddleOfNight", "SeventhOfNight", "TwilightAngle"), HighLatitudeRule.entries.map { it.key },
        )
    }
}
