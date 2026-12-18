package com.jhw.noorquran.utils

/**
 * A tafsir comes as one block of up to fifteen thousand characters. It is shown in paragraphs, cut after
 * a sentence; put together again they are the original text, character by character.
 */
object TafsirText {

    private const val PARAGRAPH = 420

    /** The end of a sentence: its mark, what closes it, the space after it. Not after "No." or an initial. */
    private val SENTENCE_END = Regex("(?<=[\\p{L}\\p{N}\\p{M})\\]\"'”’»]{3})[.!?؟۔][)\\]\"'”’»]*\\s+|\\n+")

    /** "MakkahThe": a heading of the English text ends. */
    private val HEADING_END = Regex("(?<=[a-z])(?=[A-Z][a-z])")

    /** "scholars.In", "Throne.)This": a paragraph ends. */
    private val PARAGRAPH_END = Regex("(?<=[a-z][.!?])(?=[A-Z][a-z])|(?<=[a-z][.!?][)\\]])(?=[A-Z][a-z])")

    fun paragraphs(text: String): List<String> {
        val paragraphs = mutableListOf<String>()
        var start = 0
        for (end in SENTENCE_END.findAll(text)) {
            val at = end.range.last + 1
            if (at - start >= PARAGRAPH && text.length - at >= PARAGRAPH / 3) {
                paragraphs += text.substring(start, at)
                start = at
            }
        }
        if (start < text.length) paragraphs += text.substring(start)
        return paragraphs
    }

    /**
     * The API's English tafsir has its headings and paragraphs glued together: "Introduction to FatihahWhich was
     * revealed in MakkahThe Meaning of...", "...the scholars.In an authentic Hadith". A paragraph break goes where a
     * lower-case letter runs straight into a capitalised word, and where a sentence ends with no space before the
     * next. Checked against Ibn Kathir 1:1, 2:255, 36:1 and Ma'arif 2:255: each of the 99 places is a heading or a
     * new paragraph. Arabic has no Latin letters and passes unchanged; what is saved is never changed.
     */
    fun readable(text: String): String = text.replace(HEADING_END, "\n\n").replace(PARAGRAPH_END, "\n\n")
}
