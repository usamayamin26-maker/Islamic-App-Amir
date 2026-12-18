package com.jhw.noorquran.domain.entities

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Nisab(
    val currency: String,
    val gold: NisabMetal,
    val silver: NisabMetal,
    @SerialName("prices_used") val prices: NisabPrices,
)

@Serializable
data class NisabMetal(
    @SerialName("threshold_grams") val thresholdGrams: Double,
    @SerialName("price_per_gram") val pricePerGram: Double,
    @SerialName("monetary_value") val value: Double,
)

@Serializable
data class NisabPrices(
    @SerialName("as_of") val asOf: String? = null,
    @SerialName("is_fallback") val isFallback: Boolean = false,
)

/** The fields of the calculator. What is typed into them never leaves the phone. */
enum class ZakatField { CASH, GOLD, SILVER, OTHER, DEBTS, GOLD_PRICE, SILVER_PRICE }

/**
 * The currencies offered. Each answered /api/zakat/nisab with prices in itself on 18 Dec 2026; for one it does
 * not know, the API sends USD prices instead, which the app refuses (ZakatRepositoryImp).
 */
val ZAKAT_CURRENCIES = listOf(
    "PKR", "INR", "BDT", "IDR", "MYR", "TRY", "SAR", "AED", "QAR", "KWD", "BHD", "OMR", "JOD", "EGP", "MAD",
    "DZD", "TND", "LYD", "SDG", "SOS", "SYP", "YER", "LBP", "IQD", "IRR", "AFN", "LKR", "NPR", "MVR", "BND",
    "SGD", "TJS", "KGS", "KZT", "UZS", "TMT", "AZN", "NGN", "GHS", "XOF", "XAF", "KES", "TZS", "UGX", "ETB",
    "GMD", "SLE", "DJF", "MRU", "ZAR", "MUR", "SCR", "USD", "EUR", "GBP", "CAD", "AUD", "NZD", "CHF", "SEK",
    "NOK", "DKK", "PLN", "CZK", "HUF", "RON", "BGN", "BAM", "RSD", "MKD", "ALL", "ISK", "RUB", "BYN", "UAH",
    "GEL", "AMD", "JPY", "CNY", "HKD", "TWD", "KRW", "THB", "PHP", "VND", "KHR", "MMK", "BRL", "MXN", "ARS", "ILS",
)
