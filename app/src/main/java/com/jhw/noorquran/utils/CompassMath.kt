package com.jhw.noorquran.utils

import android.view.Surface
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.exp

/** What the compass makes of the sensors' numbers. Angles in degrees, clockwise. */
object CompassMath {
    /** The earth's own field is 25 to 65 microtesla everywhere; anything else is metal or a magnet. */
    private val EARTH_FIELD = 25f..65f

    /** The shorter way from one direction to another: positive to the right, -180 until 180. */
    fun turn(from: Double, to: Double): Double = ((to - from) % 360 + 540) % 360 - 180

    /**
     * Which way the top of the picture points, from magnetic north. [rotation] is SensorManager's matrix of nine:
     * its columns are the phone's axes, its rows east, north and up. [displayRotation] is a Surface.ROTATION_*: on
     * a turned tablet the top of the picture is another edge of the device.
     */
    fun heading(rotation: FloatArray, displayRotation: Int): Double {
        val (column, sign) = when (displayRotation) {
            Surface.ROTATION_90 -> 0 to 1
            Surface.ROTATION_180 -> 1 to -1
            Surface.ROTATION_270 -> 0 to -1
            else -> 1 to 1
        }
        val east = rotation[column] * sign
        val north = rotation[3 + column] * sign
        return (Math.toDegrees(atan2(east.toDouble(), north.toDouble())) + 360) % 360
    }

    /** 0 lying on its back, 90 held upright, 180 face down. */
    fun tilt(rotation: FloatArray): Double = Math.toDegrees(acos(rotation[8].coerceIn(-1f, 1f).toDouble()))

    fun isEarthField(microtesla: Float): Boolean = microtesla in EARTH_FIELD
}

/**
 * Takes the tremble out of the needle without making it late: the further the new value is away, the faster it
 * follows. Works on the shorter way round, so 359 to 0 is one degree.
 */
class HeadingFilter(private val calmSeconds: Double = 0.12) {
    private var value = Double.NaN
    private var lastNanos = 0L

    fun next(heading: Double, nanos: Long): Double {
        val seconds = (nanos - lastNanos) / 1e9
        lastNanos = nanos
        if (value.isNaN() || seconds < 0 || seconds > LONG_PAUSE) {
            value = heading
            return value
        }
        val way = CompassMath.turn(value, heading)
        val delay = calmSeconds / (1 + abs(way) / HALF_DELAY_DEGREES)
        value = (value + way * (1 - exp(-seconds / delay)) + 360) % 360
        return value
    }

    fun reset() {
        value = Double.NaN
    }

    private companion object {
        const val LONG_PAUSE = 0.5
        const val HALF_DELAY_DEGREES = 3.0
    }
}

/** Facing the Qibla or not, and when the phone says so by a vibration. */
class QiblaArrival {
    private var hasVibrated = false

    /** [off] is how far the phone points past it. True: vibrate now. */
    fun hasJustArrived(off: Double): Boolean {
        if (abs(off) >= LEFT_AT) hasVibrated = false
        if (!isFacing(off) || hasVibrated) return false
        hasVibrated = true
        return true
    }

    companion object {
        private const val FACING_WITHIN = 4.0
        private const val LEFT_AT = 10.0

        fun isFacing(off: Double): Boolean = abs(off) <= FACING_WITHIN
    }
}

/** A yes or no that has to last a while before it counts, so that a hint does not flicker. */
class SteadySignal(private val afterNanos: Long = 1_000_000_000L) {
    var isOn = false
        private set
    private var differsSince = -1L

    fun update(isNow: Boolean, nanos: Long): Boolean {
        if (isNow == isOn) {
            differsSince = -1
        } else if (differsSince < 0) {
            differsSince = nanos
        } else if (nanos - differsSince >= afterNanos) {
            isOn = isNow
            differsSince = -1
        }
        return isOn
    }
}
