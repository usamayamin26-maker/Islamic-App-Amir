package com.jhw.noorquran.domain.repository

import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.domain.entities.AudioLink
import com.jhw.noorquran.domain.entities.Reciter

/** Reciters and links. Every link is the API's own: none is ever built from a reciter's name. */
interface AudioRepository {
    suspend fun getReciters(refresh: Boolean = false): ApiResult<List<Reciter>>

    /** For the reader: the reciters with ayah by ayah audio. */
    suspend fun getAyahReciters(): ApiResult<List<Reciter>>

    /** The whole surah by every reciter. */
    suspend fun getSurahLinks(surah: Int, refresh: Boolean = false): ApiResult<List<AudioLink>>

    /** NOT_FOUND when this reciter has none; another reciter's link is never given instead. */
    suspend fun getSurahLink(surah: Int, reciterId: Int, refresh: Boolean = false): ApiResult<AudioLink>

    /** One link per ayah, in order. NOT_FOUND for a reciter without ayah audio. */
    suspend fun getAyahLinks(surah: Int, reciterId: Int, refresh: Boolean = false): ApiResult<List<AudioLink>>
}
