package com.jhw.noorquran.data.repository

import com.jhw.noorquran.data.local.dao.PrayerDao
import com.jhw.noorquran.data.mapper.toDomain
import com.jhw.noorquran.data.mapper.toEntity
import com.jhw.noorquran.data.remote.ApiData
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.data.remote.NetworkClient
import com.jhw.noorquran.data.remote.NetworkUtil
import com.jhw.noorquran.data.remote.RequestType
import com.jhw.noorquran.data.remote.map
import com.jhw.noorquran.data.remote.unwrap
import com.jhw.noorquran.domain.entities.PrayerDay
import com.jhw.noorquran.domain.entities.PrayerDays
import com.jhw.noorquran.domain.entities.PrayerMethod
import com.jhw.noorquran.domain.entities.PrayerMethods
import com.jhw.noorquran.domain.entities.PrayerMonth
import com.jhw.noorquran.domain.entities.PrayerQuery
import com.jhw.noorquran.domain.repository.PrayerRepository
import com.jhw.noorquran.utils.HijriDates
import java.time.LocalDate
import java.time.YearMonth

class PrayerRepositoryImp(
    private val networkClient: NetworkClient,
    private val prayerDao: PrayerDao,
) : PrayerRepository {

    override suspend fun getDays(query: PrayerQuery, from: LocalDate, count: Int): ApiResult<PrayerDays> {
        val to = from.plusDays(count - 1L)
        val days = mutableListOf<PrayerDay>()
        var month = YearMonth.from(from)
        while (month <= YearMonth.from(to)) {
            val answer = getMonth(query, month, refresh = false)
            val rows = answer.data
            if (rows == null) {
                val error = answer.message ?: ApiError.UNKNOWN
                return if (days.isEmpty()) ApiResult.Failure(error) else ApiResult.Success(PrayerDays(days, count, error))
            }
            days += rows.filter { it.date >= from.toString() && it.date <= to.toString() }
            month = month.plusMonths(1)
        }
        return ApiResult.Success(PrayerDays(days, count))
    }

    override suspend fun getSavedDays(query: PrayerQuery, from: LocalDate, count: Int): List<PrayerDay> {
        val days = savedDays(query, from, from.plusDays(count - 1L)).associateBy { it.date }
        return (0L until count).map { days[from.plusDays(it).toString()] }.takeWhile { it != null }.filterNotNull()
    }

    override suspend fun getMonth(query: PrayerQuery, month: YearMonth, refresh: Boolean): ApiResult<List<PrayerDay>> =
        roomFirst(
            refresh = refresh,
            saved = { savedMonth(query, month) },
            fetch = {
                networkClient.makeNetworkRequest<ApiData<PrayerMonth>>(
                    RequestType.Get(NetworkUtil.prayerMonth(query, month.monthValue, month.year))
                ).unwrap()
            },
            save = { answer -> prayerDao.save(answer.days.map { it.toEntity(query) }) },
        )

    /** Null until every day of the month is there. */
    private suspend fun savedMonth(query: PrayerQuery, month: YearMonth): List<PrayerDay>? =
        savedDays(query, month.atDay(1), month.atEndOfMonth()).takeIf { it.size == month.lengthOfMonth() }

    private suspend fun savedDays(query: PrayerQuery, from: LocalDate, to: LocalDate): List<PrayerDay> = prayerDao.days(
        latitudeE2 = query.latitudeE2,
        longitudeE2 = query.longitudeE2,
        timezone = query.timezone,
        method = query.method,
        madhab = query.madhab,
        highLatitudeRule = query.highLatitudeRule,
        from = from.toString(),
        to = to.toString(),
    ).map { it.toDomain() }

    override suspend fun getRamadan(query: PrayerQuery, hijriYear: Int, adjustment: Int): ApiResult<PrayerDays> =
        getDays(
            query = query,
            from = HijriDates.toGregorian(hijriYear, HijriDates.RAMADAN, 1, adjustment),
            count = HijriDates.monthLength(hijriYear, HijriDates.RAMADAN),
        )

    override fun getMethods(): List<PrayerMethod> = PrayerMethods.OFFERED
}
