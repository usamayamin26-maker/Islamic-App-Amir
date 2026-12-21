package com.jhw.noorquran.utils

import android.content.Context
import android.content.SharedPreferences
import com.jhw.noorquran.domain.entities.AppLanguage
import com.jhw.noorquran.domain.entities.HighLatitudeRule
import com.jhw.noorquran.domain.entities.Prayer
import com.jhw.noorquran.domain.entities.QuranScript
import com.jhw.noorquran.domain.entities.QuranTranslation
import com.jhw.noorquran.domain.entities.ReaderPage
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate

class SharedPref(context: Context) {

    private val sharedPref = context.getSharedPreferences(Constants.PREF_NAME, Context.MODE_PRIVATE)
    private val prefEdit = sharedPref.edit()

    /** Its own file, never backed up, never sent, never logged. */
    private val zakatPref = context.getSharedPreferences(Constants.ZAKAT_PREF_NAME, Context.MODE_PRIVATE)
    private val zakatEdit = zakatPref.edit()

    // ---- start ----

    /** The app's own language, a BCP 47 tag. */
    var languageTag: String
        get() = sharedPref.getString("languageTag", "en") ?: "en"
        set(value) = prefEdit.putString("languageTag", value).apply()

    /** False until the person has chosen a language: LanguageActivity then has no tick. */
    val isLanguageChosen: Boolean
        get() = sharedPref.contains("languageTag")

    /** True while LanguageActivity is being recreated by the locale it has just applied. */
    var isLocaleChangePending: Boolean
        get() = sharedPref.getBoolean("isLocaleChangePending", false)
        set(value) = prefEdit.putBoolean("isLocaleChangePending", value).apply()

    /** True once Home has been opened: from then on every start skips the first run. */
    var onboardingSeen: Boolean
        get() = sharedPref.getBoolean("onboardingSeen", false)
        set(value) = prefEdit.putBoolean("onboardingSeen", value).apply()

    // ---- rate us (RateUsPrompt) ----

    /** Goals reached, downloads done and pictures shared since the sheet was last shown by itself. */
    var rateUsCount: Int
        get() = sharedPref.getInt("rateUsCount", 0)
        set(value) = prefEdit.putInt("rateUsCount", value).apply()

    /** True once the person has rated, from the sheet or from Settings: it never comes by itself again. */
    var isAppRated: Boolean
        get() = sharedPref.getBoolean("isAppRated", false)
        set(value) = prefEdit.putBoolean("isAppRated", value).apply()

    // ---- location: no default city. All are null until the person gives a place. ----

    var cityName: String?
        get() = sharedPref.getString("cityName", null)
        set(value) = prefEdit.putString("cityName", value).apply()

    /** ISO 3166: PK. */
    var countryCode: String?
        get() = sharedPref.getString("countryCode", null)
        set(value) = prefEdit.putString("countryCode", value).apply()

    /** The same city in Urdu, when the bundled list knows it. */
    var cityNameUrdu: String?
        get() = sharedPref.getString("cityNameUrdu", null)
        set(value) = prefEdit.putString("cityNameUrdu", value).apply()

    var latitude: Double?
        get() = sharedPref.getString("latitude", null)?.toDoubleOrNull()
        set(value) = prefEdit.putString("latitude", value?.toString()).apply()

    var longitude: Double?
        get() = sharedPref.getString("longitude", null)?.toDoubleOrNull()
        set(value) = prefEdit.putString("longitude", value?.toString()).apply()

    /** The picked city's own zone, or the phone's zone for a GPS position. Never UTC by default. */
    var timezone: String?
        get() = sharedPref.getString("timezone", null)
        set(value) = prefEdit.putString("timezone", value).apply()

    /** True for a place of the phone's position: its zone was the phone's own then. */
    var isPlaceFromGps: Boolean
        get() = sharedPref.getBoolean("isPlaceFromGps", false)
        set(value) = prefEdit.putBoolean("isPlaceFromGps", value).apply()

    /** Set at the first refusal. A later refusal without a system prompt then means "denied for good". */
    var isLocationRefused: Boolean
        get() = sharedPref.getBoolean("isLocationRefused", false)
        set(value) = prefEdit.putBoolean("isLocationRefused", value).apply()

    var isAlertsRefused: Boolean
        get() = sharedPref.getBoolean("isAlertsRefused", false)
        set(value) = prefEdit.putBoolean("isAlertsRefused", value).apply()

    // ---- prayer ----

    /** Once true, a change of place no longer changes the method and the Asr rule (PrayerDefaults). */
    var isPrayerMethodByHand: Boolean
        get() = sharedPref.getBoolean("isPrayerMethodByHand", false)
        set(value) = prefEdit.putBoolean("isPrayerMethodByHand", value).apply()

    /** A key of [com.jhw.noorquran.domain.entities.PrayerMethods]. */
    var prayerMethod: String
        get() = sharedPref.getString("prayerMethod", "Karachi") ?: "Karachi"
        set(value) = prefEdit.putString("prayerMethod", value).apply()

