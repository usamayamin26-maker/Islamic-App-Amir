package com.jhw.noorquran.ads

import com.jhw.noorquran.presentation.ads.AdPlace
import com.jhw.noorquran.presentation.ads.ScreenAds
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where ads may be, and where never (CLAUDE.md, "Ads"). */
class AdPlacesTest {

    private val main = File("src/main")
    private val defaults = Json.parseToJsonElement(AppAds.DEFAULT_JSON).jsonObject
    private val slots = Regex("ads\\.AdSlotView")

    @Test
    fun `the console's file and the app's defaults are the same`() {
        val file = Json.parseToJsonElement(File("../docs/NoorQuranAds.json").readText()).jsonObject
        // The headings are lines of slashes.
        assertEquals(defaults, file.filterValues { !it.jsonPrimitive.content.startsWith("//") })
    }

    @Test
    fun `only Google's test ids until the marketer sends ours`() {
        val ids = defaults.filterKeys { it.endsWith("_id") }.values.map { it.jsonPrimitive.content }
        assertTrue(ids.isNotEmpty() && ids.all { it.startsWith("ca-app-pub-3940256099942544") })
    }

    @Test
    fun `slots are in the allowed layouts only`() {
        val allowed = setOf(
            "activity_splash", "activity_language", "activity_onboarding", "dialog_exit_bottom_sheet", "fragment_home",
            "fragment_more", "activity_settings", "activity_calendar", "activity_zakat", "activity_saved",
            "activity_downloads", "activity_month_times",
        )
        val found = File(main, "res/layout").listFiles().orEmpty().filter { slots.containsMatchIn(it.readText()) }
        assertEquals(allowed, found.map { it.nameWithoutExtension }.toSet())
    }

    @Test
    fun `screens of worship never name the ads`() {
        val banned = ScreenAds.NO_ADS_OVER.map { it.simpleName } - "SplashActivity"
        val files = File(main, "java").walk().filter { it.nameWithoutExtension in banned }.toList()
        assertEquals(banned.size, files.size)
        files.forEach { file ->
            assertTrue(file.name, listOf("AdsController", "ScreenAds", "AdPlace").none { it in file.readText() })
        }
    }

    @Test
    fun `every place has its slot keys and ids`() {
        AdPlace.entries.forEach { place ->
            listOf("${place.key}_bottom_banner", "${place.key}_bottom_native", "admob_${place.key}_banner_id", "admob_${place.key}_native_id")
                .forEach { assertTrue(it, it in defaults) }
        }
    }
}
