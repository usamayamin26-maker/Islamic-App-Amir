package com.jhw.noorquran.data.repository

import com.jhw.noorquran.data.local.dao.DuaDao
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
import com.jhw.noorquran.domain.entities.Dua
import com.jhw.noorquran.domain.entities.DuaCategory
import com.jhw.noorquran.domain.entities.DuaList
import com.jhw.noorquran.domain.repository.DuaRepository

class DuaRepositoryImp(
    private val networkClient: NetworkClient,
    private val duaDao: DuaDao,
) : DuaRepository {

    override suspend fun getCategories(refresh: Boolean): ApiResult<List<DuaCategory>> = roomFirst(
        refresh = refresh,
        saved = { duaDao.categories().map { it.toDomain() }.ifEmpty { null } },
        fetch = { networkClient.makeNetworkRequest<ApiData<DuaList>>(RequestType.Get(NetworkUtil.DUAS)).unwrap() },
        save = { answer ->
            duaDao.saveAll(
                categories = answer.categories.mapIndexed { index, category -> category.toEntity(index) },
                duas = answer.duas.map { it.toEntity() },
            )
        },
    )

    override suspend fun getDuas(category: String): ApiResult<List<Dua>> = afterLoading {
        duaDao.duasIn(category).map { it.toDomain() }.ifEmpty { null }
    }

    override suspend fun getDua(id: Int): ApiResult<Dua> = afterLoading { duaDao.dua(id)?.toDomain() }

    override suspend fun getAllDuas(): ApiResult<List<Dua>> = afterLoading { duaDao.duas().map { it.toDomain() } }

    private suspend fun <T> afterLoading(read: suspend () -> T?): ApiResult<T> {
        val loaded = getCategories(refresh = false)
        if (loaded is ApiResult.Failure) return ApiResult.Failure(loaded.message ?: ApiError.UNKNOWN)
        return read()?.let { ApiResult.Success(it) } ?: ApiResult.Failure(ApiError.NOT_FOUND)
    }
}
