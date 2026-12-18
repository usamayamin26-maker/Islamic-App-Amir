package com.jhw.noorquran.domain.repository

import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.domain.entities.Dua
import com.jhw.noorquran.domain.entities.DuaCategory

/** One call brings all duas and topics; after it everything is read from Room. */
interface DuaRepository {
    suspend fun getCategories(refresh: Boolean = false): ApiResult<List<DuaCategory>>
    suspend fun getDuas(category: String): ApiResult<List<Dua>>
    suspend fun getDua(id: Int): ApiResult<Dua>

    /** All 127, for searching on the phone. */
    suspend fun getAllDuas(): ApiResult<List<Dua>>
}
