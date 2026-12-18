package com.jhw.noorquran.domain.repository

import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.domain.entities.PrayerDay
import com.jhw.noorquran.domain.entities.PrayerDays
import com.jhw.noorquran.domain.entities.PrayerMethod
import com.jhw.noorquran.domain.entities.PrayerQuery
import java.time.LocalDate
import java.time.YearMonth

interface PrayerRepository {
    /**
     * [count] days from [from] on, across months and years, without a gap. When a later month could not be
     * loaded there are fewer, which [PrayerDays] says; it is a failure only when the first day is missing.
     */
    suspend fun getDays(query: PrayerQuery, from: LocalDate, count: Int): ApiResult<PrayerDays>

    /** What is on the phone of these days, from the first one up to the first gap. Never asks the network. */
    suspend fun getSavedDays(query: PrayerQuery, from: LocalDate, count: Int): List<PrayerDay>

    suspend fun getMonth(query: PrayerQuery, month: YearMonth, refresh: Boolean = false): ApiResult<List<PrayerDay>>

    /**
     * Ramadan's days, from the same rows as every other day: suhoor ends at Fajr, iftar is Maghrib.
     * [adjustment] moves its start as it moves the whole Hijri calendar.
     */
    suspend fun getRamadan(query: PrayerQuery, hijriYear: Int, adjustment: Int = 0): ApiResult<PrayerDays>

    fun getMethods(): List<PrayerMethod>
}
