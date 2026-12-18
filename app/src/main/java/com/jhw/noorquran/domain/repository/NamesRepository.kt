package com.jhw.noorquran.domain.repository

import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.domain.entities.NameOfAllah

interface NamesRepository {
    suspend fun getNames(refresh: Boolean = false): ApiResult<List<NameOfAllah>>
}
