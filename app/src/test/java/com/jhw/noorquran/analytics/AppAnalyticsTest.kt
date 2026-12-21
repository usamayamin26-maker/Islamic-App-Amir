package com.jhw.noorquran.analytics

import com.jhw.noorquran.domain.entities.AppLanguage
import com.jhw.noorquran.domain.entities.ShareFormat
import com.jhw.noorquran.domain.entities.ShareKind
import com.jhw.noorquran.utils.RateUsPrompt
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

    /** Every value a parameter can ever have, except numbers. */
    private val fixedValues = setOf(AppAnalytics.ON, AppAnalytics.OFF) +
        AppLanguage.entries.map { it.tag } +
        ShareKind.entries.map { it.name.lowercase() } +
        ShareFormat.entries.map { it.name.lowercase() } +
        AnalyticsTool.entries.map { it.id } +
        RateUsPrompt.Trigger.entries.map { it.name.lowercase() } +
        AnalyticsScreen.entries.map { it.id }

    @Before fun record() { AppAnalytics.sink = sent }
    @After fun stop() { AppAnalytics.sink = null }

    /** Every event with every value it can carry. */
    private fun sendEverything() {
        AppAnalytics.onboardingDone()
        AppLanguage.entries.forEach(AppAnalytics::languageChanged)
        (1..114).forEach(AppAnalytics::surahOpened)
        listOf(1, 7, 12, 13, 400).forEach(AppAnalytics::audioStarted)
        AppAnalytics.downloadDone()
        AppAnalytics.prayerAlertsChanged(true)
        AppAnalytics.prayerAlertsChanged(false)
        ShareKind.entries.forEach { kind -> ShareFormat.entries.forEach { AppAnalytics.sharePicture(kind, it) } }
        AnalyticsTool.entries.forEach(AppAnalytics::toolOpened)
        RateUsPrompt.Trigger.entries.forEach(AppAnalytics::rateUsShown)
        (1..5).forEach(AppAnalytics::rateUsSubmitted)
        AnalyticsScreen.entries.forEach(AppAnalytics::screen)
    }

    @Test
    fun `every event is sent with its own parameters only, and every value is a number or from a fixed list`() {
        sendEverything()
        val byId = AnalyticsEvent.entries.associateBy { it.id }
        assertEquals(AnalyticsEvent.entries.map { it.id }.toSet() + "screen_view", sent.events.map { it.first }.toSet())
        sent.events.forEach { (name, params) ->
            val allowed = byId[name]?.params?.map { it.id }?.toSet() ?: setOf(AppAnalytics.PARAM_SCREEN_NAME)
            assertEquals(name, allowed, params.keys)
            params.values.forEach { value -> assertTrue("$name $value", value is Long || value in fixedValues) }
        }
        val keys = sent.events.flatMap { it.second.keys }.toSet() + AppAnalytics.KEY_SCREEN
        keys.forEach { key -> assertFalse(key, key in banned) }
        assertTrue(sent.crashScreens.all { it in AnalyticsScreen.entries.map(AnalyticsScreen::id) })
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
            listOf(
                "onboarding_done", "language_changed", "surah_opened", "audio_started", "download_done",
                "prayer_alerts_changed", "share_picture", "tool_opened", "rate_us_shown", "rate_us_submit",
            ),
            AnalyticsEvent.entries.map { it.id },
        )
        val names = AnalyticsEvent.entries.map { it.id } + AnalyticsScreen.entries.map { it.id } +
            AnalyticsParam.entries.map { it.id } + AnalyticsTool.entries.map { it.id } + AnalyticsProblem.entries.map { it.id }
        assertTrue(names.all { Regex("[a-z][a-z_]{0,39}").matches(it) })
        assertEquals(AnalyticsScreen.entries.size, AnalyticsScreen.entries.map { it.id }.toSet().size)
    }

    @Test
    fun `the same screen twice in a row counts once`() {
        AppAnalytics.screen(AnalyticsScreen.SETTINGS)
        AppAnalytics.screen(AnalyticsScreen.HOME)
        AppAnalytics.screen(AnalyticsScreen.HOME)
        assertEquals(listOf("settings", "home"), sent.crashScreens.takeLast(2))
        assertEquals(1, sent.events.count { it.second.values.single() == "home" })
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
