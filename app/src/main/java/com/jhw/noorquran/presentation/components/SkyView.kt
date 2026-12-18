package com.jhw.noorquran.presentation.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.withStyledAttributes
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withScale
import androidx.core.graphics.withTranslation
import com.jhw.noorquran.R
import com.jhw.noorquran.domain.entities.Prayer
import com.jhw.noorquran.utils.SkyStars

/**
 * The sky of a prayer: gradient, stars, two depths of skyline, and the sun or the moon.
 *
 * Sky, sun and skyline are each drawn once into a bitmap, again only for another size or palette, so moving
 * the sun draws nothing new. onDraw puts the three on the canvas in that order: no light lies on a minaret.
 * The stars are drawn in onDraw, never near the text of the views given to [keepClearOf]: a star by a letter
 * reads as one of its dots. For the same reason the sun is left out when its glow would reach that text.
 *
 * The drawing is in units of 1/390 of the width, as in the prototype, and stands on the bottom edge. The
 * near minarets end [SKYLINE_UNITS] above it. With `skyArc` the sun moves along an arc in the end half of
 * the sky, between [setArcTop] and the minarets, so the start half is free for text. Right to left the
 * whole picture is mirrored, and the sun stays opposite the text.
 */
class SkyView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private var palette = SkyPalette.DHUHR
    private var painter = SkyPainter(context, palette)
    private var hasArc = false
    private var arcTop = 0f
    private var progress = 0.5f

    /** Parts of the width and the height, for a sun that stands still. */
    private var fixedX = 0.5f
    private var fixedY = 0.2f

    private var sky: Bitmap? = null
    private var sun: Bitmap? = null
    private var skyline: Bitmap? = null
    private var sunLeft = 0f
    private var sunTop = 0f
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val shadePaint = Paint()
    private var shadeBottom = 0f

    private var allStars: List<SkyStars.Star> = emptyList()
    private var stars: List<SkyStars.Star> = emptyList()
    private var isSunClear = true
    private var clearViews: List<View> = emptyList()
    private var clearAreas: List<SkyStars.Area> = emptyList()
    private val ownPlace = IntArray(2)
    private val viewPlace = IntArray(2)
    private val onPreDraw = ViewTreeObserver.OnPreDrawListener {
        updateClearAreas()
        true
    }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        context.withStyledAttributes(attrs, R.styleable.SkyView) {
            palette = SkyPalette.entries[getInt(R.styleable.SkyView_skyPalette, palette.ordinal)]
            hasArc = getBoolean(R.styleable.SkyView_skyArc, false)
            fixedX = getFloat(R.styleable.SkyView_skySunX, fixedX)
            fixedY = getFloat(R.styleable.SkyView_skySunY, fixedY)
        }
        painter = SkyPainter(context, palette)
    }

    /**
     * The text in [views] (and in their children) keeps stars and the sun away, wherever it moves: checked before
     * each frame, redrawn only when a line moved.
     */
    fun keepClearOf(vararg views: View) {
        clearViews = views.toList()
        updateClearAreas()
    }

    /** [sunProgress] is the sun's way from sunrise (0) to Maghrib (1). The moon has one place. */
    fun show(prayer: Prayer, sunProgress: Float = progress) {
        val newPalette = SkyPalette.entries[prayer.ordinal]
        progress = sunProgress
        if (newPalette != palette) {
            palette = newPalette
            painter = SkyPainter(context, palette)
            render()
            updateShade()
        }
        placeSun()
        invalidate()
    }

    /** Where the sun stands when there is no arc. */
    fun setSunPlace(x: Float, y: Float) {
        fixedX = x
        fixedY = y
        placeSun()
        invalidate()
    }

    /** The sun's upper edge never goes above this many pixels: the bottom of the icons over it. */
    fun setArcTop(top: Float) {
        if (top == arcTop) return
        arcTop = top
        render()
        placeSun()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        render()
        placeSun()
        updateShade()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        viewTreeObserver.addOnPreDrawListener(onPreDraw)
        if (sky == null) {
            render()
            placeSun()
        }
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnPreDrawListener(onPreDraw)
        super.onDetachedFromWindow()
        sky = null
        sun = null
        skyline = null
    }

    override fun onDraw(canvas: Canvas) {
        val sky = sky ?: return
        val mirrored = layoutDirection == LAYOUT_DIRECTION_RTL
        if (mirrored) {
            canvas.save()
            canvas.scale(-1f, 1f, width / 2f, 0f)
        }
        canvas.drawBitmap(sky, 0f, 0f, bitmapPaint)
        if (shadeBottom > 0f) canvas.drawRect(0f, 0f, width.toFloat(), shadeBottom, shadePaint)
        painter.drawStars(canvas, stars)
        if (isSunClear) sun?.let { canvas.drawBitmap(it, sunLeft, sunTop, bitmapPaint) }
        skyline?.let { canvas.drawBitmap(it, 0f, (height - it.height).toFloat(), bitmapPaint) }
        if (mirrored) canvas.restore()
    }

    private val unit: Float get() = width / DESIGN_WIDTH

    /** The centre of the sun at the two ends of the arc, just over the minarets, and at its top. */
    private val arcBase: Float get() = height - (SKYLINE_UNITS + SUN_RADIUS + 4) * unit
    private val arcPeak: Float get() = minOf(arcTop + SUN_RADIUS * unit, arcBase)

    private fun placeSun() {
        val radius = GLOW_RADIUS * unit
        val x: Float
        val y: Float
        if (hasArc) {
            val t = if (palette == SkyPalette.ISHA) MOON_PROGRESS else progress
            x = (ARC_START + (ARC_END - ARC_START) * t) * width
            y = arcBase - (arcBase - arcPeak) * 4 * t * (1 - t)
        } else {
            x = fixedX * width
            y = fixedY * height
        }
        sunLeft = x - radius
        sunTop = y - radius
        filterByText()
    }

    /** Every line of text over the sky, in this view's pixels, as the eye sees it (not mirrored). */
    private fun updateClearAreas() {
        if (clearViews.isEmpty() || !isAttachedToWindow) return
        getLocationInWindow(ownPlace)
        val areas = mutableListOf<SkyStars.Area>()
        clearViews.forEach { collectText(it, areas) }
        if (areas == clearAreas) return
        clearAreas = areas
        filterByText()
        updateShade()
        invalidate()
    }

    /** On a bright sky, the shade reaches from the top to just under the last line of text, then fades out. */
    private fun updateShade() {
        val textBottom = clearAreas.maxOfOrNull { it.bottom }
        if (!palette.hasTextShade || textBottom == null || height == 0) {
            shadeBottom = 0f
            return
        }
        val full = minOf(textBottom + TEXT_MARGIN_UNITS * unit, height.toFloat())
        shadeBottom = minOf(full + SHADE_FADE_UNITS * unit, height.toFloat())
        val shade = ContextCompat.getColor(context, R.color.sky_text_shade)
        shadePaint.shader = LinearGradient(
            0f, 0f, 0f, shadeBottom,
            intArrayOf(shade, shade, ColorUtils.setAlphaComponent(shade, 0)),
            floatArrayOf(0f, full / shadeBottom, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    private fun collectText(view: View, areas: MutableList<SkyStars.Area>) {
        if (!view.isShown || view.alpha == 0f) return
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) collectText(view.getChildAt(i), areas)
            return
        }
        val text = view as? TextView ?: return
        val layout = text.layout ?: return
        if (text.text.isNullOrEmpty()) return
        text.getLocationInWindow(viewPlace)
        val left = viewPlace[0] - ownPlace[0] + text.totalPaddingLeft - text.scrollX.toFloat()
        val top = viewPlace[1] - ownPlace[1] + text.totalPaddingTop - text.scrollY.toFloat()
        for (line in 0 until layout.lineCount) {
            val area = SkyStars.Area(
                left + layout.getLineLeft(line), top + layout.getLineTop(line),
                left + layout.getLineRight(line), top + layout.getLineBottom(line),
            )
            if (area.right > 0 && area.left < width && area.bottom > 0 && area.top < height) areas += area
        }
    }

    /** The stars and the sun that keep their distance from the text; mirrored like the drawing. */
    private fun filterByText() {
        val mirrored = layoutDirection == LAYOUT_DIRECTION_RTL
        val margin = TEXT_MARGIN_UNITS * unit
        val areas = if (mirrored) clearAreas.map { SkyStars.Area(width - it.right, it.top, width - it.left, it.bottom) } else clearAreas
        stars = SkyStars.clearOf(allStars, areas, margin)
        val radius = GLOW_RADIUS * unit
        isSunClear = areas.none { SkyStars.touches(sunLeft + radius, sunTop + radius, radius, it, margin) }
    }

    private fun render() {
        if (width == 0 || height == 0) return
        sky = createBitmap(width, height).also { bitmap ->
            val canvas = Canvas(bitmap)
            painter.drawSky(canvas, width.toFloat(), height.toFloat(), unit, withStars = false)
            if (hasArc) drawArc(canvas, Paint(Paint.ANTI_ALIAS_FLAG))
        }
        // Not on a minaret: only the stars above the skyline.
        val skylineTop = height - SKYLINE_UNITS * unit
        allStars = painter.starsClearOf(width.toFloat(), height.toFloat(), unit, emptyList(), 0f).filter { it.y < skylineTop }
        val skylineHeight = (SKYLINE_UNITS * unit).toInt() + 1
        skyline = createBitmap(width, skylineHeight).also { bitmap ->
            Canvas(bitmap).withTranslation(0f, skylineHeight - SkyPainter.SCENE_HEIGHT * unit) {
                withScale(unit, unit) { painter.drawSkyline(this) }
            }
        }
        val side = (GLOW_RADIUS * unit * 2).toInt().coerceAtLeast(1)
        sun = createBitmap(side, side).also { painter.drawSun(Canvas(it), side / 2f, side / 2f, unit) }
    }

    private fun drawArc(canvas: Canvas, paint: Paint) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f * unit
        paint.color = ColorUtils.setAlphaComponent(ContextCompat.getColor(context, R.color.on_brand), 71)
        paint.pathEffect = DashPathEffect(floatArrayOf(2 * unit, 7 * unit), 0f)
        val path = Path().apply {
            moveTo(ARC_START * width, arcBase)
            quadTo((ARC_START + ARC_END) / 2 * width, 2 * arcPeak - arcBase, ARC_END * width, arcBase)
        }
        canvas.drawPath(path, paint)
        paint.pathEffect = null
        paint.style = Paint.Style.FILL
    }

    companion object {
        private const val DESIGN_WIDTH = SkyPainter.DESIGN_WIDTH

        /** From the bottom to the tips of the near minarets. */
        const val SKYLINE_UNITS = SkyPainter.SKYLINE_UNITS
        private const val SUN_RADIUS = SkyPainter.SUN_RADIUS
        private const val GLOW_RADIUS = SkyPainter.GLOW_RADIUS

        /** Parts of the width. The text ends at 0.545 (fragment_home). */
        private const val ARC_START = 0.615f
        private const val ARC_END = 0.93f
        private const val MOON_PROGRESS = 0.6f

        /** About 24 pixels on a phone 1080 wide: the share pictures keep the same distance. */
        private const val TEXT_MARGIN_UNITS = 8.7f

        /** How far below the text the shade fades out. */
        private const val SHADE_FADE_UNITS = 80f
    }
}
