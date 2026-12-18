package com.jhw.noorquran.utils

import com.jhw.noorquran.domain.entities.HijriDate
import com.jhw.noorquran.domain.entities.IslamicDay
import com.jhw.noorquran.domain.entities.IslamicDayOn
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

/** Ramadan's first day, expected by the calendar, and its 29 or 30 days. */
data class RamadanPeriod(val hijriYear: Int, val start: LocalDate, val length: Int) {
    val end: LocalDate get() = start.plusDays(length - 1L)

    operator fun contains(date: LocalDate): Boolean = date in start..end

    /** 1 on the first fast. Zero and less before it. */
    fun dayOf(date: LocalDate): Int = (date.toEpochDay() - start.toEpochDay()).toInt() + 1
}

/**
 * Umm al-Qura dates, moved by the user's adjustment where the moon is sighted on another day:
 * +1 means the local Hijri date is one day ahead of Umm al-Qura, -1 one day behind.
 *
 * java.time is desugared in every build (minSdk 24), so every phone runs the same HijrahDate.
 */
object HijriDates {
    val ADJUSTMENTS = -2..2
    const val RAMADAN = 9

    fun of(date: LocalDate, adjustment: Int = 0): HijriDate {
        val hijri = HijrahDate.from(date.plusDays(adjustment.allowed()))
        return HijriDate(
            day = hijri.get(ChronoField.DAY_OF_MONTH),
            month = hijri.get(ChronoField.MONTH_OF_YEAR),
            year = hijri.get(ChronoField.YEAR),
            monthLength = hijri.lengthOfMonth(),
        )
    }

    /** The day on which [of] gives this Hijri date. */
    fun toGregorian(year: Int, month: Int, day: Int, adjustment: Int = 0): LocalDate =
        LocalDate.ofEpochDay(HijrahDate.of(year, month, day).toEpochDay()).minusDays(adjustment.allowed())

    /** The Ramadan of [date], or the next one. */
    fun ramadanOn(date: LocalDate, adjustment: Int = 0): RamadanPeriod {
        val hijri = of(date, adjustment)
        val year = if (hijri.month <= RAMADAN) hijri.year else hijri.year + 1
        return RamadanPeriod(year, toGregorian(year, RAMADAN, 1, adjustment), monthLength(year, RAMADAN))
    }

    fun monthLength(year: Int, month: Int): Int = HijrahDate.of(year, month, 1).lengthOfMonth()

    fun eventsOf(year: Int, adjustment: Int = 0): List<IslamicDayOn> =
        IslamicDay.entries.map { IslamicDayOn(it, toGregorian(year, it.month, it.day, adjustment)) }

    /** The empty places before a month that begins on [first], in weeks that begin on [weekStart]. */
    fun daysBefore(first: DayOfWeek, weekStart: DayOfWeek): Int = Math.floorMod(first.ordinal - weekStart.ordinal, 7)

    private fun Int.allowed(): Long = coerceIn(ADJUSTMENTS).toLong()
}
