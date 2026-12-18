package com.jhw.noorquran.presentation.service

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.mp3.Mp3Extractor
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.jhw.noorquran.BuildConfig
import com.jhw.noorquran.R
import com.jhw.noorquran.analytics.AnalyticsProblem
import com.jhw.noorquran.analytics.AppAnalytics
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.domain.entities.Track
import com.jhw.noorquran.domain.repository.Sleep
import com.jhw.noorquran.presentation.listen.PlayerActivity
import com.jhw.noorquran.utils.NetworkMonitor
import com.jhw.noorquran.utils.SharedPref
import com.jhw.noorquran.utils.isInternetAvailable
import com.jhw.noorquran.utils.withFixedFontScale
import com.jhw.noorquran.utils.withLanguage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.core.context.GlobalContext

/**
 * The one player: whole surahs and ayah by ayah, with the app closed and the screen off. Media3 does the
 * notification, the lock screen and the headset buttons; the player itself the audio focus and unplugged
 * headphones. What is played comes from [TrackLinks] only.
 */
@OptIn(UnstableApi::class)
class PlayerService : MediaSessionService() {

    private val shared: PlayerSession by inject()
    private val sharedPref: SharedPref by inject()
    private val links: TrackLinks by inject()
    private val trackItems: TrackItems by inject()
    private val cache: Cache by inject()
    private val networkMonitor: NetworkMonitor by inject()

    private lateinit var player: ExoPlayer
    private var session: MediaSession? = null
    private var extending: Job? = null

    /** Links that were asked for anew after a 404; once each is enough. */
    private val renewed = mutableSetOf<Track>()

    private val track: Track? get() = player.currentMediaItem?.mediaId?.let(Track::of)

    /**
     * The notification's texts are in the app's language. The app's one SharedPref: Koin started in
     * BaseApp.onCreate, before any service, and a new instance would read the file again on the main thread.
     */
    override fun attachBaseContext(base: Context) =
        super.attachBaseContext(base.withFixedFontScale().withLanguage(GlobalContext.get().get<SharedPref>().languageTag))

