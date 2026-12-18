package com.jhw.noorquran.data.local.entities

import androidx.room.Entity

/**
 * One day's times with their offset (2026-12-17T05:36:00+05:00). The date of a time can be the next
 * day: Isha in London in June. Null where the sun does not rise or set.
 */
@Entity(
    tableName = "prayer_times",
    primaryKeys = ["latitudeE2", "longitudeE2", "timezone", "method", "madhab", "highLatitudeRule", "date"],
)
data class PrayerTimesEntity(
    val date: String,
    val latitudeE2: Int, // hundredths of a degree
    val longitudeE2: Int,
    val timezone: String,
    val method: String,
    val madhab: String,
    val highLatitudeRule: String,
    val imsak: String?,
    val fajr: String?,
    val sunrise: String?,
    val dhuhr: String?,
    val asr: String?,
    val maghrib: String?,
    val isha: String?,
)
