package com.jhw.noorquran.analytics

import com.jhw.noorquran.BuildConfig
import com.jhw.noorquran.domain.entities.AppLanguage
import com.jhw.noorquran.domain.entities.ShareFormat
import com.jhw.noorquran.domain.entities.ShareKind
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.w3c.dom.Element

/**
 * What may reach Firebase: fixed names, numbers and values from fixed lists only. Never a place or city, a search,
 * a zakat figure, an own dhikr, or which ayahs, duas, hadith or names someone saved.
 */
class AppAnalyticsTest {

    private class Recorder : AppAnalytics.Sink {
        val events = mutableListOf<Pair<String, Map<String, Any>>>()
        val crashScreens = mutableListOf<String>()
        val errors = mutableListOf<Throwable>()
        override fun event(name: String, params: Map<String, Any>) { events += name to params }
        override fun crashScreen(name: String) { crashScreens += name }
        override fun nonFatal(error: Throwable) { errors += error }
    }

    private val sent = Recorder()
    private val main = listOf(File("src/main"), File("app/src/main")).first { it.isDirectory }

    private val banned = listOf(
        "lat", "lng", "lon", "latitude", "longitude", "location", "coordinates", "city", "place", "country", "address",
        "query", "search", "text", "term", "zakat", "amount", "gold", "silver", "cash", "nisab", "wealth", "currency",
        "dhikr", "own_dhikr", "count", "ayah", "verse", "dua", "hadith", "name", "names", "bookmark", "saved", "title",
        "user", "user_id", "email", "phone", "device",
    )

    /** Every value a parameter can ever have, except numbers and the app's version. */
    private val fixedValues = setOf(AppAnalytics.ON, AppAnalytics.OFF) +
        AppLanguage.entries.map { it.tag } +
        ShareKind.entries.map { it.name.lowercase() } +
        ShareFormat.entries.map { it.name.lowercase() }

    @Before fun record() { AppAnalytics.sink = sent }
    @After fun stop() { AppAnalytics.sink = null }

    /** Every app event with every value it can carry. */
    private fun sendEverything() {
        AppAnalytics.onboardingDone()
        (1..114).forEach(AppAnalytics::surahOpened)
        listOf(1, 7, 12, 13, 400).forEach(AppAnalytics::audioStarted)
        AppAnalytics.downloadDone()
        ShareKind.entries.forEach { kind -> ShareFormat.entries.forEach { AppAnalytics.sharePicture(kind, it) } }
    }

    @Test
    fun `every app event is sent with its own parameters and the version only, every value a number or from a fixed list`() {
        sendEverything()
        val byId = AnalyticsEvent.entries.associateBy { it.id }
        assertEquals(AnalyticsEvent.entries.map { it.id }.toSet(), sent.events.map { it.first }.toSet())
        sent.events.forEach { (name, params) ->
            assertEquals(name, byId.getValue(name).params.map { it.id }.toSet() + "app_version", params.keys)
            params.filterKeys { it != "app_version" }.values
                .forEach { value -> assertTrue("$name $value", value is Long || value in fixedValues) }
        }
        val keys = sent.events.flatMap { it.second.keys }.toSet() + AppAnalytics.KEY_SCREEN + eventKeys
        keys.forEach { key -> assertFalse(key, key in banned) }
    }

    @Test
    fun `numbers out of range are not sent`() {
        AppAnalytics.surahOpened(0)
        AppAnalytics.surahOpened(115)
        AppAnalytics.audioStarted(0)
        assertTrue(sent.events.isEmpty())
    }

    @Test
    fun `the events and their names`() {
        assertEquals(
            listOf("onboarding_done", "surah_opened", "audio_started", "download_done", "share_picture"),
            AnalyticsEvent.entries.map { it.id },
        )
        val names = AnalyticsEvent.entries.map { it.id } + AnalyticsScreen.entries.map { it.id } +
            AnalyticsParam.entries.map { it.id } + AnalyticsProblem.entries.map { it.id } +
            listOf("screen_view", "button_click", "popup_shown")
        assertTrue(names.all { Regex("[a-z][a-z_]{0,39}").matches(it) })
        assertEquals(AnalyticsScreen.entries.size, AnalyticsScreen.entries.map { it.id }.toSet().size)
    }

