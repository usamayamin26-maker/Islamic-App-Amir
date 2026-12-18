package com.jhw.noorquran.domain.repository

import com.jhw.noorquran.domain.entities.AyahId
import com.jhw.noorquran.domain.entities.Reciter
import com.jhw.noorquran.domain.entities.Surah
import com.jhw.noorquran.domain.entities.Track
import kotlinx.coroutines.flow.StateFlow

/** When the player stops by itself. */
sealed interface Sleep {
    data object Off : Sleep
    data object EndOfSurah : Sleep

    /** [at] counts as SystemClock.elapsedRealtime. */
    data class After(val minutes: Int, val at: Long) : Sleep
}

/** What is in the player. [surah] and [reciter] belong to [track], so what is shown is what is heard. */
data class PlayerState(
    val track: Track? = null,
    val surah: Surah? = null,
    val reciter: Reciter? = null,
    /** True: the button shows "Pause". Also while it loads. */
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    /** An ApiError code. */
    val error: String? = null,
    val positionMs: Long = 0,
    val bufferedMs: Long = 0,
    /** 0 until it is known. */
    val durationMs: Long = 0,
    val speed: Float = 1f,
    val isRepeating: Boolean = false,
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
)

/** The one way to the player service, for every screen. */
interface AudioPlayer {
    val state: StateFlow<PlayerState>
    val sleep: StateFlow<Sleep>
    val continuesNextSurah: StateFlow<Boolean>

    fun playSurah(reciterId: Int, surah: Int)

    /** The surah ayah by ayah, beginning with [from]. */
    fun playAyahs(reciterId: Int, from: AyahId)

    /** This one ayah and nothing after it. */
    fun playAyah(reciterId: Int, id: AyahId)

    /** Pause, go on, or after an error: try again. */
    fun toggle()
    fun next()
    fun previous()
    fun seekTo(positionMs: Long)
    fun setSpeed(speed: Float)
    fun setRepeating(isRepeating: Boolean)
    fun setSleep(sleep: Sleep)
    fun setContinuesNextSurah(continues: Boolean)

    /** The whole queue goes to the new reciter; what was playing starts again with their voice. */
    fun changeReciter(reciterId: Int)
    fun stop()
}
