package com.jhw.noorquran.utils

import java.time.Instant
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** [azimuth] clockwise from true north, 0 until 360; [elevation] over the horizon, both in degrees. */
data class SunPosition(val azimuth: Double, val elevation: Double) {
    /** The upper edge still shows at -0.83: half the sun's width and the bending of the light. */
    val isUp: Boolean get() = elevation > -0.83
}

/** Where the sun stands, from NOAA's solar equations: right to a tenth of a degree in this century. */
object SunMath {

    fun at(moment: Instant, latitude: Double, longitude: Double): SunPosition {
        val days = moment.toEpochMilli() / 86_400_000.0 + 2_440_587.5 - 2_451_545.0
        val century = days / 36_525.0
        val meanLongitude = (280.46646 + century * (36_000.76983 + century * 0.0003032)) % 360
        val meanAnomaly = Math.toRadians(357.52911 + century * (35_999.05029 - 0.0001537 * century))
        val eccentricity = 0.016708634 - century * (0.000042037 + 0.0000001267 * century)
        val centre = sin(meanAnomaly) * (1.914602 - century * (0.004817 + 0.000014 * century)) +
            sin(2 * meanAnomaly) * (0.019993 - 0.000101 * century) + sin(3 * meanAnomaly) * 0.000289
        val node = Math.toRadians(125.04 - 1934.136 * century)
        val sunLongitude = Math.toRadians(meanLongitude + centre - 0.00569 - 0.00478 * sin(node))
        val tilt = Math.toRadians(
            23 + (26 + (21.448 - century * (46.815 + century * (0.00059 - century * 0.001813))) / 60) / 60 +
                0.00256 * cos(node)
        )
        val declination = asin(sin(tilt) * sin(sunLongitude))

        // The equation of time: how far the sun is ahead of the clock, in minutes.
        val y = tan(tilt / 2) * tan(tilt / 2)
        val twiceLongitude = 2 * Math.toRadians(meanLongitude)
        val equationOfTime = 4 * Math.toDegrees(
            y * sin(twiceLongitude) - 2 * eccentricity * sin(meanAnomaly) +
                4 * eccentricity * y * sin(meanAnomaly) * cos(twiceLongitude) -
                0.5 * y * y * sin(2 * twiceLongitude) - 1.25 * eccentricity * eccentricity * sin(2 * meanAnomaly)
        )
        val minutes = Math.floorMod(moment.toEpochMilli(), 86_400_000L) / 60_000.0
        val hourAngle = Math.toRadians((minutes + equationOfTime + 4 * longitude) / 4 - 180)

        val place = Math.toRadians(latitude)
        val height = sin(place) * sin(declination) + cos(place) * cos(declination) * cos(hourAngle)
        val azimuth = atan2(sin(hourAngle), cos(hourAngle) * sin(place) - tan(declination) * cos(place))
        return SunPosition(
            azimuth = (Math.toDegrees(azimuth) + 180 + 360) % 360,
            elevation = 90 - Math.toDegrees(acos(height.coerceIn(-1.0, 1.0))),
        )
    }
}
