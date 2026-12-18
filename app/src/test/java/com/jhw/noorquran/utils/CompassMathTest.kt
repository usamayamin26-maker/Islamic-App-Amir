package com.jhw.noorquran.utils

import android.view.Surface
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompassMathTest {

    /** SensorManager's matrix of a phone whose top points to [heading] and is lifted by [lift] degrees. */
    private fun rotation(heading: Double, lift: Double = 0.0): FloatArray {
        val h = Math.toRadians(heading)
        val p = Math.toRadians(lift)
        return doubleArrayOf(
            cos(h), sin(h) * cos(p), -sin(h) * sin(p),
            -sin(h), cos(h) * cos(p), -cos(h) * sin(p),
            0.0, sin(p), cos(p),
        ).map { it.toFloat() }.toFloatArray()
    }

    @Test
    fun `the heading is the top of the phone, flat or lifted`() {
        for (heading in 0 until 360 step 15) for (lift in listOf(0.0, 30.0, 55.0)) {
            val read = CompassMath.heading(rotation(heading.toDouble(), lift), Surface.ROTATION_0)
            assertEquals(0.0, CompassMath.turn(heading.toDouble(), read), 0.01)
        }
    }

    @Test
    fun `on a turned tablet the top of the picture is another edge`() {
        // Its own top points north. Turned left, the right edge is up: east.
        assertEquals(90.0, CompassMath.heading(rotation(0.0), Surface.ROTATION_90), 0.01)
        assertEquals(180.0, CompassMath.heading(rotation(0.0), Surface.ROTATION_180), 0.01)
        assertEquals(270.0, CompassMath.heading(rotation(0.0), Surface.ROTATION_270), 0.01)
    }

    @Test
    fun `the tilt tells a phone that is held upright`() {
        assertEquals(0.0, CompassMath.tilt(rotation(40.0)), 0.01)
        assertEquals(75.0, CompassMath.tilt(rotation(40.0, 75.0)), 0.01)
    }

    @Test
    fun `turns take the shorter way`() {
        assertEquals(2.0, CompassMath.turn(359.0, 1.0), 0.0)
        assertEquals(-2.0, CompassMath.turn(1.0, 359.0), 0.0)
        assertEquals(-98.1, CompassMath.turn(0.0, 261.9), 1e-9)
        assertEquals(0.0, CompassMath.turn(261.9, 261.9), 1e-9)
    }

    @Test
    fun `the needle crosses north by one degree, not by a whole turn`() {
        val filter = HeadingFilter()
        var nanos = 0L
        var last = filter.next(350.0, nanos)
        for (step in 1..40) {
            nanos += 20_000_000
            val next = filter.next((350.0 + step) % 360, nanos)
            assertTrue(abs(CompassMath.turn(last, next)) < 3)
            last = next
        }
        assertEquals(0.0, CompassMath.turn(30.0, last), 4.0)
    }

    @Test
    fun `it calms a tremble and still follows a fast turn`() {
        val calm = HeadingFilter(0.08)
        var nanos = 0L
        val seen = (0..200).map { calm.next(90.0 + if (it % 2 == 0) 1 else -1, nanos.also { nanos += 20_000_000 }) }.drop(50)
        assertTrue(seen.max() - seen.min() < 0.6)

        // 180 degrees in a second: never more than a few degrees behind, and there after a fifth of a second.
        val fast = HeadingFilter(0.08)
        nanos = 0
        var heading = 0.0
        repeat(50) {
            heading = it * 3.6
            val shown = fast.next(heading, nanos)
            assertTrue("$heading $shown", abs(CompassMath.turn(heading, shown)) < 8)
            nanos += 20_000_000
        }
        var shown = 0.0
        repeat(10) { shown = fast.next(heading, nanos.also { nanos += 20_000_000 }) }
        assertEquals(heading, shown, 1.0)
    }

    @Test
    fun `one vibration on arriving, the next only after ten degrees away`() {
        val arrival = QiblaArrival()
        assertFalse(arrival.hasJustArrived(30.0))
        assertTrue(arrival.hasJustArrived(4.0))
        assertFalse(arrival.hasJustArrived(0.0))
        assertFalse(arrival.hasJustArrived(-9.0))
        assertFalse(arrival.hasJustArrived(1.0))
        assertFalse(arrival.hasJustArrived(-10.0))
        assertTrue(arrival.hasJustArrived(-3.0))
        assertTrue(QiblaArrival.isFacing(-4.0))
        assertFalse(QiblaArrival.isFacing(4.1))
    }

    @Test
    fun `a hint waits for a second, in both directions`() {
        val signal = SteadySignal()
        val second = 1_000_000_000L
        assertFalse(signal.update(true, 0))
        assertFalse(signal.update(true, second / 2))
        assertFalse(signal.update(false, second * 3 / 4))
        assertFalse(signal.update(true, second))
        assertTrue(signal.update(true, second * 2))
        assertTrue(signal.update(false, second * 5 / 2))
        assertFalse(signal.update(false, second * 4))
    }

    @Test
    fun `the earth's field is 25 to 65 microtesla`() {
        assertTrue(CompassMath.isEarthField(48f))
        assertFalse(CompassMath.isEarthField(24.9f))
        assertFalse(CompassMath.isEarthField(120f))
    }
}
