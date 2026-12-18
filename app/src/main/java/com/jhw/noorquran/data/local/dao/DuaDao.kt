package com.jhw.noorquran.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.jhw.noorquran.data.local.entities.DuaCategoryEntity
import com.jhw.noorquran.data.local.entities.DuaEntity

@Dao
interface DuaDao {
    @Query("SELECT * FROM dua_categories ORDER BY position")
    suspend fun categories(): List<DuaCategoryEntity>

    @Query("SELECT * FROM duas ORDER BY id")
    suspend fun duas(): List<DuaEntity>

    @Query("SELECT * FROM duas WHERE category = :category ORDER BY id")
    suspend fun duasIn(category: String): List<DuaEntity>

    @Query("SELECT * FROM duas WHERE id = :id")
    suspend fun dua(id: Int): DuaEntity?

    @Upsert
    suspend fun upsertCategories(categories: List<DuaCategoryEntity>)

    @Upsert
    suspend fun upsertDuas(duas: List<DuaEntity>)

    @Transaction
    suspend fun saveAll(categories: List<DuaCategoryEntity>, duas: List<DuaEntity>) {
        upsertCategories(categories)
        upsertDuas(duas)
    }
}
