package com.jhw.noorquran.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.jhw.noorquran.data.local.entities.TafsirEntity

@Dao
interface TafsirDao {
    @Query("SELECT * FROM tafsirs WHERE surah = :surah AND ayah = :ayah AND tafsir = :tafsir")
    suspend fun find(surah: Int, ayah: Int, tafsir: String): TafsirEntity?

    @Upsert
    suspend fun save(row: TafsirEntity)
}
