package com.jhw.noorquran.presentation

import android.content.Context
import android.content.Intent
import com.jhw.noorquran.domain.entities.AyahId
import com.jhw.noorquran.domain.entities.ShareText
import com.jhw.noorquran.presentation.duas.DuaDetailActivity
import com.jhw.noorquran.presentation.duas.DuaListActivity
import com.jhw.noorquran.presentation.duas.DuasActivity
import com.jhw.noorquran.presentation.hadith.HadithActivity
import com.jhw.noorquran.presentation.hadith.HadithDetailActivity
import com.jhw.noorquran.presentation.hadith.HadithListActivity
import com.jhw.noorquran.presentation.home.ShareCardActivity
import com.jhw.noorquran.presentation.names.NameDetailActivity
import com.jhw.noorquran.presentation.names.NamesActivity
import com.jhw.noorquran.presentation.saved.SavedActivity
import com.jhw.noorquran.presentation.settings.CreditsActivity
import com.jhw.noorquran.presentation.settings.SettingsActivity
import com.jhw.noorquran.presentation.zakat.ZakatActivity
import com.jhw.noorquran.presentation.calendar.CalendarActivity
import com.jhw.noorquran.presentation.home.GoalActivity
import com.jhw.noorquran.presentation.listen.DownloadsActivity
import com.jhw.noorquran.presentation.listen.PlayerActivity
import com.jhw.noorquran.presentation.listen.ReciterActivity
import com.jhw.noorquran.presentation.onboarding.LanguageActivity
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
import com.jhw.noorquran.presentation.tasbeeh.TasbeehActivity

/** The one place that knows how to open each screen. */
object Screens {
    fun language(context: Context): Intent = LanguageActivity.fromSettings(context)
    fun city(context: Context): Intent = Intent(context, CityPickerActivity::class.java)

    fun monthTimes(context: Context): Intent = Intent(context, MonthTimesActivity::class.java)
    fun prayerSettings(context: Context): Intent = Intent(context, PrayerSettingsActivity::class.java)
    fun ramadan(context: Context): Intent = Intent(context, RamadanActivity::class.java)

    fun search(context: Context): Intent = Intent(context, SearchActivity::class.java)
    fun reader(context: Context, id: AyahId): Intent = ReaderActivity.surah(context, id.surah, id.ayah)
    fun juz(context: Context, juz: Int): Intent = ReaderActivity.juz(context, juz)
    fun translations(context: Context): Intent = Intent(context, TranslationActivity::class.java)
    fun words(context: Context, id: AyahId): Intent = WordByWordActivity.intent(context, id)
    fun tafsir(context: Context, id: AyahId): Intent = TafsirActivity.intent(context, id)

    fun player(context: Context): Intent = Intent(context, PlayerActivity::class.java)
    fun reciters(context: Context, isForAyahs: Boolean): Intent = ReciterActivity.intent(context, isForAyahs)
    fun downloads(context: Context): Intent = Intent(context, DownloadsActivity::class.java)

    fun goal(context: Context): Intent = Intent(context, GoalActivity::class.java)
    fun qibla(context: Context): Intent = Intent(context, QiblaActivity::class.java)
    fun tasbeeh(context: Context): Intent = Intent(context, TasbeehActivity::class.java)
    fun calendar(context: Context): Intent = Intent(context, CalendarActivity::class.java)
    fun shareCard(context: Context, text: ShareText): Intent = ShareCardActivity.intent(context, text)
    fun duas(context: Context): Intent = Intent(context, DuasActivity::class.java)
    fun duaTopic(context: Context, topic: String): Intent = DuaListActivity.intent(context, topic)
    fun dua(context: Context, id: Int): Intent = DuaDetailActivity.intent(context, id)
    fun hadithCollections(context: Context): Intent = Intent(context, HadithActivity::class.java)
    fun hadithList(context: Context, collection: String): Intent = HadithListActivity.intent(context, collection)
    fun hadith(context: Context, collection: String, number: String): Intent =
        HadithDetailActivity.intent(context, collection, number)
    fun hadithSearch(context: Context, collection: String?, name: String? = null): Intent =
        SearchActivity.forHadith(context, collection, name)
    fun names(context: Context): Intent = Intent(context, NamesActivity::class.java)
    fun name(context: Context, number: Int): Intent = NameDetailActivity.intent(context, number)
    fun zakat(context: Context): Intent = Intent(context, ZakatActivity::class.java)
    fun saved(context: Context): Intent = Intent(context, SavedActivity::class.java)
    fun settings(context: Context): Intent = Intent(context, SettingsActivity::class.java)
    fun credits(context: Context): Intent = Intent(context, CreditsActivity::class.java)

    fun open(context: Context, screen: Intent) = context.startActivity(screen)
}
