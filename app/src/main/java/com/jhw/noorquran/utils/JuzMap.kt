package com.jhw.noorquran.utils

import com.jhw.noorquran.domain.entities.JuzPart
import com.jhw.noorquran.domain.entities.Surah

/**
 * Where each juz begins, taken from `verses_mapping` of the API's 30 juz answers on 17 Dec 2026.
 * It never changes, and asking for it costs about 500 KB per juz.
 */
object JuzMap {
    const val COUNT = 30

    /** Surah to ayah, juz 1 first. */
    private val STARTS = listOf(
        1 to 1, 2 to 142, 2 to 253, 3 to 93, 4 to 24, 4 to 148, 5 to 82, 6 to 111, 7 to 88, 8 to 41,
        9 to 93, 11 to 6, 12 to 53, 15 to 1, 17 to 1, 18 to 75, 21 to 1, 23 to 1, 25 to 21, 27 to 56,
        29 to 46, 33 to 31, 36 to 28, 39 to 32, 41 to 47, 46 to 1, 51 to 31, 58 to 1, 67 to 1, 78 to 1,
    )

    /** [surahs] gives the lengths: all 114, in any order. */
    fun parts(juz: Int, surahs: List<Surah>): List<JuzPart> {
        require(juz in 1..COUNT) { "No juz $juz" }
        val (firstSurah, firstAyah) = STARTS[juz - 1]
        val next = STARTS.getOrNull(juz) // null after juz 30
        return surahs.sortedBy { it.number }
            .filter { it.number >= firstSurah && (next == null || it.number <= next.first) }
            .mapNotNull { surah ->
                val from = if (surah.number == firstSurah) firstAyah else 1
                val to = if (surah.number == next?.first) next.second - 1 else surah.versesCount
                JuzPart(surah.number, from, to).takeIf { from <= to }
            }
    }
}
