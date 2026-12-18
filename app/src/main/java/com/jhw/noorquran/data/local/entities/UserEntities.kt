package com.jhw.noorquran.data.local.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.jhw.noorquran.domain.entities.BookmarkType

@Entity(tableName = "bookmarks", primaryKeys = ["type", "refId"], indices = [Index("savedAt")])
data class BookmarkEntity(
    val type: BookmarkType,
    val refId: String,
    val title: String,
    val arabic: String,
    val text: String,
    val savedAt: Long,
)

/** Dates are the phone's local date, yyyy-MM-dd: they sort as text. */
@Entity(tableName = "daily_goals")
data class DailyGoalEntity(
    @PrimaryKey val date: String,
    val target: Int,
    val read: Int,
)

/** The ayahs a day's goal has already counted: each once, however often it passes by. */
@Entity(tableName = "read_ayahs", primaryKeys = ["date", "surah", "ayah"])
data class ReadAyahEntity(
    val date: String,
    val surah: Int,
    val ayah: Int,
)

/** One answer per date and type: the day's ayah, dua, hadith and name, and the day's nisab prices. */
@Entity(tableName = "daily_content", primaryKeys = ["type", "date"])
data class DailyContentEntity(
    val date: String,
    val type: String,
    val json: String,
)

@Entity(tableName = "tasbeeh", primaryKeys = ["day", "dhikr"])
data class TasbeehEntity(
    val day: String,
    val dhikr: String,
    val target: Int,
    val count: Int,
    val rounds: Int,
    /** What the ring shows: the count of the round that is going on. */
    val inRound: Int,
)

/** A person's own dhikr, or a target of their own for one of the app's, which has no [text] here. */
@Entity(tableName = "dhikrs")
data class DhikrEntity(
    @PrimaryKey val key: String,
    val text: String?,
    val target: Int,
    val createdAt: Long,
)

@Entity(tableName = "recent_searches", indices = [Index("searchedAt")])
data class RecentSearchEntity(
    @PrimaryKey val query: String,
    val searchedAt: Long,
)
