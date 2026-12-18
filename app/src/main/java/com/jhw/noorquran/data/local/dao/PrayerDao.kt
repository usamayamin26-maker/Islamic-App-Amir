package com.jhw.noorquran.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.jhw.noorquran.data.local.entities.PrayerTimesEntity

@Dao
interface PrayerDao {
    @Query(
        "SELECT * FROM prayer_times WHERE latitudeE2 = :latitudeE2 AND longitudeE2 = :longitudeE2 " +
            "AND timezone = :timezone AND method = :method AND madhab = :madhab " +
            "AND highLatitudeRule = :highLatitudeRule " +
            "AND date BETWEEN :from AND :to ORDER BY date"
    )
    suspend fun days(
        latitudeE2: Int,
        longitudeE2: Int,
        timezone: String,
        method: String,
        madhab: String,
        highLatitudeRule: String,
        from: String,
        to: String,
    ): List<PrayerTimesEntity>

    @Upsert
    suspend fun save(days: List<PrayerTimesEntity>)
}
