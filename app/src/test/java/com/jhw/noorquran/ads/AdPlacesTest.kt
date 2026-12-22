package com.jhw.noorquran.ads

import com.jhw.noorquran.presentation.ads.AdPlace
import com.jhw.noorquran.presentation.ads.ScreenAds
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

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
    fun `every id is ours and used once`() {
        val ids = defaults.filterKeys { it.endsWith("_id") }.mapValues { it.value.jsonPrimitive.content }
        // The picture-in-picture beta has no unit yet: blank means no such ad.
        val units = ids - "app_id" - listOfNotNull("admob_app_pip_id".takeIf { ids[it] == "" }).toSet()
        units.forEach { (key, id) -> assertTrue(key, Regex("ca-app-pub-7110216306365136/\\d{10}").matches(id)) }
        assertEquals(units.size, units.values.toSet().size)
        // The manifest's app id is the same one.
        assertTrue(ids.getValue("app_id") in File(main, "AndroidManifest.xml").readText())
    }

    @Test
    fun `slots are in the allowed layouts only`() {
        val allowed = setOf(
            "activity_splash", "activity_language", "activity_onboarding", "dialog_exit_bottom_sheet", "fragment_home",
            "fragment_more", "activity_settings", "activity_calendar", "activity_zakat", "activity_saved",
            "activity_downloads", "activity_month_times",
            // The mid slot of More.
            "item_ad_slot",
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
    fun `the top and bottom slots are fixed, only the mid slot scrolls`() {
        val screens = File(main, "res/layout").listFiles().orEmpty()
            .filter { slots.containsMatchIn(it.readText()) && it.nameWithoutExtension !in setOf("dialog_exit_bottom_sheet", "item_ad_slot") }
        screens.forEach { file ->
            val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement
            val frame = if (root.tagName.endsWith("AdFrame")) root else root.getElementsByTagName(FRAME).item(0) as Element
            val children = (0 until frame.childNodes.length).map { frame.childNodes.item(it) }.filterIsInstance<Element>()
            assertEquals(file.name, "@+id/ad_slot_top", children.first().getAttribute("android:id"))
            assertEquals(file.name, "@+id/ad_slot_bottom", children.last().getAttribute("android:id"))
        }
    }

    @Test
    fun `every place has its slot keys, and only the launch screens have ids of their own`() {
        (AdPlace.entries - AdPlace.EXIT).forEach { place ->
            listOf("top", "bottom").forEach { position ->
                listOf("banner", "native").forEach { assertTrue("${place.key} $position", "${place.key}_${position}_$it" in defaults) }
            }
        }
        val own = defaults.keys.filter { it.endsWith("_banner_id") }.map { it.removePrefix("admob_").removeSuffix("_banner_id") }
        assertEquals(listOf("app", "splash", "language", "onboarding_1", "onboarding_2", "onboarding_3"), own)
        assertEquals(listOf(AdPlace.LANGUAGE), AdPlace.entries.filter { it.units != null })
    }

    @Test
    fun `picture-in-picture has a corner key for each of its screens, off until the console says so`() {
        val keys = defaults.filterKeys { it.endsWith("_pip") }
        assertEquals(AdPlace.entries.filter { it.hasPip }.map { it.pipKey }.toSet(), keys.keys)
        keys.forEach { (key, value) -> assertEquals(key, "0", value.jsonPrimitive.content) }
    }

    private companion object {
        const val FRAME = "com.jhw.noorquran.presentation.components.AdFrame"
    }
}
