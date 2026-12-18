package com.jhw.noorquran.data.repository

import com.jhw.noorquran.data.local.dao.TafsirDao
import com.jhw.noorquran.data.mapper.toDomain
import com.jhw.noorquran.data.mapper.toEntity
import com.jhw.noorquran.data.remote.ApiData
import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.data.remote.NetworkClient
import com.jhw.noorquran.data.remote.NetworkUtil
import com.jhw.noorquran.data.remote.RequestType
import com.jhw.noorquran.data.remote.unwrap
import com.jhw.noorquran.domain.entities.Tafsir
import com.jhw.noorquran.domain.entities.TafsirAyah
import com.jhw.noorquran.domain.entities.TafsirEdition
import com.jhw.noorquran.domain.entities.TafsirEditions
import com.jhw.noorquran.domain.repository.TafsirRepository

class TafsirRepositoryImp(
    private val networkClient: NetworkClient,
    private val tafsirDao: TafsirDao,
) : TafsirRepository {

    override fun getEditions(): List<TafsirEdition> = TafsirEditions.ALL

    override suspend fun getTafsir(key: String, surah: Int, ayah: Int): ApiResult<Tafsir> = roomFirst(
        refresh = false,
        saved = { tafsirDao.find(surah, ayah, key)?.toDomain() },
        fetch = {
            networkClient.makeNetworkRequest<ApiData<TafsirAyah>>(
                RequestType.Get(NetworkUtil.tafsir(key, surah, ayah))
            ).unwrap()
        },
        save = { answer -> tafsirDao.save(answer.tafsir.toEntity(surah, ayah)) },
    )
}
