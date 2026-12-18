package com.jhw.noorquran.data.repository

import com.jhw.noorquran.data.local.dao.QuranDao
import com.jhw.noorquran.data.local.entities.LastReadEntity
import com.jhw.noorquran.data.mapper.toAyahWords
import com.jhw.noorquran.data.mapper.toDomain
import com.jhw.noorquran.data.mapper.toEntities
import com.jhw.noorquran.data.mapper.toEntity
import com.jhw.noorquran.data.mapper.toTranslationEntity
import com.jhw.noorquran.data.remote.ApiData
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.data.remote.NetworkClient
import com.jhw.noorquran.data.remote.NetworkUtil
import com.jhw.noorquran.data.remote.RequestType
import com.jhw.noorquran.data.remote.map
import com.jhw.noorquran.data.remote.unwrap
import com.jhw.noorquran.domain.entities.Ayah
import com.jhw.noorquran.domain.entities.AyahWords
import com.jhw.noorquran.domain.entities.JuzPart
import com.jhw.noorquran.domain.entities.LastRead
import com.jhw.noorquran.domain.entities.QuranScript
import com.jhw.noorquran.domain.entities.QuranTranslation
import com.jhw.noorquran.domain.entities.Surah
import com.jhw.noorquran.domain.entities.SurahDetail
import com.jhw.noorquran.domain.entities.SurahList
import com.jhw.noorquran.domain.entities.SurahWords
import com.jhw.noorquran.domain.repository.QuranRepository
import com.jhw.noorquran.utils.JuzMap
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map as flowMap
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

