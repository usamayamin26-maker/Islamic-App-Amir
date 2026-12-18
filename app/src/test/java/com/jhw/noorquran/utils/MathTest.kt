package com.jhw.noorquran.utils

import com.jhw.noorquran.domain.entities.JuzDetail
import com.jhw.noorquran.domain.entities.JuzPart
import com.jhw.noorquran.domain.entities.Nisab
import com.jhw.noorquran.domain.entities.Qibla
import com.jhw.noorquran.domain.entities.SurahList
import com.jhw.noorquran.testutil.answer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class MathTest {

    // ---- Qibla ----

    @Test
    fun `Bahawalpur looks at 261,91 degrees over 3308,56 km`() {
        val api = answer<Qibla>("qibla")
        assertEquals(261.91, QiblaMath.bearing(29.3956, 71.6836), 0.005)
        assertEquals(api.direction, QiblaMath.bearing(29.3956, 71.6836), 0.005)
        assertEquals(api.distanceKm, QiblaMath.distanceKm(29.3956, 71.6836), 0.05)
    }

    @Test
    fun `north, south and the other side of the date line`() {
        assertEquals(0.0, QiblaMath.bearing(0.0, QiblaMath.KAABA_LONGITUDE), 0.001)
        assertEquals(180.0, QiblaMath.bearing(60.0, QiblaMath.KAABA_LONGITUDE), 0.001)
        assertEquals(58.5, QiblaMath.bearing(40.71, -74.01), 0.1) // New York
        assertTrue(QiblaMath.bearing(-36.85, 174.76) in 250.0..270.0) // Auckland
    }

    @Test
    fun `six cities and two places near Makkah, against the API`() {
        // /api/qibla on 18 Dec 2026: direction and kilometres
        listOf(
            listOf(51.5074, -0.1278, 118.99, 4793.78), // London
            listOf(40.7128, -74.0060, 58.48, 10306.31), // New York
            listOf(-6.2088, 106.8456, 295.15, 7920.13), // Jakarta
            listOf(-33.9249, 18.4241, 23.35, 6558.31), // Cape Town
            listOf(-33.8688, 151.2093, 277.50, 13236.26), // Sydney
            listOf(29.3956, 71.6836, 261.91, 3308.56), // Bahawalpur
            listOf(21.4858, 39.1925, 96.01, 65.96), // Jeddah
            listOf(21.4133, 39.8933, 278.39, 7.02), // Mina
        ).forEach { (latitude, longitude, direction, kilometres) ->
            assertEquals(direction, QiblaMath.bearing(latitude, longitude), 0.006)
            assertEquals(kilometres, QiblaMath.distanceKm(latitude, longitude), 0.06)
        }
    }

    // ---- zakat ----

    private val nisab = answer<Nisab>("nisab")
    private val gold = BigDecimal.valueOf(nisab.gold.pricePerGram)
    private val silver = BigDecimal.valueOf(nisab.silver.pricePerGram)
    private fun input(cash: String, goldGrams: String = "0", silverGrams: String = "0", debts: String = "0") =
        ZakatInput(
            goldPrice = gold, silverPrice = silver, cash = BigDecimal(cash),
            goldGrams = BigDecimal(goldGrams), silverGrams = BigDecimal(silverGrams), debts = BigDecimal(debts),
        )

    @Test
    fun `both nisabs are the API's`() {
        assertEquals(BigDecimal("2777228.80"), ZakatMath.nisab(NisabBase.GOLD, gold, silver))
        assertEquals(BigDecimal("228414.55"), ZakatMath.nisab(NisabBase.SILVER, gold, silver))
    }

    @Test
    fun `debts come off before the nisab is compared`() {
        // 500,000 + 20 g gold (653,465.60) - 50,000
        val result = ZakatMath.calculate(input("500000", goldGrams = "20", debts = "50000"), NisabBase.SILVER)
        assertEquals(BigDecimal("1103465.60"), result.netWealth)
        assertEquals(BigDecimal("27586.64"), result.due)
        assertFalse(ZakatMath.calculate(input("300000", debts = "100000"), NisabBase.SILVER).isDue)
    }

    @Test
    fun `the same wealth is above the silver nisab and below the gold one`() {
        assertTrue(ZakatMath.calculate(input("1000000"), NisabBase.SILVER).isDue)
        assertFalse(ZakatMath.calculate(input("1000000"), NisabBase.GOLD).isDue)
    }

    @Test
    fun `exactly the nisab is due, one paisa less is not`() {
        assertEquals(BigDecimal("5710.36"), ZakatMath.calculate(input("228414.55"), NisabBase.SILVER).due)
        assertEquals(BigDecimal("0.00"), ZakatMath.calculate(input("228414.54"), NisabBase.SILVER).due)
        assertTrue(ZakatMath.calculate(input("0", silverGrams = "595"), NisabBase.SILVER).isDue)
        assertTrue(ZakatMath.calculate(input("0", goldGrams = "85"), NisabBase.GOLD).isDue)
    }

    @Test
    fun `more debts than wealth is zero, and without a price nothing is due`() {
        assertEquals(BigDecimal("0.00"), ZakatMath.calculate(input("10", debts = "50"), NisabBase.GOLD).netWealth)
        val noPrice = ZakatInput(BigDecimal.ZERO, BigDecimal.ZERO, cash = BigDecimal("100"))
        assertFalse(ZakatMath.calculate(noPrice, NisabBase.GOLD).isDue)
    }

    // ---- juz ----

    private val surahs = answer<SurahList>("surahs").surahs

    @Test
    fun `juz 30 is the API's mapping`() {
        val api = answer<JuzDetail>("juz_30").versesMapping.map { (surah, range) ->
            JuzPart(surah.toInt(), range.substringBefore('-').toInt(), range.substringAfter('-').toInt())
        }
        assertEquals(api, JuzMap.parts(30, surahs))
    }

    @Test
    fun `the thirty juz are the whole Quran, every ayah once`() {
        val all = (1..30).flatMap { JuzMap.parts(it, surahs) }
            .flatMap { part -> (part.fromAyah..part.toAyah).map { part.surah to it } }
        assertEquals(surahs.flatMap { s -> (1..s.versesCount).map { s.number to it } }, all)
        assertEquals(listOf(JuzPart(1, 1, 7), JuzPart(2, 1, 141)), JuzMap.parts(1, surahs))
        assertEquals(listOf(JuzPart(2, 142, 252)), JuzMap.parts(2, surahs))
    }
}
