package com.jhw.noorquran.presentation.components

import android.content.Context
import com.jhw.noorquran.R
import com.jhw.noorquran.domain.entities.Surah
import com.jhw.noorquran.utils.appLocale
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.keepTogether

/** In Urdu and Arabic a surah goes by its Arabic name. */
fun Context.isArabicScript(): Boolean = appLocale.language in setOf("ur", "ar")

fun Context.surahName(surah: Surah): String = if (isArabicScript()) surah.nameArabic else surah.nameEnglish

/** "Al-Baqarah 2:255" in the app's language and digits. */
fun Context.ayahReference(surah: Surah, ayah: Int): String =
    getString(R.string.ayah_reference, surahName(surah), formatNumber(surah.number), formatNumber(ayah))

/** "2:255" in the app's digits. */
fun Context.ayahKey(surah: Int, ayah: Int): String =
    getString(R.string.verse_key, formatNumber(surah), formatNumber(ayah))

fun Context.ayahCount(count: Int): String = getString(R.string.ayah_count, formatNumber(count)).keepTogether()

/** "The Opener · Makkah · 7 ayahs". The API has the meaning in English only, so only English shows it. */
fun Context.surahDetails(surah: Surah): String {
    val place = getString(if (surah.revelationPlace == "madinah") R.string.place_madinah else R.string.place_makkah)
    val count = ayahCount(surah.versesCount)
    return if (appLocale.language == "en") getString(R.string.details_three, surah.nameTranslation, place, count) else {
        getString(R.string.details_two, place, count)
    }
}
