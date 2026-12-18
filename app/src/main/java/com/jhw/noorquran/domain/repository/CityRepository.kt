package com.jhw.noorquran.domain.repository

import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.domain.entities.City

interface CityRepository {
    /** The bundled cities, Pakistan's first; with [query], those whose English or Urdu name has it. */
    suspend fun getCities(query: String = ""): ApiResult<List<City>>
}