class QuranRepositoryImp(
    private val networkClient: NetworkClient,
    private val quranDao: QuranDao,
) : QuranRepository {

    override suspend fun getSurahs(refresh: Boolean): ApiResult<List<Surah>> = roomFirst(
        refresh = refresh,
        saved = { quranDao.surahs().map { it.toDomain() }.ifEmpty { null } },
        fetch = { networkClient.makeNetworkRequest<ApiData<SurahList>>(RequestType.Get(NetworkUtil.SURAHS)).unwrap() },
        save = { answer -> quranDao.saveSurahs(answer.surahs.map { it.toEntity() }) },
    )

    override suspend fun getAyahs(
        surah: Int,
        script: QuranScript,
        translations: List<QuranTranslation>,
        refresh: Boolean,
    ): ApiResult<List<Ayah>> {
        val keys = translations.map { it.key }.distinct()
        val hasText = !refresh && quranDao.ayahs(surah, script.key).isNotEmpty()
        val savedKeys = if (refresh) emptySet() else quranDao.translations(surah, keys).map { it.translation }.toSet()
        var missing = keys - savedKeys
        // The text alone still needs a translation in the call, or the API sends all twelve.
        if (missing.isEmpty() && !hasText) missing = listOf(keys.firstOrNull() ?: TEXT_ONLY_TRANSLATION.key)
        for (key in missing) {
            val answer = fetchSurah(surah, script, key)
            if (answer is ApiResult.Failure) return ApiResult.Failure(answer.message ?: ApiError.UNKNOWN)
        }
        val ayahs = getSavedAyahs(surah, script, translations)
        return if (ayahs.isEmpty()) ApiResult.Failure(ApiError.UNKNOWN) else ApiResult.Success(ayahs)
    }

    override suspend fun getSavedAyahs(
        surah: Int,
        script: QuranScript,
        translations: List<QuranTranslation>,
    ): List<Ayah> {
        val byAyah = quranDao.translations(surah, translations.map { it.key }.distinct()).groupBy { it.ayah }
        return quranDao.ayahs(surah, script.key).map { row ->
            row.toDomain(byAyah[row.ayah].orEmpty().associate { it.translation to it.text })
        }
    }

    override suspend fun getBismillah(script: QuranScript): ApiResult<String> =
        getAyahs(1, script, emptyList(), refresh = false).map { it.first().arabic }

    override fun observeSavedSurahs(script: QuranScript, translations: List<QuranTranslation>): Flow<List<Int>> {
        val keys = translations.map { it.key }.distinct()
        return quranDao.observeSavedSurahs(script.key, keys, keys.size).distinctUntilChanged()
    }

    override suspend fun saveWholeQuran(script: QuranScript, translations: List<QuranTranslation>): ApiResult<Unit> {
        val surahs = getSurahs(refresh = false)
        val numbers = surahs.data?.map { it.number } ?: return ApiResult.Failure(surahs.message ?: ApiError.UNKNOWN)
        val missing = numbers - observeSavedSurahs(script, translations).first().toSet()
        return inParallel(missing, WHOLE_QURAN_CALLS) { getAyahs(it, script, translations, refresh = false) }.map { }
    }

    /** All of [surahs], [calls] at a time. The first failure stops the rest; what came stays saved. */
    private suspend fun <T> inParallel(
        surahs: List<Int>,
        calls: Int,
        load: suspend (Int) -> ApiResult<T>,
    ): ApiResult<List<T>> = coroutineScope {
        val gate = Semaphore(calls)
        val failure = AtomicReference<String>()
        val answers = surahs.map { surah ->
            async {
                gate.withPermit {
                    if (failure.get() != null) return@withPermit null
                    val answer = load(surah)
                    if (answer.data == null) failure.set(answer.message ?: ApiError.UNKNOWN)
                    answer.data
                }
            }
        }.awaitAll()
        failure.get()?.let { ApiResult.Failure(it) } ?: ApiResult.Success(answers.filterNotNull())
    }

    /** Saves a surah only when it is whole: every ayah in order, every one with the asked translation. */
    private suspend fun fetchSurah(surah: Int, script: QuranScript, translation: String): ApiResult<Unit> {
        val answer = networkClient.makeNetworkRequest<ApiData<SurahDetail>>(
            RequestType.Get(NetworkUtil.surah(surah, script.key, translation))
        ).unwrap()
        val detail = answer.data ?: return ApiResult.Failure(answer.message ?: ApiError.UNKNOWN)
        val texts = detail.verses.mapNotNull { it.toTranslationEntity(translation) }
        val isWhole = detail.verses.map { it.verseKey } == (1..detail.totalVerses).map { "$surah:$it" } &&
            texts.size == detail.verses.size && detail.verses.isNotEmpty()
        if (!isWhole) return ApiResult.Failure(ApiError.UNKNOWN)
        quranDao.saveSurahText(detail.verses.map { it.toEntity(script.key) }, texts)
        return ApiResult.Success(Unit)
    }

    override suspend fun getJuzParts(juz: Int): ApiResult<List<JuzPart>> =
        getSurahs(refresh = false).map { JuzMap.parts(juz, it) }

    override suspend fun getJuz(
        juz: Int,
        script: QuranScript,
        translations: List<QuranTranslation>,
    ): ApiResult<List<Ayah>> {
        val answer = getJuzParts(juz)
        val parts = answer.data ?: return ApiResult.Failure(answer.message ?: ApiError.UNKNOWN)
        // Juz 30 is 37 short surahs: one after the other they would take half a minute the first time.
        return inParallel(parts.map { it.surah }, JUZ_CALLS) { getAyahs(it, script, translations, refresh = false) }
            .map { surahs ->
                parts.zip(surahs).flatMap { (part, ayahs) -> ayahs.filter { it.ayah in part.fromAyah..part.toAyah } }
            }
    }

    override suspend fun getWords(surah: Int): ApiResult<List<AyahWords>> = roomFirst(
        refresh = false,
        saved = { quranDao.words(surah).toAyahWords().ifEmpty { null } },
        fetch = { networkClient.makeNetworkRequest<ApiData<SurahWords>>(RequestType.Get(NetworkUtil.words(surah))).unwrap() },
        save = { answer -> quranDao.saveWords(answer.verses.flatMap { it.toEntities() }) },
    )

    /** One ayah's words are shown but not saved: rows of a surah mean the whole surah is there. */
    override suspend fun getWords(surah: Int, ayah: Int): ApiResult<AyahWords> {
        quranDao.words(surah, ayah).toAyahWords().firstOrNull()?.let { return ApiResult.Success(it) }
        return networkClient.makeNetworkRequest<ApiData<AyahWords>>(
            RequestType.Get(NetworkUtil.words(surah, ayah))
        ).unwrap()
    }

    override fun observeLastRead(): Flow<LastRead?> = quranDao.observeLastRead().flowMap { it?.toDomain() }

    override suspend fun getLastReadIn(surah: Int): LastRead? = quranDao.lastReadIn(surah)?.toDomain()

    override suspend fun saveLastRead(surah: Int, ayah: Int) =
        quranDao.saveLastRead(LastReadEntity(surah, ayah, System.currentTimeMillis()))

    private companion object {
        val TEXT_ONLY_TRANSLATION = QuranTranslation.SAHIH_INTERNATIONAL
        const val WHOLE_QURAN_CALLS = 2
        const val JUZ_CALLS = 4
    }
}
