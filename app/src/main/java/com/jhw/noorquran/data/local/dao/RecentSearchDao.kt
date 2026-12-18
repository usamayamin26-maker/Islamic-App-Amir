package com.jhw.noorquran.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.jhw.noorquran.data.local.entities.RecentSearchEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecentSearchDao {
    @Query("SELECT * FROM recent_searches ORDER BY searchedAt DESC")
    fun observeAll(): Flow<List<RecentSearchEntity>>

    @Upsert
    suspend fun upsert(row: RecentSearchEntity)

    @Query(
        "DELETE FROM recent_searches WHERE `query` NOT IN " +
            "(SELECT `query` FROM recent_searches ORDER BY searchedAt DESC LIMIT :keep)"
    )
    suspend fun keepNewest(keep: Int)

    @Transaction
    suspend fun add(row: RecentSearchEntity, keep: Int) {
        upsert(row)
        keepNewest(keep)
    }

    @Query("DELETE FROM recent_searches WHERE `query` = :query")
    suspend fun delete(query: String)

    @Query("DELETE FROM recent_searches")
    suspend fun clear()
}
