package com.jhw.noorquran.presentation.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.withRotation
import androidx.core.graphics.withScale
import com.jhw.noorquran.R
import com.jhw.noorquran.utils.CompassMath
import com.jhw.noorquran.utils.formatNumber
import kotlin.math.roundToInt

/**
 * The dial with the Kaaba on its rim, in the prototype's units: 320 wide, the centre at 0. It turns against the
 * phone, so the Kaaba is at the top when the phone points to it. It is the world seen from above and never
 * mirrored, whatever the language.
 */
class QiblaView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private val points = resources.getStringArray(R.array.compass_points).filterIndexed { index, _ -> index % 2 == 0 }
    private val letterFont = ResourcesCompat.getFont(context, R.font.ui_bold)
    private val numberFont = ResourcesCompat.getFont(context, R.font.manrope_bold)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val arrow = Path().apply {
        moveTo(-11f, -80f)
        lineTo(0f, -98f)
        lineTo(11f, -80f)
        close()
    }

    private var bearing = 0f
    private var heading = 0f
    private var isFacing = false

    /** Where the sun stands from true north, for a phone without a compass. */
    private var sunAzimuth: Float? = null
    private var number = ""

    /** [heading] is where the phone points, from true north. */
    fun show(bearing: Double, heading: Double, isFacing: Boolean) = draw(bearing, heading, isFacing, null, heading)

    /** Without a compass: north stays at the top, the number in the middle is the Qibla's. */
    fun showStill(bearing: Double, sunAzimuth: Double?) = draw(bearing, 0.0, false, sunAzimuth, bearing)

    private fun draw(bearing: Double, heading: Double, isFacing: Boolean, sunAzimuth: Double?, number: Double) {
        this.bearing = bearing.toFloat()
        this.heading = heading.toFloat()
        this.isFacing = isFacing
        this.sunAzimuth = sunAzimuth?.toFloat()
        this.number = context.getString(R.string.degrees, context.formatNumber(number.roundToInt() % 360))
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) =
        super.onMeasure(widthMeasureSpec, widthMeasureSpec)

    override fun onDraw(canvas: Canvas) {
        canvas.translate(width / 2f, height / 2f)
        canvas.withScale(width / SIZE, width / SIZE) {
            fill(if (isFacing) R.color.brand else R.color.card_surface)
            drawCircle(0f, 0f, 150f, paint)
            stroke(if (isFacing) R.color.on_sky_track else R.color.goal_track, 1.5f)
            drawCircle(0f, 0f, 118f, paint)
            withRotation(-heading) {
                drawTicks()
                points.forEachIndexed { index, point ->
                    // A name the Kaaba or its arrow would touch is left out. The thick tick stays.
                    val turn = CompassMath.turn(index * 90.0, bearing.toDouble())
                    if (!QiblaLayout.touchesKaaba(letterBox(point), turn)) withRotation(index * 90f) { drawLetter(point, index == 0) }
                }
                sunAzimuth?.let { withRotation(it) { drawSun() } }
                withRotation(bearing) { drawKaaba() }
            }
            fill(if (isFacing) R.color.on_brand else R.color.text_primary)
            drawText(number, numberFont, 30f, 10f)
        }
    }

    private fun Canvas.drawTicks() {
        repeat(72) { index ->
            stroke(if (isFacing) R.color.on_brand_caption else R.color.chevron, if (index % 18 == 0) 3f else 1f)
            withRotation(index * 5f) { drawLine(0f, -146f, 0f, if (index % 6 == 0) -132f else -139f, paint) }
        }
    }

    private fun Canvas.drawLetter(letter: String, isNorth: Boolean) {
        fill(
            when {
                isFacing -> R.color.on_brand
                isNorth -> R.color.compass_north
                else -> R.color.text_secondary
            }
        )
        drawText(letter, letterFont, letterSize(letter), LETTER_BASELINE)
    }

    /** Where a direction's name is drawn, pointing up: its size as [drawText] makes it, and the font's full height. */
    private fun letterBox(letter: String): QiblaLayout.Box {
        fitText(letter, letterFont, letterSize(letter))
        val half = paint.measureText(letter) / 2
        val metrics = paint.fontMetrics
        return QiblaLayout.Box(-half, LETTER_BASELINE + metrics.ascent, half, LETTER_BASELINE + metrics.descent)
    }

    private fun letterSize(letter: String) = if (letter.length > 1) 16f else 20f

    private fun Canvas.drawKaaba() {
        stroke(R.color.accent, 5f)
        paint.strokeCap = Paint.Cap.ROUND
        drawLine(0f, -42f, 0f, -80f, paint)
        paint.strokeCap = Paint.Cap.BUTT
        fill(R.color.accent)
        drawPath(arrow, paint)
        fill(R.color.kaaba)
        drawRect(-15f, -142f, 15f, -112f, paint)
        fill(R.color.accent)
        drawRect(-15f, -134f, 15f, -129f, paint)
    }

    private fun Canvas.drawSun() {
        fill(R.color.accent_soft)
        drawCircle(0f, -127f, 15f, paint)
        fill(R.color.accent)
        drawCircle(0f, -127f, 9f, paint)
    }

    /** Long names of a direction become smaller, so they never reach their neighbour. */
    private fun Canvas.drawText(text: String, font: Typeface?, size: Float, baseline: Float) {
        fitText(text, font, size)
        drawText(text, 0f, baseline, paint)
    }

    private fun fitText(text: String, font: Typeface?, size: Float) {
        paint.typeface = font
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = size
        val width = paint.measureText(text)
        if (width > LETTER_ROOM) paint.textSize = size * LETTER_ROOM / width
    }

    private fun fill(@ColorRes color: Int) {
        paint.style = Paint.Style.FILL
        paint.color = ContextCompat.getColor(context, color)
    }

    private fun stroke(@ColorRes color: Int, width: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width
        paint.color = ContextCompat.getColor(context, color)
    }

    private companion object {
        const val SIZE = 320f
        const val LETTER_ROOM = 64f
        const val LETTER_BASELINE = -95f
    }
}
