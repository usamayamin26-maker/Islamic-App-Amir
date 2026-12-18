package com.jhw.noorquran.presentation.components

import android.app.Activity
import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import com.jhw.noorquran.R
import com.jhw.noorquran.domain.entities.Prayer
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * White text over the Home sky must reach WCAG contrast on all five skies: 4.5:1 for normal text, 3:1 for large text
 * (18 sp and more, the countdown). Measured against the brightest sky pixel behind every line of the real hero layout,
 * with the text itself left out of the drawing.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w360dp-h800dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SkyTextContrastTest {

    @Test
    fun `white text on the home sky is readable on every sky`() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        activity.setTheme(R.style.Theme_NoorQuran)
        val root = LayoutInflater.from(activity).inflate(R.layout.fragment_home, FrameLayout(activity), false)
        activity.setContentView(root)
        val hero = root.findViewById<ViewGroup>(R.id.hero)
        val sky = root.findViewById<SkyView>(R.id.sky)
        root.findViewById<TextView>(R.id.city_name).text = "Bahawalpur"
        root.findViewById<TextView>(R.id.next_label).text = "Asr at 3:41 PM"
        root.findViewById<TextView>(R.id.countdown).text = "2:35:58"
        root.findViewById<TextView>(R.id.dates).text = "8 Rajab 1448 · 4 Poh 2083"
        val texts = textViews(hero).filter { it.isShown && !it.text.isNullOrEmpty() }
        assertTrue(texts.size >= 4)
        val failures = mutableListOf<String>()
        for (prayer in Prayer.entries) {
            sky.show(prayer, sunProgress = 0.5f)
            layOut(root)
            sky.keepClearOf(hero)
            val colors = texts.associateWith { it.currentTextColor }
            texts.forEach { it.setTextColor(Color.TRANSPARENT) }
            val bitmap = createBitmap(hero.width, hero.height)
            hero.draw(Canvas(bitmap))
            texts.forEach { it.setTextColor(colors.getValue(it)) }
            for (text in texts) {
                val ground = brightestBehind(text, hero, bitmap)
                val color = ColorUtils.compositeColors(colors.getValue(text), ground)
                val ratio = ColorUtils.calculateContrast(color, ground)
                val isLarge = text.textSize / text.resources.displayMetrics.scaledDensity >= LARGE_SP
                val needed = if (isLarge) LARGE_RATIO else NORMAL_RATIO
                if (ratio < needed) failures += "$prayer \"${text.text}\": %.2f < $needed".format(ratio)
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    private fun layOut(root: View) {
        val metrics = root.resources.displayMetrics
        root.measure(
            View.MeasureSpec.makeMeasureSpec(metrics.widthPixels, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(metrics.heightPixels, View.MeasureSpec.EXACTLY),
        )
        root.layout(0, 0, metrics.widthPixels, metrics.heightPixels)
    }

    private fun textViews(view: View): List<TextView> = when (view) {
        is TextView -> listOf(view)
        is ViewGroup -> (0 until view.childCount).flatMap { textViews(view.getChildAt(it)) }
        else -> emptyList()
    }

    /** The lightest pixel inside the lines of [text]: the worst case for white letters. */
    private fun brightestBehind(text: TextView, hero: View, bitmap: Bitmap): Int {
        val place = IntArray(2).also(text::getLocationInWindow)
        val heroPlace = IntArray(2).also(hero::getLocationInWindow)
        val layout = text.layout
        val left = place[0] - heroPlace[0] + text.totalPaddingLeft
        val top = place[1] - heroPlace[1] + text.totalPaddingTop
        var best = Color.BLACK
        var bestLuminance = -1.0
        for (line in 0 until layout.lineCount) {
            val x0 = (left + layout.getLineLeft(line)).toInt().coerceIn(0, bitmap.width - 1)
            val x1 = (left + layout.getLineRight(line)).toInt().coerceIn(0, bitmap.width - 1)
            val y0 = (top + layout.getLineTop(line)).coerceIn(0, bitmap.height - 1)
            val y1 = (top + layout.getLineBottom(line)).coerceIn(0, bitmap.height - 1)
            for (y in y0..y1 step 2) for (x in x0..x1 step 2) {
                val pixel = bitmap.getPixel(x, y)
                val luminance = ColorUtils.calculateLuminance(pixel)
                if (luminance > bestLuminance) {
                    bestLuminance = luminance
                    best = pixel
                }
            }
        }
        return best
    }

    private companion object {
        const val NORMAL_RATIO = 4.5
        const val LARGE_RATIO = 3.0
        const val LARGE_SP = 18f
    }
}
