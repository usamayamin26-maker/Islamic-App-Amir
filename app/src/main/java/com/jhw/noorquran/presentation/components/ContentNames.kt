package com.jhw.noorquran.presentation.components

import android.content.Context
import com.jhw.noorquran.R
import com.jhw.noorquran.domain.entities.Ayah
import com.jhw.noorquran.domain.entities.AyahDetail
import com.jhw.noorquran.domain.entities.Dua
import com.jhw.noorquran.domain.entities.DuaCategory
import com.jhw.noorquran.domain.entities.Hadith
import com.jhw.noorquran.domain.entities.HadithCollection
import com.jhw.noorquran.domain.entities.NameOfAllah
import com.jhw.noorquran.domain.entities.ShareKind
import com.jhw.noorquran.domain.entities.ShareText
import com.jhw.noorquran.domain.entities.Surah
import com.jhw.noorquran.utils.AyahText
import com.jhw.noorquran.utils.appLocale
import com.jhw.noorquran.utils.formatNumber
import java.text.DecimalFormatSymbols

/** "402.2" in the app's digits: "٤٠٢٫٢" in Arabic. */
fun Context.hadithNumber(number: String): String {
    val symbols = DecimalFormatSymbols.getInstance(appLocale)
    return number.map { char ->
        when (char) {
            in '0'..'9' -> symbols.zeroDigit + (char - '0')
            '.' -> symbols.decimalSeparator
            else -> char
        }
    }.joinToString("")
}

/** "Sahih al-Bukhari, 402.2". The collection's name is the API's: hadith are in English and Arabic only. */
fun Context.hadithReference(hadith: Hadith): String =
    getString(R.string.hadith_reference, hadith.collectionName, hadithNumber(hadith.number))

/** "Imam Bukhari · 7,580 hadith" */
fun Context.collectionDetails(collection: HadithCollection): String {
    val count = getString(R.string.hadith_count, formatNumber(collection.total, isGrouped = true))
    return if (collection.author.isBlank()) count else getString(R.string.dot_join, collection.author, count)
}

private val TOPIC_NAMES = mapOf(
    "morning" to R.string.dua_topic_morning,
    "evening" to R.string.dua_topic_evening,
    "wudu" to R.string.dua_topic_wudu,
    "prayer" to R.string.dua_topic_prayer,
    "after_prayer" to R.string.dua_topic_after_prayer,
    "sleep" to R.string.dua_topic_sleep,
    "food" to R.string.dua_topic_food,
    "travel" to R.string.dua_topic_travel,
    "home" to R.string.dua_topic_home,
    "masjid" to R.string.dua_topic_masjid,
    "distress" to R.string.dua_topic_distress,
    "forgiveness" to R.string.dua_topic_forgiveness,
    "illness" to R.string.dua_topic_illness,
    "weather" to R.string.dua_topic_weather,
    "knowledge" to R.string.dua_topic_knowledge,
    "parents" to R.string.dua_topic_parents,
    "guidance" to R.string.dua_topic_guidance,
    "gratitude" to R.string.dua_topic_gratitude,
    "protection" to R.string.dua_topic_protection,
    "dhikr" to R.string.dua_topic_dhikr,
    "marriage" to R.string.dua_topic_marriage,
    "hajj" to R.string.dua_topic_hajj,
    "grief" to R.string.dua_topic_grief,
    "children" to R.string.dua_topic_children,
    "business" to R.string.dua_topic_business,
    "night_prayer" to R.string.dua_topic_night_prayer,
    "quran_recitation" to R.string.dua_topic_quran,
)

/** A topic in the app's language; one the API adds later keeps its English name. */
fun Context.topicName(topic: DuaCategory): String = TOPIC_NAMES[topic.id]?.let(::getString) ?: topic.name

/** "Sahih Muslim 2713", with the reference after the source when the API has one. */
fun Context.duaSource(dua: Dua): String =
    dua.reference?.takeIf { it.isNotBlank() }?.let { getString(R.string.dot_join, dua.source, it) } ?: dua.source

/** The texts are the API's English: the meaning of a dua or hadith has no other language. */
fun Context.isEnglishOnlyNoteNeeded(): Boolean = appLocale.language != "en"

// ---- copy and share ----

fun Context.duaCopyText(dua: Dua): String = listOf(
    dua.title, dua.arabic, dua.transliteration, dua.translation, duaSource(dua), dua.authenticityNote,
).filterNot { it.isNullOrBlank() }.joinToString("\n\n")

fun Context.hadithCopyText(hadith: Hadith): String = listOf(
    hadith.arabic, hadith.english, hadithReference(hadith), hadith.grade?.let { getString(R.string.hadith_grade, it) },
).filterNot { it.isNullOrBlank() }.joinToString("\n\n")

fun Context.nameCopyText(name: NameOfAllah): String = listOf(
    name.arabic, name.transliteration, name.english, name.meaning, nameReference(name),
).filterNot { it.isBlank() }.joinToString("\n")

/** "1 of the 99 Names" */
fun Context.nameReference(name: NameOfAllah): String =
    getString(R.string.name_reference, formatNumber(name.number), formatNumber(99))

fun Context.shareTextOf(ayah: AyahDetail, translation: String?, translationLanguage: String) =
    shareTextOf(ayah.verse, ayah.surah, translation, translationLanguage)

/** The ayah exactly as the reader shows it, with one translation: the first one shown. */
fun Context.shareTextOf(ayah: Ayah, surah: Surah, translation: String?, translationLanguage: String) = ShareText(
    kind = ShareKind.AYAH,
    arabic = AyahText.of(ayah).text,
    meaning = translation.orEmpty(),
    meaningLanguage = translationLanguage,
    reference = ayahReference(surah, ayah.ayah),
)

fun Context.shareTextOf(dua: Dua) = ShareText(
    kind = ShareKind.DUA,
    arabic = dua.arabic,
    meaning = dua.translation,
    reference = duaSource(dua),
    note = dua.authenticityNote?.takeIf { it.isNotBlank() },
)

fun Context.shareTextOf(hadith: Hadith) = ShareText(
    kind = ShareKind.HADITH,
    arabic = hadith.arabic,
    meaning = hadith.english,
    reference = hadithReference(hadith),
    note = hadith.grade?.let { getString(R.string.hadith_grade, it) },
)

fun Context.shareTextOf(name: NameOfAllah) = ShareText(
    kind = ShareKind.NAME,
    arabic = name.arabic,
    meaning = name.english,
    reference = nameReference(name),
    note = name.meaning.takeIf { it.isNotBlank() },
    title = name.transliteration,
)

/** The whole text with its reference, for "Share as text": nothing cut. */
fun ShareText.plainText(): String =
    listOfNotNull(title, arabic, meaning, reference, note).filter { it.isNotBlank() }.joinToString("\n\n")
