package com.jhw.noorquran.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.jhw.noorquran.data.local.entities.DailyGoalEntity
import com.jhw.noorquran.data.local.entities.ReadAyahEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GoalDao {
    @Query("SELECT * FROM daily_goals WHERE date = :date")
    suspend fun goal(date: String): DailyGoalEntity?

    /** The newest day up to [date]: that day itself, or the one whose target still holds. */
    @Query("SELECT * FROM daily_goals WHERE date <= :date ORDER BY date DESC LIMIT 1")
    fun observeNewest(date: String): Flow<DailyGoalEntity?>

    @Query("SELECT * FROM daily_goals WHERE date <= :date ORDER BY date DESC LIMIT 1")
    suspend fun newest(date: String): DailyGoalEntity?

    /** One small row for each day that was read on. */
    @Query("SELECT * FROM daily_goals WHERE date <= :date ORDER BY date")
    fun observeUpTo(date: String): Flow<List<DailyGoalEntity>>

    @Upsert
    suspend fun save(row: DailyGoalEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRead(ayahs: List<ReadAyahEntity>): List<Long>

    /** Counts only the [ayahs] that this day does not have yet. True when they reach the day's target. */
    @Transaction
    suspend fun addRead(date: String, ayahs: List<ReadAyahEntity>, defaultTarget: Int): Boolean {
        val added = insertRead(ayahs).count { it != -1L }
        if (added == 0) return false
        val row = goal(date) ?: DailyGoalEntity(date, newest(date)?.target ?: defaultTarget, 0)
        val read = row.read + added
        save(row.copy(read = read))
        return row.read < row.target && read >= row.target
    }

    @Transaction
    suspend fun setTarget(date: String, target: Int) {
        save(goal(date)?.copy(target = target) ?: DailyGoalEntity(date, target, 0))
    }
}