    /** Hanafi or Shafi: decides Asr. */
    var asrMadhab: String
        get() = sharedPref.getString("asrMadhab", "Hanafi") ?: "Hanafi"
        set(value) = prefEdit.putString("asrMadhab", value).apply()

    /** A key of [HighLatitudeRule]; used only above 48 degrees. */
    var highLatitudeRule: String
        get() = sharedPref.getString("highLatitudeRule", null) ?: HighLatitudeRule.RECOMMENDED.key
        set(value) = prefEdit.putString("highLatitudeRule", value).apply()

    /** The prayer and moment of the last alert shown: none comes twice, also when the clock is set back. */
    var lastAlert: String?
        get() = sharedPref.getString("lastAlert", null)
        set(value) = prefEdit.putString("lastAlert", value).apply()

    /** True once the dialog about exact alarms has been shown: it comes by itself only once. */
    var isExactAlarmExplained: Boolean
        get() = sharedPref.getBoolean("isExactAlarmExplained", false)
        set(value) = prefEdit.putBoolean("isExactAlarmExplained", value).apply()

    /** The bell of one prayer. */
    fun isAlertOn(prayer: Prayer): Boolean = when (prayer) {
        Prayer.FAJR -> alertFajr
        Prayer.DHUHR -> alertDhuhr
        Prayer.ASR -> alertAsr
        Prayer.MAGHRIB -> alertMaghrib
        Prayer.ISHA -> alertIsha
    }

    fun setAlertOn(prayer: Prayer, isOn: Boolean) = when (prayer) {
        Prayer.FAJR -> alertFajr = isOn
        Prayer.DHUHR -> alertDhuhr = isOn
        Prayer.ASR -> alertAsr = isOn
        Prayer.MAGHRIB -> alertMaghrib = isOn
        Prayer.ISHA -> alertIsha = isOn
    }

