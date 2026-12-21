package com.jhw.noorquran.presentation.components

import androidx.annotation.DrawableRes
import android.content.Context
import androidx.annotation.StringRes
import com.jhw.noorquran.R
import com.jhw.noorquran.domain.entities.DesiDate
import com.jhw.noorquran.domain.entities.HighLatitudeRule
import com.jhw.noorquran.domain.entities.HijriDate
import com.jhw.noorquran.domain.entities.Prayer
import com.jhw.noorquran.domain.entities.PrayerTimes
import com.jhw.noorquran.utils.FastMoment
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.formatTime
import kotlin.math.roundToInt

@get:StringRes
val Prayer.label: Int
    get() = when (this) {
        Prayer.FAJR -> R.string.prayer_fajr
        Prayer.DHUHR -> R.string.prayer_dhuhr
        Prayer.ASR -> R.string.prayer_asr
        Prayer.MAGHRIB -> R.string.prayer_maghrib
        Prayer.ISHA -> R.string.prayer_isha
    }

@get:StringRes
val FastMoment.label: Int
    get() = when (this) {
        FastMoment.SUHOOR_ENDS -> R.string.ramadan_suhoor
        FastMoment.IFTAR -> R.string.ramadan_iftar
    }

@get:StringRes
val HighLatitudeRule.label: Int
    get() = when (this) {
        HighLatitudeRule.RECOMMENDED -> R.string.rule_recommended
        HighLatitudeRule.MIDDLE_OF_NIGHT -> R.string.rule_middle
        HighLatitudeRule.SEVENTH_OF_NIGHT -> R.string.rule_seventh
        HighLatitudeRule.TWILIGHT_ANGLE -> R.string.rule_twilight
    }

@get:StringRes
val HighLatitudeRule.hint: Int
    get() = when (this) {
        HighLatitudeRule.RECOMMENDED -> R.string.rule_recommended_hint
        HighLatitudeRule.MIDDLE_OF_NIGHT -> R.string.rule_middle_hint
        HighLatitudeRule.SEVENTH_OF_NIGHT -> R.string.rule_seventh_hint
        HighLatitudeRule.TWILIGHT_ANGLE -> R.string.rule_twilight_hint
    }

/** A key of PrayerMethods.OFFERED. */
@StringRes
fun methodLabel(key: String): Int = when (key) {
    "MuslimWorldLeague" -> R.string.method_world_league
    "UmmAlQura" -> R.string.method_umm_al_qura
    "Egyptian" -> R.string.method_egyptian
    "ISNA" -> R.string.method_isna
    "Turkey" -> R.string.method_turkey
    "Dubai" -> R.string.method_dubai
    "Kuwait" -> R.string.method_kuwait
    "Qatar" -> R.string.method_qatar
    "Singapore" -> R.string.method_singapore
    "JAKIM" -> R.string.method_jakim
    "UOIF" -> R.string.method_uoif
    else -> R.string.method_karachi
}

@StringRes
fun madhabLabel(key: String): Int = if (key == "Hanafi") R.string.asr_hanafi else R.string.asr_shafi

/**
 * One time in a row or table, without AM or PM: its place says which half of the day it is. "--:--" while
 * the times are not known, "-" where there is none that day (the far north).
 */
fun Context.shortTime(time: String?, isLoaded: Boolean): String = when {
    time != null -> formatTime(time, withMarker = false)
    isLoaded -> getString(R.string.time_none)
    else -> getString(R.string.time_missing)
}

fun Context.prayerTime(times: PrayerTimes?, prayer: Prayer): String = shortTime(times?.of(prayer), times != null)

/** "8 Rajab 1448" */
fun Context.hijriText(date: HijriDate): String = getString(
    R.string.date_format, formatNumber(date.day), hijriMonth(date.month), formatNumber(date.year),
)

/** "4 Poh 2083" */
fun Context.desiText(date: DesiDate): String = getString(
    R.string.date_format, formatNumber(date.day), resources.getStringArray(R.array.desi_months)[date.month.ordinal], formatNumber(date.year),
)

/** "+1", "0", "-2", the sign in front in every language. */
fun Context.signedNumber(value: Int): String = when {
    value < 0 -> getString(R.string.minus_number, formatNumber(-value))
    value > 0 -> getString(R.string.plus_number, formatNumber(value))
    else -> formatNumber(0)
}

fun Context.hijriMonth(month: Int): String = resources.getStringArray(R.array.hijri_months)[month - 1]

/** "262° W": [bearing] in degrees from true north. */
fun Context.bearingText(bearing: Double): String {
    val points = resources.getStringArray(R.array.compass_points)
    val point = (bearing / 360 * points.size).roundToInt() % points.size
    return getString(R.string.qibla_bearing, formatNumber(bearing.roundToInt() % 360), points[point])
}

@get:DrawableRes
val Prayer.icon: Int
    get() = when (this) {
        Prayer.FAJR -> R.drawable.ic_prayer_fajr
        Prayer.DHUHR -> R.drawable.ic_prayer_dhuhr
        Prayer.ASR -> R.drawable.ic_prayer_asr
        Prayer.MAGHRIB -> R.drawable.ic_prayer_maghrib
        Prayer.ISHA -> R.drawable.ic_prayer_isha
    }
