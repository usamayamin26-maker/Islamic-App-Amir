package com.jhw.noorquran.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.jhw.noorquran.data.local.entities.AudioLinkEntity
import com.jhw.noorquran.data.local.entities.ReciterEntity

@Dao
interface AudioDao {
    @Query("SELECT * FROM reciters ORDER BY id")
    suspend fun reciters(): List<ReciterEntity>

    @Upsert
    suspend fun saveReciters(reciters: List<ReciterEntity>)

    /** Every reciter's link for the whole surah. */
    @Query("SELECT * FROM audio_links WHERE surah = :surah AND ayah = 0 ORDER BY reciterId")
    suspend fun surahLinks(surah: Int): List<AudioLinkEntity>

    @Query("SELECT * FROM audio_links WHERE surah = :surah AND reciterId = :reciterId AND ayah > 0 ORDER BY ayah")
    suspend fun ayahLinks(surah: Int, reciterId: Int): List<AudioLinkEntity>

    @Upsert
    suspend fun saveLinks(links: List<AudioLinkEntity>)
}
