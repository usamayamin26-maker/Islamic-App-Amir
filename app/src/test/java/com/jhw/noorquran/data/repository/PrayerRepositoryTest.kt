package com.jhw.noorquran.data.repository

import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.domain.entities.Prayer
import com.jhw.noorquran.domain.entities.PrayerMonth
import com.jhw.noorquran.domain.entities.PrayerQuery
import com.jhw.noorquran.domain.entities.Ramadan
import com.jhw.noorquran.testutil.FakeApi
import com.jhw.noorquran.testutil.RoomTest
import com.jhw.noorquran.testutil.answer
import com.jhw.noorquran.utils.PrayerClock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth

class PrayerRepositoryTest : RoomTest() {

    private fun month(month: Int, year: Int) = "/api/prayer-times/month?lat=29.40&lng=71.68&method=Karachi" +
        "&madhab=Hanafi&timezone=Asia%2FKarachi&highLatitudeRule=recommended&month=$month&year=$year"

    private val api = FakeApi(
        month(12, 2026) to "prayer_month",
        month(1, 2027) to "prayer_month_2027_01",
        month(2, 2027) to "prayer_month_2027_02",
        month(3, 2027) to "prayer_month_2027_03",
    )
    private val repository = PrayerRepositoryImp(api.client, db.prayerDao())
    private fun query(method: String = "Karachi") = PrayerQuery(29.3956, 71.6836, "Asia/Karachi", method, "Hanafi")

    @Test
    fun `a month comes back from Room as the API sent it`() = runTest {
        val sent = answer<PrayerMonth>("prayer_month").days
        assertEquals(sent, repository.getMonth(query(), YearMonth.of(2026, 12)).data)
        api.online = false
        assertEquals(sent, repository.getMonth(query(), YearMonth.of(2026, 12)).data)
        assertEquals(1, api.requests.size)
    }

    @Test
    fun `another method does not get these rows`() = runTest {
        repository.getMonth(query(), YearMonth.of(2026, 12))
        api.online = false
        assertEquals(ApiError.NO_INTERNET, repository.getMonth(query("Turkey"), YearMonth.of(2026, 12)).message)
    }

    @Test
    fun `fourteen days run over New Year, and Isha of 31 December is followed by 1 January's Fajr`() = runTest {
        val days = repository.getDays(query(), LocalDate.of(2026, 12, 30), 14).data!!.days
        assertEquals(14, days.size)
        assertEquals("2027-01-12", days.last().date)
        val now = PrayerClock.at(OffsetDateTime.parse("2026-12-31T23:00:00+05:00").toInstant(), days)
        assertEquals(Prayer.ISHA, now.current?.prayer)
        assertEquals(OffsetDateTime.parse("2027-01-01T05:43:00+05:00").toInstant(), now.next?.at)
    }

    @Test
    fun `without January the list ends on 31 December and no Fajr is invented`() = runTest {
        repository.getMonth(query(), YearMonth.of(2026, 12))
        api.online = false
        val answer = repository.getDays(query(), LocalDate.of(2026, 12, 30), 14).data!!
        val days = answer.days
        assertEquals(listOf("2026-12-30", "2026-12-31"), days.map { it.date })
        assertEquals(14, answer.asked)
        assertFalse(answer.isComplete)
        assertEquals(ApiError.NO_INTERNET, answer.error)
        assertNull(PrayerClock.at(OffsetDateTime.parse("2026-12-31T23:00:00+05:00").toInstant(), days).next)
        assertEquals(ApiError.NO_INTERNET, repository.getDays(query(), LocalDate.of(2027, 1, 1), 1).message)
    }

    @Test
    fun `all the days that were asked for are complete`() = runTest {
        val answer = repository.getDays(query(), LocalDate.of(2026, 12, 30), 14).data!!
        assertTrue(answer.isComplete)
        assertNull(answer.error)
    }

    @Test
    fun `a Ramadan over two months says when the second one is missing`() = runTest {
        repository.getMonth(query(), YearMonth.of(2027, 2))
        api.online = false
        val answer = repository.getRamadan(query(), 1448).data!!
        assertEquals(21, answer.days.size) // 8 to 28 February
        assertEquals(29, answer.asked)
        assertFalse(answer.isComplete)
    }

    @Test
    fun `saved days never ask the network and stop at the first gap`() = runTest {
        assertEquals(emptyList<Any>(), repository.getSavedDays(query(), LocalDate.of(2026, 12, 30), 14))
        repository.getMonth(query(), YearMonth.of(2026, 12))
        val asked = api.requests.size
        assertEquals(
            listOf("2026-12-30", "2026-12-31"),
            repository.getSavedDays(query(), LocalDate.of(2026, 12, 30), 14).map { it.date },
        )
        assertEquals(emptyList<Any>(), repository.getSavedDays(query(), LocalDate.of(2026, 11, 30), 14))
        assertEquals(asked, api.requests.size)
    }

    @Test
    fun `our Ramadan is the API's`() = runTest {
        val sent = answer<Ramadan>("ramadan").days
        val ours = repository.getRamadan(query(), 1448).data!!.days
        assertEquals(sent.map { it.date }, ours.map { it.date })
        assertEquals(sent.map { it.suhoorEnds }, ours.map { it.times.fajr })
        assertEquals(sent.map { it.iftar }, ours.map { it.times.maghrib })
        assertEquals("2027-02-09", repository.getRamadan(query(), 1448, adjustment = -1).data!!.days.first().date)
    }
}
