package com.jhw.noorquran.analytics

import com.jhw.noorquran.presentation.calendar.CalendarActivity
import com.jhw.noorquran.presentation.duas.DuaDetailActivity
import com.jhw.noorquran.presentation.duas.DuaListActivity
import com.jhw.noorquran.presentation.duas.DuasActivity
import com.jhw.noorquran.presentation.hadith.HadithActivity
import com.jhw.noorquran.presentation.hadith.HadithDetailActivity
import com.jhw.noorquran.presentation.hadith.HadithListActivity
import com.jhw.noorquran.presentation.home.GoalActivity
import com.jhw.noorquran.presentation.home.ShareCardActivity
import com.jhw.noorquran.presentation.listen.DownloadsActivity
import com.jhw.noorquran.presentation.listen.PlayerActivity
import com.jhw.noorquran.presentation.listen.ReciterActivity
import com.jhw.noorquran.presentation.names.NameDetailActivity
import com.jhw.noorquran.presentation.names.NamesActivity
import com.jhw.noorquran.presentation.onboarding.LanguageActivity
import com.jhw.noorquran.presentation.onboarding.OnboardingActivity
import com.jhw.noorquran.presentation.onboarding.SetupActivity
import com.jhw.noorquran.presentation.onboarding.SplashActivity
import com.jhw.noorquran.presentation.prayer.CityPickerActivity
import com.jhw.noorquran.presentation.prayer.MonthTimesActivity
import com.jhw.noorquran.presentation.prayer.PrayerSettingsActivity
import com.jhw.noorquran.presentation.prayer.QiblaActivity
import com.jhw.noorquran.presentation.prayer.RamadanActivity
import com.jhw.noorquran.presentation.quran.ReaderActivity
import com.jhw.noorquran.presentation.quran.SearchActivity
import com.jhw.noorquran.presentation.quran.TafsirActivity
import com.jhw.noorquran.presentation.quran.TranslationActivity
import com.jhw.noorquran.presentation.quran.WordByWordActivity
import com.jhw.noorquran.presentation.saved.SavedActivity
import com.jhw.noorquran.presentation.settings.CreditsActivity
import com.jhw.noorquran.presentation.settings.SettingsActivity
import com.jhw.noorquran.presentation.tasbeeh.TasbeehActivity
import com.jhw.noorquran.presentation.zakat.ZakatActivity

/**
 * The actions that are counted, with the only parameters each may carry ([AnalyticsParam]). A value is always
 * a number or comes from a fixed list: never text someone typed, a place, a figure or what they saved.
 */
enum class AnalyticsEvent(val id: String, val params: Set<AnalyticsParam> = emptySet()) {
    ONBOARDING_DONE("onboarding_done"),
    LANGUAGE_CHANGED("language_changed", setOf(AnalyticsParam.LANGUAGE)),
    SURAH_OPENED("surah_opened", setOf(AnalyticsParam.SURAH)),
    AUDIO_STARTED("audio_started", setOf(AnalyticsParam.RECITER)),
    DOWNLOAD_DONE("download_done"),
    PRAYER_ALERTS_CHANGED("prayer_alerts_changed", setOf(AnalyticsParam.STATE)),
    SHARE_PICTURE("share_picture", setOf(AnalyticsParam.KIND, AnalyticsParam.FORMAT)),
    TOOL_OPENED("tool_opened", setOf(AnalyticsParam.TOOL)),
    RATE_US_SHOWN("rate_us_shown", setOf(AnalyticsParam.TRIGGER)),
    RATE_US_SUBMIT("rate_us_submit", setOf(AnalyticsParam.STARS)),
}

/** Parameter names. Their values: [AppAnalytics] builds them from enums and numbers only. */
enum class AnalyticsParam(val id: String) {
    /** An app language tag, one of the eleven (AppLanguage). */
    LANGUAGE("language"),

    /** 1 to 114. */
    SURAH("surah"),

    /** The API's reciter number. */
    RECITER("reciter"),

