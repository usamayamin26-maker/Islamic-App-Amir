package com.jhw.noorquran.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.jhw.noorquran.data.local.entities.BookmarkEntity
import com.jhw.noorquran.domain.entities.BookmarkType
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY savedAt DESC")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE type = :type ORDER BY savedAt DESC")
    fun observe(type: BookmarkType): Flow<List<BookmarkEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE type = :type AND refId = :refId)")
    fun observeIsSaved(type: BookmarkType, refId: String): Flow<Boolean>

    @Upsert
    suspend fun save(row: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE type = :type AND refId = :refId")
    suspend fun delete(type: BookmarkType, refId: String): Int

    /** True when the item is saved afterwards. */
    @Transaction
    suspend fun toggle(row: BookmarkEntity): Boolean {
        if (delete(row.type, row.refId) > 0) return false
        save(row)
        return true
    }
}
