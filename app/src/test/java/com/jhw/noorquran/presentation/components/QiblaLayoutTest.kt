package com.jhw.noorquran.presentation.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** N6 left a "W" under the arrow's tip in Bahawalpur, 8° away: names are now left out by their real size. */
class QiblaLayoutTest {

    /** A single letter at the compass's size and place: 20 units, baseline at -95. */
    private val letter = QiblaLayout.Box(-8f, -115f, 8f, -90f)

    /** A long name, shrunk to the 64 units the compass gives one. */
    private val name = QiblaLayout.Box(-32f, -109f, 32f, -91f)

    @Test
    fun `Bahawalpur's W is left out, 8 degrees from the Kaaba`() {
        assertTrue(QiblaLayout.touchesKaaba(letter, 8.0))
        assertTrue(QiblaLayout.touchesKaaba(letter, -8.0))
    }

    @Test
    fun `a name far enough away stays`() {
        assertFalse(QiblaLayout.touchesKaaba(letter, 30.0))
        assertFalse(QiblaLayout.touchesKaaba(letter, 90.0))
        assertFalse(QiblaLayout.touchesKaaba(letter, 180.0))
        assertFalse(QiblaLayout.touchesKaaba(name, 45.0))
    }

    @Test
    fun `whenever a name is drawn, nothing of the Kaaba or its arrow is within the margin`() {
        var hidden = 0
        for (tenth in -1800..1800) {
            val turn = tenth / 10.0
            listOf(letter, name).forEach { box ->
                if (QiblaLayout.touchesKaaba(box, turn)) hidden++ else {
                    // Drawn: then also not with a margin a hair smaller, and not at the next tenth of a degree.
                    assertFalse("$turn", QiblaLayout.touchesKaaba(box.grown(-0.5f), turn))
                }
            }
        }
        assertTrue(hidden in 1..1000)
        // A long name is left out further away than a letter.
        val letterLimit = (0..180).first { !QiblaLayout.touchesKaaba(letter, it.toDouble()) }
        val nameLimit = (0..180).first { !QiblaLayout.touchesKaaba(name, it.toDouble()) }
        assertTrue("$letterLimit < $nameLimit", letterLimit < nameLimit)
    }

    @Test
    fun `the number in the middle never reaches the arrow`() {
        // At most 64 units wide (the text shrinks), 30 units high with the font's full ascent, baseline at 10.
        val number = QiblaLayout.Box(-32f, 10f - 30f * 1.0f, 32f, 10f + 30f * 0.25f)
        assertTrue("${number.reach} < ${QiblaLayout.ARROW_START}", number.reach < QiblaLayout.ARROW_START)
    }
}