    @Test
    fun `screens, buttons and popups go as in the other JH apps, each with the version`() {
        AppEvents.screen("settings")
        AppEvents.tap("share_app")
        AppEvents.click("bottom_nav", "home")
        AppEvents.popup("exit")
        assertEquals(listOf("screen_view", "button_click", "button_click", "popup_shown"), sent.events.map { it.first }.takeLast(4))
        val (screen, tap, nav, popup) = sent.events.takeLast(4).map { it.second }
        assertEquals("settings", screen["screen_name"])
        assertEquals(mapOf("screen" to "settings", "button" to "share_app"), tap - "app_version")
        assertEquals(mapOf("screen" to "bottom_nav", "button" to "home"), nav - "app_version")
        assertEquals(mapOf("popup" to "exit", "screen" to "settings"), popup - "app_version")
        assertTrue(sent.events.takeLast(4).all { it.second["app_version"] == BuildConfig.VERSION_NAME })
        assertEquals("settings", sent.crashScreens.last())
    }

    @Test
    fun `the same screen twice in a row counts once`() {
        AppEvents.screen("settings")
        AppEvents.screen("home")
        AppEvents.screen("home")
        assertEquals(listOf("settings", "home"), sent.crashScreens.takeLast(2))
        assertEquals(1, sent.events.count { it.second["screen_name"] == "home" })
    }

    @Test
    fun `log keeps to Firebase's limits and types`() {
        AppAnalytics.log("e".repeat(50), mapOf("k".repeat(45) to "v".repeat(150), "n" to 3, "d" to 1.5, "b" to true, "x" to null))
        val (name, params) = sent.events.last()
        assertEquals(40, name.length)
        assertEquals(mapOf("k".repeat(40) to "v".repeat(100), "n" to 3L, "d" to 1.5, "b" to 1L), params)
    }

    /** Parameter names the screen, button and popup events may carry; their values are fixed names too. */
    private val eventKeys = setOf("app_version", "screen_name", "screen", "button", "popup", "language", "prayer", "state", "trigger", "stars")

    /** What a call's name may be besides a fixed "snake_case" text: names from fixed lists, never what the user typed. */
    private val fixedExpressions = setOf(
        "screenName", "name", "popup", "button", "tab.name.lowercase(Locale.ROOT)", "resources.getResourceEntryName(title)", "resources.getResourceEntryName(label)",
        "root.resources.getResourceEntryName(tool.title)", "action.name.lowercase(java.util.Locale.ROOT)",
        "currentScreen ?: \"unknown\"", "screen",
    )

    @Test
    fun `every screen, button and popup name in the code is a fixed name, and its extra values come from fixed lists`() {
        val calls = Regex("""(AppEvents\.(?:screen|tap|click|popup)\(|reportTap\(|asPopup\(|(?<!val )button = |(?<!val )popup = )((?:[^,()\n]|\([^()]*\))+)""")
        var found = 0
        File(main, "java").walkTopDown().filter { it.extension == "kt" }.forEach { file ->
            file.readLines().filterNot { it.trimStart().startsWith("*") || it.trimStart().startsWith("fun ") }.forEach { line ->
                calls.findAll(line).forEach { match ->
                    val first = match.groupValues[2].trim()
                    found++
                    val choice = Regex("if \\(.*\\) \"[a-z][a-z0-9_]*\" else \"[a-z][a-z0-9_]*\"")
                    assertTrue(
                        "${file.name}: $line",
                        Regex("\"[a-z][a-z0-9_]*\"").matches(first) || first in fixedExpressions || choice.matches(first),
                    )
                }
                if (calls.containsMatchIn(line)) {
                    Regex("\"(\\w+)\" to ").findAll(line).forEach { assertTrue("${file.name}: $line", it.groupValues[1] in eventKeys) }
                }
            }
        }
        assertTrue(found > 60)
    }

    @Test
    fun `every activity has a screen name`() {
        val nodes = elements("activity").map { it.getAttribute("android:name") }.filter { it.startsWith(".presentation") }
        val named = AnalyticsScreen.entries.mapNotNull { it.activity?.name?.removePrefix("com.jhw.noorquran") }
        assertEquals(nodes.filterNot { it.endsWith(".MainActivity") }.toSet(), named.toSet())
    }

    @Test
    fun `only AppAnalytics, the ads config and the push messages talk to Firebase, and nobody sets a user, a property, a key or a log`() {
        val sources = File(main, "java").walkTopDown().filter { it.extension == "kt" }.associate { it.name to it.readText() }
        assertEquals(setOf("AppAnalytics.kt", "RemoteConfigManager.kt", "AppMessagingService.kt"), sources.filterValues { "com.google.firebase" in it }.keys)
        // The ads read their JSON from Remote Config, and nothing else of Firebase.
        val ads = Regex("import com\\.google\\.firebase\\.(\\w+)").findAll(sources.getValue("RemoteConfigManager.kt"))
        assertEquals(setOf("Firebase", "remoteconfig"), ads.map { it.groupValues[1] }.toSet())
        val push = Regex("import com\\.google\\.firebase\\.(\\w+)").findAll(sources.getValue("AppMessagingService.kt"))
        assertEquals(setOf("messaging"), push.map { it.groupValues[1] }.toSet())
        val calls = listOf("setUserId(", "setUserProperty(", "setCustomKey(", "setCustomKeys(", "crashlytics.log(", ".log(\"")
        sources.forEach { (file, text) ->
            calls.forEach { call ->
                val allowed = if (file == "AppAnalytics.kt" && call == "setCustomKey(") 1 else 0
                assertEquals("$file $call", allowed, text.split(call).size - 1)
            }
        }
    }

