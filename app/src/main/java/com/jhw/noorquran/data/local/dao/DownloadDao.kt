package com.jhw.noorquran.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.jhw.noorquran.data.local.entities.DownloadEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY reciterId, surah")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE reciterId = :reciterId AND surah = :surah")
    suspend fun find(reciterId: Int, surah: Int): DownloadEntity?

    /** The one that was cut off goes on first, then the oldest wish. */
    @Query(
        "SELECT * FROM downloads WHERE state IN ('QUEUED', 'RUNNING') " +
            "ORDER BY downloadedBytes > 0 DESC, updatedAt LIMIT 1"
    )
    suspend fun next(): DownloadEntity?

    /** 0 when the row is gone: the person has cancelled. */
    @Query("UPDATE downloads SET downloadedBytes = :bytes WHERE reciterId = :reciterId AND surah = :surah")
    suspend fun setProgress(reciterId: Int, surah: Int, bytes: Long): Int

    @Update
    suspend fun update(row: DownloadEntity): Int

    @Upsert
    suspend fun save(row: DownloadEntity)

    @Query("DELETE FROM downloads WHERE reciterId = :reciterId AND surah = :surah")
    suspend fun delete(reciterId: Int, surah: Int)
}
