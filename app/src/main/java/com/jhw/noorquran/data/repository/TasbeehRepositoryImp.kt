package com.jhw.noorquran.data.repository

import android.util.Log
import com.jhw.noorquran.analytics.AnalyticsProblem
import com.jhw.noorquran.analytics.AppAnalytics
import com.jhw.noorquran.data.local.dao.TasbeehDao
import com.jhw.noorquran.data.local.entities.DhikrEntity
import com.jhw.noorquran.data.mapper.toDomain
import com.jhw.noorquran.data.mapper.toEntity
import com.jhw.noorquran.domain.entities.Dhikr
import com.jhw.noorquran.domain.entities.DhikrPreset
import com.jhw.noorquran.domain.entities.TasbeehCount
import com.jhw.noorquran.domain.repository.TasbeehRepository
import com.jhw.noorquran.utils.GoalMath
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.map as flowMap

/** [scope] lives as long as the app: a count is written although its screen is already closed. */
class TasbeehRepositoryImp(
    private val tasbeehDao: TasbeehDao,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) : TasbeehRepository {

    /** The newest count of each day and dhikr that is not in Room yet. */
    private val waiting = LinkedHashMap<Pair<LocalDate, String>, TasbeehCount>()
    private val writing = Mutex()

    override fun observeDhikrs(): Flow<List<Dhikr>> = tasbeehDao.observeDhikrs().flowMap { rows ->
        val targets = rows.associate { it.key to it.target }
        DhikrPreset.entries.map { Dhikr(it.key, it.arabic, targets[it.key] ?: it.target, isOwn = false) } +
            rows.mapNotNull { row -> row.text?.let { Dhikr(row.key, it, row.target, isOwn = true) } }
    }

    override suspend fun saveDhikr(dhikr: Dhikr) = tasbeehDao.saveDhikr(
        DhikrEntity(
            key = dhikr.key,
            text = dhikr.text.takeIf { dhikr.isOwn },
            target = dhikr.target.coerceIn(Dhikr.TARGETS),
            createdAt = tasbeehDao.dhikr(dhikr.key)?.createdAt ?: System.currentTimeMillis(),
        )
    )

    override suspend fun deleteDhikr(key: String) {
        writeWaiting()
        tasbeehDao.deleteDhikr(key)
    }

    override suspend fun getDay(day: LocalDate): List<TasbeehCount> {
        writeWaiting()
        return tasbeehDao.day(day.toString()).map { it.toDomain() }
    }

    override suspend fun getWeek(dhikr: String, today: LocalDate): List<Int> {
        writeWaiting()
        val first = today.minusDays(GoalMath.WEEK - 1L)
        val counts = tasbeehDao.days(dhikr, first.toString(), today.toString()).associate { it.day to it.count }
        return List(GoalMath.WEEK) { counts[first.plusDays(it.toLong()).toString()] ?: 0 }
    }

    override fun save(count: TasbeehCount) {
        synchronized(waiting) { waiting[count.day to count.dhikr] = count }
        scope.launch {
            try {
                writeWaiting()
            } catch (e: Exception) {
                Log.e(TAG, "A count was not written; the next one tries again", e)
                AppAnalytics.handledError(AnalyticsProblem.DATABASE, e)
            }
        }
    }

    /** One writer at a time, so an older count never lands on a newer one. */
    private suspend fun writeWaiting() = withContext(NonCancellable) {
        writing.withLock {
            val rows = synchronized(waiting) { waiting.toMap() }
            if (rows.isEmpty()) return@withLock
            tasbeehDao.save(rows.values.map { it.toEntity() })
            synchronized(waiting) { rows.forEach { (key, count) -> if (waiting[key] == count) waiting.remove(key) } }
        }
    }

    private companion object {
        const val TAG = "TasbeehRepository"
    }
}
