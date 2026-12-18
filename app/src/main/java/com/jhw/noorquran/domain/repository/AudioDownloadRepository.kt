package com.jhw.noorquran.domain.repository

import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.domain.entities.AudioDownload
import java.io.File
import kotlinx.coroutines.flow.Flow

/** Whole surahs on the phone, per reciter. One is loaded at a time, in the order they were asked for. */
interface AudioDownloadRepository {
    /** A row whose file is gone (a restored backup) is left out and forgotten. */
    fun observeDownloads(): Flow<List<AudioDownload>>

    /** The file's size in bytes, from the server itself. */
    suspend fun getSize(reciterId: Int, surah: Int): ApiResult<Long>

    /** NO_SPACE when the phone has no room for [size] bytes. */
    suspend fun start(reciterId: Int, surah: Int, size: Long): ApiResult<Unit>

    /** Cancels it or deletes the file. */
    suspend fun remove(reciterId: Int, surah: Int)

    suspend fun setWifiOnly(isWifiOnly: Boolean)

    /** The finished file, or null. */
    suspend fun getFile(reciterId: Int, surah: Int): File?

    /**
     * For the worker: loads what is waiting. A Failure means "later again"; on the [isLastAttempt] the surah
     * is marked as failed instead.
     */
    suspend fun loadQueue(isLastAttempt: Boolean): ApiResult<Unit>
}
