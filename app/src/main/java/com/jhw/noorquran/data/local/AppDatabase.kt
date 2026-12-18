package com.jhw.noorquran.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.jhw.noorquran.data.local.dao.AudioDao
import com.jhw.noorquran.data.local.dao.BookmarkDao
import com.jhw.noorquran.data.local.dao.DailyContentDao
import com.jhw.noorquran.data.local.dao.DownloadDao
import com.jhw.noorquran.data.local.dao.DuaDao
import com.jhw.noorquran.data.local.dao.GoalDao
import com.jhw.noorquran.data.local.dao.HadithDao
import com.jhw.noorquran.data.local.dao.NameDao
import com.jhw.noorquran.data.local.dao.PrayerDao
import com.jhw.noorquran.data.local.dao.QuranDao
import com.jhw.noorquran.data.local.dao.RecentSearchDao
import com.jhw.noorquran.data.local.dao.StorageDao
import com.jhw.noorquran.data.local.dao.TafsirDao
import com.jhw.noorquran.data.local.dao.TasbeehDao
import com.jhw.noorquran.data.local.entities.AudioLinkEntity
import com.jhw.noorquran.data.local.entities.AyahEntity
import com.jhw.noorquran.data.local.entities.AyahTranslationEntity
import com.jhw.noorquran.data.local.entities.AyahWordEntity
import com.jhw.noorquran.data.local.entities.BookmarkEntity
import com.jhw.noorquran.data.local.entities.DailyContentEntity
import com.jhw.noorquran.data.local.entities.DailyGoalEntity
import com.jhw.noorquran.data.local.entities.DhikrEntity
import com.jhw.noorquran.data.local.entities.DownloadEntity
import com.jhw.noorquran.data.local.entities.DuaCategoryEntity
import com.jhw.noorquran.data.local.entities.DuaEntity
import com.jhw.noorquran.data.local.entities.HadithCollectionEntity
import com.jhw.noorquran.data.local.entities.HadithEntity
import com.jhw.noorquran.data.local.entities.LastReadEntity
import com.jhw.noorquran.data.local.entities.NameOfAllahEntity
import com.jhw.noorquran.data.local.entities.PrayerTimesEntity
import com.jhw.noorquran.data.local.entities.ReadAyahEntity
import com.jhw.noorquran.data.local.entities.RecentSearchEntity
import com.jhw.noorquran.data.local.entities.ReciterEntity
import com.jhw.noorquran.data.local.entities.SurahEntity
import com.jhw.noorquran.data.local.entities.TafsirEntity
import com.jhw.noorquran.data.local.entities.TasbeehEntity

/**
 * The app's Room database. Schemas are exported to app/schemas. It holds the user's own bookmarks,
 * goals and counts, so a new version always comes with a Migration and its test, never a destructive fallback.
 * Version 1 went to QA in N8 and is fixed: any change is version 2 or later.
 */
@Database(
    entities = [
        SurahEntity::class,
        AyahEntity::class,
        AyahTranslationEntity::class,
        AyahWordEntity::class,
        LastReadEntity::class,
        TafsirEntity::class,
        ReciterEntity::class,
        AudioLinkEntity::class,
        DownloadEntity::class,
        DuaEntity::class,
        DuaCategoryEntity::class,
        HadithCollectionEntity::class,
        HadithEntity::class,
        NameOfAllahEntity::class,
        PrayerTimesEntity::class,
        BookmarkEntity::class,
        DailyGoalEntity::class,
        ReadAyahEntity::class,
        DailyContentEntity::class,
        TasbeehEntity::class,
        DhikrEntity::class,
        RecentSearchEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun quranDao(): QuranDao
    abstract fun audioDao(): AudioDao
    abstract fun downloadDao(): DownloadDao
    abstract fun tafsirDao(): TafsirDao
    abstract fun prayerDao(): PrayerDao
    abstract fun duaDao(): DuaDao
    abstract fun hadithDao(): HadithDao
    abstract fun nameDao(): NameDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun goalDao(): GoalDao
    abstract fun dailyContentDao(): DailyContentDao
    abstract fun tasbeehDao(): TasbeehDao
    abstract fun recentSearchDao(): RecentSearchDao
    abstract fun storageDao(): StorageDao
}
