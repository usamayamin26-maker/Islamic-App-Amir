package com.jhw.noorquran.domain.entities

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Only `/surahs` and the surah call send every field; the ayah calls send the number and the names. */
@Serializable
data class Surah(
    val number: Int,
    @SerialName("name_arabic") val nameArabic: String,
    @SerialName("name_english") val nameEnglish: String,
    @SerialName("name_translation") val nameTranslation: String = "",
    @SerialName("revelation_place") val revelationPlace: String = "", // makkah | madinah
    @SerialName("revelation_order") val revelationOrder: Int = 0,
    @SerialName("bismillah_pre") val bismillahPre: Boolean = false,
    @SerialName("verses_count") val versesCount: Int = 0,
    val pages: List<Int> = emptyList(), // first and last, only in /surahs
)

@Serializable
data class SurahList(val surahs: List<Surah>)

@Serializable
data class Ayah(
    @SerialName("verse_key") val verseKey: String, // "2:255"
    val ayah: Int,
    val arabic: String,
    val transliteration: String? = null,
    val translation: String? = null,
    @SerialName("translation_source") val translationSource: String? = null,
    val translations: Map<String, String> = emptyMap(),
    val audio: AyahAudio? = null,
) {
    val surah: Int get() = verseKey.substringBefore(':').toInt()
    val id: AyahId get() = AyahId(surah, ayah)
}

@Serializable
data class AyahAudio(
    @SerialName("reciter_id") val reciterId: Int? = null, // only with reciter=
    @SerialName("ayah_audio") val ayahAudio: String? = null, // missing for reciters 12 and 13
    @SerialName("surah_audio") val surahAudio: String? = null,
)

/** `/api/quran/surah/{n}` */
@Serializable
data class SurahDetail(
    val surah: Surah,
    @SerialName("total_verses") val totalVerses: Int,
    val verses: List<Ayah>,
)

/** `/api/quran/surah/{s}/ayah/{a}` */
@Serializable
data class AyahDetail(val surah: Surah, val verse: Ayah)

/** `/api/quran/juz/{n}`: about 500 KB, so only [com.jhw.noorquran.utils.JuzMap]'s test reads it. */
@Serializable
data class JuzDetail(
    @SerialName("juz_number") val number: Int,
    @SerialName("verses_mapping") val versesMapping: Map<String, String>, // "78" to "1-40"
)

/** One ayah's place in the Quran. */
data class AyahId(val surah: Int, val ayah: Int) {
    val key: String get() = "$surah:$ayah" // as the API and the bookmarks write it

    companion object {
        fun of(key: String): AyahId? {
            val (surah, ayah) = key.split(':').map { it.toIntOrNull() ?: return null }.takeIf { it.size == 2 } ?: return null
            return AyahId(surah, ayah)
        }
    }
}

/** The ayahs of one surah that belong to a juz, both ends included. */
data class JuzPart(val surah: Int, val fromAyah: Int, val toAyah: Int)

/** `/api/quran` */
@Serializable
data class QuranInfo(
    @SerialName("total_surahs") val totalSurahs: Int,
    @SerialName("total_verses") val totalVerses: Int,
    @SerialName("translations_available") val translations: List<String>,
    @SerialName("scripts_available") val scripts: List<String>,
    val attribution: String = "",
)

@Serializable
data class SurahWords(val surah: Int, val verses: List<AyahWords>)

@Serializable
data class AyahWords(
    val surah: Int,
    val ayah: Int,
    val words: List<QuranWord>,
)

@Serializable
data class QuranWord(
    val position: Int,
    val arabic: String,
    val transliteration: WordTransliteration? = null,
    val translation: String? = null,
)

@Serializable
data class WordTransliteration(val text: String? = null)

@Serializable
data class QuranSearchResults(val results: List<QuranSearchResult>)

@Serializable
data class QuranSearchResult(
    @SerialName("verse_key") val verseKey: String,
    @SerialName("surah_number") val surah: Int,
    @SerialName("surah_name") val surahName: String,
    val ayah: Int,
    val arabic: String,
    val transliteration: String? = null,
    val translation: String? = null,
    @SerialName("matched_in") val matchedIn: String? = null, // "arabic", "transliteration" or the translation's key
) {
    companion object {
        const val IN_ARABIC = "arabic"
        const val IN_TRANSLITERATION = "transliteration"
    }
}

/** The scripts the app offers. The API's third one, tajweed, comes as tags: not in version 1. */
enum class QuranScript(val key: String) {
    UTHMANI("uthmani"),
    INDOPAK("indopak"),
}

/** The API's twelve translations and the language each is written in. */
enum class QuranTranslation(val key: String, val languageTag: String) {
    URDU("urdu", "ur"),
    SAHIH_INTERNATIONAL("sahih_international", "en"),
    YUSUF_ALI("yusuf_ali", "en"),
    PICKTHALL("pickthall", "en"),
    TURKISH("turkish", "tr"),
    INDONESIAN("indonesian", "id"),
    FRENCH("french", "fr"),
    GERMAN("german", "de"),
    BENGALI("bengali", "bn"),
    SPANISH("spanish", "es"),
    MALAY("malay", "ms"),
    BOSNIAN("bosnian", "bs"),
}

data class LastRead(val surah: Int, val ayah: Int, val readAt: Long)
