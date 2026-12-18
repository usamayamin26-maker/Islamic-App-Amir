package com.jhw.noorquran.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.jhw.noorquran.data.local.entities.DhikrEntity
import com.jhw.noorquran.data.local.entities.TasbeehEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TasbeehDao {
    @Query("SELECT * FROM tasbeeh WHERE day = :day")
    suspend fun day(day: String): List<TasbeehEntity>

    @Query("SELECT * FROM tasbeeh WHERE dhikr = :dhikr AND day BETWEEN :from AND :to")
    suspend fun days(dhikr: String, from: String, to: String): List<TasbeehEntity>

    @Upsert
    suspend fun save(rows: List<TasbeehEntity>)

    @Query("SELECT * FROM dhikrs ORDER BY createdAt")
    fun observeDhikrs(): Flow<List<DhikrEntity>>

    @Query("SELECT * FROM dhikrs WHERE `key` = :key")
    suspend fun dhikr(key: String): DhikrEntity?

    @Upsert
    suspend fun saveDhikr(dhikr: DhikrEntity)

    @Query("DELETE FROM dhikrs WHERE `key` = :key")
    suspend fun deleteDhikrRow(key: String)

    @Query("DELETE FROM tasbeeh WHERE dhikr = :key")
    suspend fun deleteCounts(key: String)

    @Transaction
    suspend fun deleteDhikr(key: String) {
        deleteDhikrRow(key)
        deleteCounts(key)
    }
}
