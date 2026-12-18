package com.jhw.noorquran.domain.repository

import com.jhw.noorquran.domain.entities.Dhikr
import com.jhw.noorquran.domain.entities.TasbeehCount
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/** Counts per dhikr and local date, and the person's own dhikrs and targets. */
interface TasbeehRepository {
    /** The app's own first, each with the person's target, then the ones the person added. */
    fun observeDhikrs(): Flow<List<Dhikr>>

    /** A new one, or one with another text or target. */
    suspend fun saveDhikr(dhikr: Dhikr)

    /** Only a person's own one. Its counts go with it. */
    suspend fun deleteDhikr(key: String)

    suspend fun getDay(day: LocalDate): List<TasbeehCount>

    /** The counts of the seven days that end with [today]. */
    suspend fun getWeek(dhikr: String, today: LocalDate): List<Int>

    /**
     * Written behind the caller's back, at once: fast taps wait for no disk, and of several counts of the same
     * day only the last is written. It goes on when the screen is closed.
     */
    fun save(count: TasbeehCount)
}
