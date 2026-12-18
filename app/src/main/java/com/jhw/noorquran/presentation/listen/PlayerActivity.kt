package com.jhw.noorquran.presentation.listen

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.SystemClock
import android.view.LayoutInflater
import android.view.View
import androidx.activity.addCallback
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.slider.Slider
import com.jhw.noorquran.R
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.databinding.ActivityPlayerBinding
import com.jhw.noorquran.domain.repository.AudioPlayer
import com.jhw.noorquran.domain.repository.PlayerState
import com.jhw.noorquran.domain.repository.Sleep
import com.jhw.noorquran.presentation.MainActivity
import com.jhw.noorquran.presentation.Screens
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.audioError
import com.jhw.noorquran.presentation.components.formatDuration
import com.jhw.noorquran.presentation.components.formatSpeed
import com.jhw.noorquran.presentation.components.isArabicScript
import com.jhw.noorquran.presentation.components.reciterName
import com.jhw.noorquran.presentation.components.trackTitle
import com.jhw.noorquran.presentation.service.PlayerConnection
import com.jhw.noorquran.utils.expandTouchTarget
import com.jhw.noorquran.utils.applySystemBarInsets
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.setTextIfNew
import com.jhw.noorquran.utils.visibleIf
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

/** What is in the player, in full. It closes when nothing is left to show. */
class PlayerActivity : BaseActivity<ActivityPlayerBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityPlayerBinding = ActivityPlayerBinding::inflate
    override val applyDefaultInsets: Boolean = false
    override val darkStatusBarContent: Boolean = true

    private val connection: PlayerConnection by inject()
    private val player: AudioPlayer get() = connection
    private var sleepSheet: BottomSheetDialog? = null
    private var isSeeking = false
    private var hasTrack = false

    override fun setupViews(): Unit = with(binding) {
        sky.keepClearOf(content)
        lifecycle.addObserver(connection)
        content.applySystemBarInsets()
        // The ground at the foot is the night's, whatever the phone's own mode.
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = false
        backButton.root.imageTintList = ColorStateList.valueOf(getColor(R.color.on_brand))
        listOf(backButton.root, sleep, speed, previous, next, repeat, reciter).forEach { it.expandTouchTarget() }
        backButton.root.onClick { close() }
        onBackPressedDispatcher.addCallback(this@PlayerActivity) { close() }
        sleep.onClick { showSleepSheet() }
        reciter.onClick { openReciters() }
        error.onClick { if (player.state.value.error == ApiError.NOT_FOUND) openReciters() else player.toggle() }
        toggle.onClick(0) { player.toggle() }
        previous.onClick(0) { player.previous() }
        next.onClick(0) { player.next() }
        repeat.onClick(0) { player.setRepeating(!player.state.value.isRepeating) }
        speed.onClick(0) {
            player.setSpeed(SPEEDS[(SPEEDS.indexOf(player.state.value.speed) + 1) % SPEEDS.size])
        }
        setupSeek()
    }

    private fun setupSeek() = with(binding) {
        seek.addOnChangeListener { _, value, isFromUser ->
            if (isFromUser) position.text = formatDuration((value * player.state.value.durationMs).toLong())
            // With TalkBack or keys there is no touch that ends.
            if (isFromUser && !isSeeking) player.seekTo((value * player.state.value.durationMs).toLong())
        }
        seek.addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) {
                isSeeking = true
            }

            override fun onStopTrackingTouch(slider: Slider) {
                isSeeking = false
                player.seekTo((slider.value * player.state.value.durationMs).toLong())
            }
        })
    }

    override fun observeState() {
        player.state.collectState(::show)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                player.sleep.collect { showSleep(it) }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    showSleep(player.sleep.value)
                    delay(SLEEP_TICK_MS)
                }
            }
        }
        // Opened from an old notification with nothing behind it any more.
        lifecycleScope.launch {
            delay(EMPTY_LIMIT_MS)
            if (!hasTrack) close()
        }
    }

    private fun show(state: PlayerState) = with(binding) {
        val track = state.track
        if (track == null) {
            if (hasTrack) close()
            return
        }
        hasTrack = true
        val surah = state.surah
        surahArabic.setTextIfNew(surah?.nameArabic.orEmpty())
        val title = surah?.let { trackTitle(track, it) }.orEmpty()
        surahTitle.setTextIfNew(title)
        // In Urdu and Arabic the big name already is the title.
        surahTitle.visibility = if (isArabicScript() && track.ayahId == null) View.GONE else View.VISIBLE
        reciterName.setTextIfNew(state.reciter?.let(::reciterName).orEmpty())
        error.visibleIf(state.error != null)
        state.error?.let { error.setTextIfNew(audioError(it)) }

        toggle.setImageResource(if (state.isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
        toggle.contentDescription = getString(if (state.isPlaying) R.string.audio_pause else R.string.action_play)
        buffering.visibleIf(state.isBuffering)
        speed.setTextIfNew(formatSpeed(state.speed))
        speed.contentDescription = "${getString(R.string.audio_speed)} ${formatSpeed(state.speed)}"
        repeat.imageTintList = ColorStateList.valueOf(getColor(if (state.isRepeating) R.color.accent else R.color.on_brand))
        repeat.isSelected = state.isRepeating
        listOf(previous to true, next to state.hasNext).forEach { (button, isEnabled) ->
            button.isEnabled = isEnabled
            button.alpha = if (isEnabled) 1f else DISABLED
        }

        seek.isEnabled = state.durationMs > 0
        duration.setTextIfNew(if (state.durationMs > 0) formatDuration(state.durationMs) else "")
        if (!isSeeking) {
            seek.value = if (state.durationMs <= 0) 0f else (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f)
            position.setTextIfNew(formatDuration(state.positionMs))
        }
    }

    private fun showSleep(sleep: Sleep) = with(binding) {
        sleepLeft.text = when (sleep) {
            Sleep.Off -> ""
            Sleep.EndOfSurah -> getString(R.string.sleep_end)
            is Sleep.After -> {
                val left = (sleep.at - SystemClock.elapsedRealtime()).coerceAtLeast(0)
                getString(R.string.sleep_left, formatNumber((left + 59_999) / 60_000))
            }
        }
        this.sleep.imageTintList = ColorStateList.valueOf(getColor(if (sleep == Sleep.Off) R.color.on_brand else R.color.accent))
    }

    private fun showSleepSheet() {
        if (sleepSheet?.isShowing == true) return
        sleepSheet = sleepSheet(this, player).also { it.show() }
    }

    private fun openReciters() {
        val track = player.state.value.track ?: return
        Screens.open(this, Screens.reciters(this, isForAyahs = !track.isWholeSurah))
    }

    /** Opened from the notification there may be nothing under it: then the app comes first. */
    private fun close() {
        if (isTaskRoot) Screens.open(this, Intent(this, MainActivity::class.java))
        finish()
    }

    override fun onDestroy() {
        sleepSheet?.dismiss()
        super.onDestroy()
    }

    companion object {
        private val SPEEDS = listOf(0.75f, 1f, 1.25f, 1.5f)
        private const val SLEEP_TICK_MS = 5_000L
        private const val EMPTY_LIMIT_MS = 4_000L
        private const val DISABLED = 0.4f

        /** For the notification: on top of whatever of the app is open. */
        fun pendingIntent(context: Context): PendingIntent = PendingIntent.getActivity(
            context, 0,
            Intent(context, PlayerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
