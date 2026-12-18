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

    /** Arabic letters and their marks: the Arabic, Arabic Supplement and both Presentation Forms blocks. */
    private const val ARABIC = "[\\u0600-\\u06FF\\u0750-\\u077F\\uFB50-\\uFDFF\\uFE70-\\uFEFF]"

    /**
     * An Arabic quotation glued to the English around it: "said,الْحَمْدُ", "الْعَظِيمُAl-Hamdu", "الْقَيُّومُ(Allah!",
     * "الرَّحِيمِ(1 In the Name". A bracket of Arabic digits, "(١)", stays with its Arabic.
     * In Ibn Kathir 1:1, 2:255, 36:1 and Ma'arif 2:255 each of the 165 places is such a join.
     */
    private val SCRIPT_JOIN = Regex(
        "(?<=$ARABIC)(?=[A-Za-z])|(?<=[A-Za-z])(?=$ARABIC)|(?<=[A-Za-z][,.;:!?)])(?=$ARABIC)|(?<=$ARABIC)(?=[(][A-Za-z0-9\"'“‘])",
    )

    /** Once in Ibn Kathir 1:1: "the Prophet&nbsp;ﷺ". */
    private const val NO_BREAK_ENTITY = "&nbsp;"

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
     * new paragraph. An Arabic quotation glued to the English gets a space on each side. Only what is shown changes:
     * what is saved stays as the API gave it, and an Arabic-only text passes unchanged.
     */
    fun readable(text: String): String = text
        .replace(NO_BREAK_ENTITY, " ")
        .replace(HEADING_END, "\n\n").replace(PARAGRAPH_END, "\n\n")
        .replace(SCRIPT_JOIN, " ")
}
