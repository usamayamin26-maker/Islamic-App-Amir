package com.jhw.noorquran.data.repository

import com.jhw.noorquran.data.local.dao.DailyContentDao
import com.jhw.noorquran.data.local.dao.DuaDao
import com.jhw.noorquran.data.local.dao.NameDao
import com.jhw.noorquran.data.local.dao.QuranDao
import com.jhw.noorquran.data.local.entities.DailyContentEntity
import com.jhw.noorquran.data.mapper.toDomain
import com.jhw.noorquran.data.mapper.trimAyahEnds
import com.jhw.noorquran.data.remote.ApiData
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.data.remote.NetworkClient
import com.jhw.noorquran.data.remote.NetworkUtil
import com.jhw.noorquran.data.remote.RequestType
import com.jhw.noorquran.data.remote.map
import com.jhw.noorquran.data.remote.unwrap
import com.jhw.noorquran.domain.entities.AyahDetail
import com.jhw.noorquran.domain.entities.AyahId
import com.jhw.noorquran.domain.entities.Dua
import com.jhw.noorquran.domain.entities.Hadith
import com.jhw.noorquran.domain.entities.NameOfAllah
import com.jhw.noorquran.domain.entities.QuranScript
import com.jhw.noorquran.domain.entities.QuranTranslation
import com.jhw.noorquran.domain.entities.RandomNameOfAllah
import com.jhw.noorquran.domain.repository.DailyContentRepository
import com.jhw.noorquran.domain.repository.HadithRepository
import com.jhw.noorquran.utils.DailyAyahs
import com.jhw.noorquran.utils.SerializingHelper
import java.time.LocalDate

class DailyContentRepositoryImp(
    private val networkClient: NetworkClient,
    private val dailyContentDao: DailyContentDao,
    private val quranDao: QuranDao,
    private val duaDao: DuaDao,
    private val nameDao: NameDao,
    private val hadithRepository: HadithRepository,
) : DailyContentRepository {

    /** [DailyAyahs] decides. A saved surah needs no call; the API's answer has all twelve translations. */
    override suspend fun getAyah(date: LocalDate, translation: QuranTranslation): ApiResult<AyahDetail> {
        val id = DailyAyahs.of(date)
        savedAyah(id, translation)?.let { return ApiResult.Success(it) }
        return daily(date, "DAILY_AYAH") {
            networkClient.makeNetworkRequest<ApiData<AyahDetail>>(RequestType.Get(NetworkUtil.ayah(id.surah, id.ayah)))
                .unwrap().map { it.copy(verse = it.verse.copy(arabic = it.verse.arabic.trimAyahEnds())) }
        }
    }

    private suspend fun savedAyah(id: AyahId, translation: QuranTranslation): AyahDetail? {
        val surah = quranDao.surah(id.surah) ?: return null
        val text = quranDao.translation(id.surah, id.ayah, translation.key) ?: return null
        val ayah = quranDao.ayahs(id.surah, QuranScript.UTHMANI.key).find { it.ayah == id.ayah } ?: return null
        return AyahDetail(surah.toDomain(), ayah.toDomain(mapOf(translation.key to text.text)))
    }

    /** Duas and names that are already on the phone need no call. */
    override suspend fun getDua(date: LocalDate): ApiResult<Dua> = daily(date, "DUA") {
        duaDao.duas().ofDay(date)?.let { ApiResult.Success(it.toDomain()) }
            ?: networkClient.makeNetworkRequest<ApiData<Dua>>(RequestType.Get(NetworkUtil.RANDOM_DUA)).unwrap()
    }

    /** From Nawawi's forty (42), in their order: read page by page once, from Room ever after. */
    override suspend fun getHadith(date: LocalDate): ApiResult<Hadith> = daily(date, "NAWAWI") {
        // The collection's total is what tells Room that a saved page is whole.
        val collections = hadithRepository.getCollections()
        if (collections.data == null) return@daily ApiResult.Failure(collections.message ?: ApiError.UNKNOWN)
        val hadiths = mutableListOf<Hadith>()
        var page = 1
        do {
            val answer = hadithRepository.getPage(NAWAWI, page)
            val content = answer.data ?: return@daily ApiResult.Failure(answer.message ?: ApiError.UNKNOWN)
            hadiths += content.hadiths
        } while (page++ < content.totalPages)
        hadiths.ofDay(date)?.let { ApiResult.Success(it) } ?: ApiResult.Failure(ApiError.UNKNOWN)
    }

    override suspend fun getName(date: LocalDate): ApiResult<NameOfAllah> = daily(date, "NAME") {
        nameDao.names().ofDay(date)?.let { ApiResult.Success(it.toDomain()) }
            ?: networkClient.makeNetworkRequest<ApiData<RandomNameOfAllah>>(
                RequestType.Get(NetworkUtil.RANDOM_NAME)
            ).unwrap().map { it.name }
    }

    private fun <T> List<T>.ofDay(date: LocalDate): T? =
        if (isEmpty()) null else this[Math.floorMod(date.toEpochDay(), size)]

    /**
     * [choose] runs only while the date has no row; whoever is first decides for everybody. Without an
     * answer the last saved choice is shown, and the date stays open until there is one.
     */
    private suspend inline fun <reified T> daily(
        date: LocalDate,
        type: String,
        choose: () -> ApiResult<T>,
    ): ApiResult<T> {
        saved<T>(date, type)?.let { return ApiResult.Success(it) }
        val choice = choose()
        val json = choice.data?.let { SerializingHelper.toJson(it) } 
            ?: return dailyContentDao.newest(type)?.let { SerializingHelper.fromJson<T>(it.json) }
                ?.let { ApiResult.Success(it) } ?: choice
        dailyContentDao.saveFirst(DailyContentEntity(date.toString(), type, json))
        return saved<T>(date, type)?.let { ApiResult.Success(it) } ?: choice
    }

    private suspend inline fun <reified T> saved(date: LocalDate, type: String): T? =
        dailyContentDao.find(type, date.toString())?.let { SerializingHelper.fromJson<T>(it.json) }

    private companion object {
        const val NAWAWI = "nawawi"
    }
}
