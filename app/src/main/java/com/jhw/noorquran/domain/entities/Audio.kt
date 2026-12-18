package com.jhw.noorquran.domain.entities

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
data class Reciter(
    val id: Int,
    val name: String,
    @SerialName("name_arabic") val nameArabic: String? = null,
    val style: String, // Murattal | Mujawwad
    @SerialName("full_surah_audio") val fullSurahAudio: String? = null,
    @SerialName("audio_url") val ayahAudioUrl: String? = null,
    /** False for reciters the API has no ayah by ayah audio for (12 and 13): the reader leaves them out. */
    @Transient val hasAyahAudio: Boolean = false,
)

/** `/api/quran/reciters`, `/api/quran/audio/{s}` and `/api/quran/audio/{s}/{a}` */
@Serializable
data class ReciterList(val reciters: List<Reciter>)

/** A link exactly as the API sent it. [ayah] is null for the whole surah. */
data class AudioLink(val surah: Int, val ayah: Int?, val reciterId: Int, val url: String)

/**
 * One thing to play. [ayah] is null for a whole surah and 0 for the bismillah in front of it. The reciter is
 * part of it everywhere: in the queue, in the cache and in the file's place.
 */
data class Track(val reciterId: Int, val surah: Int, val ayah: Int? = null) {

    val key: String get() = listOfNotNull(reciterId, surah, ayah).joinToString(":")

    val isWholeSurah: Boolean get() = ayah == null

    /** What is heard: the bismillah is the same reciter's 1:1. */
    val source: Track get() = if (ayah == 0) Track(reciterId, 1, 1) else this

    /** The ayah that is being recited; none for a whole surah or a bismillah. */
    val ayahId: AyahId? get() = ayah?.takeIf { it > 0 }?.let { AyahId(surah, it) }

    companion object {
        fun of(key: String): Track? {
            val parts = key.split(':').map { it.toIntOrNull() ?: return null }
            return if (parts.size in 2..3) Track(parts[0], parts[1], parts.getOrNull(2)) else null
        }
    }
}

enum class DownloadState { QUEUED, RUNNING, COMPLETE, FAILED }

/** A surah by one reciter on the phone, or on its way. [error] is an ApiError code. */
data class AudioDownload(
    val reciterId: Int,
    val surah: Int,
    val state: DownloadState,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val error: String? = null,
) {
    val isActive: Boolean get() = state == DownloadState.QUEUED || state == DownloadState.RUNNING
}
