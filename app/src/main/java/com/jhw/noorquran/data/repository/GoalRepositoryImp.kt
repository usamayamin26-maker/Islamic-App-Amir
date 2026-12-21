package com.jhw.noorquran.data.repository

import com.jhw.noorquran.data.local.dao.GoalDao
import com.jhw.noorquran.data.local.entities.ReadAyahEntity
import com.jhw.noorquran.data.mapper.toDomain
import com.jhw.noorquran.data.remote.map
import com.jhw.noorquran.domain.entities.AyahId
import com.jhw.noorquran.domain.entities.DailyGoal
import com.jhw.noorquran.domain.entities.GoalStats
import com.jhw.noorquran.domain.repository.GoalRepository
import com.jhw.noorquran.utils.GoalMath
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map as flowMap

class GoalRepositoryImp(private val goalDao: GoalDao) : GoalRepository {

    override fun observeGoal(date: LocalDate): Flow<DailyGoal> =
        goalDao.observeNewest(date.toString()).flowMap { row ->
            if (row?.date == date.toString()) row.toDomain() else DailyGoal(date, row?.target ?: GoalMath.DEFAULT_TARGET, 0)
        }

    override suspend fun setTarget(date: LocalDate, target: Int) =
        goalDao.setTarget(date.toString(), target.coerceAtLeast(1))

    override suspend fun addRead(date: LocalDate, ayahs: Collection<AyahId>): Boolean =
        goalDao.addRead(date.toString(), ayahs.map { ReadAyahEntity(date.toString(), it.surah, it.ayah) }, GoalMath.DEFAULT_TARGET)

    override fun observeStats(today: LocalDate): Flow<GoalStats> =
        goalDao.observeUpTo(today.toString()).flowMap { rows -> GoalMath.statsOf(rows.map { it.toDomain() }, today) }
}
