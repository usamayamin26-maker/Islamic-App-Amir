package com.jhw.noorquran.data.worker

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.jhw.noorquran.analytics.AppAnalytics
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.domain.entities.QuranScript
import com.jhw.noorquran.domain.entities.QuranTranslation
import com.jhw.noorquran.domain.repository.QuranRepository
import com.jhw.noorquran.utils.RateUs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

/**
 * Saves the whole Quran in one script with the chosen translations. Every surah is saved as it comes, so
 * a lost connection, a killed app or a second run only continues.
 */
class SurahDownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params), KoinComponent {

    override suspend fun doWork(): Result {
        val script = QuranScript.entries.find { it.key == inputData.getString(KEY_SCRIPT) } ?: return Result.failure()
        val keys = inputData.getStringArray(KEY_TRANSLATIONS)?.toList().orEmpty()
        val translations = QuranTranslation.entries.filter { it.key in keys }
        // WorkManager can start a waiting worker while the application is still starting. The main thread
        // is free only after Application.onCreate, and with it Koin, is done.
        withContext(Dispatchers.Main) { }
        val answer = get<QuranRepository>().saveWholeQuran(script, translations)
        if (answer.data != null) {
            AppAnalytics.downloadDone()
            get<RateUs>().onSuccess()
            return Result.success()
        }
        Log.w(TAG, "Stopped: ${answer.message}, attempt $runAttemptCount")
        // Without internet the constraint holds it back until there is one: that is no failed attempt of ours.
        val canTryAgain = answer.message == ApiError.NO_INTERNET || runAttemptCount < MAX_ATTEMPTS
        return if (canTryAgain) Result.retry() else Result.failure()
    }

    companion object {
        const val NAME = "whole_quran"
        private const val TAG = "SurahDownloadWorker"
        private const val KEY_SCRIPT = "script"
        private const val KEY_TRANSLATIONS = "translations"
        private const val MAX_ATTEMPTS = 8

        fun input(script: QuranScript, translations: List<QuranTranslation>): Data = workDataOf(
            KEY_SCRIPT to script.key,
            KEY_TRANSLATIONS to translations.map { it.key }.toTypedArray(),
        )
    }
}
