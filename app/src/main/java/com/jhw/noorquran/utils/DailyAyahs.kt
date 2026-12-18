package com.jhw.noorquran.utils

import com.jhw.noorquran.domain.entities.AyahId
import java.time.LocalDate

/**
 * The ayah of the day: the owner's list (docs/daily-ayahs.md), one per date, the same on every phone. The
 * order is mixed but fixed, and no surah comes twice within four days.
 */
object DailyAyahs {

    val ALL: List<AyahId> = """
        25:74 18:46 67:2 41:30 59:23 14:7 94:5 2:201 112:1 14:40
        29:69 23:118 2:153 3:139 65:3 40:60 103:3 49:13 57:4 3:159
        16:128 31:17 2:286 59:24 47:7 49:10 2:186 41:34 55:60 10:57
        33:41 9:51 64:11 94:6 13:28 93:5 20:114 2:152 73:8 50:16
        17:80 7:23 11:6 14:41 39:53 3:8 17:24 33:56 30:21 25:63
        59:22 2:255 3:200 51:56 49:12 99:7 3:173 16:97 7:56 6:162
    """.trim().split(Regex("\\s+")).map { requireNotNull(AyahId.of(it)) }

    fun of(date: LocalDate): AyahId = ALL[Math.floorMod(date.toEpochDay(), ALL.size)]
}
