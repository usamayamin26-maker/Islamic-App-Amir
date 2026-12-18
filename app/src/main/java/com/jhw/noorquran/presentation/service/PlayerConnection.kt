package com.jhw.noorquran.presentation.service

import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.jhw.noorquran.analytics.AnalyticsProblem
import com.jhw.noorquran.analytics.AppAnalytics
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.data.remote.ApiResult
import com.jhw.noorquran.domain.entities.AyahId
import com.jhw.noorquran.domain.entities.Reciter
import com.jhw.noorquran.domain.entities.Surah
import com.jhw.noorquran.domain.entities.Track
import com.jhw.noorquran.domain.repository.AudioPlayer
import com.jhw.noorquran.domain.repository.AudioRepository
import com.jhw.noorquran.domain.repository.PlayerState
import com.jhw.noorquran.domain.repository.QuranRepository
import com.jhw.noorquran.domain.repository.Sleep
import com.jhw.noorquran.utils.PlayQueue
import com.jhw.noorquran.utils.SharedPref
import kotlin.coroutines.resume
import kotlin.math.max
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Holds Media3's controller while a screen that observes this is visible, and only once there is something
 * to play: the service is not started for nothing, and nothing keeps it alive when the app is gone.
 */
@OptIn(UnstableApi::class)
class PlayerConnection(
    private val context: Context,
    private val shared: PlayerSession,
    private val trackItems: TrackItems,
    private val quranRepository: QuranRepository,
    private val audioRepository: AudioRepository,
    private val sharedPref: SharedPref,
) : AudioPlayer, DefaultLifecycleObserver {

    private val scope = MainScope()
    private val _state = MutableStateFlow(PlayerState())
    override val state: StateFlow<PlayerState> = _state.asStateFlow()
    override val sleep: StateFlow<Sleep> = shared.sleep.asStateFlow()
    override val continuesNextSurah: StateFlow<Boolean> = shared.continuesNextSurah.asStateFlow()

    private var controller: MediaController? = null
    private var connecting: ListenableFuture<MediaController>? = null
    private var visibleScreens = 0
    private var ticker: Job? = null
    private var starting: Job? = null

    /** The command that could not even begin, for "try again". */
    private var failedStart: (() -> Unit)? = null

    private var surahs: Map<Int, Surah> = emptyMap()
    private var reciters: Map<Int, Reciter> = emptyMap()

    init {
        scope.launch { shared.error.collect { publish() } }
    }

    // ---- connection ----

    override fun onStart(owner: LifecycleOwner) {
        visibleScreens++
        if (controller == null && sharedPref.lastTrack != null) scope.launch { connect() }
        controller?.let(::publish)
    }

    override fun onStop(owner: LifecycleOwner) {
        visibleScreens--
        if (visibleScreens == 0) release()
    }

    private fun release() {
        ticker?.cancel()
        val future = connecting
        // Cleared first: Media3 calls onDisconnected inside release(), and that must not look like the
        // service dropping us, which would empty the state (the player screen would close on its return).
        connecting = null
        controller = null
        future?.let(MediaController::releaseFuture)
    }

    private suspend fun connect(): MediaController? {
        controller?.let { return it }
        val future = connecting ?: MediaController.Builder(
            context, SessionToken(context, ComponentName(context, PlayerService::class.java))
        ).setListener(object : MediaController.Listener {
            override fun onDisconnected(controller: MediaController) {
                if (this@PlayerConnection.controller !== controller) return
                release()
                _state.value = PlayerState()
            }
        }).buildAsync().also { connecting = it }
        val connected = suspendCancellableCoroutine { waiting ->
            future.addListener({
                val result = try {
                    future.get()
                } catch (e: Exception) {
                    Log.w(TAG, "No connection to the player", e)
                    AppAnalytics.handledError(AnalyticsProblem.PLAYER, e)
                    null
                }
                if (waiting.isActive) waiting.resume(result)
            }, ContextCompat.getMainExecutor(context))
        }
        if (connected == null) {
            if (connecting === future) connecting = null
            return null
        }
        if (connecting !== future) {
            // The screens let go (release) or a newer connection replaced this one while it was on its way: nobody
            // holds it, so it is released here instead of staying bound to the service.
            if (connected !== controller) connected.release()
            return controller
        }
        if (controller == null) {
            controller = connected
            connected.addListener(object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) = publish()
            })
            publish()
        }
        return controller
    }

    // ---- state ----

    private fun publish() {
        controller?.let(::publish)
    }

    private fun publish(player: MediaController) {
        val track = player.currentMediaItem?.mediaId?.let(Track::of)
        if (track == null) {
            // A start that is still under way, or that failed, shows its own state.
            // With a last track the service has just begun and is about to put it back.
            val isRestoring = sharedPref.lastTrack != null
            if (starting?.isActive != true && failedStart == null && !isRestoring) _state.value = PlayerState()
            return
        }
        if (starting?.isActive == true || failedStart != null) return
        val error = shared.error.value
        _state.value = PlayerState(
            track = track,
            surah = surahs[track.surah],
            reciter = reciters[track.reciterId],
            isPlaying = !Util.shouldShowPlayButton(player) && error == null,
            isBuffering = error == null && player.playWhenReady && player.playbackState == Player.STATE_BUFFERING,
            error = error,
            positionMs = max(0, player.currentPosition),
            bufferedMs = max(0, player.bufferedPosition),
            durationMs = player.duration.takeIf { it != C.TIME_UNSET } ?: 0,
            speed = player.playbackParameters.speed,
            isRepeating = player.repeatMode == Player.REPEAT_MODE_ONE,
            hasPrevious = player.hasPreviousMediaItem(),
            hasNext = player.hasNextMediaItem(),
        )
        if (surahs[track.surah] == null || reciters[track.reciterId] == null) loadNames()
        tick(player)
    }

    private var namesJob: Job? = null

    private fun loadNames() {
        if (namesJob?.isActive == true) return
        namesJob = scope.launch {
            rememberNames()
            if (surahs.isNotEmpty() && reciters.isNotEmpty()) publish()
        }
    }

    private suspend fun rememberNames() {
        quranRepository.getSurahs().data?.let { all -> surahs = all.associateBy { it.number } }
        audioRepository.getReciters().data?.let { all -> reciters = all.associateBy { it.id } }
    }

    private fun tick(player: MediaController) {
        if (ticker?.isActive == true || !player.isPlaying) return
        ticker = scope.launch {
            while (controller != null && player.isPlaying) {
                delay(TICK_MS)
                if (controller != null) _state.value = _state.value.copy(
                    positionMs = max(0, player.currentPosition), bufferedMs = max(0, player.bufferedPosition)
                )
            }
        }
    }

    // ---- commands ----

    override fun playSurah(reciterId: Int, surah: Int) =
        start(Track(reciterId, surah)) { trackItems.surah(reciterId, surah) }

    override fun playAyahs(reciterId: Int, from: AyahId) =
        start(PlayQueue.first(reciterId, from.surah, from.ayah)) { trackItems.ayahs(reciterId, from.surah, from.ayah) }

    override fun playAyah(reciterId: Int, id: AyahId) = Track(reciterId, id.surah, id.ayah).let { track ->
        start(track) { trackItems.queue(listOf(track), 0) }
    }

    /** [track] is shown at once; without its names or links the error stands in its place. */
    private fun start(track: Track, plays: Boolean = true, load: suspend () -> ApiResult<TrackQueue>) {
        starting?.cancel()
        failedStart = null
        shared.error.value = null
        // The old voice is silent before the new name is shown.
        controller?.let { if (plays) it.pause() }
        _state.value = PlayerState(
            track = track, surah = surahs[track.surah], reciter = reciters[track.reciterId],
            isPlaying = plays, isBuffering = plays, speed = sharedPref.playbackSpeed,
        )
        // While the bismillah is loaded or heard, the surah's own links are already on their way.
        if (track.ayah == 0) scope.launch { audioRepository.getAyahLinks(track.surah, track.reciterId) }
        val job = scope.launch {
            rememberNames()
            _state.value = _state.value.copy(surah = surahs[track.surah], reciter = reciters[track.reciterId])
            val answer = load()
            val queue = answer.data
            val player = if (queue == null) null else connect()
            starting = null
            if (queue == null || player == null) {
                failedStart = { start(track, true, load) }
                _state.value = _state.value.copy(
                    isPlaying = false, isBuffering = false, error = answer.message ?: ApiError.UNKNOWN
                )
                return@launch
            }
            player.setMediaItems(queue.items, queue.index, queue.positionMs)
            player.repeatMode = Player.REPEAT_MODE_OFF
            player.setPlaybackSpeed(sharedPref.playbackSpeed)
            player.prepare()
            if (plays) {
                player.play()
                AppAnalytics.audioStarted(track.reciterId)
            }
            publish()
        }
        if (job.isActive) starting = job
    }

    override fun toggle() {
        failedStart?.let { return it() }
        withPlayer { player ->
            if (shared.error.value != null || player.playbackState == Player.STATE_IDLE) player.prepare()
            if (shared.error.value != null || Util.shouldShowPlayButton(player)) {
                shared.error.value = null
                player.play()
            } else player.pause()
        }
    }

    override fun next() = withPlayer { it.move { seekToNextMediaItem() } }

    override fun previous() = withPlayer { it.move { seekToPrevious() } }

    /** After an error the player has stopped: another item is a new try. */
    private fun MediaController.move(step: MediaController.() -> Unit) {
        val hadError = shared.error.value != null
        step()
        if (hadError) {
            shared.error.value = null
            prepare()
        }
    }

    override fun seekTo(positionMs: Long) = withPlayer { it.seekTo(positionMs) }

    override fun setSpeed(speed: Float) {
        sharedPref.playbackSpeed = speed
        withPlayer { it.setPlaybackSpeed(speed) }
    }

    override fun setRepeating(isRepeating: Boolean) = withPlayer {
        it.repeatMode = if (isRepeating) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    override fun setSleep(sleep: Sleep) {
        shared.sleep.value = sleep
    }

    override fun setContinuesNextSurah(continues: Boolean) {
        sharedPref.continuesNextSurah = continues
        shared.continuesNextSurah.value = continues
    }

    override fun changeReciter(reciterId: Int) {
        val track = _state.value.track ?: return
        if (track.reciterId == reciterId) return
        val player = controller
        val queue = if (player == null) emptyList() else (0 until player.mediaItemCount).mapNotNull { Track.of(player.getMediaItemAt(it).mediaId) }
        val index = player?.currentMediaItemIndex ?: 0
        // An error is why one changes the reciter, so it plays then too.
        val plays = _state.value.isPlaying || _state.value.error != null
        val changed = track.copy(reciterId = reciterId)
        if (queue.isEmpty() || Track.of(queue[index].key)?.surah != track.surah) {
            // The first start has failed: there is no queue to change.
            if (track.isWholeSurah) playSurah(reciterId, track.surah) else {
                playAyahs(reciterId, AyahId(track.surah, track.ayah ?: 1))
            }
            return
        }
        start(changed, plays) { trackItems.queue(PlayQueue.withReciter(queue, reciterId), index) }
    }

    override fun stop() {
        starting?.cancel()
        starting = null
        failedStart = null
        sharedPref.lastTrack = null
        _state.value = PlayerState()
        withPlayer {
            it.stop()
            it.clearMediaItems()
        }
    }

    private fun withPlayer(action: (MediaController) -> Unit) {
        val player = controller
        if (player != null) action(player) else if (sharedPref.lastTrack != null) scope.launch { connect()?.let(action) }
    }

    private companion object {
        const val TAG = "PlayerConnection"
        const val TICK_MS = 500L
    }
}
