package com.jhw.noorquran.domain.entities

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.LocalDate

/** `/api/today-hijri` and `/api/gregorian-date` */
@Serializable
data class CalendarDate(val gregorian: GregorianDate, val hijri: HijriDate)

@Serializable
data class GregorianDate(val date: String, val day: Int, val month: Int, val year: Int)

@Serializable
data class HijriDate(
    val day: Int,
    val month: Int,
    val year: Int,
    @SerialName("days_in_month") val monthLength: Int,
)

/** A date of the Punjabi (desi) calendar; month 1 is Chet. */
data class DesiDate(val day: Int, val month: DesiMonth, val year: Int)

enum class DesiMonth { CHET, VAISAKH, JETH, HARH, SAWAN, BHADON, ASSU, KATAK, MAGHAR, POH, MAGH, PHAGUN }

@Serializable
data class IslamicMonth(
    val number: Int,
    @SerialName("name_english") val nameEnglish: String,
    @SerialName("name_arabic") val nameArabic: String,
)

@Serializable
data class IslamicMonthList(val months: List<IslamicMonth>)

@Serializable
data class IslamicEvent(val month: Int, val day: Int, val name: String)

@Serializable
data class IslamicEventList(val events: List<IslamicEvent>)

/** The API's eleven events, kept in the app so that the screen can name them in its own language. */
enum class IslamicDay(val month: Int, val day: Int) {
    NEW_YEAR(1, 1),
    ASHURA(1, 10),
    MAWLID(3, 12),
    ISRA_MIRAJ(7, 27),
    MID_SHABAN(8, 15),
    RAMADAN_START(9, 1),
    LAYLAT_AL_QADR(9, 21),
    EID_AL_FITR(10, 1),
    HAJJ_START(12, 8),
    ARAFAH(12, 9),
    EID_AL_ADHA(12, 10),
}

data class IslamicDayOn(val event: IslamicDay, val date: LocalDate)
