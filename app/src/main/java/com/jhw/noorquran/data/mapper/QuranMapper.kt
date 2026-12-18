package com.jhw.noorquran.data.mapper

import com.jhw.noorquran.data.local.entities.AyahEntity
import com.jhw.noorquran.data.local.entities.AyahTranslationEntity
import com.jhw.noorquran.data.local.entities.AyahWordEntity
import com.jhw.noorquran.data.local.entities.LastReadEntity
import com.jhw.noorquran.data.local.entities.SurahEntity
import com.jhw.noorquran.data.local.entities.TafsirEntity
import com.jhw.noorquran.domain.entities.Ayah
import com.jhw.noorquran.domain.entities.AyahWords
import com.jhw.noorquran.domain.entities.LastRead
import com.jhw.noorquran.domain.entities.QuranWord
import com.jhw.noorquran.domain.entities.Surah
import com.jhw.noorquran.domain.entities.Tafsir
import com.jhw.noorquran.domain.entities.WordTransliteration

/**
 * Space, en space, em space, zero-width space and BOM: everything the API puts around an ayah, seen
 * over all 6,236 in both scripts. The right-to-left mark at the end of IndoPak ayahs stays.
 */
private val AYAH_ENDS = charArrayOf('\u0020', '\u2002', '\u2003', '\u200B', '\uFEFF')

/** The only change ever made to Quran text: what surrounds the ayah goes, nothing inside it. */
fun String.trimAyahEnds(): String = trim(*AYAH_ENDS)

fun Surah.toEntity() = SurahEntity(
    number = number,
    nameArabic = nameArabic,
    nameEnglish = nameEnglish,
    nameTranslation = nameTranslation,
    revelationPlace = revelationPlace,
    revelationOrder = revelationOrder,
    bismillahPre = bismillahPre,
    versesCount = versesCount,
    firstPage = pages.firstOrNull() ?: 0,
    lastPage = pages.lastOrNull() ?: 0,
)

fun SurahEntity.toDomain() = Surah(
    number = number,
    nameArabic = nameArabic,
    nameEnglish = nameEnglish,
    nameTranslation = nameTranslation,
    revelationPlace = revelationPlace,
    revelationOrder = revelationOrder,
    bismillahPre = bismillahPre,
    versesCount = versesCount,
    pages = listOf(firstPage, lastPage),
)

fun Ayah.toEntity(script: String) = AyahEntity(
    surah = surah,
    ayah = ayah,
    script = script,
    text = arabic.trimAyahEnds(),
    transliteration = transliteration,
)

/** Null when the API sent no translation, or another one than was asked for. */
fun Ayah.toTranslationEntity(key: String): AyahTranslationEntity? {
    val text = translation?.takeIf { translationSource == key } ?: return null
    return AyahTranslationEntity(surah, ayah, key, text)
}

fun AyahEntity.toDomain(translations: Map<String, String>) = Ayah(
    verseKey = "$surah:$ayah",
    ayah = ayah,
    arabic = text,
    transliteration = transliteration,
    translations = translations,
)

fun AyahWords.toEntities(): List<AyahWordEntity> = words.map {
    AyahWordEntity(
        surah = surah,
        ayah = ayah,
        position = it.position,
        arabic = it.arabic.trimAyahEnds(),
        transliteration = it.transliteration?.text,
        translation = it.translation,
    )
}

/** Rows sorted by ayah and position, back to one [AyahWords] per ayah. */
fun List<AyahWordEntity>.toAyahWords(): List<AyahWords> =
    groupBy { it.surah to it.ayah }.map { (key, rows) ->
        AyahWords(
            surah = key.first,
            ayah = key.second,
            words = rows.map {
                QuranWord(it.position, it.arabic, WordTransliteration(it.transliteration), it.translation)
            },
        )
    }

fun LastReadEntity.toDomain() = LastRead(surah, ayah, readAt)

fun Tafsir.toEntity(surah: Int, ayah: Int) = TafsirEntity(surah, ayah, key, name, language, text)

fun TafsirEntity.toDomain() = Tafsir(tafsir, name, language, text)
