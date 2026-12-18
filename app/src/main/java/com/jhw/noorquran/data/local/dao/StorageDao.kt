package com.jhw.noorquran.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction

/**
 * Sizes for the Settings screen, as the bytes of the stored text (Room's own overhead not counted), and
 * "Clear saved texts". Nothing here touches bookmarks, last read, goals, tasbeeh, downloads, prayer times or the
 * day's choices.
 */
@Dao
interface StorageDao {

    @Query(
        "SELECT (SELECT COALESCE(SUM(LENGTH(CAST(text AS BLOB)) + COALESCE(LENGTH(CAST(transliteration AS BLOB)), 0)), 0) FROM ayahs)" +
            " + (SELECT COALESCE(SUM(LENGTH(CAST(text AS BLOB))), 0) FROM ayah_translations)",
    )
    suspend fun quranBytes(): Long

    @Query(
        "SELECT (SELECT COALESCE(SUM(LENGTH(CAST(arabic AS BLOB)) + LENGTH(CAST(english AS BLOB))), 0) FROM hadiths)" +
            " + (SELECT COALESCE(SUM(LENGTH(CAST(text AS BLOB))), 0) FROM tafsirs)" +
            " + (SELECT COALESCE(SUM(LENGTH(CAST(arabic AS BLOB)) + COALESCE(LENGTH(CAST(translation AS BLOB)), 0)" +
            " + COALESCE(LENGTH(CAST(transliteration AS BLOB)), 0)), 0) FROM ayah_words)" +
            " + (SELECT COALESCE(SUM(LENGTH(CAST(arabic AS BLOB)) + LENGTH(CAST(transliteration AS BLOB))" +
            " + LENGTH(CAST(translation AS BLOB)) + LENGTH(CAST(title AS BLOB))), 0) FROM duas)" +
            " + (SELECT COALESCE(SUM(LENGTH(CAST(arabic AS BLOB)) + LENGTH(CAST(meaning AS BLOB))), 0) FROM names_of_allah)",
    )
    suspend fun otherTextBytes(): Long

    @Query("DELETE FROM hadiths")
    suspend fun deleteHadiths()

    @Query("DELETE FROM hadith_collections")
    suspend fun deleteHadithCollections()

    @Query("DELETE FROM tafsirs")
    suspend fun deleteTafsirs()

    @Query("DELETE FROM ayah_words")
    suspend fun deleteWords()

    @Query("DELETE FROM duas")
    suspend fun deleteDuas()

    @Query("DELETE FROM dua_categories")
    suspend fun deleteDuaCategories()

    @Query("DELETE FROM names_of_allah")
    suspend fun deleteNames()

    /** Loaded again, with internet, when they are next opened. */
    @Transaction
    suspend fun clearTexts() {
        deleteHadiths()
        deleteHadithCollections()
        deleteTafsirs()
        deleteWords()
        deleteDuas()
        deleteDuaCategories()
        deleteNames()
    }
}
