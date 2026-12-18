package com.jhw.noorquran.presentation.components

import android.annotation.SuppressLint
import android.content.Context
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.text.LineBreaker
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristic
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.annotation.ColorInt
import androidx.annotation.FontRes
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import com.jhw.noorquran.R
import com.jhw.noorquran.domain.entities.ShareBackground
import com.jhw.noorquran.domain.entities.ShareContent
import com.jhw.noorquran.domain.entities.ShareFormat
import com.jhw.noorquran.domain.entities.ShareKind
import com.jhw.noorquran.domain.entities.ShareText
import com.jhw.noorquran.utils.CardText
import com.jhw.noorquran.utils.SkyStars
import com.jhw.noorquran.utils.formatNumber
import java.io.File
import kotlin.math.max

/**
 * Draws share pictures, off the main thread. Every size is in pixels of a picture 1080 wide. A text too long for one
 * picture is first drawn smaller ([CardText.SCALES]) and then cut between words over several, each with the
 * reference and its number ("1/3"). Nothing is ever cut off: what does not fit goes onto the next picture.
 */
class ShareCardRenderer(private val context: Context) {

    private class Look(@ColorInt val text: Int, @ColorInt val quiet: Int, @ColorInt val note: Int, val hasShadow: Boolean)

    /** One picture before it is drawn: its text in place, and the stars and sun that keep away from it. */
    class Scene internal constructor(
        internal val blocks: List<Pair<Block, Float>>,
        val textAreas: List<SkyStars.Area>,
        val stars: List<SkyStars.Star>,
        /** The sun's or moon's glow as a circle, or null where it is left out. */
        val sun: SkyStars.Star?,
    )

    /**
     * Writes the pictures into [folder] as JPEG files, in order, and gives them back. Cancelled, it stops before the
     * next picture; the caller deletes the folder.
     */
    suspend fun render(
        text: ShareText,
        background: ShareBackground,
        format: ShareFormat,
        content: ShareContent,
        folder: File,
        stamp: Long,
    ): List<File> {
        val look = look(background)
        return scenes(text, background, format, content).mapIndexed { index, scene ->
            currentCoroutineContext().ensureActive()
            val bitmap = createBitmap(format.width, format.height)
            val canvas = Canvas(bitmap)
            drawBackground(canvas, background, format, scene)
            scene.blocks.forEach { (block, top) ->
                canvas.withTranslation(textLeft(format).toFloat(), top) { block.layout.draw(this) }
            }
            drawAppName(canvas, background, format, look)
            val file = File(folder, "noor-quran-$stamp-${index + 1}.jpg")
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
            bitmap.recycle()
            file
        }
    }

    /** Every picture of this text, laid out: what [render] draws, and what the tests check. */
    fun scenes(text: ShareText, background: ShareBackground, format: ShareFormat, content: ShareContent): List<Scene> {
        val arabic = if (content == ShareContent.MEANING && text.meaning.isNotBlank()) "" else text.arabic
        val meaning = if (content == ShareContent.ARABIC && text.arabic.isNotBlank()) "" else text.meaning
        val title = text.title?.takeIf { content != ShareContent.ARABIC }
        val box = textBox(format, background)
        val look = look(background)
        val plan = CardText.plan(arabic, meaning) { arabicPart, meaningPart, scale ->
            // Measured with the widest part number, so "· 1/40" never needs a line the plan did not count.
            stack(text, title, arabicPart, meaningPart, scale, box.width(), WIDEST_PART, WIDEST_PART, look)
                .sumOf { it.height + it.gapAbove } <= box.height()
        }
        val pictures = plan.size
        return (0 until pictures).map { index ->
            val blocks = stack(
                text, title, plan.arabic.getOrElse(index) { "" }, plan.meaning.getOrElse(index) { "" }, plan.scale,
                box.width(), index + 1, pictures, look,
            )
            var top = box.top + (box.height() - blocks.sumOf { it.height + it.gapAbove }) / 2f
            val placed = blocks.map { block ->
                top += block.gapAbove
                (block to top).also { top += block.height }
            }
            val areas = placed.flatMap { (block, blockTop) -> block.areas(box.left.toFloat(), blockTop) } +
                appNameArea(background, format)
            sceneOf(placed, areas, background, format)
        }
    }

