package com.jhw.noorquran.data.remote

import com.jhw.noorquran.domain.entities.PrayerQuery
import io.ktor.http.encodeURLParameter
import java.time.LocalDate

/** Every UmmahAPI route the app knows (docs/api.md). The API needs no key and the app has none. */
object NetworkUtil {
    const val BASE_URL = "https://ummahapi.com"

    // ---- Quran ----
    const val QURAN = "$BASE_URL/api/quran"
    const val SURAHS = "$QURAN/surahs"
    const val RECITERS = "$QURAN/reciters"

    /** Always with one translation: without it the API sends all twelve. */
    fun surah(surah: Int, script: String, translation: String, reciter: Int? = null): String =
        "$QURAN/surah/$surah?script=$script&translation=$translation" +
            if (reciter == null) "" else "&reciter=$reciter"

    fun ayah(surah: Int, ayah: Int) = "$QURAN/surah/$surah/ayah/$ayah"
    fun words(surah: Int) = "$QURAN/words/$surah"
    fun words(surah: Int, ayah: Int) = "$QURAN/words/$surah/$ayah"
    fun surahAudio(surah: Int) = "$QURAN/audio/$surah"
    fun ayahAudio(surah: Int, ayah: Int) = "$QURAN/audio/$surah/$ayah"
    fun searchQuran(query: String, translation: String, limit: Int) =
        "$QURAN/search?q=${query.encodeURLParameter()}&translation=$translation&limit=$limit"

    // ---- Tafsir ----
    const val TAFSIRS = "$BASE_URL/api/tafsir"
    fun tafsir(key: String, surah: Int, ayah: Int) = "$TAFSIRS/$key/surah/$surah/ayah/$ayah"

    // ---- Prayer times, Ramadan, Qibla ----
    private const val PRAYER_TIMES = "$BASE_URL/api/prayer-times"
    const val PRAYER_METHODS = "$PRAYER_TIMES/methods"
    fun prayerDay(query: PrayerQuery, date: LocalDate) = "$PRAYER_TIMES?${parameters(query)}&date=$date"
    fun prayerMonth(query: PrayerQuery, month: Int, year: Int) =
        "$PRAYER_TIMES/month?${parameters(query)}&month=$month&year=$year"

    /** Takes the Gregorian year: 2027, not 1448. */
    fun ramadan(query: PrayerQuery, gregorianYear: Int) = "$BASE_URL/api/ramadan/$gregorianYear?${parameters(query)}"

    private fun parameters(query: PrayerQuery) =
        "lat=${query.latitudeText}&lng=${query.longitudeText}&method=${query.method}" +
            "&madhab=${query.madhab}&timezone=${query.timezone.encodeURLParameter()}" +
            "&highLatitudeRule=${query.highLatitudeRule}"

    // ---- Calendar ----
    const val ISLAMIC_MONTHS = "$BASE_URL/api/islamic-months"
    const val ISLAMIC_EVENTS = "$BASE_URL/api/islamic-events"
    fun todayHijri(timezone: String) = "$BASE_URL/api/today-hijri?timezone=${timezone.encodeURLParameter()}"
    fun gregorianDate(year: Int, month: Int, day: Int) =
        "$BASE_URL/api/gregorian-date?year=$year&month=$month&day=$day"

    // ---- Duas, hadith, names ----
    const val DUAS = "$BASE_URL/api/duas"
    const val RANDOM_DUA = "$DUAS/random"
    private const val HADITH = "$BASE_URL/api/hadith"
    const val HADITH_COLLECTIONS = "$HADITH/collections"
    fun hadithPage(collection: String, page: Int, limit: Int) = "$HADITH/$collection?page=$page&limit=$limit"
    fun hadith(collection: String, number: String) = "$HADITH/$collection/$number"
    fun searchHadith(query: String, collection: String?, limit: Int) =
        "$HADITH/search?q=${query.encodeURLParameter()}&limit=$limit" +
            if (collection == null) "" else "&collection=$collection"
    const val NAMES = "$BASE_URL/api/asma-ul-husna"
    const val RANDOM_NAME = "$NAMES/random"

    // ---- Zakat ----
    fun nisab(currency: String) = "$BASE_URL/api/zakat/nisab?currency=$currency"
}
