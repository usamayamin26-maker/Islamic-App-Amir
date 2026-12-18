package com.jhw.noorquran.domain.repository

import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.domain.entities.Hadith
import com.jhw.noorquran.domain.entities.HadithCollection
import com.jhw.noorquran.domain.entities.HadithPage

interface HadithRepository {
    suspend fun getCollections(refresh: Boolean = false): ApiResult<List<HadithCollection>>

    /** Pages count from 1. A page after the last one is empty, not a failure. */
    suspend fun getPage(collection: String, page: Int, refresh: Boolean = false): ApiResult<HadithPage>

    /** [number] as the API writes it: "7", "402.2". NOT_FOUND for a number the collection does not have. */
    suspend fun getHadith(collection: String, number: String): ApiResult<Hadith>

    /** The hadith at [position] (from 0) of its collection, through its page. */
    suspend fun getAt(collection: String, position: Int): ApiResult<Hadith>

    /** Where [number] stands in its collection, from 0. NOT_FOUND for a gap in the numbers. */
    suspend fun locate(collection: String, number: String): ApiResult<Int>
}
