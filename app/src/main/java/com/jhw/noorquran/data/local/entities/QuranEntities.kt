package com.jhw.noorquran.data.local.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "surahs")
data class SurahEntity(
    @PrimaryKey val number: Int,
    val nameArabic: String,
    val nameEnglish: String,
    val nameTranslation: String,
    val revelationPlace: String,
    val revelationOrder: Int,
    val bismillahPre: Boolean,
    val versesCount: Int,
    val firstPage: Int,
    val lastPage: Int,
)

/**
 * The Arabic as the API sent it, only its ends trimmed. A surah is written whole, in one transaction,
 * or not at all: one row of a (surah, script) means all of it is there.
 */
@Entity(tableName = "ayahs", primaryKeys = ["surah", "script", "ayah"])
data class AyahEntity(
    val surah: Int,
    val ayah: Int,
    val script: String,
    val text: String,
    val transliteration: String?,
)

/** Written whole per (surah, translation), like [AyahEntity]. */
@Entity(tableName = "ayah_translations", primaryKeys = ["surah", "translation", "ayah"])
data class AyahTranslationEntity(
    val surah: Int,
    val ayah: Int,
    val translation: String,
    val text: String,
)

/** Written whole per surah. */
@Entity(tableName = "ayah_words", primaryKeys = ["surah", "ayah", "position"])
data class AyahWordEntity(
    val surah: Int,
    val ayah: Int,
    val position: Int,
    val arabic: String,
    val transliteration: String?,
    val translation: String?,
)

/** The last ayah seen in each surah; the newest row is "Continue reading". */
@Entity(tableName = "last_read", indices = [Index("readAt")])
data class LastReadEntity(
    @PrimaryKey val surah: Int,
    val ayah: Int,
    val readAt: Long,
)

@Entity(tableName = "tafsirs", primaryKeys = ["surah", "ayah", "tafsir"])
data class TafsirEntity(
    val surah: Int,
    val ayah: Int,
    val tafsir: String,
    val name: String,
    val language: String,
    val text: String,
)
