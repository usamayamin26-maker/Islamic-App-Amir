package com.jhw.noorquran.presentation.components

import android.content.Context
import android.text.format.Formatter
import android.widget.TextView
import com.jhw.noorquran.R
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.domain.entities.Reciter
import com.jhw.noorquran.domain.entities.Surah
import com.jhw.noorquran.domain.entities.Track
import com.jhw.noorquran.utils.appLocale
import com.jhw.noorquran.utils.formatCountdown
import com.jhw.noorquran.utils.formatNumber

/** In Urdu and Arabic the reciter goes by the Arabic name, when the API has it. */
fun Context.reciterName(reciter: Reciter): String =
    reciter.nameArabic?.takeIf { isArabicScript() && it.isNotBlank() } ?: reciter.name

/** "Murattal", and for a reciter without ayah audio "Murattal · whole surahs only". */
fun Context.reciterDetails(reciter: Reciter): String {
    val style = when (reciter.style.lowercase()) {
        "murattal" -> getString(R.string.style_murattal)
        "mujawwad" -> getString(R.string.style_mujawwad)
        else -> reciter.style
    }
    return if (reciter.hasAyahAudio) style else getString(R.string.details_two, style, getString(R.string.reciter_whole_only))
}

/** "MR" for Mishary Rashid Alafasy: the first two words that begin with a capital. */
fun TextView.showInitials(reciter: Reciter) {
    text = reciter.name.split(' ', '-').filter { it.firstOrNull()?.isUpperCase() == true }.take(2).joinToString("") { it.take(1) }
}

/** "Al-Baqarah", or "Al-Baqarah 2:255" while it goes ayah by ayah. */
fun Context.trackTitle(track: Track, surah: Surah): String =
    track.ayahId?.let { ayahReference(surah, it.ayah) } ?: surahName(surah)

/** "0:47", "1:55:10". */
fun Context.formatDuration(ms: Long): String {
    val seconds = ms / 1000
    return if (seconds >= 3600) formatCountdown(seconds) else String.format(appLocale, "%d:%02d", seconds / 60, seconds % 60)
}

/** "114 MB" in the app's digits. */
fun Context.formatSize(bytes: Long): String = Formatter.formatShortFileSize(this, bytes)

fun Context.formatSpeed(speed: Float): String = getString(R.string.audio_speed_value, formatNumber(speed, 2))

/** What went wrong, for an ApiError code of the player. */
fun Context.audioError(code: String): String = getString(
    when (code) {
        ApiError.NO_INTERNET -> R.string.audio_error_offline
        ApiError.NOT_FOUND -> R.string.audio_error_missing
        else -> R.string.audio_error
    }
)
