package com.jhw.noorquran.domain.repository

import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.domain.entities.Tafsir
import com.jhw.noorquran.domain.entities.TafsirEdition

interface TafsirRepository {
    fun getEditions(): List<TafsirEdition>
    suspend fun getTafsir(key: String, surah: Int, ayah: Int): ApiResult<Tafsir>
}
