package com.jhw.noorquran.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.jhw.noorquran.domain.entities.DownloadState

@Entity(tableName = "reciters")
data class ReciterEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val nameArabic: String?,
    val style: String,
    val hasAyahAudio: Boolean,
)

/**
 * The API's audio links, apart from the text and with the reciter in the key, so another reciter can
 * never be given the old voice. [ayah] 0 is the whole surah.
 */
@Entity(tableName = "audio_links", primaryKeys = ["surah", "reciterId", "ayah"])
data class AudioLinkEntity(
    val surah: Int,
    val ayah: Int,
    val reciterId: Int,
    val url: String,
)

/**
 * A file is played only when its row says [DownloadState.COMPLETE]. Its place follows from the two ids.
 * [version] is the server's Last-Modified: a download goes on only while the file there is still the same.
 */
@Entity(tableName = "downloads", primaryKeys = ["reciterId", "surah"])
data class DownloadEntity(
    val reciterId: Int,
    val surah: Int,
    val state: DownloadState,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val updatedAt: Long,
    val version: String? = null,
    val error: String? = null,
)