    /** One value at once and one after every change of what a prayer alert depends on. */
    val alertChanges: Flow<Unit> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key in ALERT_KEYS) trySend(Unit)
        }
        sharedPref.registerOnSharedPreferenceChangeListener(listener)
        trySend(Unit)
        awaitClose { sharedPref.unregisterOnSharedPreferenceChangeListener(listener) }
    }.conflate()

    var alertFajr: Boolean
        get() = sharedPref.getBoolean("alertFajr", true)
        set(value) = prefEdit.putBoolean("alertFajr", value).apply()

    var alertDhuhr: Boolean
        get() = sharedPref.getBoolean("alertDhuhr", true)
        set(value) = prefEdit.putBoolean("alertDhuhr", value).apply()

    var alertAsr: Boolean
        get() = sharedPref.getBoolean("alertAsr", true)
        set(value) = prefEdit.putBoolean("alertAsr", value).apply()

    var alertMaghrib: Boolean
        get() = sharedPref.getBoolean("alertMaghrib", true)
        set(value) = prefEdit.putBoolean("alertMaghrib", value).apply()

    var alertIsha: Boolean
        get() = sharedPref.getBoolean("alertIsha", true)
        set(value) = prefEdit.putBoolean("alertIsha", value).apply()

    /** Days added to the Umm al-Qura date, -2 to +2 (see HijriDates). */
    var hijriAdjustment: Int
        get() = sharedPref.getInt("hijriAdjustment", 0)
        set(value) = prefEdit.putInt("hijriAdjustment", value.coerceIn(HijriDates.ADJUSTMENTS)).apply()

    // ---- tasbeeh ----

    /** The key of the dhikr counted last. */
    var dhikr: String?
        get() = sharedPref.getString("dhikr", null)
        set(value) = prefEdit.putString("dhikr", value).apply()

    var isTasbeehVibrating: Boolean
        get() = sharedPref.getBoolean("isTasbeehVibrating", true)
        set(value) = prefEdit.putBoolean("isTasbeehVibrating", value).apply()

    /** The volume keys count too, while the Tasbeeh screen is open. */
    var isTasbeehOnVolumeKeys: Boolean
        get() = sharedPref.getBoolean("isTasbeehOnVolumeKeys", false)
        set(value) = prefEdit.putBoolean("isTasbeehOnVolumeKeys", value).apply()

    // ---- reader ----

    /** A [QuranScript] key. */
    var script: String
        get() = sharedPref.getString("script", null) ?: QuranScript.UTHMANI.key
        set(value) = prefEdit.putString("script", value).apply()

    /**
     * A [QuranTranslation] key. Stored only when the person picks it by hand (and by the first run before F1a, so
     * those count as picked by hand); until then it is the app language's own and follows a change of language.
     */
    var translation: String
        get() = sharedPref.getString("translation", null)
            ?: (AppLanguage.of(languageTag) ?: AppLanguage.ENGLISH).firstTranslation.key
        set(value) = prefEdit.putString("translation", value).apply()

    /** True once a translation has been picked by hand: a change of the app language then leaves it. */
    val isTranslationChosen: Boolean
        get() = sharedPref.contains("translation")

    /** The second translation under each ayah; null: none. */
    var secondTranslation: String?
        get() = sharedPref.getString("secondTranslation", null)
        set(value) = prefEdit.putString("secondTranslation", value).apply()

    /** The Arabic's size in the reader, 22 to 44 in the prototype's units (Extensions.ayahTextSize). */
    var arabicFontSize: Int
        get() = sharedPref.getInt("arabicFontSize", 29)
        set(value) = prefEdit.putInt("arabicFontSize", value).apply()

    var readerPage: ReaderPage
        get() = sharedPref.getString("readerPage", null)
            ?.let { name -> ReaderPage.entries.find { it.name == name } } ?: ReaderPage.LIGHT
        set(value) = prefEdit.putString("readerPage", value.name).apply()

    /** True: the surah as one flowing text. False: ayah by ayah with the translation. */
    var isPageView: Boolean
        get() = sharedPref.getBoolean("isPageView", false)
        set(value) = prefEdit.putBoolean("isPageView", value).apply()

    /** The tafsir read last, a key of TafsirEditions; null: the first one. */
    var tafsirKey: String?
        get() = sharedPref.getString("tafsirKey", null)
        set(value) = prefEdit.putString("tafsirKey", value).apply()

    // ---- hadith ----

    /** The place (from 0) read last in each collection, by its key. */
    var hadithPlaces: Map<String, Int>
        get() = sharedPref.getString("hadithPlaces", null)
            ?.let { SerializingHelper.fromJson<Map<String, Int>>(it) } ?: emptyMap()
        set(value) = prefEdit.putString("hadithPlaces", SerializingHelper.toJson(value)).apply()

    // ---- zakat: in [zakatPref] ----

    /** ISO 4217; null: the place's own. */
    var zakatCurrency: String?
        get() = zakatPref.getString("currency", null)
        set(value) = zakatEdit.putString("currency", value).apply()

    /** A NisabBase name. */
    var zakatNisab: String?
        get() = zakatPref.getString("nisab", null)
        set(value) = zakatEdit.putString("nisab", value).apply()

    var isZakatInTola: Boolean
        get() = zakatPref.getBoolean("isInTola", false)
        set(value) = zakatEdit.putBoolean("isInTola", value).apply()

    /** The typed amounts, as plain numbers ("1234.5"), by field name. */
    var zakatAmounts: Map<String, String>
        get() = zakatPref.getString("amounts", null)
            ?.let { SerializingHelper.fromJson<Map<String, String>>(it) } ?: emptyMap()
        set(value) = zakatEdit.putString("amounts", SerializingHelper.toJson(value)).apply()

    fun clearZakat() = zakatEdit.clear().apply()

    // ---- audio ----

    /** The reciter for whole surahs (Listen). */
    var reciterId: Int
        get() = sharedPref.getInt("reciterId", 1)
        set(value) = prefEdit.putInt("reciterId", value).apply()

    /** The reciter for single ayahs (the reader); only one with ayah audio. */
    var ayahReciterId: Int
        get() = sharedPref.getInt("ayahReciterId", 1)
        set(value) = prefEdit.putInt("ayahReciterId", value).apply()

    var isWifiOnly: Boolean
        get() = sharedPref.getBoolean("isWifiOnly", true)
        set(value) = prefEdit.putBoolean("isWifiOnly", value).apply()

    /** At the end of a surah: go on with the next one. */
    var continuesNextSurah: Boolean
        get() = sharedPref.getBoolean("continuesNextSurah", false)
        set(value) = prefEdit.putBoolean("continuesNextSurah", value).apply()

    var playbackSpeed: Float
        get() = sharedPref.getFloat("playbackSpeed", 1f)
        set(value) = prefEdit.putFloat("playbackSpeed", value).apply()

    /** The key of the Track that is in the player; null: nothing. It outlives the process, not a "Stop". */
    var lastTrack: String?
        get() = sharedPref.getString("lastTrack", null)
        set(value) = prefEdit.putString("lastTrack", value).apply()

    var lastPositionMs: Long
        get() = sharedPref.getLong("lastPositionMs", 0)
        set(value) = prefEdit.putLong("lastPositionMs", value).apply()

    /** True: only that one ayah was being played. */
    var isLastTrackAlone: Boolean
        get() = sharedPref.getBoolean("isLastTrackAlone", false)
        set(value) = prefEdit.putBoolean("isLastTrackAlone", value).apply()

    private companion object {
        /** The language is for the name of the notification channel. */
        val ALERT_KEYS = setOf(
            "latitude", "longitude", "timezone", "prayerMethod", "asrMadhab", "highLatitudeRule", "languageTag",
            "alertFajr", "alertDhuhr", "alertAsr", "alertMaghrib", "alertIsha",
        )
    }
}
