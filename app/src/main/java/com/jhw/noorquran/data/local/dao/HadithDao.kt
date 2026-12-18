package com.jhw.noorquran.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.jhw.noorquran.data.local.entities.HadithCollectionEntity
import com.jhw.noorquran.data.local.entities.HadithEntity

@Dao
interface HadithDao {
    @Query("SELECT * FROM hadith_collections ORDER BY position")
    suspend fun collections(): List<HadithCollectionEntity>

    @Query("SELECT * FROM hadith_collections WHERE `key` = :key")
    suspend fun collection(key: String): HadithCollectionEntity?

    @Upsert
    suspend fun saveCollections(collections: List<HadithCollectionEntity>)

    @Query(
        "SELECT * FROM hadiths WHERE collection = :collection AND position >= :from AND position < :until " +
            "ORDER BY position"
    )
    suspend fun page(collection: String, from: Int, until: Int): List<HadithEntity>

    @Query("SELECT * FROM hadiths WHERE collection = :collection AND number = :number LIMIT 1")
    suspend fun hadith(collection: String, number: String): HadithEntity?

    @Query("SELECT * FROM hadiths WHERE collection = :collection AND position = :position")
    suspend fun at(collection: String, position: Int): HadithEntity?

    @Upsert
    suspend fun savePage(hadiths: List<HadithEntity>)

    /** For a hadith opened on its own: it must not wipe the position a page gave it. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun saveOne(hadith: HadithEntity)
}
