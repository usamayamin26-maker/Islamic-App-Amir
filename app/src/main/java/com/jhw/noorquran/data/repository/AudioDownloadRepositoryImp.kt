package com.jhw.noorquran.data.repository

import android.util.Log
import com.jhw.noorquran.data.local.dao.DownloadDao
import com.jhw.noorquran.data.local.entities.DownloadEntity
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.data.remote.NetworkClient
import com.jhw.noorquran.domain.entities.AudioDownload
import com.jhw.noorquran.domain.entities.DownloadState
import com.jhw.noorquran.domain.repository.AudioDownloadRepository
import com.jhw.noorquran.domain.repository.AudioRepository
import com.jhw.noorquran.utils.SharedPref
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.timeout
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.contentLength
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readAvailable
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Files are `<root>/<reciterId>/<surah>.mp3`, and `.part` until the last byte is there. [schedule] hands
 * the queue to WorkManager; true: at once with new conditions, false: after what is running.
 */
class AudioDownloadRepositoryImp(
    private val root: File,
    private val networkClient: NetworkClient,
    private val audioRepository: AudioRepository,
    private val downloadDao: DownloadDao,
    private val sharedPref: SharedPref,
    private val schedule: suspend (isNewCondition: Boolean) -> Unit,
    private val freeSpace: () -> Long = { root.apply { mkdirs() }.usableSpace },
) : AudioDownloadRepository {

    private fun file(reciterId: Int, surah: Int) = File(root, "$reciterId/$surah.mp3")
    private fun part(reciterId: Int, surah: Int) = File(root, "$reciterId/$surah.mp3.part")

    override fun observeDownloads(): Flow<List<AudioDownload>> = downloadDao.observeAll().map { rows ->
        val (there, gone) = rows.partition { it.state != DownloadState.COMPLETE || it.isFileThere() }
        gone.forEach { downloadDao.delete(it.reciterId, it.surah) }
        there.map { AudioDownload(it.reciterId, it.surah, it.state, it.downloadedBytes, it.totalBytes, it.error) }
    }.distinctUntilChanged().flowOn(Dispatchers.IO)

    private fun DownloadEntity.isFileThere() = file(reciterId, surah).let { it.exists() && it.length() == totalBytes }

    override suspend fun getFile(reciterId: Int, surah: Int): File? = withContext(Dispatchers.IO) {
        val row = downloadDao.find(reciterId, surah)
        if (row?.state == DownloadState.COMPLETE && row.isFileThere()) file(reciterId, surah) else null
    }

    override suspend fun getSize(reciterId: Int, surah: Int): ApiResult<Long> = withContext(Dispatchers.IO) {
        val link = audioRepository.getSurahLink(surah, reciterId)
        val url = link.data?.url ?: return@withContext ApiResult.Failure(link.message ?: ApiError.UNKNOWN)
        try {
            networkClient.httpClient.prepareGet(url) { header(HttpHeaders.Range, "bytes=0-0") }.execute { response ->
                val size = response.totalLength()
                when {
                    response.status.value in GONE -> ApiResult.Failure(ApiError.NOT_FOUND)
                    response.status.value in 200..299 && size != null -> ApiResult.Success(size)
                    else -> ApiResult.Failure(ApiError.SERVER_UNREACHABLE)
                }
            }
        } catch (e: IOException) {
            Log.w(TAG, "Size: ${e.javaClass.simpleName}")
            ApiResult.Failure(networkError())
        }
    }

    override suspend fun start(reciterId: Int, surah: Int, size: Long): ApiResult<Unit> {
        val saved = downloadDao.find(reciterId, surah)
        if (freeSpace() < size - (saved?.downloadedBytes ?: 0) + RESERVE_BYTES) return ApiResult.Failure(ApiError.NO_SPACE)
        downloadDao.save(
            (saved ?: DownloadEntity(reciterId, surah, DownloadState.QUEUED, 0, size, 0))
                .copy(state = DownloadState.QUEUED, updatedAt = System.currentTimeMillis(), error = null)
        )
        schedule(false)
        return ApiResult.Success(Unit)
    }

    /** A running download notices within half a second that its row is gone, and removes its part itself. */
    override suspend fun remove(reciterId: Int, surah: Int) = withContext(Dispatchers.IO) {
        downloadDao.delete(reciterId, surah)
        file(reciterId, surah).delete()
        part(reciterId, surah).delete()
        Unit
    }

    override suspend fun setWifiOnly(isWifiOnly: Boolean) {
        sharedPref.isWifiOnly = isWifiOnly
        if (downloadDao.next() != null) schedule(true)
    }

    private val loading = Mutex()

    override suspend fun loadQueue(isLastAttempt: Boolean): ApiResult<Unit> = withContext(Dispatchers.IO) {
        loading.withLock { loadAll(isLastAttempt) }
    }

    private suspend fun loadAll(isLastAttempt: Boolean): ApiResult<Unit> {
        while (true) {
            val row = downloadDao.next() ?: break
            val error = load(row) ?: continue
            Log.w(TAG, "Surah ${row.surah} by ${row.reciterId}: $error")
            val isTemporary = error == ApiError.NO_INTERNET || error == ApiError.SERVER_UNREACHABLE && !isLastAttempt
            // The row as it is now: the progress of this attempt stays.
            val now = downloadDao.find(row.reciterId, row.surah) ?: continue
            downloadDao.update(now.copy(state = if (isTemporary) DownloadState.QUEUED else DownloadState.FAILED, error = error))
            if (isTemporary) return ApiResult.Failure(error)
        }
        return ApiResult.Success(Unit)
    }

    /** Null when the surah is done (or no longer wanted), else an ApiError code. */
    private suspend fun load(row: DownloadEntity): String? {
        val link = audioRepository.getSurahLink(row.surah, row.reciterId)
        val url = link.data?.url ?: return link.message ?: ApiError.UNKNOWN
        val error = load(row, url)
        if (error != ApiError.NOT_FOUND) return error
        // The API may know a newer link of the same reciter.
        val newUrl = audioRepository.getSurahLink(row.surah, row.reciterId, refresh = true).data?.url
        return if (newUrl == null || newUrl == url) error else load(row.copy(version = null), newUrl)
    }

    private suspend fun load(row: DownloadEntity, url: String): String? {
        val part = part(row.reciterId, row.surah)
        part.parentFile?.mkdirs()
        val have = if (row.version != null && part.length() <= row.totalBytes) part.length() else 0L
        if (have > 0 && have == row.totalBytes) return finish(row, part)
        return try {
            networkClient.httpClient.prepareGet(url) {
                timeout { requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS }
                header(HttpHeaders.AcceptEncoding, "identity")
                if (have > 0) {
                    header(HttpHeaders.Range, "bytes=$have-")
                    header(HttpHeaders.IfRange, row.version)
                }
            }.execute { response -> save(row, part, have, response) }
        } catch (e: IOException) {
            Log.w(TAG, e.javaClass.simpleName)
            if (freeSpace() < MINIMUM_BYTES) ApiError.NO_SPACE else networkError()
        }
    }

    private suspend fun save(row: DownloadEntity, part: File, have: Long, response: HttpResponse): String? {
        val status = response.status.value
        val total = response.totalLength()
        val from = if (status == PARTIAL) have else 0L
        when {
            status in GONE -> return ApiError.NOT_FOUND
            status == NOT_SATISFIABLE || status == PARTIAL && total != row.totalBytes -> {
                part.delete() // another file than the one we began with: from the start, next time
                return ApiError.SERVER_UNREACHABLE
            }
            status !in 200..299 -> return ApiError.SERVER_UNREACHABLE
            total == null || total <= 0 -> return ApiError.UNKNOWN // nothing to check the file against
            freeSpace() < total - from + MINIMUM_BYTES -> return ApiError.NO_SPACE
        }
        val started = row.copy(
            state = DownloadState.RUNNING,
            downloadedBytes = from,
            totalBytes = requireNotNull(total),
            version = response.headers[HttpHeaders.LastModified],
            error = null,
        )
        if (downloadDao.update(started) == 0) return cancelled(part)
        if (!copy(response.bodyAsChannel(), part, isAppending = from > 0, started)) return cancelled(part)
        return finish(started, part)
    }

    /** False when the row has gone in the meantime. */
    private suspend fun copy(channel: ByteReadChannel, part: File, isAppending: Boolean, row: DownloadEntity): Boolean {
        val buffer = ByteArray(BUFFER_BYTES)
        var bytes = if (isAppending) part.length() else 0L
        var reportedAt = 0L
        FileOutputStream(part, isAppending).use { output ->
            while (true) {
                val count = channel.readAvailable(buffer)
                if (count < 0) break
                output.write(buffer, 0, count)
                bytes += count
                val now = System.currentTimeMillis()
                if (now - reportedAt >= PROGRESS_MS) {
                    reportedAt = now
                    if (downloadDao.setProgress(row.reciterId, row.surah, bytes) == 0) return false
                }
            }
        }
        return downloadDao.setProgress(row.reciterId, row.surah, bytes) > 0
    }

    private suspend fun finish(row: DownloadEntity, part: File): String? {
        if (part.length() != row.totalBytes) {
            if (part.length() > row.totalBytes) part.delete()
            return ApiError.SERVER_UNREACHABLE // shorter: the rest comes with the next attempt
        }
        val file = file(row.reciterId, row.surah)
        if (!part.renameTo(file)) return ApiError.UNKNOWN
        val done = row.copy(state = DownloadState.COMPLETE, downloadedBytes = row.totalBytes, error = null)
        if (downloadDao.update(done) == 0) file.delete()
        return null
    }

    private fun cancelled(part: File): String? {
        part.delete()
        return null
    }

    private fun networkError() = if (networkClient.isOnline()) ApiError.SERVER_UNREACHABLE else ApiError.NO_INTERNET

    /** "bytes 0-0/356480", or the length of a whole answer. */
    private fun HttpResponse.totalLength(): Long? =
        if (status.value == PARTIAL) headers[HttpHeaders.ContentRange]?.substringAfter('/')?.toLongOrNull() else contentLength()

    private companion object {
        const val TAG = "AudioDownloads"
        const val PARTIAL = 206
        const val NOT_SATISFIABLE = 416
        val GONE = setOf(403, 404, 410)
        const val BUFFER_BYTES = 64 * 1024
        const val PROGRESS_MS = 500L

        /** What a download leaves free for the phone, when it is asked for and while it runs. */
        const val RESERVE_BYTES = 100L * 1024 * 1024
        const val MINIMUM_BYTES = 20L * 1024 * 1024
    }
}
