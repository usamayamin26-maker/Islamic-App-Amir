package com.jhw.noorquran.data.local

import android.app.Application
import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The exported schema is there and holds every table. The first migration's test starts from here. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class AppDatabaseSchemaTest {

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test
    fun `version 1 has every table`() {
        val tables = mutableSetOf<String>()
        helper.createDatabase("schema-test", 1).use { db ->
            db.query(
                "SELECT name FROM sqlite_master WHERE type = 'table' " +
                    "AND name NOT IN ('android_metadata', 'room_master_table', 'sqlite_sequence')"
            ).use { while (it.moveToNext()) tables += it.getString(0) }
        }
        val expected = setOf(
            "surahs", "ayahs", "ayah_translations", "last_read", "daily_goals", "read_ayahs", "bookmarks", "duas",
            "dua_categories", "names_of_allah", "hadiths", "tafsirs", "ayah_words", "prayer_times",
            "daily_content", "downloads", "tasbeeh", "dhikrs", "recent_searches",
            // Not in CLAUDE.md's list: what "Room first" needs for reciters, links and collections.
            "reciters", "audio_links", "hadith_collections",
        )
        assertEquals(expected, tables)
    }
}
