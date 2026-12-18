package com.jhw.noorquran.data.repository

import com.jhw.noorquran.data.local.dao.HadithDao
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
import com.jhw.noorquran.domain.entities.Hadith
import com.jhw.noorquran.domain.entities.HadithCollection
import com.jhw.noorquran.domain.entities.HadithCollectionList
import com.jhw.noorquran.domain.entities.HadithPage
import com.jhw.noorquran.domain.repository.HadithRepository
import com.jhw.noorquran.utils.HadithPaging

class HadithRepositoryImp(
    private val networkClient: NetworkClient,
    private val hadithDao: HadithDao,
) : HadithRepository {

    override suspend fun getCollections(refresh: Boolean): ApiResult<List<HadithCollection>> = roomFirst(
        refresh = refresh,
        saved = { hadithDao.collections().map { it.toDomain() }.ifEmpty { null } },
        fetch = {
            networkClient.makeNetworkRequest<ApiData<HadithCollectionList>>(
                RequestType.Get(NetworkUtil.HADITH_COLLECTIONS)
            ).unwrap()
        },
        save = { answer ->
            hadithDao.saveCollections(answer.collections.mapIndexed { index, item -> item.toEntity(index) })
        },
    )

    override suspend fun getPage(collection: String, page: Int, refresh: Boolean): ApiResult<HadithPage> {
        val from = HadithPaging.firstPosition(page)
        // The total says how many rows make a page complete: the last one is shorter.
        val total = totalOf(collection)
        if (!refresh && total != null) {
            val rows = hadithDao.page(collection, from, from + PAGE_SIZE)
            if (rows.size >= (total - from).coerceIn(0, PAGE_SIZE)) {
                val pages = HadithPaging.pages(total)
                return ApiResult.Success(
                    HadithPage(collection, page, PAGE_SIZE, total, pages, rows.map { it.toDomain() })
                )
            }
        }
        val answer = networkClient.makeNetworkRequest<ApiData<HadithPage>>(
            RequestType.Get(NetworkUtil.hadithPage(collection, page, PAGE_SIZE))
        ).unwrap()
        val fetched = answer.data ?: return ApiResult.Failure(answer.message ?: ApiError.UNKNOWN)
        val rows = fetched.hadiths.mapIndexed { index, hadith -> hadith.toEntity(position = from + index) }
        hadithDao.savePage(rows)
        return ApiResult.Success(fetched.copy(hadiths = rows.map { it.toDomain() }))
    }

    override suspend fun getHadith(collection: String, number: String): ApiResult<Hadith> = roomFirst(
        refresh = false,
        saved = { hadithDao.hadith(collection, number)?.toDomain() },
        fetch = {
            networkClient.makeNetworkRequest<ApiData<Hadith>>(
                RequestType.Get(NetworkUtil.hadith(collection, number))
            ).unwrap()
        },
        save = { answer -> hadithDao.saveOne(answer.toEntity(position = null)) },
    )

    override suspend fun getAt(collection: String, position: Int): ApiResult<Hadith> {
        hadithDao.at(collection, position)?.let { return ApiResult.Success(it.toDomain()) }
        val page = getPage(collection, HadithPaging.pageOf(position))
        val rows = page.data?.hadiths ?: return ApiResult.Failure(page.message ?: ApiError.UNKNOWN)
        return rows.getOrNull(position - HadithPaging.firstPosition(HadithPaging.pageOf(position)))
            ?.let { ApiResult.Success(it) } ?: ApiResult.Failure(ApiError.NOT_FOUND)
    }

    override suspend fun locate(collection: String, number: String): ApiResult<Int> {
        hadithDao.hadith(collection, number)?.position?.let { return ApiResult.Success(it) }
        val total = totalOf(collection) ?: run {
            val loaded = getCollections()
            loaded.data?.find { it.key == collection }?.total
                ?: return ApiResult.Failure(loaded.message ?: ApiError.NOT_FOUND)
        }
        return HadithPaging.findPosition(number, total) { page ->
            getPage(collection, page).map { answer -> answer.hadiths.map { it.number } }
        }
    }

    private suspend fun totalOf(collection: String): Int? = hadithDao.collection(collection)?.total

    private companion object {
        const val PAGE_SIZE = HadithPaging.PAGE_SIZE
    }
}
