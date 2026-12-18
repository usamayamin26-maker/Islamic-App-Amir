package com.jhw.noorquran.utils

import com.jhw.noorquran.domain.entities.Prayer
import com.jhw.noorquran.domain.entities.PrayerDay
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/**
 * One alarm. [date] is the day it belongs to; [at] can be after that day's midnight (Isha in the north).
 * [end] is when the prayer is over: sunrise for Fajr, the next prayer for the others. Null when the next
 * day's times are not on the phone.
 */
data class PrayerAlert(val prayer: Prayer, val date: LocalDate, val at: Instant, val end: Instant? = null) {
    /**
     * Which of the app's [AlertPlan.SLOTS] alarms this is. A prayer of a date always has the same one, so
     * planning again replaces an alarm and never adds a second.
     */
    val slot: Int
        get() = Math.floorMod(date.toEpochDay(), AlertPlan.SLOT_DAYS.toLong()).toInt() * Prayer.entries.size + prayer.ordinal
}

object AlertPlan {
    const val DAYS_AHEAD = 14

    /** Yesterday (its Isha can still come), the days ahead, and one to spare. */
    const val SLOT_DAYS = DAYS_AHEAD + 2
    const val SLOTS = SLOT_DAYS * 5

    /** Without the exact alarm permission Android may take an hour. Later than this an alert helps nobody. */
    private val LATE_LIMIT: Duration = Duration.ofMinutes(60)

    /** From here on the alert says when the prayer began, no longer that it begins. */
    private val LATE_TEXT: Duration = Duration.ofMinutes(5)

    /** A phone's clock can be set back a little between the alarm and now. */
    private val EARLY_LIMIT: Duration = Duration.ofMinutes(1)

    /** Every alert of [days] still to come. A time that does not exist that day has none. */
    fun ahead(now: Instant, days: List<PrayerDay>, isOn: (Prayer) -> Boolean): List<PrayerAlert> =
        all(days).filter { it.at > now && isOn(it.prayer) }

    /** Due already, but Android may still be about to deliver them: their alarms are left alone. */
    fun due(now: Instant, days: List<PrayerDay>): List<PrayerAlert> =
        all(days).filter { it.at <= now && isInTime(it.at, it.end, now) }

    /** At most an hour late, and never once the prayer is over. */
    fun isInTime(at: Instant, end: Instant?, now: Instant): Boolean =
        now >= at - EARLY_LIMIT && now <= at + LATE_LIMIT && (end == null || now < end)

    fun isLate(at: Instant, now: Instant): Boolean = now > at + LATE_TEXT

    private fun all(days: List<PrayerDay>): List<PrayerAlert> {
        val begins = days.flatMap(PrayerClock::momentsOf).map { it.at }
        return days.flatMap { day ->
            val date = LocalDate.parse(day.date)
            PrayerClock.momentsOf(day).map { (prayer, at) ->
                val ends = if (prayer == Prayer.FAJR) begins + listOfNotNull(PrayerClock.sunriseOf(day)) else begins
                PrayerAlert(prayer, date, at, ends.filter { it > at }.minOrNull())
            }
        }
    }
}
