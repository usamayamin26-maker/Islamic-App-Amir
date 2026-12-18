package com.jhw.noorquran.utils

import com.jhw.noorquran.domain.entities.Prayer
import com.jhw.noorquran.domain.entities.PrayerDay
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class FastMoment { SUHOOR_ENDS, IFTAR }

/**
 * What the top of Home shows at one moment. [next] is the prayer counted down to; during Fajr it is null
 * and [nextAt] is the sunrise that ends it. Both are null while the times are not known.
 * In Ramadan [fast] is what is counted down to instead: the end of suhoor, then iftar.
 * [sunProgress] is the sun's way from sunrise (0) to Maghrib (1). After [validUntil] it must be worked
 * out again: at the next prayer, at midnight, and each minute for the sun.
 */
data class HomeMoment(
    val date: LocalDate,
    val sky: Prayer,
    val current: Prayer?,
    val next: Prayer?,
    val nextAt: Instant?,
    val sunProgress: Float,
    val validUntil: Instant,
    val fast: FastMoment? = null,
) {
    companion object {
        fun at(
            now: Instant,
            zone: ZoneId,
            days: List<PrayerDay>,
            isFastDay: (LocalDate) -> Boolean = { false },
        ): HomeMoment {
            val local = now.atZone(zone)
            val date = local.toLocalDate()
            val midnight = date.plusDays(1).atStartOfDay(zone).toInstant()
            val nextMinute = now.truncatedTo(ChronoUnit.MINUTES).plus(1, ChronoUnit.MINUTES)
            val today = days.find { it.date == date.toString() }
                ?: return byTheClock(local.hour + local.minute / 60f, date, minOf(midnight, nextMinute))

            val (current, next) = PrayerClock.at(now, days)
            val sunrise = PrayerClock.sunriseOf(today)
            val moments = PrayerClock.momentsOf(today).associate { it.prayer to it.at }
            val beforeFajr = moments[Prayer.FAJR]?.let { now < it } ?: false
            val isFajr = current?.prayer == Prayer.FAJR
            val endOfFajr = sunrise?.takeIf { isFajr && it > now }
            val fast = fastAt(now, date, days, isFastDay)
            val nextAt = fast?.second ?: endOfFajr ?: next?.at
            return HomeMoment(
                date = date,
                // Nothing is current between sunrise and Dhuhr, and before Fajr when yesterday is missing.
                sky = current?.prayer ?: if (beforeFajr) Prayer.ISHA else Prayer.DHUHR,
                current = current?.prayer,
                next = if (endOfFajr == null) next?.prayer else null,
                nextAt = nextAt,
                sunProgress = progress(now, sunrise, moments[Prayer.MAGHRIB]),
                validUntil = listOfNotNull(nextAt, next?.at, sunrise?.takeIf { it > now }, midnight, nextMinute).min(),
                fast = fast?.first,
            )
        }

        /**
         * Until Fajr of a fast the end of suhoor, until Maghrib iftar, and after it tomorrow's suhoor, if
         * tomorrow is a fast too. Null outside Ramadan, and on its last evening.
         */
        private fun fastAt(
            now: Instant,
            date: LocalDate,
            days: List<PrayerDay>,
            isFastDay: (LocalDate) -> Boolean,
        ): Pair<FastMoment, Instant>? {
            fun momentsOn(day: LocalDate) =
                days.find { it.date == day.toString() }?.let(PrayerClock::momentsOf).orEmpty().associate { it.prayer to it.at }

            val tomorrow = date.plusDays(1)
            val todays = if (isFastDay(date)) momentsOn(date) else emptyMap()
            val tomorrows = if (isFastDay(tomorrow)) momentsOn(tomorrow) else emptyMap()
            return todays[Prayer.FAJR]?.takeIf { now < it }?.let { FastMoment.SUHOOR_ENDS to it }
                ?: todays[Prayer.MAGHRIB]?.takeIf { now < it }?.let { FastMoment.IFTAR to it }
                // On the evening before the first fast it also waits for Maghrib.
                ?: tomorrows[Prayer.FAJR]?.takeIf { momentsOn(date)[Prayer.MAGHRIB]?.let { now >= it } == true }
                    ?.let { FastMoment.SUHOOR_ENDS to it }
        }

        /** No times yet: a sky that suits the hour, and nothing claimed about any prayer. */
        private fun byTheClock(hour: Float, date: LocalDate, validUntil: Instant) = HomeMoment(
            date = date,
            sky = when {
                hour < 5f -> Prayer.ISHA
                hour < 6.5f -> Prayer.FAJR
                hour < 15f -> Prayer.DHUHR
                hour < 17.5f -> Prayer.ASR
                hour < 19f -> Prayer.MAGHRIB
                else -> Prayer.ISHA
            },
            current = null,
            next = null,
            nextAt = null,
            sunProgress = ((hour - 6.5f) / 11f).coerceIn(0f, 1f),
            validUntil = validUntil,
        )

        private fun progress(now: Instant, sunrise: Instant?, maghrib: Instant?): Float {
            if (sunrise == null || maghrib == null || maghrib <= sunrise) return 0.5f
            val part = Duration.between(sunrise, now).seconds.toFloat() / Duration.between(sunrise, maghrib).seconds
            return part.coerceIn(0f, 1f)
        }
    }
}
