package com.jhw.noorquran.domain.entities

import kotlinx.serialization.Serializable

enum class ShareKind { AYAH, DUA, HADITH, NAME }

/**
 * What goes on a share picture, as the screen that shares it shows it. [reference] is always on the picture;
 * [note] is a dua's authenticity note or a hadith's grade, when there is one.
 */
@Serializable
data class ShareText(
    val kind: ShareKind,
    val arabic: String,
    val meaning: String,
    /** The meaning's language: its font and direction. Duas and hadith are "en". */
    val meaningLanguage: String = "en",
    val reference: String,
    val note: String? = null,
    /** A name's Latin letters, above its meaning. */
    val title: String? = null,
)

enum class ShareBackground { FAJR, DHUHR, ASR, MAGHRIB, ISHA, PLAIN }

enum class ShareFormat(val width: Int, val height: Int) { SQUARE(1080, 1080), STATUS(1080, 1920) }

enum class ShareContent { BOTH, ARABIC, MEANING }
