package com.jhw.noorquran.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.jhw.noorquran.data.local.entities.AyahEntity
import com.jhw.noorquran.data.local.entities.AyahTranslationEntity
import com.jhw.noorquran.data.local.entities.AyahWordEntity
import com.jhw.noorquran.data.local.entities.LastReadEntity
import com.jhw.noorquran.data.local.entities.SurahEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface QuranDao {
    @Query("SELECT * FROM surahs ORDER BY number")
    suspend fun surahs(): List<SurahEntity>

    @Query("SELECT * FROM surahs WHERE number = :number")
    suspend fun surah(number: Int): SurahEntity?

    @Upsert
    suspend fun saveSurahs(surahs: List<SurahEntity>)

    @Query("SELECT * FROM ayahs WHERE surah = :surah AND script = :script ORDER BY ayah")
    suspend fun ayahs(surah: Int, script: String): List<AyahEntity>

    @Query("SELECT * FROM ayah_translations WHERE surah = :surah AND translation IN (:translations) ORDER BY ayah")
    suspend fun translations(surah: Int, translations: List<String>): List<AyahTranslationEntity>

    /** The surahs whose text and every one of the [translations] are here. Saved whole, so one row tells. */
    @Query(
        "SELECT DISTINCT surah FROM ayahs WHERE script = :script AND ayah = 1 AND " +
            "(SELECT COUNT(*) FROM ayah_translations t WHERE t.surah = ayahs.surah AND t.ayah = 1 " +
            "AND t.translation IN (:translations)) = :count ORDER BY surah"
    )
    fun observeSavedSurahs(script: String, translations: List<String>, count: Int): Flow<List<Int>>

    @Query("SELECT * FROM ayahs WHERE script = :script ORDER BY surah, ayah")
    suspend fun allAyahs(script: String): List<AyahEntity>

    @Query("SELECT * FROM ayah_translations WHERE surah = :surah AND ayah = :ayah AND translation = :translation")
    suspend fun translation(surah: Int, ayah: Int, translation: String): AyahTranslationEntity?

    @Upsert
    suspend fun upsertAyahs(ayahs: List<AyahEntity>)

    @Upsert
    suspend fun upsertTranslations(translations: List<AyahTranslationEntity>)

    /** The only way text gets in: a whole surah at once. */
    @Transaction
    suspend fun saveSurahText(ayahs: List<AyahEntity>, translations: List<AyahTranslationEntity>) {
        upsertAyahs(ayahs)
        upsertTranslations(translations)
    }

    @Query("SELECT * FROM ayah_words WHERE surah = :surah ORDER BY ayah, position")
    suspend fun words(surah: Int): List<AyahWordEntity>

    @Query("SELECT * FROM ayah_words WHERE surah = :surah AND ayah = :ayah ORDER BY position")
    suspend fun words(surah: Int, ayah: Int): List<AyahWordEntity>

    @Upsert
    suspend fun saveWords(words: List<AyahWordEntity>)

    @Query("SELECT * FROM last_read ORDER BY readAt DESC LIMIT 1")
    fun observeLastRead(): Flow<LastReadEntity?>

    @Query("SELECT * FROM last_read WHERE surah = :surah")
    suspend fun lastReadIn(surah: Int): LastReadEntity?

    @Upsert
    suspend fun saveLastRead(row: LastReadEntity)
}
