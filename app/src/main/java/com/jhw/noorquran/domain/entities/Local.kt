package com.jhw.noorquran.domain.entities

import kotlinx.serialization.Serializable
import java.time.LocalDate

/** What exists on the phone only: no API sends or receives any of it. */

enum class BookmarkType { AYAH, DUA, HADITH, NAME }

/** [refId] is the ayah's "2:255", the dua's id, the hadith's "nawawi-7" or the name's number. */
data class Bookmark(
    val type: BookmarkType,
    val refId: String,
    val title: String,
    val arabic: String,
    val text: String,
    val savedAt: Long,
)

data class DailyGoal(val date: LocalDate, val target: Int, val read: Int) {
    val isReached: Boolean get() = read >= target
}

/** [week] is the last seven days, today last, each with the target it had. */
data class GoalStats(val week: List<DailyGoal>, val streak: Int, val bestStreak: Int, val monthTotal: Int) {
    val today: DailyGoal get() = week.last()
}

/** A city of assets/cities.json, with its own time zone. */
@Serializable
data class City(
    val name: String,
    val nameUrdu: String,
    val country: String, // ISO 3166: PK
    val latitude: Double,
    val longitude: Double,
    val timezone: String,
)

enum class ReaderPage { LIGHT, SEPIA, DARK }
