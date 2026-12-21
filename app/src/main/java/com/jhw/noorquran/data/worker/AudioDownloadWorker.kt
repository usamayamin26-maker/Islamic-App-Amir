package com.jhw.noorquran.data.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkRequest
import androidx.work.WorkerParameters
import com.jhw.noorquran.analytics.AppAnalytics
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.domain.repository.AudioDownloadRepository
import com.jhw.noorquran.utils.RateUs
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

/** Empties the queue in the `downloads` table. Stopped by Android or by a lost network, it goes on where it was. */
class AudioDownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params), KoinComponent {

    override suspend fun doWork(): Result {
        withContext(Dispatchers.Main) { } // after Application.onCreate: see SurahDownloadWorker
        val answer = get<AudioDownloadRepository>().loadQueue(isLastAttempt = runAttemptCount >= MAX_ATTEMPTS)
        if (answer.message == null) {
            AppAnalytics.downloadDone()
            get<RateUs>().onSuccess()
        }
        return if (answer.message == null || answer.message == ApiError.UNKNOWN) Result.success() else Result.retry()
    }

    companion object {
        private const val NAME = "audio_download"
        private const val MAX_ATTEMPTS = 6

        /** While one is running, the new wish waits behind it; otherwise it starts without an old pause. */
        suspend fun schedule(context: Context, isWifiOnly: Boolean, isNewCondition: Boolean) {
            val manager = WorkManager.getInstance(context)
            val isRunning = manager.getWorkInfosForUniqueWorkFlow(NAME).first().any { it.state == WorkInfo.State.RUNNING }
            val network = if (isWifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
            val request = OneTimeWorkRequestBuilder<AudioDownloadWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(network).build())
                .setBackoffCriteria(BackoffPolicy.LINEAR, WorkRequest.MIN_BACKOFF_MILLIS, TimeUnit.MILLISECONDS)
                .build()
            val policy = if (isRunning && !isNewCondition) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.REPLACE
            manager.enqueueUniqueWork(NAME, policy, request)
        }
    }
}