    private fun sceneOf(placed: List<Pair<Block, Float>>, areas: List<SkyStars.Area>, background: ShareBackground, format: ShareFormat): Scene {
        if (background == ShareBackground.PLAIN) return Scene(placed, areas, emptyList(), null)
        val width = format.width.toFloat()
        val height = format.height.toFloat()
        val unit = width / SkyPainter.DESIGN_WIDTH
        val painter = SkyPainter(context, SkyPalette.entries[background.ordinal])
        val stars = painter.starsClearOf(width, height, unit, areas, TEXT_MARGIN)
        // The sun or moon only on a Status picture, above the text, and only where its glow keeps clear of it.
        val sun = SkyStars.Star(width * SUN_X, height * SUN_Y, SkyPainter.GLOW_RADIUS * unit * SUN_SCALE, 255)
            .takeIf { format == ShareFormat.STATUS && areas.none { area -> SkyStars.touches(it.x, it.y, it.radius, area, TEXT_MARGIN) } }
        return Scene(placed, areas, stars, sun)
    }

    private fun textLeft(format: ShareFormat) = (format.width * MARGIN).toInt()

    internal class Block(val layout: StaticLayout, val gapAbove: Int, val extraBottom: Int = 0) {
        val height: Int get() = layout.height + extraBottom

        /** Each line where it stands; an ayah's marks reach [extraBottom] above and below it. */
        fun areas(left: Float, top: Float): List<SkyStars.Area> = (0 until layout.lineCount).map { line ->
            SkyStars.Area(
                left + layout.getLineLeft(line), top + layout.getLineTop(line) - extraBottom,
                left + layout.getLineRight(line), top + layout.getLineBottom(line) + extraBottom,
            )
        }
    }

    /** What one picture shows, top to bottom. */
    private fun stack(
        text: ShareText,
        title: String?,
        arabic: String,
        meaning: String,
        scale: Float,
        width: Int,
        part: Int,
        parts: Int,
        look: Look,
    ): List<Block> {
        val blocks = mutableListOf<Block>()
        val isName = text.kind == ShareKind.NAME
        val arabicText = arabic.trim()
        if (arabicText.isNotEmpty()) {
            val isAyah = text.kind == ShareKind.AYAH
            val size = (if (isName) NAME_SIZE else if (isAyah) AYAH_SIZE else ARABIC_SIZE) * scale
            // A name is drawn large: Amiri keeps every mark on one line far above short letters, Noto Naskh on its letter.
            val font = if (isAyah) R.font.amiri_quran else if (isName) R.font.noto_naskh_regular else R.font.amiri_regular
            // Amiri Quran's marks reach past its line: room above and below, as in the reader.
            val room = if (isAyah) (size * AYAH_MARK_ROOM).toInt() else 0
            val layout = layout(arabicText, font, size, look.text, width, TextDirectionHeuristics.RTL, ARABIC_SPACING, look.hasShadow)
            blocks += Block(layout, room, room)
        }
        if (title != null && isName) {
            blocks += Block(
                layout(title, R.font.manrope_bold, TITLE_SIZE * scale, look.text, width, TextDirectionHeuristics.LTR, 1.1f, look.hasShadow),
                if (blocks.isEmpty()) 0 else (GAP * scale).toInt(),
            )
        }
        val meaningText = meaning.trim()
        if (meaningText.isNotEmpty()) {
            val language = text.meaningLanguage
            val isUrdu = language == "ur"
            val font = when (language) {
                "ur" -> R.font.noto_nastaliq_regular
                "ar" -> R.font.amiri_regular
                else -> R.font.manrope_medium
            }
            val direction = if (isUrdu || language == "ar") TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR
            val size = MEANING_SIZE * scale
            val spacing = if (isUrdu) nastaliqSpacing(size) else MEANING_SPACING
            blocks += Block(
                layout(meaningText, font, size, look.text, width, direction, spacing, look.hasShadow),
                if (blocks.isEmpty()) 0 else (GAP * scale).toInt(),
            )
        }
        val reference = if (parts > 1) {
            context.getString(R.string.share_part, text.reference, context.formatNumber(part), context.formatNumber(parts))
        } else text.reference
        blocks += Block(
            layout(reference, R.font.manrope_bold, REFERENCE_SIZE, look.quiet, width, TextDirectionHeuristics.FIRSTSTRONG_LTR, 1.1f, look.hasShadow),
            if (blocks.isEmpty()) 0 else GAP.toInt(),
        )
        text.note?.takeIf { it.isNotBlank() }?.let { note ->
            blocks += Block(
                layout(note, R.font.manrope_regular, NOTE_SIZE, look.note, width, TextDirectionHeuristics.FIRSTSTRONG_LTR, 1.15f, look.hasShadow),
                SMALL_GAP.toInt(),
            )
        }
        return blocks
    }

