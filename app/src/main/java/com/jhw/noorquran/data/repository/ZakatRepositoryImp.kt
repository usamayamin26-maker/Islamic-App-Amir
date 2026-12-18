package com.jhw.noorquran.data.repository

import com.jhw.noorquran.data.local.dao.DailyContentDao
import com.jhw.noorquran.data.local.entities.DailyContentEntity
import com.jhw.noorquran.data.remote.ApiData
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.data.remote.NetworkClient
import com.jhw.noorquran.data.remote.NetworkUtil
import com.jhw.noorquran.data.remote.RequestType
import com.jhw.noorquran.data.remote.unwrap
import com.jhw.noorquran.domain.entities.Nisab
import com.jhw.noorquran.domain.repository.ZakatRepository
import com.jhw.noorquran.utils.SerializingHelper
import java.time.LocalDate

class ZakatRepositoryImp(
    private val networkClient: NetworkClient,
    private val dailyContentDao: DailyContentDao,
) : ZakatRepository {

    override suspend fun getNisab(currency: String, date: LocalDate, refresh: Boolean): ApiResult<Nisab> {
        val type = "NISAB_$currency"
        if (!refresh) {
            dailyContentDao.find(type, date.toString())?.toNisab()?.let { return ApiResult.Success(it) }
        }
        val answer = networkClient.makeNetworkRequest<ApiData<Nisab>>(
            RequestType.Get(NetworkUtil.nisab(currency))
        ).unwrap()
        // A currency it has no price in comes back in USD, with a warning: that is no price of ours.
        val nisab = answer.data?.takeIf { it.currency.equals(currency, ignoreCase = true) }
        if (answer.data != null && nisab == null) return ApiResult.Failure(ApiError.NOT_FOUND)
        if (nisab == null) {
            return dailyContentDao.newest(type)?.toNisab()?.let { ApiResult.Success(it) } ?: answer
        }
        SerializingHelper.toJson(nisab)?.let {
            dailyContentDao.replace(DailyContentEntity(date.toString(), type, it))
        }
        return ApiResult.Success(nisab)
    }

    private fun DailyContentEntity.toNisab(): Nisab? = SerializingHelper.fromJson<Nisab>(json)
}
