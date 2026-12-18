package com.jhw.noorquran.data.repository

import com.jhw.noorquran.data.local.dao.QuranDao
import com.jhw.noorquran.data.local.dao.RecentSearchDao
import com.jhw.noorquran.data.local.entities.RecentSearchEntity
import com.jhw.noorquran.data.mapper.trimAyahEnds
import com.jhw.noorquran.data.mapper.withLineBreaks
import com.jhw.noorquran.data.remote.ApiData
import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.data.remote.NetworkClient
import com.jhw.noorquran.data.remote.NetworkUtil
import com.jhw.noorquran.data.remote.RequestType
import com.jhw.noorquran.data.remote.map
import com.jhw.noorquran.data.remote.unwrap
import com.jhw.noorquran.domain.entities.Hadith
import com.jhw.noorquran.domain.entities.HadithSearchResults
import com.jhw.noorquran.domain.entities.QuranSearchResult
import com.jhw.noorquran.domain.entities.QuranSearchResults
import com.jhw.noorquran.domain.entities.QuranScript
import com.jhw.noorquran.domain.entities.QuranTranslation
import com.jhw.noorquran.domain.repository.SearchRepository
import com.jhw.noorquran.utils.SearchText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map as flowMap

class SearchRepositoryImp(
    private val networkClient: NetworkClient,
    private val recentSearchDao: RecentSearchDao,
    private val quranDao: QuranDao,
) : SearchRepository {

    override suspend fun searchQuran(
        query: String,
        translation: QuranTranslation,
        limit: Int,
    ): ApiResult<List<QuranSearchResult>> {
        val text = query.trim()
        if (text.isEmpty()) return ApiResult.Success(emptyList())
        val answer = networkClient.makeNetworkRequest<ApiData<QuranSearchResults>>(
            RequestType.Get(NetworkUtil.searchQuran(text, translation.key, limit))
        ).unwrap().map { answer -> answer.results.map { it.copy(arabic = it.arabic.trimAyahEnds()) } }
        if (!answer.data.isNullOrEmpty() || !SearchText.isArabic(text)) return answer
        // The API finds Arabic only with the Quran's own vowel marks, which nobody types.
        val saved = searchSavedArabic(text, translation, limit)
        return if (saved.isEmpty()) answer else ApiResult.Success(saved)
    }

    private suspend fun searchSavedArabic(
        text: String,
        translation: QuranTranslation,
        limit: Int,
    ): List<QuranSearchResult> = withContext(Dispatchers.Default) {
        val names = quranDao.surahs().associate { it.number to it.nameEnglish }
        val needle = SearchText.fold(text).text
        quranDao.allAyahs(QuranScript.UTHMANI.key).asSequence()
            .onEach { ensureActive() }
            .filter { needle in SearchText.fold(it.text).text }
            .take(limit).toList()
            .map { row ->
                QuranSearchResult(
                    verseKey = "${row.surah}:${row.ayah}",
                    surah = row.surah,
                    surahName = names[row.surah].orEmpty(),
                    ayah = row.ayah,
                    arabic = row.text,
                    transliteration = row.transliteration,
                    translation = quranDao.translation(row.surah, row.ayah, translation.key)?.text,
                    matchedIn = QuranSearchResult.IN_ARABIC,
                )
            }
    }

    override suspend fun searchHadith(query: String, collection: String?, limit: Int): ApiResult<List<Hadith>> {
        val text = query.trim()
        if (text.isEmpty()) return ApiResult.Success(emptyList())
        return networkClient.makeNetworkRequest<ApiData<HadithSearchResults>>(
            RequestType.Get(NetworkUtil.searchHadith(text, collection, limit))
        ).unwrap().map { answer -> answer.hadiths.map { it.withLineBreaks() } }
    }

    override fun observeRecent(): Flow<List<String>> =
        recentSearchDao.observeAll().flowMap { rows -> rows.map { it.query } }

    override suspend fun addRecent(query: String) {
        val text = query.trim()
        if (text.isNotEmpty()) recentSearchDao.add(RecentSearchEntity(text, System.currentTimeMillis()), KEEP)
    }

    override suspend fun deleteRecent(query: String) = recentSearchDao.delete(query)

    override suspend fun clearRecent() = recentSearchDao.clear()

    private companion object {
        const val KEEP = 20
    }
}
