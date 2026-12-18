package com.jhw.noorquran.data.repository

import com.jhw.noorquran.data.local.dao.NameDao
import com.jhw.noorquran.data.mapper.toDomain
import com.jhw.noorquran.data.mapper.toEntity
import com.jhw.noorquran.data.remote.ApiData
import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.data.remote.NetworkClient
import com.jhw.noorquran.data.remote.NetworkUtil
import com.jhw.noorquran.data.remote.RequestType
import com.jhw.noorquran.data.remote.map
import com.jhw.noorquran.data.remote.unwrap
import com.jhw.noorquran.domain.entities.NameOfAllah
import com.jhw.noorquran.domain.entities.NameOfAllahList
import com.jhw.noorquran.domain.repository.NamesRepository

class NamesRepositoryImp(
    private val networkClient: NetworkClient,
    private val nameDao: NameDao,
) : NamesRepository {

    override suspend fun getNames(refresh: Boolean): ApiResult<List<NameOfAllah>> = roomFirst(
        refresh = refresh,
        saved = { nameDao.names().map { it.toDomain() }.ifEmpty { null } },
        fetch = { networkClient.makeNetworkRequest<ApiData<NameOfAllahList>>(RequestType.Get(NetworkUtil.NAMES)).unwrap() },
        save = { answer -> nameDao.save(answer.names.map { it.toEntity() }) },
    )
}
