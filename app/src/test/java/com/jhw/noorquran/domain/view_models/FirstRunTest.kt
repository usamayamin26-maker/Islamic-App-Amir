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
import com.jhw.noorquran.utils.PrayerDefaults
import com.jhw.noorquran.utils.PrayerRule
import com.jhw.noorquran.utils.SharedPref
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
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
    fun `the first run suggests the phone's language and sets the translation`() {
        val viewModel = LanguageViewModel(sharedPref)
        viewModel.start(listOf("sv-SE", "ur-PK", "en-US"))
        assertEquals(AppLanguage.URDU, viewModel.selected.value)
        assertEquals("ur", viewModel.store(isFirstRun = true))
        assertEquals("urdu", sharedPref.translation)
    }

    @Test
    fun `an unknown phone language falls back to English`() {
        val viewModel = LanguageViewModel(sharedPref)
        viewModel.start(listOf("sv-SE"))
        assertEquals(AppLanguage.ENGLISH, viewModel.selected.value)
    }

    @Test
    fun `from Settings the translation stays`() {
        sharedPref.translation = "pickthall"
        val viewModel = LanguageViewModel(sharedPref)
        viewModel.start(emptyList())
        viewModel.onLanguageSelected(AppLanguage.TURKISH)
        assertEquals("tr", viewModel.store(isFirstRun = false))
        assertEquals("pickthall", sharedPref.translation)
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
