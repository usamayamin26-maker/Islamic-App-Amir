package com.jhw.noorquran.utils

import com.jhw.noorquran.domain.entities.Track
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayQueueTest {

    @Test
    fun `the bismillah stands before every surah but 1 and 9`() {
        assertEquals(listOf(0, 1, 2, 3, 4), PlayQueue.ayahs(7, 112, 4).map { it.ayah })
        assertEquals((1..7).toList(), PlayQueue.ayahs(7, 1, 7).map { it.ayah })
        assertEquals(1, PlayQueue.ayahs(7, 9, 129).first().ayah)
    }

    @Test
    fun `from the beginning with the bismillah, from the middle without`() {
        val queue = PlayQueue.ayahs(7, 2, 286)
        assertEquals(Track(7, 2, 0), queue[PlayQueue.startOf(queue, 1)])
        assertEquals(Track(7, 2, 255), queue[PlayQueue.startOf(queue, 255)])
        assertEquals(Track(7, 2, 0), PlayQueue.first(7, 2, 1))
        assertEquals(Track(7, 9, 1), PlayQueue.first(7, 9, 1))
    }

    @Test
    fun `a new reciter takes over the whole queue`() {
        val queue = PlayQueue.withReciter(PlayQueue.surahs(1), 13)
        assertEquals((1..114).toList(), queue.map { it.surah })
        assertEquals(setOf(13), queue.map { it.reciterId }.toSet())
    }
}