    private fun layout(
        text: String,
        @FontRes font: Int,
        size: Float,
        @ColorInt color: Int,
        width: Int,
        direction: TextDirectionHeuristic,
        spacing: Float,
        hasShadow: Boolean,
    ): StaticLayout {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
        paint.typeface = typeface(font)
        paint.textSize = size
        paint.color = color
        if (hasShadow) paint.setShadowLayer(size * 0.12f, 0f, size * 0.04f, ContextCompat.getColor(context, R.color.sky_text_shadow))
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setTextDirection(direction)
            .setLineSpacing(0f, spacing)
            .setIncludePad(true)
            // The value 1 is copied in at build time, so it is the same on every version from API 24 on.
            .setBreakStrategy(@SuppressLint("InlinedApi") LineBreaker.BREAK_STRATEGY_HIGH_QUALITY)
            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
            .build()
    }

    private val fonts = mutableMapOf<Int, Typeface?>()

    private fun typeface(@FontRes font: Int): Typeface? = fonts.getOrPut(font) { ResourcesCompat.getFont(context, font) }

    /** Noto Nastaliq is tall: each line at least 2.1 times the text size. */
    private fun nastaliqSpacing(size: Float): Float {
        val paint = TextPaint().apply {
            typeface = typeface(R.font.noto_nastaliq_regular)
            textSize = size
        }
        val natural = paint.fontMetrics.let { it.descent - it.ascent }
        return max(1f, NASTALIQ_LINE * size / natural)
    }

    private fun look(background: ShareBackground): Look = if (background == ShareBackground.PLAIN) {
        Look(color(R.color.text_primary), color(R.color.brand), color(R.color.text_secondary), hasShadow = false)
    } else {
        Look(color(R.color.on_brand), color(R.color.on_brand_soft), color(R.color.accent_soft), hasShadow = true)
    }

    private fun color(id: Int) = ContextCompat.getColor(context, id)

    /** The room for text: within the margins, over the skyline and the app's name. */
    private fun textBox(format: ShareFormat, background: ShareBackground): android.graphics.Rect {
        val margin = (format.width * MARGIN).toInt()
        val top = if (format == ShareFormat.STATUS) (format.height * STATUS_TOP).toInt() else margin
        val bottom = if (background == ShareBackground.PLAIN) {
            format.height - margin - APP_NAME_ROOM
        } else {
            format.height - skylineHeight(format).toInt() - margin / 2
        }
        return android.graphics.Rect(margin, top, format.width - margin, bottom)
    }

    /** Pixels per prototype unit for the skyline: smaller on a square, so the text has room. */
    private fun skylineUnit(format: ShareFormat) =
        format.width / SkyPainter.DESIGN_WIDTH * if (format == ShareFormat.SQUARE) SQUARE_SKYLINE else 1f

    private fun skylineHeight(format: ShareFormat) = SkyPainter.SKYLINE_UNITS * skylineUnit(format)

