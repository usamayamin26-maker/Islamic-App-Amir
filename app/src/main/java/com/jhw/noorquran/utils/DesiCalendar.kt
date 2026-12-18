package com.jhw.noorquran.utils

import com.jhw.noorquran.domain.entities.DesiDate
import com.jhw.noorquran.domain.entities.DesiMonth
import java.time.LocalDate
import java.time.MonthDay
import java.time.temporal.ChronoUnit

/** The Punjabi solar calendar with fixed start dates (docs/api.md). The year begins with Chet. */
object DesiCalendar {
    /** In the order of the Gregorian year. */
    private val STARTS = listOf(
        MonthDay.of(1, 13) to DesiMonth.MAGH,
        MonthDay.of(2, 12) to DesiMonth.PHAGUN,
        MonthDay.of(3, 14) to DesiMonth.CHET,
        MonthDay.of(4, 14) to DesiMonth.VAISAKH,
        MonthDay.of(5, 15) to DesiMonth.JETH,
        MonthDay.of(6, 15) to DesiMonth.HARH,
        MonthDay.of(7, 16) to DesiMonth.SAWAN,
        MonthDay.of(8, 16) to DesiMonth.BHADON,
        MonthDay.of(9, 15) to DesiMonth.ASSU,
        MonthDay.of(10, 15) to DesiMonth.KATAK,
        MonthDay.of(11, 14) to DesiMonth.MAGHAR,
        MonthDay.of(12, 14) to DesiMonth.POH,
    )
    private val NEW_YEAR = MonthDay.of(3, 14)

    fun of(date: LocalDate): DesiDate {
        val today = MonthDay.from(date)
        // 1 to 12 January still belong to Poh, which began in December.
        val current = STARTS.lastOrNull { it.first <= today }
        val (startDay, month) = current ?: STARTS.last()
        val start = startDay.atYear(if (current == null) date.year - 1 else date.year)
        return DesiDate(
            day = ChronoUnit.DAYS.between(start, date).toInt() + 1,
            month = month,
            year = date.year + if (today >= NEW_YEAR) 57 else 56,
        )
    }
}
