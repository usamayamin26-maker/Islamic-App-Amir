package com.jhw.noorquran.domain.entities

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

enum class Prayer { FAJR, DHUHR, ASR, MAGHRIB, ISHA }

/**
 * What prayer times depend on. The position is kept to two decimals (about 1 km): that is all that is
 * sent to the API and all that is stored.
 */
class PrayerQuery(
    latitude: Double,
    longitude: Double,
    val timezone: String,
    val method: String,
    val madhab: String,
    /** A key of [HighLatitudeRule]: what Fajr and Isha are where the summer night never gets dark. */
    val highLatitudeRule: String = HighLatitudeRule.RECOMMENDED.key,
) {
    private val roundedLatitude = latitude.toTwoDecimals()
    private val roundedLongitude = longitude.toTwoDecimals()

    /** Hundredths of a degree, the key in Room: whole numbers compare exactly. */
    val latitudeE2: Int = roundedLatitude.unscaledValue().toInt()
    val longitudeE2: Int = roundedLongitude.unscaledValue().toInt()

    /** For the URL: Latin digits and a point in every app language. */
    val latitudeText: String = roundedLatitude.toPlainString()
    val longitudeText: String = roundedLongitude.toPlainString()

    /** Two queries with the same key have the same times: the same row in Room. */
    private val key = listOf(latitudeE2, longitudeE2, timezone, method, madhab, highLatitudeRule)

    override fun equals(other: Any?): Boolean = other is PrayerQuery && other.key == key

    override fun hashCode(): Int = key.hashCode()

    private fun Double.toTwoDecimals() = BigDecimal.valueOf(this).setScale(2, RoundingMode.HALF_UP)
}

/**
 * The API's `highLatitudeRule`. RECOMMENDED is the seventh of the night above 48 degrees and changes
 * nothing elsewhere; the other three can be chosen only up there ([isNeededAt]).
 */
enum class HighLatitudeRule(val key: String) {
    RECOMMENDED("recommended"),
    MIDDLE_OF_NIGHT("MiddleOfNight"),
    SEVENTH_OF_NIGHT("SeventhOfNight"),
    TWILIGHT_ANGLE("TwilightAngle");

    companion object {
        private const val HIGH_LATITUDE = 48.0

        fun isNeededAt(latitude: Double): Boolean = abs(latitude) > HIGH_LATITUDE
    }
}

/**
 * The days that were asked for, or the first [days] of them: a later month may not be on the phone and
 * out of reach. [error] is then its ApiError code.
 */
data class PrayerDays(val days: List<PrayerDay>, val asked: Int, val error: String? = null) {
    val isComplete: Boolean get() = days.size == asked
}

@Serializable
data class PrayerDay(
    val date: String, // 2026-12-17
    @SerialName("prayer_times") val times: PrayerTimes,
    @SerialName("prayer_datetimes") val datetimes: PrayerTimes, // 2026-12-17T05:36:00+05:00
)

/** Null where the sun does not rise or set that day (northern Norway in June). */
@Serializable
data class PrayerTimes(
    val imsak: String? = null,
    val fajr: String? = null,
    val sunrise: String? = null,
    val dhuhr: String? = null,
    val asr: String? = null,
    val maghrib: String? = null,
    val isha: String? = null,
) {
    fun of(prayer: Prayer): String? = when (prayer) {
        Prayer.FAJR -> fajr
        Prayer.DHUHR -> dhuhr
        Prayer.ASR -> asr
        Prayer.MAGHRIB -> maghrib
        Prayer.ISHA -> isha
    }
}

@Serializable
data class PrayerMonth(val month: Int, val year: Int, val days: List<PrayerDay>)

@Serializable
data class PrayerMethod(val key: String, val name: String, val description: String = "")

@Serializable
data class PrayerMethodList(val methods: List<PrayerMethod>, val madhabs: List<String>)

/** `/api/ramadan/{gregorian year}` */
@Serializable
data class Ramadan(
    @SerialName("hijri_year") val hijriYear: Int,
    @SerialName("ramadan_start") val start: String,
    @SerialName("ramadan_end") val end: String,
    val days: List<RamadanDay>,
)

@Serializable
data class RamadanDay(
    val day: Int,
    val date: String,
    @SerialName("suhoor_ends") val suhoorEnds: String? = null,
    val iftar: String? = null,
)

/** Used by a test only: the app computes the Qibla itself. */
@Serializable
data class Qibla(
    @SerialName("qibla_direction") val direction: Double,
    @SerialName("distance_km") val distanceKm: Double,
)

/**
 * The methods the app offers, a fixed choice out of the API's 27 keys: the rest are aliases
 * (NorthAmerica, Diyanet), madhabs (Hanafi, Shafi ...) or single countries none of our languages aim at.
 */
object PrayerMethods {
    val OFFERED: List<PrayerMethod> = listOf(
        PrayerMethod("Karachi", "University of Islamic Sciences, Karachi"),
        PrayerMethod("MuslimWorldLeague", "Muslim World League"),
        PrayerMethod("UmmAlQura", "Umm Al-Qura University, Makkah"),
        PrayerMethod("Egyptian", "Egyptian General Authority of Survey"),
        PrayerMethod("ISNA", "Islamic Society of North America"),
        PrayerMethod("Turkey", "Diyanet (Turkey)"),
        PrayerMethod("Dubai", "Dubai"),
        PrayerMethod("Kuwait", "Kuwait"),
        PrayerMethod("Qatar", "Qatar"),
        PrayerMethod("Singapore", "Singapore"),
        PrayerMethod("JAKIM", "Jabatan Kemajuan Islam Malaysia"),
        PrayerMethod("UOIF", "Union des Organisations Islamiques de France"),
    )
    val MADHABS: List<String> = listOf("Hanafi", "Shafi")
}
