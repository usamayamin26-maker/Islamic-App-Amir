package com.jhw.noorquran.data.repository

import com.jhw.noorquran.data.local.CityCatalog
import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.domain.entities.City
import com.jhw.noorquran.domain.repository.CityRepository
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class CityRepositoryImp(private val cityCatalog: CityCatalog) : CityRepository {

    override suspend fun getCities(query: String): ApiResult<List<City>> = withContext(Dispatchers.IO) {
        val text = query.forSearch()
        ApiResult.Success(
            cityCatalog.cities.filter { text in it.name.forSearch() || text in it.nameUrdu.forSearch() }
        )
    }

    /** Small letters, and the Arabic keyboard's yeh, kaf and heh as the Urdu ones the list is written in. */
    private fun String.forSearch(): String = trim().lowercase(Locale.ROOT)
        .replace('\u064A', '\u06CC') // yeh
        .replace('\u0643', '\u06A9') // kaf
        .replace('\u0647', '\u06C1') // heh
}
