package com.jhw.noorquran.utils

import java.math.BigDecimal
import java.math.RoundingMode

enum class NisabBase { GOLD, SILVER }

/** What the person typed. Money in their currency, metal in grams, prices per gram. */
data class ZakatInput(
    val goldPrice: BigDecimal,
    val silverPrice: BigDecimal,
    val cash: BigDecimal = BigDecimal.ZERO,
    val goldGrams: BigDecimal = BigDecimal.ZERO,
    val silverGrams: BigDecimal = BigDecimal.ZERO,
    /** Trade goods, shares, money owed to the person. */
    val otherAssets: BigDecimal = BigDecimal.ZERO,
    val debts: BigDecimal = BigDecimal.ZERO,
)

data class ZakatResult(
    val netWealth: BigDecimal,
    val nisab: BigDecimal,
    /** 0 below the nisab. */
    val due: BigDecimal,
) {
    val isDue: Boolean get() = due.signum() > 0
}

/** The whole sum, on the phone: nothing typed here is sent or logged. */
object ZakatMath {
    val GOLD_NISAB_GRAMS: BigDecimal = BigDecimal(85)
    val SILVER_NISAB_GRAMS: BigDecimal = BigDecimal(595)
    private val RATE = BigDecimal("0.025")

    /** [RATE] as people say it: 2.5%. */
    val RATE_PERCENT: BigDecimal = RATE.movePointRight(2)

    /** One tola, the weight gold is sold by in Pakistan and India. */
    val TOLA_GRAMS: BigDecimal = BigDecimal("11.6638")

    fun grams(weight: BigDecimal, isTola: Boolean): BigDecimal = if (isTola) weight * TOLA_GRAMS else weight

    fun nisab(base: NisabBase, goldPrice: BigDecimal, silverPrice: BigDecimal): BigDecimal = when (base) {
        NisabBase.GOLD -> GOLD_NISAB_GRAMS * goldPrice
        NisabBase.SILVER -> SILVER_NISAB_GRAMS * silverPrice
    }.money()

    fun calculate(input: ZakatInput, base: NisabBase): ZakatResult {
        val assets = input.cash + input.goldGrams * input.goldPrice +
            input.silverGrams * input.silverPrice + input.otherAssets
        val net = (assets - input.debts).max(BigDecimal.ZERO).money()
        val nisab = nisab(base, input.goldPrice, input.silverPrice)
        // Without a price there is no nisab to reach: nothing is called due on a missing number.
        val due = if (nisab.signum() > 0 && net >= nisab) net * RATE else BigDecimal.ZERO
        return ZakatResult(net, nisab, due.money())
    }

    private fun BigDecimal.money(): BigDecimal = setScale(2, RoundingMode.HALF_UP)
}
