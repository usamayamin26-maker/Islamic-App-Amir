package com.jhw.noorquran.domain.view_models

import android.app.Application
import android.content.Context
import android.location.Address
import androidx.test.core.app.ApplicationProvider
import com.jhw.noorquran.data.local.CityCatalog
import com.jhw.noorquran.data.repository.CityRepositoryImp
import com.jhw.noorquran.data.repository.PlaceRepositoryImp
import com.jhw.noorquran.domain.entities.AppLanguage
import com.jhw.noorquran.domain.entities.PrayerMethods
import com.jhw.noorquran.domain.entities.QuranTranslation
import com.jhw.noorquran.utils.PrayerDefaults
import com.jhw.noorquran.utils.PrayerRule
import com.jhw.noorquran.utils.SharedPref
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class FirstRunTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val sharedPref = SharedPref(context)
    private val catalog = CityCatalog(context)
    private val places = PlaceRepositoryImp(context, sharedPref, catalog)
    private val cities = CityRepositoryImp(catalog)
    private val phoneZone = TimeZone.getDefault()

    @After
    fun putZoneBack() = TimeZone.setDefault(phoneZone)

    // ---- language ----

    @Test
    fun `the first run has no language chosen, and stores none`() {
        val viewModel = LanguageViewModel(sharedPref)
        assertNull(viewModel.selected.value)
        assertNull(viewModel.store())
        assertFalse(sharedPref.isLanguageChosen)
    }

    @Test
    fun `the picked language is stored, its translation follows, and it has the tick the next time`() {
        val viewModel = LanguageViewModel(sharedPref)
        viewModel.onLanguageSelected(AppLanguage.URDU)
        assertEquals("ur", viewModel.store())
        assertEquals("urdu", sharedPref.translation)
        assertFalse(sharedPref.isTranslationChosen)
        assertEquals(AppLanguage.URDU, LanguageViewModel(sharedPref).selected.value)
    }

    @Test
    fun `a translation never picked by hand follows a later change of the app language`() {
        chooseLanguage(AppLanguage.ENGLISH)
        assertEquals("sahih_international", sharedPref.translation)
        chooseLanguage(AppLanguage.TURKISH)
        assertEquals("turkish", sharedPref.translation)
        chooseLanguage(AppLanguage.ARABIC)
        assertEquals("sahih_international", sharedPref.translation)
    }

    @Test
    fun `a translation picked by hand stays when the app language changes`() {
        chooseLanguage(AppLanguage.URDU)
        TranslationViewModel(sharedPref).choose(QuranTranslation.PICKTHALL)
        assertTrue(sharedPref.isTranslationChosen)
        chooseLanguage(AppLanguage.TURKISH)
        assertEquals("pickthall", sharedPref.translation)
    }

    @Test
    fun `a choice stored by an earlier version counts as made by hand`() {
        // Before F1a the first run stored the language's translation itself.
        sharedPref.languageTag = "ur"
        sharedPref.translation = "urdu"
        chooseLanguage(AppLanguage.GERMAN)
        assertEquals("urdu", sharedPref.translation)
    }

    @Test
    fun `adding only a second translation leaves the first following the language`() {
        chooseLanguage(AppLanguage.ENGLISH)
        TranslationViewModel(sharedPref).apply { showSecond(true); choose(QuranTranslation.URDU) }
        assertFalse(sharedPref.isTranslationChosen)
        assertEquals("urdu", sharedPref.secondTranslation)
        chooseLanguage(AppLanguage.FRENCH)
        assertEquals("french", sharedPref.translation)
    }

    private fun chooseLanguage(language: AppLanguage) = LanguageViewModel(sharedPref).run {
        onLanguageSelected(language)
        store()
    }

    @Test
    fun `English and Arabic start with Sahih International, the others with their own`() {
        val english = AppLanguage.entries.filter { it.firstTranslation.key == "sahih_international" }
        assertEquals(listOf(AppLanguage.ENGLISH, AppLanguage.ARABIC), english)
        (AppLanguage.entries - english.toSet()).forEach { assertEquals(it.tag, it.firstTranslation.languageTag) }
    }

    // ---- method and Asr ----

    @Test
    fun `every country's method is one the app offers`() {
        val countries = catalog.cities.map { it.country }.toSet()
        val offered = PrayerMethods.OFFERED.map { it.key }
        countries.forEach { assertTrue(it, PrayerDefaults.of(it).method in offered) }
        assertEquals(PrayerRule("Karachi", "Hanafi"), PrayerDefaults.of("PK"))
        assertEquals(PrayerRule("JAKIM", "Shafi"), PrayerDefaults.of("my"))
        assertEquals(PrayerRule("MuslimWorldLeague", "Shafi"), PrayerDefaults.of("GB"))
    }

    @Test
    fun `a picked city brings its zone and rule, until the person chose a rule`() = runTest {
        assertNull(places.getPlace())
        places.saveCity(cities.getCities("istanbul").data!!.single())
        assertEquals("Europe/Istanbul", places.getPlace()!!.timezone)
        assertEquals("Turkey", sharedPref.prayerMethod)
        assertEquals("Shafi", sharedPref.asrMadhab)

        sharedPref.isPrayerMethodByHand = true
        places.saveCity(cities.getCities("dubai").data!!.single())
        assertEquals("Asia/Dubai", sharedPref.timezone)
        assertEquals("Turkey", sharedPref.prayerMethod)
    }

    // ---- GPS ----

    @Test
    fun `a position without a name takes the nearest city and the phone's zone`() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Dubai"))
        val place = places.placeAt(29.39, 71.68, address = null)
        assertEquals("Bahawalpur", place.name)
        assertEquals("PK", place.country)
        assertEquals("Asia/Dubai", place.timezone)
        assertEquals("بہاولپور", place.nameIn("ur"))
        assertEquals("Bahawalpur", place.nameIn("ar"))
    }

    @Test
    fun `the Geocoder's name and country win, and two decimals are kept`() {
        val address = Address(Locale.ENGLISH).apply {
            locality = "Windsor"
            countryCode = "CA"
        }
        val place = places.placeAt(42.31234, -83.03678, address)
        places.savePlace(place)
        val saved = places.getPlace()!!
        assertEquals("Windsor", saved.nameIn("ur")) // no Urdu name known
        assertEquals(42.31, saved.latitude, 0.0)
        assertEquals(-83.04, saved.longitude, 0.0)
        assertEquals("ISNA", sharedPref.prayerMethod)
    }

    // ---- city search ----

    @Test
    fun `cities are found in English and in Urdu, also from an Arabic keyboard`() = runTest {
        suspend fun names(query: String) = cities.getCities(query).data!!.map { it.name }
        assertEquals(listOf("Bahawalpur"), names(" bahaw "))
        assertEquals(listOf("Lahore"), names("لاہور"))
        assertEquals(listOf("Lahore"), names("لاهور")) // Arabic heh
        assertEquals(listOf("Karachi"), names("كراچي")) // Arabic kaf and yeh
        assertEquals(2, names("Hyderabad").size)
        assertTrue(names("zzz").isEmpty())
    }
}