    override fun onCreate() {
        super.onCreate()
        player = buildPlayer()
        player.addListener(Listener())
        session = MediaSession.Builder(this, player)
            .setSessionActivity(PlayerActivity.pendingIntent(this))
            .setCallback(Callback())
            .build()
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).setChannelName(R.string.player_channel).build()
                .apply { setSmallIcon(R.drawable.ic_headphones) }
        )
        shared.error.value = null
        lifecycleScope.launch { shared.sleep.collectLatest(::sleep) }
        lifecycleScope.launch {
            shared.continuesNextSurah.collect {
                updateEnd()
                extendQueue()
            }
        }
        lifecycleScope.launch {
            networkMonitor.isOnline.collect { if (it) goOnAfterLostNetwork() }
        }
        lifecycleScope.launch { restore() }
    }

    private fun buildPlayer(): ExoPlayer {
        val http = DefaultHttpDataSource.Factory().setConnectTimeoutMs(CONNECT_MS).setReadTimeoutMs(READ_MS)
        // Only what comes over the network goes through the cache; a downloaded file is read directly.
        val cached = CacheDataSource.Factory().setCache(cache).setUpstreamDataSourceFactory(http)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        val sources = ResolvingDataSource.Factory(DefaultDataSource.Factory(this, cached), links)
        // The files' own tags stay out: they carry another site's picture, and names that are not checked.
        val extractors = DefaultExtractorsFactory()
            .setMp3ExtractorFlags(Mp3Extractor.FLAG_DISABLE_ID3_METADATA)
            .setConstantBitrateSeekingEnabled(true)
        return ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(sources, extractors).setLoadErrorHandlingPolicy(Retries()))
            // Speech: another app's short sound pauses the recitation instead of talking over it.
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
            .apply { setPlaybackSpeed(sharedPref.playbackSpeed) }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /** Swiped away: what plays goes on, what is paused or stuck ends. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val goesOn = player.playWhenReady && player.playbackState in setOf(Player.STATE_BUFFERING, Player.STATE_READY)
        if (!goesOn) {
            player.stop()
            player.clearMediaItems()
            stopSelf()
        }
    }

    override fun onDestroy() {
        shared.sleep.value = Sleep.Off
        session?.release()
        session = null
        player.release()
        super.onDestroy()
    }

    // ---- the queue ----

    /** The process was killed: back to the same place, paused. */
    private suspend fun restore() {
        val queue = trackItems.last()
        if (queue == null) {
            sharedPref.lastTrack = null
            return
        }
        if (player.mediaItemCount == 0) player.setMediaItems(queue.items, queue.index, queue.positionMs)
    }

    private fun remember() {
        val track = track
        sharedPref.lastTrack = track?.key
        sharedPref.lastPositionMs = player.currentPosition
        sharedPref.isLastTrackAlone = player.mediaItemCount == 1
    }

    /** The reader goes on: the next surah joins the queue before the last ayahs are reached. */
    private fun extendQueue() {
        val last = player.lastTrack() ?: return
        val isNear = player.currentMediaItemIndex >= player.mediaItemCount - AHEAD
        val isNeeded = shared.continuesNextSurah.value && !last.isWholeSurah && player.mediaItemCount > 1 && isNear
        if (!isNeeded || last.surah == LAST_SURAH || extending?.isActive == true) return
        extending = lifecycleScope.launch {
            val more = trackItems.ayahs(last.reciterId, last.surah + 1, 1).data ?: return@launch
            // Another queue may have come in the meantime.
            if (player.lastTrack() == last) player.addMediaItems(more.items)
        }
    }

    private fun Player.lastTrack(): Track? =
        if (mediaItemCount == 0) null else Track.of(getMediaItemAt(mediaItemCount - 1).mediaId)

    private fun trackAt(index: Int): Track? =
        if (index in 0 until player.mediaItemCount) Track.of(player.getMediaItemAt(index).mediaId) else null

    /** Whether the player has to stop after the current item. */
    private fun updateEnd() {
        val isLastOfSurah = trackAt(player.currentMediaItemIndex + 1)?.surah != track?.surah
        val stops = shared.sleep.value == Sleep.EndOfSurah ||
            !shared.continuesNextSurah.value && player.repeatMode == Player.REPEAT_MODE_OFF
        player.pauseAtEndOfMediaItems = isLastOfSurah && stops
    }

    /** A surah is over: paused at its beginning, so "Play" plays it again. */
    private fun rewind() {
        val surah = track?.surah ?: return
        val first = (0 until player.mediaItemCount).first { trackAt(it)?.surah == surah }
        player.pause()
        player.seekTo(first, 0)
        if (shared.sleep.value == Sleep.EndOfSurah) shared.sleep.value = Sleep.Off
    }

    private suspend fun sleep(sleep: Sleep) {
        updateEnd()
        if (sleep !is Sleep.After) return
        delay(sleep.at - SystemClock.elapsedRealtime())
        player.pause()
        shared.sleep.value = Sleep.Off
    }

    // ---- errors ----

    private fun onError(error: PlaybackException) {
        val causes = generateSequence<Throwable>(error) { it.cause }.take(MAX_CAUSES).toList()
        val status = causes.filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()?.responseCode
        val track = track
        if (status in GONE && track != null && renewed.add(track)) {
            lifecycleScope.launch {
                links.find(track, refresh = true)
                player.prepare()
            }
            return
        }
        val code = causes.filterIsInstance<TrackLinks.LinkException>().firstOrNull()?.code ?: when {
            status in GONE -> ApiError.NOT_FOUND
            error.errorCode !in NETWORK_ERRORS -> ApiError.UNKNOWN
            isInternetAvailable() -> ApiError.SERVER_UNREACHABLE
            else -> ApiError.NO_INTERNET
        }
        logIt("$code at ${track?.key} (${error.errorCodeName})")
        // Not the network's doing: a file or decoder problem worth a report.
        if (code == ApiError.UNKNOWN) AppAnalytics.handledError(AnalyticsProblem.PLAYER, error)
        shared.error.value = code
    }

    /** What the lost connection has stopped goes on by itself; what the person has paused does not. */
    private fun goOnAfterLostNetwork() {
        val wasLost = shared.error.value in setOf(ApiError.NO_INTERNET, ApiError.SERVER_UNREACHABLE)
        if (wasLost && player.playWhenReady) player.prepare()
    }

    private inner class Listener : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            logIt("Now ${track?.key}, ${player.duration} ms, buffered ${player.totalBufferedDuration} ms")
            updateEnd()
            extendQueue()
            remember()
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            updateEnd()
            if (timeline.isEmpty) {
                remember()
                shared.sleep.value = Sleep.Off
                shared.error.value = null
                stopSelf()
            }
        }

        override fun onRepeatModeChanged(repeatMode: Int) = updateEnd()

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            logIt("${if (playWhenReady) "Play" else "Pause"} ${track?.key}, reason $reason")
            if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) rewind()
            remember()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) rewind()
            if (playbackState == Player.STATE_READY) {
                shared.error.value = null
                logIt("Plays ${track?.key}, ${player.duration} ms")
            }
        }

        override fun onPlayerError(error: PlaybackException) = onError(error)
    }

    /** A reciter who has no such link is asked once, not four times. */
    private class Retries : DefaultLoadErrorHandlingPolicy() {
        override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
            val isFinal = generateSequence<Throwable>(loadErrorInfo.exception) { it.cause }.take(MAX_CAUSES)
                .any { it is TrackLinks.LinkException && it.code == ApiError.NOT_FOUND }
            return if (isFinal) C.TIME_UNSET else super.getRetryDelayMsFor(loadErrorInfo)
        }
    }

    private inner class Callback : MediaSession.Callback {
        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult =
            if (controller.packageName == packageName || controller.isTrusted) super.onConnect(session, controller)
            else MediaSession.ConnectionResult.reject()

        /** A controller sends ids without the uris; anything that is no track of ours is refused. */
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
        ): ListenableFuture<List<MediaItem>> = Futures.immediateFuture(
            mediaItems.mapNotNull { item -> Track.of(item.mediaId)?.let { TrackItems.playable(it, item).build() } }
        )

        /** "Play" on a headset or in the notification after the process was killed. */
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            isForPlayback: Boolean,
        ): ListenableFuture<MediaItemsWithStartPosition> {
            val future = SettableFuture.create<MediaItemsWithStartPosition>()
            lifecycleScope.launch {
                val queue = trackItems.last()
                if (queue == null) future.setException(UnsupportedOperationException("Nothing to resume")) else {
                    future.set(MediaItemsWithStartPosition(queue.items, queue.index, queue.positionMs))
                }
            }
            return future
        }
    }

    /** What somebody listens to stays out of a release build's log. */
    private fun logIt(msg: String) {
        if (BuildConfig.DEBUG) Log.d(TAG, msg)
    }

    private companion object {
        const val TAG = "PlayerService"
        const val CONNECT_MS = 20_000
        const val READ_MS = 30_000
        const val LAST_SURAH = 114
        const val AHEAD = 4
        const val MAX_CAUSES = 8
        val GONE = setOf(403, 404, 410)
        val NETWORK_ERRORS = setOf(
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
        )
    }
}
