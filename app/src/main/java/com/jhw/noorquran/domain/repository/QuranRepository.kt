package com.jhw.noorquran.domain.repository

import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.domain.entities.Ayah
import com.jhw.noorquran.domain.entities.AyahWords
import com.jhw.noorquran.domain.entities.JuzPart
import com.jhw.noorquran.domain.entities.LastRead
import com.jhw.noorquran.domain.entities.QuranScript
import com.jhw.noorquran.domain.entities.QuranTranslation
import com.jhw.noorquran.domain.entities.Surah
import kotlinx.coroutines.flow.Flow

/** Every answer comes from Room when it is there; [refresh] asks the API again and saves what it says. */
interface QuranRepository {
    suspend fun getSurahs(refresh: Boolean = false): ApiResult<List<Surah>>

    /**
     * A whole surah with any number of translations, each in [Ayah.translations] under its key. Only
     * what is not saved yet is asked for, one call per translation.
     */
    suspend fun getAyahs(
        surah: Int,
        script: QuranScript,
        translations: List<QuranTranslation>,
        refresh: Boolean = false,
    ): ApiResult<List<Ayah>>

    /** What the phone has of it, without a call; a translation that is not there is simply missing. Empty: no text. */
    suspend fun getSavedAyahs(surah: Int, script: QuranScript, translations: List<QuranTranslation>): List<Ayah>

    /** The API's own 1:1, which stands above every surah but 1 and 9. */
    suspend fun getBismillah(script: QuranScript): ApiResult<String>

    /** The surahs that can be read without internet in this script with all of these translations. */
    fun observeSavedSurahs(script: QuranScript, translations: List<QuranTranslation>): Flow<List<Int>>

    /** Saves every surah that is not here yet, two calls at a time. Asked again, it goes on where it stopped. */
    suspend fun saveWholeQuran(script: QuranScript, translations: List<QuranTranslation>): ApiResult<Unit>

    suspend fun getJuzParts(juz: Int): ApiResult<List<JuzPart>>

    /** A juz put together from its surahs, never from the API's 500 KB juz call. */
    suspend fun getJuz(
        juz: Int,
        script: QuranScript,
        translations: List<QuranTranslation>,
    ): ApiResult<List<Ayah>>

    suspend fun getWords(surah: Int): ApiResult<List<AyahWords>>
    suspend fun getWords(surah: Int, ayah: Int): ApiResult<AyahWords>

    fun observeLastRead(): Flow<LastRead?>
    suspend fun getLastReadIn(surah: Int): LastRead?
    suspend fun saveLastRead(surah: Int, ayah: Int)
}
