package com.jhw.noorquran.domain.repository

import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.domain.entities.Nisab
import java.time.LocalDate

/** Prices only. What the person types stays in the screen and in ZakatMath. */
interface ZakatRepository {
    /**
     * The gold and silver prices of [date]. Without internet the last saved ones, whose own date is in
     * [Nisab.prices].
     */
    suspend fun getNisab(currency: String, date: LocalDate, refresh: Boolean = false): ApiResult<Nisab>
}
