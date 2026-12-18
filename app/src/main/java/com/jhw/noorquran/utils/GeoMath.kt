package com.jhw.noorquran.utils

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object GeoMath {
    private const val EARTH_RADIUS_KM = 6371.0

    /** Along the great circle. */
    fun distanceKm(fromLatitude: Double, fromLongitude: Double, toLatitude: Double, toLongitude: Double): Double {
        val from = Math.toRadians(fromLatitude)
        val to = Math.toRadians(toLatitude)
        val east = Math.toRadians(toLongitude - fromLongitude)
        val h = sin((to - from) / 2).pow(2) + cos(from) * cos(to) * sin(east / 2).pow(2)
        return 2 * EARTH_RADIUS_KM * asin(sqrt(h))
    }
}
