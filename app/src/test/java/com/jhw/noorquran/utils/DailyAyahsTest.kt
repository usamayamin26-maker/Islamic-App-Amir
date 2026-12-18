package com.jhw.noorquran.utils

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyAyahsTest {

    @Test
    fun `60 ayahs, each once in 60 days, then again from the start`() {
        val day = LocalDate.of(2026, 12, 17)
        val ayahs = (0L until 60).map { DailyAyahs.of(day.plusDays(it)) }
        assertEquals(60, ayahs.toSet().size)
        assertEquals("39:53", ayahs.first().key)
        assertEquals(ayahs.first(), DailyAyahs.of(day.plusDays(60)))
    }

    @Test
    fun `no surah twice within four days`() {
        val surahs = DailyAyahs.ALL.map { it.surah }
        surahs.indices.forEach { i -> (1..3).forEach { assertTrue(surahs[i] != surahs[(i + it) % surahs.size]) } }
    }
}