    @Test
    fun `collection follows the build type, and Analytics takes no advertising id`() {
        val meta = elements("meta-data").associate { it.getAttribute("android:name") to it.getAttribute("android:value") }
        assertEquals("\${FIREBASE_COLLECTION}", meta["firebase_analytics_collection_enabled"])
        assertEquals("\${FIREBASE_COLLECTION}", meta["firebase_crashlytics_collection_enabled"])
        assertEquals("false", meta["google_analytics_adid_collection_enabled"])
        assertEquals("false", meta["google_analytics_ssaid_collection_enabled"])
        assertEquals("false", meta["google_analytics_automatic_screen_reporting_enabled"])
        assertEquals("false", meta["google_analytics_default_allow_ad_personalization_signals"])
        // The permission is there for the ads (ads/), not for Analytics.
        val permissions = elements("uses-permission").map { it.getAttribute("android:name") }
        assertTrue("com.google.android.gms.permission.AD_ID" in permissions)
        val gradle = File(main, "../../build.gradle.kts").readText()
        val release = gradle.substringAfter("release {").substringBefore("proguardFiles")
        assertTrue("[\"FIREBASE_COLLECTION\"] = \"true\"" in release)
        assertEquals(1, Regex("FIREBASE_COLLECTION\"\\] = \"true\"").findAll(gradle).count())
        assertTrue("manifestPlaceholders[\"FIREBASE_COLLECTION\"] = \"false\"" in gradle.substringBefore("buildTypes {"))
    }

    // ---------- crash messages ----------

    private fun chain(error: Throwable) = generateSequence(error) { it.cause }.toList()

    @Test
    fun `a crash loses its messages but keeps type, causes and stack trace`() {
        val cause = IllegalArgumentException("Bahawalpur, 29.39, 71.68")
        val crash = IllegalStateException("search: rahman", cause)
        crash.addSuppressed(RuntimeException("gold 1250000"))
        val frames = crash.stackTrace.toList()
        val clean = withoutMessages(crash)
        val text = clean.stackTraceToString()
        listOf("Bahawalpur", "29.39", "rahman", "1250000").forEach { assertFalse(it, it in text) }
        assertEquals(2, chain(clean).size)
        assertTrue("java.lang.IllegalStateException" in text && "java.lang.IllegalArgumentException" in text)
        assertEquals(frames, clean.stackTrace.toList())
    }

    private class OwnText(private val what: String) : Exception() {
        override val message: String get() = "lost $what"
    }

    @Test
    fun `an exception that builds its own text is replaced by its type`() {
        val clean = withoutMessages(RuntimeException("x", OwnText("My own dhikr")))
        assertFalse("dhikr" in clean.stackTraceToString())
        assertTrue(chain(clean).last().message!!.endsWith("OwnText"))
        assertNull(chain(clean).last().cause)
    }

    @Test
    fun `a chain that points at itself ends`() {
        val a = OwnText("a")
        val b = RuntimeException("b", a)
        a.initCause(b)
        assertFalse("lost" in withoutMessages(b).stackTraceToString())
    }

    @Test
    fun `a handled error carries only the problem's name and the cleaned cause`() {
        AppAnalytics.handledError(AnalyticsProblem.DATABASE, IllegalStateException("UPDATE dhikrs SET text = 'Subhan Allah'"))
        val reported = sent.errors.single()
        val text = reported.stackTraceToString()
        assertEquals("database", reported.message)
        assertFalse("Subhan" in text)
        assertTrue("java.lang.IllegalStateException" in text)
    }

    @Test
    fun `nothing throws without a sink`() {
        AppAnalytics.sink = null
        sendEverything()
        AppAnalytics.handledError(AnalyticsProblem.PLAYER, RuntimeException())
    }

    private fun elements(tag: String): List<Element> {
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(main, "AndroidManifest.xml")).getElementsByTagName(tag)
        return (0 until nodes.length).map { nodes.item(it) as Element }
    }
}
