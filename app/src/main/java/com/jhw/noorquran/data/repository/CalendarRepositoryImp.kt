package com.jhw.noorquran.data.repository

import com.jhw.noorquran.data.remote.ApiData
import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.data.remote.NetworkClient
import com.jhw.noorquran.data.remote.NetworkUtil
import com.jhw.noorquran.data.remote.RequestType
import com.jhw.noorquran.data.remote.unwrap
import com.jhw.noorquran.domain.entities.CalendarDate
import com.jhw.noorquran.domain.entities.DesiDate
import com.jhw.noorquran.domain.entities.HijriDate
import com.jhw.noorquran.domain.entities.IslamicDayOn
import com.jhw.noorquran.domain.repository.CalendarRepository
import com.jhw.noorquran.utils.DesiCalendar
import com.jhw.noorquran.utils.HijriDates
import java.time.LocalDate

class CalendarRepositoryImp(private val networkClient: NetworkClient) : CalendarRepository {

    override fun getHijri(date: LocalDate, adjustment: Int): HijriDate = HijriDates.of(date, adjustment)

    override fun getGregorian(hijriYear: Int, month: Int, day: Int, adjustment: Int): LocalDate =
        HijriDates.toGregorian(hijriYear, month, day, adjustment)

    override fun getDesi(date: LocalDate): DesiDate = DesiCalendar.of(date)

    override fun getEvents(hijriYear: Int, adjustment: Int): List<IslamicDayOn> =
        HijriDates.eventsOf(hijriYear, adjustment)

    override suspend fun getTodayHijri(timezone: String): ApiResult<CalendarDate> =
        networkClient.makeNetworkRequest<ApiData<CalendarDate>>(
            RequestType.Get(NetworkUtil.todayHijri(timezone))
        ).unwrap()
}
