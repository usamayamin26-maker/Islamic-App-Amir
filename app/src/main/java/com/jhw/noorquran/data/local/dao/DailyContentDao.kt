package com.jhw.noorquran.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.jhw.noorquran.data.local.entities.DailyContentEntity

@Dao
interface DailyContentDao {
    @Query("SELECT * FROM daily_content WHERE type = :type AND date = :date")
    suspend fun find(type: String, date: String): DailyContentEntity?

    @Query("SELECT * FROM daily_content WHERE type = :type ORDER BY date DESC LIMIT 1")
    suspend fun newest(type: String): DailyContentEntity?

    /** The first choice of a date stays, also when two screens ask at the same moment. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun saveFirst(row: DailyContentEntity)

    @Upsert
    suspend fun replace(row: DailyContentEntity)
}
