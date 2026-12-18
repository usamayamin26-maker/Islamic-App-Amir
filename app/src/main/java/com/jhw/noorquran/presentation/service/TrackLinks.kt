package com.jhw.noorquran.presentation.service

import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.ResolvingDataSource
import com.jhw.noorquran.BuildConfig
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.data.remote.map
import com.jhw.noorquran.domain.entities.Track
import com.jhw.noorquran.domain.repository.AudioDownloadRepository
import com.jhw.noorquran.domain.repository.AudioRepository
import java.io.InterruptedIOException
import kotlinx.coroutines.runBlocking

/**
 * From a track to its sound: the downloaded file, or the API's link of exactly this reciter. Without one
 * there is an error; no other reciter is ever tried.
 *
 * The queue holds only [uri]s of our own, and the player asks here when it is about to load one.
 */
@OptIn(UnstableApi::class)
class TrackLinks(
    private val audioRepository: AudioRepository,
    private val downloadRepository: AudioDownloadRepository,
) : ResolvingDataSource.Resolver {

    suspend fun find(track: Track, refresh: Boolean = false): ApiResult<String> {
        val source = track.source
        val ayah = source.ayah
        if (ayah == null) {
            downloadRepository.getFile(source.reciterId, source.surah)?.let { return ApiResult.Success(Uri.fromFile(it).toString()) }
            return audioRepository.getSurahLink(source.surah, source.reciterId, refresh).map { it.url }
        }
        val links = audioRepository.getAyahLinks(source.surah, source.reciterId, refresh)
        val all = links.data ?: return ApiResult.Failure(links.message ?: ApiError.UNKNOWN)
        val link = all.find { it.ayah == ayah && it.reciterId == source.reciterId }
        return if (link == null) ApiResult.Failure(ApiError.NOT_FOUND) else ApiResult.Success(link.url)
    }

    /** On the player's loading thread. */
    override fun resolveDataSpec(dataSpec: DataSpec): DataSpec {
        val track = trackOf(dataSpec.uri) ?: return dataSpec
        val link = try {
            runBlocking { find(track) }
        } catch (_: InterruptedException) {
            throw InterruptedIOException() // the player has moved on
        }
        val url = link.data ?: throw LinkException(link.message ?: ApiError.UNKNOWN)
        if (BuildConfig.DEBUG) Log.d(TAG, "${track.key} is $url")
        return dataSpec.withUri(url.toUri())
    }

    /** [code] is an ApiError code. */
    class LinkException(val code: String) : DataSourceException(
        if (code == ApiError.NOT_FOUND) PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND
        else PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
    )

    companion object {
        private const val TAG = "TrackLinks"
        private const val SCHEME = "noor"

        fun uri(track: Track): Uri = Uri.Builder().scheme(SCHEME).authority("audio").appendPath(track.key).build()

        fun trackOf(uri: Uri): Track? = if (uri.scheme == SCHEME) uri.lastPathSegment?.let(Track::of) else null
    }
}
