package com.jhw.noorquran.presentation.components

import android.content.Context
import androidx.core.widget.doAfterTextChanged
import com.jhw.noorquran.R
import com.jhw.noorquran.analytics.AppEvents
import com.jhw.noorquran.databinding.ViewMiniPlayerBinding
import com.jhw.noorquran.domain.repository.AudioPlayer
import com.jhw.noorquran.domain.repository.PlayerState
import com.jhw.noorquran.presentation.Screens
import com.jhw.noorquran.utils.clipToRoundRect
import com.jhw.noorquran.utils.expandTouchTarget
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.setTextIfNew
import com.jhw.noorquran.utils.sitCloseUnder
import com.jhw.noorquran.utils.visibleIf

/** The bar that shows what is playing. The screen gives it every [PlayerState]. */
class MiniPlayer(private val binding: ViewMiniPlayerBinding, player: AudioPlayer) {

    /** Out of the way while something is typed. */
    var isHidden = false
        set(value) {
            field = value
            binding.root.visibleIf(hasTrack && !value)
        }
    private var hasTrack = false

    private val context: Context get() = binding.root.context

    init {
        with(binding) {
            miniCard.clipToRoundRect(context.resources.getDimension(com.intuit.sdp.R.dimen._15sdp))
            listOf(miniToggle, miniStop).forEach { it.expandTouchTarget() }
            listOf(miniTitle, miniSubtitle).forEach { text -> text.doAfterTextChanged { miniSubtitle.sitCloseUnder(miniTitle) } }
            miniToggle.onClick(0, report = false) { AppEvents.click("mini_player", "play_pause"); player.toggle() }
            miniStop.onClick(report = false) { AppEvents.click("mini_player", "close"); player.stop() }
            miniOpen.onClick(report = false) { AppEvents.click("mini_player", "open"); Screens.open(context, Screens.player(context)) }
        }
    }

    fun show(state: PlayerState) = with(binding) {
        val track = state.track
        hasTrack = track != null
        root.visibleIf(hasTrack && !isHidden)
        if (track == null) return
        miniTitle.setTextIfNew(state.surah?.let { context.trackTitle(track, it) }.orEmpty())
        miniSubtitle.setTextIfNew(
            state.error?.let(context::audioError) ?: state.reciter?.let(context::reciterName).orEmpty()
        )
        miniToggle.setImageResource(if (state.isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
        miniToggle.contentDescription = context.getString(if (state.isPlaying) R.string.audio_pause else R.string.action_play)
        miniLoading.visibleIf(state.isBuffering)
        miniProgress.progress =
            if (state.durationMs <= 0) 0 else (miniProgress.max * state.positionMs / state.durationMs).toInt()
    }
}
