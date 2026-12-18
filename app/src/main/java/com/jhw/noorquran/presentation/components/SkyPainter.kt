package com.jhw.noorquran.presentation.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.jhw.noorquran.R
import com.jhw.noorquran.utils.SkyStars

/** The five skies, in the order of [com.jhw.noorquran.domain.entities.Prayer]. */
enum class SkyPalette(
    @param:ColorRes val top: Int,
    @param:ColorRes val middle: Int,
    @param:ColorRes val bottom: Int,
    @param:ColorRes val far: Int,
    @param:ColorRes val near: Int,
    @param:ColorRes val sun: Int,
    /** A fourth colour between [middle] and [bottom], at 80 % of the height; most skies have none. */
    @param:ColorRes val lower: Int? = null,
) {
    FAJR(R.color.sky_fajr_top, R.color.sky_fajr_middle, R.color.sky_fajr_bottom, R.color.sky_fajr_far, R.color.sky_fajr_near, R.color.sky_fajr_sun),
    DHUHR(R.color.sky_dhuhr_top, R.color.sky_dhuhr_middle, R.color.sky_dhuhr_bottom, R.color.sky_dhuhr_far, R.color.sky_dhuhr_near, R.color.sky_dhuhr_sun),
    ASR(R.color.sky_asr_top, R.color.sky_asr_middle, R.color.sky_asr_bottom, R.color.sky_asr_far, R.color.sky_asr_near, R.color.sky_asr_sun),
    MAGHRIB(R.color.sky_maghrib_top, R.color.sky_maghrib_middle, R.color.sky_maghrib_bottom, R.color.sky_maghrib_far, R.color.sky_maghrib_near, R.color.sky_maghrib_sun),
    ISHA(R.color.sky_isha_top, R.color.sky_isha_middle, R.color.sky_isha_bottom, R.color.sky_isha_far, R.color.sky_isha_near, R.color.sky_isha_sun),

    /** The share pictures only (ShareCardRenderer): Dhuhr and Asr deep enough for white text, with no shade. */
    DHUHR_PICTURE(
        R.color.sky_dhuhr_picture_top, R.color.sky_dhuhr_picture_middle, R.color.sky_dhuhr_picture_bottom,
        R.color.sky_dhuhr_picture_far, R.color.sky_dhuhr_picture_near, R.color.sky_dhuhr_sun,
    ),
    ASR_PICTURE(
        R.color.sky_asr_picture_top, R.color.sky_asr_picture_middle, R.color.sky_asr_picture_bottom,
        R.color.sky_asr_picture_far, R.color.sky_asr_picture_near, R.color.sky_asr_sun, lower = R.color.sky_asr_picture_lower,
    );

    val hasStars: Boolean get() = this == FAJR || this == ISHA

    /** Home's and Prayer's Dhuhr and Asr are light behind the text: SkyView lays a shade under it (WCAG 4.5:1). */
    val hasTextShade: Boolean get() = this == DHUHR || this == ASR
}

/**
 * The drawing of one sky, for [SkyView] on screen and for the share pictures off the main thread. [unit] is
 * 1/390 of the width the prototype drew at.
 */
class SkyPainter(private val context: Context, val palette: SkyPalette) {

    private fun color(@ColorRes id: Int) = ContextCompat.getColor(context, id)

