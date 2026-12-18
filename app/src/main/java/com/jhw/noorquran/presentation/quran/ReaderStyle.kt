package com.jhw.noorquran.presentation.quran

import android.content.Context
import androidx.annotation.ColorInt
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import com.jhw.noorquran.R
import com.jhw.noorquran.domain.entities.ReaderPage
import com.jhw.noorquran.utils.ayahTextSize

/** The colours of a page and the size of its Arabic, ready to draw with. */
data class ReaderStyle(
    val isDark: Boolean,
    @param:ColorInt val page: Int,
    @param:ColorInt val text: Int,
    @param:ColorInt val quiet: Int,
    @param:ColorInt val line: Int,
    @param:ColorInt val mark: Int,
    @param:ColorInt val playing: Int,
    val arabicSizePx: Float,
) {
    companion object {
        fun of(context: Context, page: ReaderPage, arabicSize: Int): ReaderStyle {
            fun style(
                @ColorRes ground: Int, @ColorRes text: Int, @ColorRes quiet: Int, @ColorRes line: Int, @ColorRes playing: Int,
            ) = ReaderStyle(
                isDark = page == ReaderPage.DARK,
                page = ContextCompat.getColor(context, ground),
                text = ContextCompat.getColor(context, text),
                quiet = ContextCompat.getColor(context, quiet),
                line = ContextCompat.getColor(context, line),
                mark = ContextCompat.getColor(context, R.color.ayah_mark),
                playing = ContextCompat.getColor(context, playing),
                arabicSizePx = context.ayahTextSize(arabicSize),
            )
            return when (page) {
                ReaderPage.LIGHT -> style(
                    R.color.reader_light_page, R.color.reader_light_text, R.color.reader_light_quiet, R.color.reader_light_line,
                    R.color.reader_light_playing,
                )
                ReaderPage.SEPIA -> style(
                    R.color.reader_sepia_page, R.color.reader_sepia_text, R.color.reader_sepia_quiet, R.color.reader_sepia_line,
                    R.color.reader_sepia_playing,
                )
                ReaderPage.DARK -> style(
                    R.color.reader_dark_page, R.color.reader_dark_text, R.color.reader_dark_quiet, R.color.reader_dark_line,
                    R.color.reader_dark_playing,
                )
            }
        }
    }
}
