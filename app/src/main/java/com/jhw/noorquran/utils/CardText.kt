package com.jhw.noorquran.utils

/**
 * Long texts on share pictures: first smaller, down to a readable size, then over several pictures. A text is cut
 * only between words, so the parts joined are the text itself, letter for letter (the Quran is never changed).
 */
object CardText {

    /**
     * The text sizes tried, as parts of the usual size: a short text is drawn larger, a long one smaller, down to
     * the last, the smallest still easy to read.
     */
    val SCALES = listOf(1.35f, 1.2f, 1.1f, 1f, 0.92f, 0.85f, 0.78f, 0.72f)

    /** A guard only: one word per picture would be reached long before this. */
    const val MOST_PARTS = 400

    /** [arabic] and [meaning] cut into the same number of parts: part i of each shares picture i. */
    data class Plan(val scale: Float, val arabic: List<String>, val meaning: List<String>) {
        val size: Int get() = maxOf(arabic.size, meaning.size)
    }

    /**
     * The fewest pictures at the largest size that [fits]. One picture tries every size; more pictures are tried
     * only when the smallest size does not fit.
     */
    fun plan(arabic: String, meaning: String, fits: (arabic: String, meaning: String, scale: Float) -> Boolean): Plan {
        val smallest = SCALES.last()
        fun fitsIn(parts: Int): Boolean {
            val arabicParts = split(arabic, parts)
            val meaningParts = split(meaning, parts)
            return arabicParts.indices.all { fits(arabicParts[it], meaningParts[it], smallest) }
        }
        // Fewest pictures at the smallest size: double until it fits, then halve the gap back.
        var parts = 1
        if (!fitsIn(1)) {
            var tooFew = 1
            var enough = 2
            while (enough < MOST_PARTS && !fitsIn(enough)) {
                tooFew = enough
                enough = minOf(enough * 2, MOST_PARTS)
            }
            while (enough - tooFew > 1) {
                val middle = (tooFew + enough) / 2
                if (fitsIn(middle)) enough = middle else tooFew = middle
            }
            parts = enough
        }
        val arabicParts = split(arabic, parts)
        val meaningParts = split(meaning, parts)
        val scale = SCALES.firstOrNull { scale -> arabicParts.indices.all { fits(arabicParts[it], meaningParts[it], scale) } } ?: smallest
        return Plan(scale, arabicParts, meaningParts)
    }

    /**
     * [text] in [parts] pieces of about one length, cut only where a space or a line break is: after a sentence's
     * end where one is near. The pieces joined give [text] back exactly. With fewer words than [parts], the last
     * pieces are empty.
     */
    fun split(text: String, parts: Int): List<String> {
        if (parts <= 1) return listOf(text)
        val breaks = text.indices.filter { it > 0 && text[it - 1].isBreak() && !text[it].isBreak() }
        if (breaks.isEmpty()) return listOf(text) + List(parts - 1) { "" }
        val cuts = mutableListOf<Int>()
        var from = 0
        for (piece in 1 until parts) {
            val target = text.length * piece / parts
            val window = text.length / parts / 6
            val open = breaks.filter { it > from }
            if (open.isEmpty()) break
            val sentence = open.filter { kotlin.math.abs(it - target) <= window && text.endsSentenceBefore(it) }
            val cut = (sentence.ifEmpty { open }).minBy { kotlin.math.abs(it - target) }
            cuts += cut
            from = cut
        }
        val bounds = listOf(0) + cuts + text.length
        val pieces = bounds.zipWithNext { start, end -> text.substring(start, end) }
        return pieces + List(parts - pieces.size) { "" }
    }

    /** Spaces and line breaks; never the no-break space that keeps an ayah's number with its last word. */
    private fun Char.isBreak() = this == ' ' || this == '\n' || this == '\t'

    private fun String.endsSentenceBefore(index: Int): Boolean {
        var at = index - 1
        while (at >= 0 && this[at].isBreak()) at--
        return at >= 0 && this[at] in SENTENCE_ENDS
    }

    private const val SENTENCE_ENDS = ".!?;:،؛۔\"”)"
}