    /**
     * Gradient and, at Fajr and Isha, the stars: none within [margin] of the [clear] areas, where text goes. With
     * [withStars] false the stars are left to [drawStars], for a sky whose text moves.
     */
    fun drawSky(
        canvas: Canvas,
        width: Float,
        height: Float,
        unit: Float,
        clear: List<SkyStars.Area> = emptyList(),
        margin: Float = 0f,
        withStars: Boolean = true,
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        val lower = palette.lower
        paint.shader = if (lower == null) {
            LinearGradient(
                0f, 0f, 0f, height,
                intArrayOf(color(palette.top), color(palette.middle), color(palette.bottom)),
                floatArrayOf(0f, MIDDLE_AT, 1f),
                Shader.TileMode.CLAMP,
            )
        } else {
            LinearGradient(
                0f, 0f, 0f, height,
                intArrayOf(color(palette.top), color(palette.middle), color(lower), color(palette.bottom)),
                floatArrayOf(0f, MIDDLE_AT, LOWER_AT, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width, height, paint)
        if (withStars) drawStars(canvas, starsClearOf(width, height, unit, clear, margin))
    }

    /** This sky's stars that keep [margin] from every area; none at Dhuhr, Asr and Maghrib. */
    fun starsClearOf(width: Float, height: Float, unit: Float, clear: List<SkyStars.Area>, margin: Float): List<SkyStars.Star> =
        if (palette.hasStars) SkyStars.clearOf(SkyStars.place(width, height, unit), clear, margin) else emptyList()

    fun drawStars(canvas: Canvas, stars: List<SkyStars.Star>) {
        if (stars.isEmpty()) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = color(R.color.on_brand)
        stars.forEach { star ->
            paint.alpha = star.alpha
            canvas.drawCircle(star.x, star.y, star.radius, paint)
        }
    }

    /** The prototype's skyline, in its own units: 390 wide and [SCENE_HEIGHT] high. */
    fun drawSkyline(canvas: Canvas) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = color(palette.far)
        canvas.drawPath(Path().apply {
            dome(64f, 246f, 20f)
            minaret(28f, 196f)
            dome(346f, 250f, 16f)
            minaret(374f, 206f)
            addRect(-600f, 262f, DESIGN_WIDTH + 600f, SCENE_HEIGHT, Path.Direction.CW)
        }, paint)
        paint.color = color(palette.near)
        canvas.drawPath(Path().apply {
            dome(236f, 240f, 36f)
            dome(178f, 256f, 17f)
            dome(294f, 256f, 17f)
            minaret(146f, 172f)
            minaret(326f, 172f)
            moveTo(-100f, 282f)
            rQuadTo(190f, -12f, 250f, -8f)
            rLineTo(190f, 0f)
            rQuadTo(80f, 0f, 160f, 6f)
            rLineTo(0f, 22f)
            rLineTo(-600f, 0f)
            close()
            // Wider pictures than the prototype's screen: the ground goes on to both edges.
            addRect(-600f, 282f, DESIGN_WIDTH + 600f, SCENE_HEIGHT, Path.Direction.CW)
        }, paint)
    }

    private fun Path.dome(x: Float, y: Float, w: Float) {
        moveTo(x - w, y)
        rCubicTo(0f, -w * 0.9f, w * 0.7f, -w, w, -w * 1.5f)
        rCubicTo(w * 0.3f, w * 0.5f, w, w * 0.6f, w, w * 1.5f)
        close()
        // Half a unit up into the dome, so no seam shows between the two.
        addRect(x - w * 1.12f, y - 0.5f, x + w * 1.12f, SCENE_HEIGHT, Path.Direction.CW)
        addCircle(x, y - w * 1.62f, w * 0.07f + 1, Path.Direction.CW)
    }

    private fun Path.minaret(x: Float, y: Float) {
        addRect(x - 5, y + 26, x + 5, SCENE_HEIGHT, Path.Direction.CW)
        addRect(x - 8, y + 20, x + 8, y + 26, Path.Direction.CW)
        moveTo(x - 4.5f, y + 20)
        rLineTo(0f, -12f)
        rLineTo(4.5f, -12f)
        rLineTo(4.5f, 12f)
        rLineTo(0f, 12f)
        close()
    }

    /** The sun, or at Isha the moon, with its glow: [centre] is the middle of a square [GLOW_RADIUS] * 2 units wide. */
    fun drawSun(canvas: Canvas, centreX: Float, centreY: Float, unit: Float) {
        val glow = GLOW_RADIUS * unit
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        val light = color(palette.sun)
        paint.shader = RadialGradient(
            centreX, centreY, glow,
            ColorUtils.setAlphaComponent(light, 153), ColorUtils.setAlphaComponent(light, 0),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(centreX, centreY, glow, paint)
        paint.shader = null
        paint.color = light
        if (palette == SkyPalette.ISHA) {
            val disc = Path().apply { addCircle(centreX, centreY, 17 * unit, Path.Direction.CW) }
            val shadow = Path().apply { addCircle(centreX + 8 * unit, centreY - 6 * unit, 14 * unit, Path.Direction.CW) }
            disc.op(shadow, Path.Op.DIFFERENCE)
            canvas.drawPath(disc, paint)
        } else {
            canvas.drawCircle(centreX, centreY, SUN_RADIUS * unit, paint)
        }
    }

    companion object {
        const val DESIGN_WIDTH = 390f
        private const val MIDDLE_AT = 0.55f
        private const val LOWER_AT = 0.8f
        const val SCENE_HEIGHT = 300f

        /** From the bottom to the tips of the near minarets. */
        const val SKYLINE_UNITS = 132f
        const val SUN_RADIUS = 15f
        const val GLOW_RADIUS = 48f
    }
}
