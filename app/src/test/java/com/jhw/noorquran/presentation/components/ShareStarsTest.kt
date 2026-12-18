package com.jhw.noorquran.presentation.components

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.jhw.noorquran.domain.entities.ShareBackground
import com.jhw.noorquran.domain.entities.ShareContent
import com.jhw.noorquran.domain.entities.ShareFormat
import com.jhw.noorquran.domain.entities.ShareKind
import com.jhw.noorquran.domain.entities.ShareText
import com.jhw.noorquran.testutil.fixture
import com.jhw.noorquran.utils.SkyStars
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * N7 left stars between the Arabic letters, where they read as dots of the letters. On every share picture no star,
 * sun or moon may come within 24 pixels of any line of text, measured here from the laid-out lines themselves.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ShareStarsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val renderer = ShareCardRenderer(context)
    private val skies = ShareBackground.entries - ShareBackground.PLAIN

    private val short = ShareText(ShareKind.AYAH, "قُلْ هُوَ ٱللَّهُ أَحَدٌ", "Say, He is Allah, One.", reference = "Al-Ikhlas 112:1")

    private val long = JSONObject(fixture("ayah_2_282")).getJSONObject("data").let { data ->
        val verse = data.getJSONObject("verse")
        ShareText(
            ShareKind.AYAH,
            verse.getString("arabic"),
            (verse.optJSONObject("translations")?.let { it.optString(it.keys().next()) } ?: "").ifBlank { "Meaning ".repeat(120) },
            reference = "Al-Baqarah 2:282",
        )
    }

    private val name = ShareText(ShareKind.NAME, "ٱلْمُهَيْمِنُ", "The Guardian, the Witness", reference = "7 / 99", title = "Al-Muhaymin")

    @Test
    fun `no star, sun or moon within 24 pixels of the text, on every sky, format and length`() {
        var starsSeen = 0
        for (text in listOf(short, long, name)) for (sky in skies) for (format in ShareFormat.entries) {
            val scenes = renderer.scenes(text, sky, format, ShareContent.BOTH)
            assertTrue(scenes.isNotEmpty())
            scenes.forEachIndexed { index, scene ->
                val lines = linesOf(scene, format)
                assertTrue(lines.isNotEmpty())
                val where = "${text.reference} $sky $format picture ${index + 1}"
                scene.stars.forEach { star ->
                    lines.forEach { line -> assertFalse("star at ${star.x},${star.y}: $where", SkyStars.touches(star.x, star.y, star.radius, line, MARGIN)) }
                }
                scene.sun?.let { sun ->
                    lines.forEach { line -> assertFalse("sun: $where", SkyStars.touches(sun.x, sun.y, sun.radius, line, MARGIN)) }
                }
                if (sky == ShareBackground.FAJR || sky == ShareBackground.ISHA) starsSeen += scene.stars.size
                else assertTrue(where, scene.stars.isEmpty())
            }
        }
        // The rule leaves a starry sky, not an empty one.
        assertTrue(starsSeen > 0)
    }

    @Test
    fun `the short text fits one picture and the long one is split`() {
        assertTrue(renderer.scenes(short, ShareBackground.ISHA, ShareFormat.SQUARE, ShareContent.BOTH).size == 1)
        assertTrue(renderer.scenes(long, ShareBackground.ISHA, ShareFormat.SQUARE, ShareContent.BOTH).size > 1)
    }

    /** Each line as the picture draws it, worked out again from the layouts, with an ayah's marks above and below. */
    private fun linesOf(scene: ShareCardRenderer.Scene, format: ShareFormat): List<SkyStars.Area> {
        val left = format.width * 0.085f
        return scene.blocks.flatMap { (block, top) ->
            val layout = block.layout
            (0 until layout.lineCount).map { line ->
                SkyStars.Area(
                    left + layout.getLineLeft(line), top + layout.getLineTop(line) - block.extraBottom,
                    left + layout.getLineRight(line), top + layout.getLineBottom(line) + block.extraBottom,
                )
            }
        }
    }

    private companion object {
        const val MARGIN = 24f
    }
}
