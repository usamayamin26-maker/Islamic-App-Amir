package com.jhw.noorquran.domain.repository

import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.domain.entities.AyahDetail
import com.jhw.noorquran.domain.entities.Dua
import com.jhw.noorquran.domain.entities.Hadith
import com.jhw.noorquran.domain.entities.NameOfAllah
import com.jhw.noorquran.domain.entities.QuranTranslation
import java.time.LocalDate

/** One choice per local date: the first answer of a date is kept and shown for the rest of it. */
interface DailyContentRepository {
    suspend fun getAyah(date: LocalDate, translation: QuranTranslation): ApiResult<AyahDetail>
    suspend fun getDua(date: LocalDate): ApiResult<Dua>
    suspend fun getHadith(date: LocalDate): ApiResult<Hadith>
    suspend fun getName(date: LocalDate): ApiResult<NameOfAllah>
}
