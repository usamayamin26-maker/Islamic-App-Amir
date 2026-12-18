package com.jhw.noorquran.utils

import com.jhw.noorquran.domain.entities.Prayer
import com.jhw.noorquran.domain.entities.PrayerDay
import java.time.Instant
import java.time.OffsetDateTime

data class PrayerMoment(val prayer: Prayer, val at: Instant)

/**
 * [current] is null between sunrise and Dhuhr, and when yesterday's row is missing before Fajr.
 * [next] is null when the next day's row is missing: it is never guessed from today's times.
 */
data class PrayerNow(val current: PrayerMoment?, val next: PrayerMoment?)

object PrayerClock {
    /**
     * The prayer of this moment and the one after it. [days] are rows that follow each other without
     * a gap; with yesterday, today and tomorrow in them every moment of today has both answers, also
     * at a month's end and on New Year's Eve.
     */
    fun at(now: Instant, days: List<PrayerDay>): PrayerNow {
        // The sort is stable: when Isha of one day and Fajr of the next share a minute (far north in
        // summer), Isha stays first.
        val moments = days.sortedBy { it.date }.flatMap(::momentsOf).sortedBy { it.at }
        val last = moments.lastOrNull { it.at <= now }
        val fajrIsOver = last?.prayer == Prayer.FAJR &&
            days.mapNotNull(::sunriseOf).any { it > last.at && it <= now }
        return PrayerNow(
            current = last.takeUnless { fajrIsOver },
            next = moments.firstOrNull { it.at > now },
        )
    }

    fun momentsOf(day: PrayerDay): List<PrayerMoment> = Prayer.entries.mapNotNull { prayer ->
        day.datetimes.of(prayer)?.let { PrayerMoment(prayer, it.toInstant()) }
    }

    fun sunriseOf(day: PrayerDay): Instant? = day.datetimes.sunrise?.toInstant()

    private fun String.toInstant(): Instant = OffsetDateTime.parse(this).toInstant()
}
