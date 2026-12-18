package com.jhw.noorquran.data.repository

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkRequest
import com.jhw.noorquran.data.worker.SurahDownloadWorker
import com.jhw.noorquran.domain.entities.QuranScript
import com.jhw.noorquran.domain.entities.QuranTranslation
import com.jhw.noorquran.domain.repository.QuranDownloadRepository
import com.jhw.noorquran.domain.repository.QuranDownloadStatus
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class QuranDownloadRepositoryImp(private val context: Context) : QuranDownloadRepository {

    private val workManager get() = WorkManager.getInstance(context)

    override fun observeStatus(): Flow<QuranDownloadStatus> =
        workManager.getWorkInfosForUniqueWorkFlow(SurahDownloadWorker.NAME).map { infos ->
            when (infos.firstOrNull()?.state) {
                WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> QuranDownloadStatus.WAITING
                WorkInfo.State.RUNNING -> QuranDownloadStatus.RUNNING
                WorkInfo.State.FAILED -> QuranDownloadStatus.FAILED
                WorkInfo.State.SUCCEEDED, WorkInfo.State.CANCELLED, null -> QuranDownloadStatus.IDLE
            }
        }.distinctUntilChanged()

    /** A new choice of translation replaces the running download; what is saved stays saved. */
    override fun start(script: QuranScript, translations: List<QuranTranslation>) {
        val request = OneTimeWorkRequestBuilder<SurahDownloadWorker>()
            .setInputData(SurahDownloadWorker.input(script, translations))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.LINEAR, WorkRequest.MIN_BACKOFF_MILLIS, TimeUnit.MILLISECONDS)
            .build()
        workManager.enqueueUniqueWork(SurahDownloadWorker.NAME, ExistingWorkPolicy.REPLACE, request)
    }

    override fun cancel() {
        workManager.cancelUniqueWork(SurahDownloadWorker.NAME)
    }
}
