package com.jhw.noorquran.domain.repository

import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.domain.entities.Hadith
import com.jhw.noorquran.domain.entities.QuranSearchResult
import com.jhw.noorquran.domain.entities.QuranTranslation
import kotlinx.coroutines.flow.Flow

/** Searches go to the API as typed and are never logged; only [addRecent] keeps one, on the phone. */
interface SearchRepository {
    /** At most 50 results: the API's own limit. A blank query is an empty answer without a call. */
    suspend fun searchQuran(query: String, translation: QuranTranslation, limit: Int = 50): ApiResult<List<QuranSearchResult>>

    /** In one collection, or in all of them when [collection] is null. */
    suspend fun searchHadith(query: String, collection: String? = null, limit: Int = 50): ApiResult<List<Hadith>>

    fun observeRecent(): Flow<List<String>>
    suspend fun addRecent(query: String)
    suspend fun deleteRecent(query: String)
    suspend fun clearRecent()
}
