package com.jhw.noorquran.utils

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** The way to the Kaaba along the great circle. The bearing is from true north, not from the compass's. */
object QiblaMath {
    const val KAABA_LATITUDE = 21.4225
    const val KAABA_LONGITUDE = 39.8262

    /** Degrees clockwise from true north, 0 until 360. */
    fun bearing(latitude: Double, longitude: Double): Double {
        val from = Math.toRadians(latitude)
        val kaaba = Math.toRadians(KAABA_LATITUDE)
        val east = Math.toRadians(KAABA_LONGITUDE - longitude)
        val angle = atan2(sin(east), cos(from) * tan(kaaba) - sin(from) * cos(east))
        return (Math.toDegrees(angle) + 360.0) % 360.0
    }

    fun distanceKm(latitude: Double, longitude: Double): Double =
        GeoMath.distanceKm(latitude, longitude, KAABA_LATITUDE, KAABA_LONGITUDE)
}
