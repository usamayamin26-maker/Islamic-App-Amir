package com.jhw.noorquran.domain.repository

import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.domain.entities.CalendarDate
import com.jhw.noorquran.domain.entities.DesiDate
import com.jhw.noorquran.domain.entities.HijriDate
import com.jhw.noorquran.domain.entities.IslamicDayOn
import java.time.LocalDate

/** The three calendars are computed on the phone. The API only confirms today's date. */
interface CalendarRepository {
    fun getHijri(date: LocalDate, adjustment: Int = 0): HijriDate
    fun getGregorian(hijriYear: Int, month: Int, day: Int, adjustment: Int = 0): LocalDate
    fun getDesi(date: LocalDate): DesiDate
    fun getEvents(hijriYear: Int, adjustment: Int = 0): List<IslamicDayOn>

    /** Umm al-Qura's date as the API has it now in [timezone], without an adjustment. */
    suspend fun getTodayHijri(timezone: String): ApiResult<CalendarDate>
}
