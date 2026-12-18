package com.jhw.noorquran.presentation.service

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.MediaMetadata
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.domain.entities.Track
import com.jhw.noorquran.domain.repository.AudioRepository
import com.jhw.noorquran.domain.repository.QuranRepository
import com.jhw.noorquran.presentation.components.reciterName
import com.jhw.noorquran.presentation.components.trackTitle
import com.jhw.noorquran.utils.PlayQueue
import com.jhw.noorquran.utils.SharedPref
import com.jhw.noorquran.utils.withLanguage

/** Where a queue starts. */
class TrackQueue(val items: List<MediaItem>, val index: Int, val positionMs: Long = 0)

/** Media3's items with what the notification shows: the names belong to the track's own ids. */
class TrackItems(
    private val context: Context,
    private val quranRepository: QuranRepository,
    private val audioRepository: AudioRepository,
    private val sharedPref: SharedPref,
) {
    suspend fun surah(reciterId: Int, surah: Int): ApiResult<TrackQueue> = queue(PlayQueue.surahs(reciterId), surah - 1)

    /** [ayah] 0 and 1 are the beginning, with the bismillah. */
    suspend fun ayahs(reciterId: Int, surah: Int, ayah: Int): ApiResult<TrackQueue> {
        val surahs = quranRepository.getSurahs()
        val count = surahs.data?.find { it.number == surah }?.versesCount
            ?: return ApiResult.Failure(surahs.message ?: ApiError.UNKNOWN)
        val tracks = PlayQueue.ayahs(reciterId, surah, count)
        return queue(tracks, PlayQueue.startOf(tracks, ayah))
    }

    suspend fun queue(tracks: List<Track>, index: Int): ApiResult<TrackQueue> {
        val surahs = quranRepository.getSurahs()
        val bySurah = surahs.data?.associateBy { it.number } ?: return ApiResult.Failure(surahs.message ?: ApiError.UNKNOWN)
        val reciters = audioRepository.getReciters()
        val byId = reciters.data?.associateBy { it.id } ?: return ApiResult.Failure(reciters.message ?: ApiError.UNKNOWN)
        val localized = context.withLanguage(sharedPref.languageTag)
        val items = tracks.map { track ->
            val surah = bySurah[track.surah] ?: return ApiResult.Failure(ApiError.NOT_FOUND)
            val reciter = byId[track.reciterId] ?: return ApiResult.Failure(ApiError.NOT_FOUND)
            item(track, localized.trackTitle(track, surah), localized.reciterName(reciter))
        }
        return ApiResult.Success(TrackQueue(items, index))
    }

    /** What was in the player when the process ended; null: nothing. */
    suspend fun last(): TrackQueue? {
        val track = sharedPref.lastTrack?.let(Track::of) ?: return null
        val ayah = track.ayah
        val answer = when {
            ayah == null -> surah(track.reciterId, track.surah)
            sharedPref.isLastTrackAlone -> queue(listOf(track), 0)
            else -> ayahs(track.reciterId, track.surah, ayah)
        }
        val queue = answer.data ?: return null
        val index = queue.items.indexOfFirst { it.mediaId == track.key }.takeIf { it >= 0 } ?: return null
        return TrackQueue(queue.items, index, sharedPref.lastPositionMs)
    }

    companion object {
        private fun item(track: Track, title: String, reciter: String): MediaItem = playable(track).setMediaMetadata(
            MediaMetadata.Builder().setTitle(title).setArtist(reciter).setIsPlayable(true).setIsBrowsable(false).build()
        ).build()

        /** The reciter is in the uri and in the cache key. */
        @androidx.annotation.OptIn(UnstableApi::class)
        fun playable(track: Track, item: MediaItem? = null): MediaItem.Builder = (item?.buildUpon() ?: MediaItem.Builder())
            .setMediaId(track.key)
            .setUri(TrackLinks.uri(track))
            .setCustomCacheKey(track.source.key)
    }
}
