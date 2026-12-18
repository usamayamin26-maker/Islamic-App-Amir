package com.jhw.noorquran.data.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.jhw.noorquran.presentation.service.PrayerAlarmScheduler
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

/**
 * Keeps 14 days of alerts planned while nobody opens the app, and this month and the next on the phone.
 * The daily one runs without internet too; what it misses then is asked for as soon as there is internet.
 */
class PrayerRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params), KoinComponent {

    override suspend fun doWork(): Result {
        // See SurahDownloadWorker: Koin is ready once the main thread is free.
        withContext(Dispatchers.Main) { }
        get<PrayerAlarmScheduler>().plan()
        return Result.success()
    }

    companion object {
        private const val DAILY = "prayer_alerts_daily"
        private const val ONCE = "prayer_times_missing"

        fun scheduleDaily(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                DAILY,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<PrayerRefreshWorker>(1, TimeUnit.DAYS).build(),
            )
        }

        /** A minute's pause: when the server does not answer, this is not asked again at once. */
        fun runWhenOnline(context: Context) {
            val request = OneTimeWorkRequestBuilder<PrayerRefreshWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setInitialDelay(1, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(ONCE, ExistingWorkPolicy.KEEP, request)
        }
    }
}
