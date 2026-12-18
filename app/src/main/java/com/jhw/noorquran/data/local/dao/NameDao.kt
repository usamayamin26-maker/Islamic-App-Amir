package com.jhw.noorquran.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.jhw.noorquran.data.local.entities.NameOfAllahEntity

@Dao
interface NameDao {
    @Query("SELECT * FROM names_of_allah ORDER BY number")
    suspend fun names(): List<NameOfAllahEntity>

    @Upsert
    suspend fun save(names: List<NameOfAllahEntity>)
}
