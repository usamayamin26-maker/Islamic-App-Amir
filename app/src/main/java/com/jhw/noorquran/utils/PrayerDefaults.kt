package com.jhw.noorquran.utils

import java.util.Locale

/** The calculation method and Asr rule a country starts with, until the person chooses their own. */
data class PrayerRule(val method: String, val madhab: String)

object PrayerDefaults {
    private const val HANAFI = "Hanafi"
    private const val SHAFI = "Shafi"

    /** [country] is an ISO 3166 code: PK. */
    fun of(country: String): PrayerRule = when (country.uppercase(Locale.ROOT)) {
        "PK", "IN", "BD", "AF" -> PrayerRule("Karachi", HANAFI)
        "SA" -> PrayerRule("UmmAlQura", SHAFI)
        "AE" -> PrayerRule("Dubai", SHAFI)
        "EG" -> PrayerRule("Egyptian", SHAFI)
        "TR" -> PrayerRule("Turkey", SHAFI)
        "MY" -> PrayerRule("JAKIM", SHAFI)
        "SG" -> PrayerRule("Singapore", SHAFI)
        "KW" -> PrayerRule("Kuwait", SHAFI)
        "QA" -> PrayerRule("Qatar", SHAFI)
        "US", "CA" -> PrayerRule("ISNA", SHAFI)
        else -> PrayerRule("MuslimWorldLeague", SHAFI)
    }
}
