package com.jhw.noorquran.data.repository

import com.jhw.noorquran.data.local.dao.AudioDao
import com.jhw.noorquran.data.local.entities.AudioLinkEntity
import com.jhw.noorquran.data.mapper.toDomain
import com.jhw.noorquran.data.mapper.toEntity
import com.jhw.noorquran.data.mapper.toSurahLink
import com.jhw.noorquran.data.remote.ApiData
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.data.remote.NetworkClient
import com.jhw.noorquran.data.remote.NetworkUtil
import com.jhw.noorquran.data.remote.RequestType
import com.jhw.noorquran.data.remote.map
import com.jhw.noorquran.data.remote.unwrap
import com.jhw.noorquran.domain.entities.AudioLink
import com.jhw.noorquran.domain.entities.QuranScript
import com.jhw.noorquran.domain.entities.QuranTranslation
import com.jhw.noorquran.domain.entities.Reciter
import com.jhw.noorquran.domain.entities.ReciterList
import com.jhw.noorquran.domain.entities.SurahDetail
import com.jhw.noorquran.domain.repository.AudioRepository

class AudioRepositoryImp(
    private val networkClient: NetworkClient,
    private val audioDao: AudioDao,
) : AudioRepository {

    override suspend fun getReciters(refresh: Boolean): ApiResult<List<Reciter>> {
        if (!refresh) {
            val saved = audioDao.reciters()
            if (saved.isNotEmpty()) return ApiResult.Success(saved.map { it.toDomain() })
        }
        val list = fetchReciters(NetworkUtil.RECITERS)
        val reciters = list.data ?: return ApiResult.Failure(list.message ?: ApiError.UNKNOWN)
        // The list does not say who has ayah audio; the links of one ayah do.
        val firstAyah = fetchReciters(NetworkUtil.ayahAudio(1, 1))
        val withAyahs = firstAyah.data ?: return ApiResult.Failure(firstAyah.message ?: ApiError.UNKNOWN)
        val ids = withAyahs.filter { it.ayahAudioUrl != null }.map { it.id }.toSet()
        val rows = reciters.map { it.toEntity(hasAyahAudio = it.id in ids) }
        audioDao.saveReciters(rows)
        return ApiResult.Success(rows.map { it.toDomain() })
    }

    private suspend fun fetchReciters(url: String): ApiResult<List<Reciter>> =
        networkClient.makeNetworkRequest<ApiData<ReciterList>>(RequestType.Get(url)).unwrap().map { it.reciters }

    override suspend fun getAyahReciters(): ApiResult<List<Reciter>> =
        getReciters(refresh = false).map { reciters -> reciters.filter { it.hasAyahAudio } }

    override suspend fun getSurahLinks(surah: Int, refresh: Boolean): ApiResult<List<AudioLink>> = roomFirst(
        refresh = refresh,
        saved = { audioDao.surahLinks(surah).map { it.toDomain() }.ifEmpty { null } },
        fetch = { fetchReciters(NetworkUtil.surahAudio(surah)) },
        save = { reciters -> audioDao.saveLinks(reciters.mapNotNull { it.toSurahLink(surah) }) },
    )

    override suspend fun getSurahLink(surah: Int, reciterId: Int, refresh: Boolean): ApiResult<AudioLink> {
        val links = getSurahLinks(surah, refresh)
        val all = links.data ?: return ApiResult.Failure(links.message ?: ApiError.UNKNOWN)
        return all.find { it.reciterId == reciterId }?.let { ApiResult.Success(it) }
            ?: ApiResult.Failure(ApiError.NOT_FOUND)
    }

    override suspend fun getAyahLinks(surah: Int, reciterId: Int, refresh: Boolean): ApiResult<List<AudioLink>> {
        if (!refresh) {
            val saved = audioDao.ayahLinks(surah, reciterId)
            if (saved.isNotEmpty()) return ApiResult.Success(saved.map { it.toDomain() })
        }
        // The one call that has a reciter's links for a whole surah; its text is left alone here.
        val url = NetworkUtil.surah(
            surah, QuranScript.UTHMANI.key, QuranTranslation.SAHIH_INTERNATIONAL.key, reciterId,
        )
        val answer = networkClient.makeNetworkRequest<ApiData<SurahDetail>>(RequestType.Get(url)).unwrap()
        val verses = answer.data?.verses ?: return ApiResult.Failure(answer.message ?: ApiError.UNKNOWN)
        val links = verses.mapNotNull { verse ->
            // An unknown reciter falls back to another voice in the API: that link is not this reciter's.
            val link = verse.audio?.takeIf { it.reciterId == reciterId }?.ayahAudio
            link?.let { AudioLinkEntity(surah = surah, ayah = verse.ayah, reciterId = reciterId, url = it) }
        }
        if (links.isEmpty() || links.size != verses.size) return ApiResult.Failure(ApiError.NOT_FOUND)
        audioDao.saveLinks(links)
        return ApiResult.Success(links.map { it.toDomain() })
    }
}
