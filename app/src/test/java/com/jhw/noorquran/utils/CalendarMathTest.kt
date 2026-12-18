package com.jhw.noorquran.utils

import com.jhw.noorquran.domain.entities.CalendarDate
import com.jhw.noorquran.domain.entities.DesiDate
import com.jhw.noorquran.domain.entities.DesiMonth
import com.jhw.noorquran.domain.entities.HijriDate
import com.jhw.noorquran.domain.entities.IslamicDay
import com.jhw.noorquran.testutil.answer
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CalendarMathTest {

    private val today = LocalDate.of(2026, 12, 17)

    @Test
    fun `17 December 2026 is 8 Rajab 1448`() {
        assertEquals(HijriDate(8, 7, 1448, 30), HijriDates.of(today))
        assertEquals(answer<CalendarDate>("today_hijri").hijri, HijriDates.of(today))
    }

    @Test
    fun `1 Ramadan 1448 is 8 February 2027`() {
        assertEquals(LocalDate.of(2027, 2, 8), HijriDates.toGregorian(1448, 9, 1))
        assertEquals(29, HijriDates.monthLength(1448, 9))
    }

    @Test
    fun `the adjustment moves both ways and stops at two days`() {
        assertEquals(listOf(6, 7, 8, 9, 10), (-2..2).map { HijriDates.of(today, it).day })
        assertEquals(10, HijriDates.of(today, 9).day)
        assertEquals(LocalDate.of(2027, 2, 9), HijriDates.toGregorian(1448, 9, 1, -1))
        // Over the end of a month: 1 Ramadan seen a day late is still 30 (or 29) Shaban.
        assertEquals(8, HijriDates.of(LocalDate.of(2027, 2, 8), -1).month)
    }

    @Test
    fun `there and back again for ten years, with every adjustment`() {
        for (adjustment in HijriDates.ADJUSTMENTS) {
            for (offset in 0L..3650L step 7) {
                val date = today.plusDays(offset)
                val hijri = HijriDates.of(date, adjustment)
                assertEquals(date, HijriDates.toGregorian(hijri.year, hijri.month, hijri.day, adjustment))
            }
        }
    }

    @Test
    fun `events of 1448`() {
        val events = HijriDates.eventsOf(1448).associate { it.event to it.date }
        assertEquals(11, events.size)
        assertEquals(LocalDate.of(2027, 2, 8), events[IslamicDay.RAMADAN_START])
        assertEquals(LocalDate.of(2027, 3, 9), events[IslamicDay.EID_AL_FITR])
    }

    @Test
    fun `17 December 2026 is 4 Poh 2083`() =
        assertEquals(DesiDate(4, DesiMonth.POH, 2083), DesiCalendar.of(today))

    @Test
    fun `every desi month begins on its day`() {
        val starts = mapOf(
            LocalDate.of(2026, 1, 13) to DesiMonth.MAGH, LocalDate.of(2026, 2, 12) to DesiMonth.PHAGUN,
            LocalDate.of(2026, 3, 14) to DesiMonth.CHET, LocalDate.of(2026, 4, 14) to DesiMonth.VAISAKH,
            LocalDate.of(2026, 5, 15) to DesiMonth.JETH, LocalDate.of(2026, 6, 15) to DesiMonth.HARH,
            LocalDate.of(2026, 7, 16) to DesiMonth.SAWAN, LocalDate.of(2026, 8, 16) to DesiMonth.BHADON,
            LocalDate.of(2026, 9, 15) to DesiMonth.ASSU, LocalDate.of(2026, 10, 15) to DesiMonth.KATAK,
            LocalDate.of(2026, 11, 14) to DesiMonth.MAGHAR, LocalDate.of(2026, 12, 14) to DesiMonth.POH,
        )
        starts.forEach { (date, month) ->
            assertEquals(1 to month, DesiCalendar.of(date).let { it.day to it.month })
            assertEquals(month.ordinal, (DesiCalendar.of(date.minusDays(1)).month.ordinal + 1) % 12)
        }
    }

    @Test
    fun `the desi year changes with Chet, not in January`() {
        assertEquals(DesiDate(19, DesiMonth.POH, 2083), DesiCalendar.of(LocalDate.of(2027, 1, 1)))
        assertEquals(DesiDate(30, DesiMonth.PHAGUN, 2083), DesiCalendar.of(LocalDate.of(2027, 3, 13)))
        assertEquals(DesiDate(1, DesiMonth.CHET, 2084), DesiCalendar.of(LocalDate.of(2027, 3, 14)))
    }
}