    /** "on" or "off". */
    STATE("state"),

    /** ShareKind: ayah, dua, hadith, name. */
    KIND("kind"),

    /** ShareFormat: square, status. */
    FORMAT("format"),

    /** [AnalyticsTool]. */
    TOOL("tool"),

    /** RateUsPrompt.Trigger: auto, exit. */
    TRIGGER("trigger"),

    /** 1 to 5. */
    STARS("stars"),
}

/** The tools counted by `tool_opened`, each by its screen. */
enum class AnalyticsTool(val id: String, val activity: Class<*>) {
    QIBLA("qibla", QiblaActivity::class.java),
    TASBEEH("tasbeeh", TasbeehActivity::class.java),
    CALENDAR("calendar", CalendarActivity::class.java),
    RAMADAN("ramadan", RamadanActivity::class.java),
    ZAKAT("zakat", ZakatActivity::class.java),
    DUAS("duas", DuasActivity::class.java),
    HADITH("hadith", HadithActivity::class.java),
    NAMES("names", NamesActivity::class.java),
    ;

    companion object {
        fun of(activity: Class<*>): AnalyticsTool? = entries.firstOrNull { it.activity == activity }
    }
}

/** The handled errors worth a Crashlytics report. A lost connection is never one of them. */
enum class AnalyticsProblem(val id: String) {
    DATABASE("database"),
    ALARM_PLANNING("alarm_planning"),
    PLAYER("player"),
}

/** The screens, by fixed names: the only values `screen_view` and the crash reports ever carry. */
enum class AnalyticsScreen(val id: String, val activity: Class<*>? = null) {
    SPLASH("splash", SplashActivity::class.java),
    LANGUAGE("language", LanguageActivity::class.java),
    ONBOARDING("onboarding", OnboardingActivity::class.java),
    SETUP("setup", SetupActivity::class.java),
    HOME("home"),
    QURAN("quran"),
    PRAYER("prayer"),
    LISTEN("listen"),
    MORE("more"),
    READER("reader", ReaderActivity::class.java),
    SEARCH("search", SearchActivity::class.java),
    TRANSLATIONS("translations", TranslationActivity::class.java),
    WORD_BY_WORD("word_by_word", WordByWordActivity::class.java),
    TAFSIR("tafsir", TafsirActivity::class.java),
    CITY("city", CityPickerActivity::class.java),
    MONTH_TIMES("month_times", MonthTimesActivity::class.java),
    PRAYER_SETTINGS("prayer_settings", PrayerSettingsActivity::class.java),
    QIBLA("qibla", QiblaActivity::class.java),
    RAMADAN("ramadan", RamadanActivity::class.java),
    PLAYER("player", PlayerActivity::class.java),
    RECITERS("reciters", ReciterActivity::class.java),
    DOWNLOADS("downloads", DownloadsActivity::class.java),
    GOAL("goal", GoalActivity::class.java),
    SHARE_PICTURE("share_picture", ShareCardActivity::class.java),
    TASBEEH("tasbeeh", TasbeehActivity::class.java),
    CALENDAR("calendar", CalendarActivity::class.java),
    DUAS("duas", DuasActivity::class.java),
    DUA_LIST("dua_list", DuaListActivity::class.java),
    DUA("dua", DuaDetailActivity::class.java),
    HADITH("hadith", HadithActivity::class.java),
    HADITH_LIST("hadith_list", HadithListActivity::class.java),
    HADITH_DETAIL("hadith_detail", HadithDetailActivity::class.java),
    NAMES("names", NamesActivity::class.java),
    NAME("name", NameDetailActivity::class.java),
    ZAKAT("zakat", ZakatActivity::class.java),
    SAVED("saved", SavedActivity::class.java),
    SETTINGS("settings", SettingsActivity::class.java),
    CREDITS("credits", CreditsActivity::class.java),
    ;

    companion object {
        fun of(activity: Class<*>): AnalyticsScreen? = entries.firstOrNull { it.activity == activity }
    }
}