    internal fun drawBackground(canvas: Canvas, background: ShareBackground, format: ShareFormat, scene: Scene) {
        val width = format.width.toFloat()
        val height = format.height.toFloat()
        if (background == ShareBackground.PLAIN) {
            canvas.drawColor(color(R.color.card_surface))
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color(R.color.brand) }
            canvas.drawRect(0f, height - PLAIN_BAND, width, height, paint)
            return
        }
        val painter = SkyPainter(context, SkyPalette.entries[background.ordinal])
        val unit = width / SkyPainter.DESIGN_WIDTH
        painter.drawSky(canvas, width, height, unit, withStars = false)
        painter.drawStars(canvas, scene.stars)
        scene.sun?.let { painter.drawSun(canvas, it.x, it.y, unit * SUN_SCALE) }
        // A veil over the sky, so white text reads on its lightest part too.
        canvas.drawColor(ColorUtils.setAlphaComponent(color(R.color.sky_text_shadow), VEIL_ALPHA))
        drawTextShade(canvas, painter.palette, format, background)
        val skylineUnit = skylineUnit(format)
        canvas.withTranslation((width - SkyPainter.DESIGN_WIDTH * skylineUnit) / 2f, height - SkyPainter.SCENE_HEIGHT * skylineUnit) {
            scale(skylineUnit, skylineUnit)
            painter.drawSkyline(this)
        }
        if (painter.palette.hasTextShade) drawAppNameShade(canvas, format)
    }

    /** The app's name stands on the far skyline, which is light on the daylight skies: a soft band darkens it there. */
    private fun drawAppNameShade(canvas: Canvas, format: ShareFormat) {
        val height = format.height.toFloat()
        val top = height - format.height * APP_NAME_BOTTOM - APP_NAME_SIZE * APP_NAME_SHADE_ROOM
        val shade = color(R.color.sky_text_shade)
        val paint = Paint().apply {
            shader = LinearGradient(
                0f, top, 0f, height,
                ColorUtils.setAlphaComponent(shade, 0), ColorUtils.setAlphaComponent(shade, APP_NAME_SHADE),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, top, format.width.toFloat(), height, paint)
    }

    /**
     * As SkyView's shade: the sky grows lighter downwards, so a shade darkening towards the text's bottom keeps every
     * line at 4.5:1 or more (SkyTextContrastTest). Strong on the two daylight skies, light on the others for the
     * reference's softer colour.
     */
    private fun drawTextShade(canvas: Canvas, palette: SkyPalette, format: ShareFormat, background: ShareBackground) {
        val (top, bottom) = if (palette.hasTextShade) SHADE_DAY_TOP to SHADE_DAY_BOTTOM else 0 to SHADE_NIGHT_BOTTOM
        val shade = color(R.color.sky_text_shade)
        val paint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, textBox(format, background).bottom.toFloat(),
                ColorUtils.setAlphaComponent(shade, top), ColorUtils.setAlphaComponent(shade, bottom),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, format.width.toFloat(), format.height.toFloat(), paint)
    }

    /** Where the app's name stands: a wide band, its exact width does not matter. */
    private fun appNameArea(background: ShareBackground, format: ShareFormat): SkyStars.Area {
        val baseline = appNameBaseline(background, format)
        val half = format.width * APP_NAME_HALF_WIDTH
        return SkyStars.Area(format.width / 2f - half, baseline - APP_NAME_SIZE, format.width / 2f + half, baseline + APP_NAME_SIZE / 3f)
    }

    private fun appNameBaseline(background: ShareBackground, format: ShareFormat) = format.height -
        (if (background == ShareBackground.PLAIN) PLAIN_BAND / 2f - APP_NAME_SIZE / 3f else format.height * APP_NAME_BOTTOM)

    /** The app's name, small, at the bottom. */
    private fun drawAppName(canvas: Canvas, background: ShareBackground, format: ShareFormat, look: Look) {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = typeface(R.font.manrope_bold)
            textSize = APP_NAME_SIZE
            textAlign = Paint.Align.CENTER
            this.color = if (background == ShareBackground.PLAIN) color(R.color.on_brand) else ColorUtils.setAlphaComponent(look.text, 200)
        }
        canvas.drawText(context.getString(R.string.app_name), format.width / 2f, appNameBaseline(background, format), paint)
    }

    private companion object {
        const val JPEG_QUALITY = 92
        const val MARGIN = 0.085f
        const val STATUS_TOP = 0.11f
        const val SQUARE_SKYLINE = 0.62f
        const val APP_NAME_ROOM = 96
        const val APP_NAME_SIZE = 28f
        const val APP_NAME_BOTTOM = 0.028f
        const val PLAIN_BAND = 84f
        const val VEIL_ALPHA = 46
        const val SHADE_DAY_TOP = 40
        const val SHADE_DAY_BOTTOM = 130
        const val SHADE_NIGHT_BOTTOM = 40
        const val APP_NAME_SHADE = 200
        const val APP_NAME_SHADE_ROOM = 4f
        const val SUN_X = 0.83f
        const val SUN_Y = 0.055f
        const val SUN_SCALE = 1.2f
        const val WIDEST_PART = 888
        const val APP_NAME_HALF_WIDTH = 0.12f

        /** No star or sun closer than this to any letter. */
        const val TEXT_MARGIN = 24f

        const val AYAH_SIZE = 66f
        const val ARABIC_SIZE = 62f
        const val NAME_SIZE = 150f
        const val TITLE_SIZE = 50f
        const val MEANING_SIZE = 40f
        const val REFERENCE_SIZE = 34f
        const val NOTE_SIZE = 28f
        const val GAP = 34f
        const val SMALL_GAP = 12f
        const val ARABIC_SPACING = 1.25f
        const val MEANING_SPACING = 1.18f
        const val AYAH_MARK_ROOM = 0.2f
        const val NASTALIQ_LINE = 2.1f
    }
}
