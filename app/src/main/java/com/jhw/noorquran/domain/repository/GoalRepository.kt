package com.jhw.noorquran.domain.repository

import com.jhw.noorquran.domain.entities.AyahId
import com.jhw.noorquran.domain.entities.DailyGoal
import com.jhw.noorquran.domain.entities.GoalStats
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/** Ayahs read per local date. A day without a row has the target of the last day that had one. */
interface GoalRepository {
    fun observeGoal(date: LocalDate): Flow<DailyGoal>

    /** From [date] on: the days before keep the target they had. */
    suspend fun setTarget(date: LocalDate, target: Int)

    /** Each ayah counts once a day: the ones this day already has change nothing. True when the goal is reached now. */
    suspend fun addRead(date: LocalDate, ayahs: Collection<AyahId>): Boolean

    /** The last seven days, the streaks (today breaks none while it is not reached) and this month's ayahs. */
    fun observeStats(today: LocalDate): Flow<GoalStats>
}
