package com.jhw.noorquran.utils

import com.jhw.noorquran.domain.entities.Ayah
import com.jhw.noorquran.domain.entities.AyahId

/**
 * What a TextView gets for ayahs: each one exactly as Room has it, followed by its number in the ornate
 * brackets. Nothing inside an ayah is ever added, removed or replaced here.
 */
object AyahText {

    /** An ayah inside a longer text: [start] until [markStart] is the ayah, up to [end] its number. */
    data class Span(val id: AyahId, val start: Int, val markStart: Int, val end: Int)

    class Flow(val text: String, val spans: List<Span>)

    /** The no-break space keeps the number on the line of the ayah's last word. */
    private const val BEFORE_MARK = '\u00A0'
    private const val BETWEEN_AYAHS = ' '

    fun mark(ayah: Int): String =
        "\uFD3F" + ayah.toString().map { '\u0660' + (it - '0') }.joinToString("") + "\uFD3E"

    fun of(ayah: Ayah): Flow = flow(listOf(ayah))

    fun flow(ayahs: List<Ayah>): Flow {
        val text = StringBuilder()
        val spans = ayahs.map { ayah ->
            if (text.isNotEmpty()) text.append(BETWEEN_AYAHS)
            val start = text.length
            text.append(ayah.arabic).append(BEFORE_MARK)
            val markStart = text.length
            text.append(mark(ayah.ayah))
            Span(ayah.id, start, markStart, text.length)
        }
        return Flow(text.toString(), spans)
    }

    /**
     * The page view's pieces. One text of a whole surah would take seconds to lay out, so a piece ends
     * with the ayah that brings it past [PIECE_LENGTH].
     */
    fun pieces(ayahs: List<Ayah>): List<List<Ayah>> {
        val pieces = mutableListOf<MutableList<Ayah>>()
        var length = PIECE_LENGTH
        for (ayah in ayahs) {
            if (length >= PIECE_LENGTH) {
                pieces += mutableListOf<Ayah>()
                length = 0
            }
            pieces.last() += ayah
            length += ayah.arabic.length
        }
        return pieces
    }

    private const val PIECE_LENGTH = 600
}
