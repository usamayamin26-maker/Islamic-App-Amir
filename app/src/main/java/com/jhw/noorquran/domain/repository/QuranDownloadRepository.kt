package com.jhw.noorquran.domain.repository

import com.jhw.noorquran.domain.entities.QuranScript
import com.jhw.noorquran.domain.entities.QuranTranslation
import kotlinx.coroutines.flow.Flow

/** What the download is doing; how far it is says [QuranRepository.observeSavedSurahs]. */
enum class QuranDownloadStatus { IDLE, WAITING, RUNNING, FAILED }

/** The whole Quran for reading without internet. It starts only when the person asks, and goes on without the app. */
interface QuranDownloadRepository {
    fun observeStatus(): Flow<QuranDownloadStatus>
    fun start(script: QuranScript, translations: List<QuranTranslation>)
    fun cancel()
}
