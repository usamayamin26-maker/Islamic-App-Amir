package com.jhw.noorquran.data.mapper

import com.jhw.noorquran.data.local.entities.AudioLinkEntity
import com.jhw.noorquran.data.local.entities.ReciterEntity
import com.jhw.noorquran.domain.entities.AudioLink
import com.jhw.noorquran.domain.entities.Reciter

fun Reciter.toEntity(hasAyahAudio: Boolean) = ReciterEntity(id, name, nameArabic, style, hasAyahAudio)

fun ReciterEntity.toDomain() =
    Reciter(id = id, name = name, nameArabic = nameArabic, style = style, hasAyahAudio = hasAyahAudio)

/** Null for a reciter the API has no link for: no other link may take its place. */
fun Reciter.toSurahLink(surah: Int): AudioLinkEntity? =
    fullSurahAudio?.let { AudioLinkEntity(surah = surah, ayah = 0, reciterId = id, url = it) }

fun AudioLinkEntity.toDomain() = AudioLink(surah, ayah.takeIf { it > 0 }, reciterId, url)
