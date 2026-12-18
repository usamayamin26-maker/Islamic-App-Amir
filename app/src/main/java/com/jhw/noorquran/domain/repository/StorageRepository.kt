package com.jhw.noorquran.domain.repository

import com.jhw.noorquran.domain.entities.StorageUse

interface StorageRepository {
    suspend fun getUse(): StorageUse

    /** Hadith, tafsir, word meanings, duas and the 99 Names; never what the user made or downloaded. */
    suspend fun clearTexts()
}
