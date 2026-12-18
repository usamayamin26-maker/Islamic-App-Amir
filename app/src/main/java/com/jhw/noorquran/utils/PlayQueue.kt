package com.jhw.noorquran.utils

import com.jhw.noorquran.domain.entities.Track

/** What follows what. Every track of a queue has the same reciter. */
object PlayQueue {

    private const val SURAHS = 114

    /** Al-Fatihah has it as its first ayah, At-Tawbah begins without it. */
    private val NO_BISMILLAH = setOf(1, 9)

    /** Listen: all surahs, so previous and next work; the player stops after each unless told to go on. */
    fun surahs(reciterId: Int): List<Track> = (1..SURAHS).map { Track(reciterId, it) }

    /** The reader: one surah ayah by ayah, the bismillah first where it belongs. */
    fun ayahs(reciterId: Int, surah: Int, count: Int): List<Track> {
        val first = if (surah in NO_BISMILLAH) 1 else 0
        return (first..count).map { Track(reciterId, surah, it) }
    }

    /** What is heard first when the surah is played from [ayah] on. */
    fun first(reciterId: Int, surah: Int, ayah: Int) =
        Track(reciterId, surah, if (ayah <= 1 && surah !in NO_BISMILLAH) 0 else ayah)

    /** From its beginning a surah starts with the bismillah, from anywhere else with the ayah itself. */
    fun startOf(queue: List<Track>, ayah: Int): Int =
        if (ayah <= 1) 0 else queue.indexOfFirst { it.ayah == ayah }.coerceAtLeast(0)

    fun withReciter(queue: List<Track>, reciterId: Int): List<Track> = queue.map { it.copy(reciterId = reciterId) }
}
