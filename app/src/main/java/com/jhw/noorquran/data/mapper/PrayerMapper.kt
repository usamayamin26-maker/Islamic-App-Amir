package com.jhw.noorquran.data.mapper

import com.jhw.noorquran.data.local.entities.PrayerTimesEntity
import com.jhw.noorquran.domain.entities.PrayerDay
import com.jhw.noorquran.domain.entities.PrayerQuery
import com.jhw.noorquran.domain.entities.PrayerTimes

fun PrayerDay.toEntity(query: PrayerQuery) = PrayerTimesEntity(
    date = date,
    latitudeE2 = query.latitudeE2,
    longitudeE2 = query.longitudeE2,
    timezone = query.timezone,
    method = query.method,
    madhab = query.madhab,
    highLatitudeRule = query.highLatitudeRule,
    imsak = datetimes.imsak,
    fajr = datetimes.fajr,
    sunrise = datetimes.sunrise,
    dhuhr = datetimes.dhuhr,
    asr = datetimes.asr,
    maghrib = datetimes.maghrib,
    isha = datetimes.isha,
)

fun PrayerTimesEntity.toDomain(): PrayerDay {
    val datetimes = PrayerTimes(imsak, fajr, sunrise, dhuhr, asr, maghrib, isha)
    return PrayerDay(
        date = date,
        times = PrayerTimes(
            imsak.clock(), fajr.clock(), sunrise.clock(), dhuhr.clock(), asr.clock(), maghrib.clock(), isha.clock(),
        ),
        datetimes = datetimes,
    )
}

/** 2026-12-17T05:36:00+05:00 to 05:36 */
private fun String?.clock(): String? = this?.substringAfter('T')?.take(5)
