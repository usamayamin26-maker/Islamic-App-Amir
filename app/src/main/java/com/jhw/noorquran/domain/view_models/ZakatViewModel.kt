package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhw.noorquran.domain.entities.Nisab
import com.jhw.noorquran.domain.entities.ZAKAT_CURRENCIES
import com.jhw.noorquran.domain.entities.ZakatField
import com.jhw.noorquran.domain.repository.ZakatRepository
import com.jhw.noorquran.utils.NisabBase
import com.jhw.noorquran.utils.SharedPref
import com.jhw.noorquran.utils.ZakatInput
import com.jhw.noorquran.utils.ZakatMath
import com.jhw.noorquran.utils.ZakatResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.Currency
import java.util.Locale

data class ZakatUiState(
    val currency: String = "USD",
    val base: NisabBase = NisabBase.SILVER,
    val isInTola: Boolean = false,
    /** What was typed, as plain numbers ("1234.5"). A price here is one typed over the live one. */
    val amounts: Map<ZakatField, String> = emptyMap(),
    val live: Nisab? = null,
    val isLoadingPrices: Boolean = false,
    /** An ApiError code: no live price. NOT_FOUND: none in this currency. */
    val pricesError: String? = null,
    /** The day the live prices are of, in the phone's zone. */
    val pricesDate: LocalDate? = null,
    val isPriceOld: Boolean = false,
) {
    fun amount(field: ZakatField): BigDecimal = amounts[field]?.toBigDecimalOrNull() ?: BigDecimal.ZERO

    fun isEdited(field: ZakatField): Boolean = field in amounts

    val goldPrice: BigDecimal?
        get() = amounts[ZakatField.GOLD_PRICE]?.toBigDecimalOrNull() ?: live?.gold?.pricePerGram?.toBigDecimal()
    val silverPrice: BigDecimal?
        get() = amounts[ZakatField.SILVER_PRICE]?.toBigDecimalOrNull() ?: live?.silver?.pricePerGram?.toBigDecimal()

    val hasPrice: Boolean get() = (if (base == NisabBase.GOLD) goldPrice else silverPrice)?.signum() == 1

    val result: ZakatResult
        get() = ZakatMath.calculate(
            ZakatInput(
                goldPrice = goldPrice ?: BigDecimal.ZERO,
                silverPrice = silverPrice ?: BigDecimal.ZERO,
                cash = amount(ZakatField.CASH),
                goldGrams = ZakatMath.grams(amount(ZakatField.GOLD), isInTola),
                silverGrams = ZakatMath.grams(amount(ZakatField.SILVER), isInTola),
                otherAssets = amount(ZakatField.OTHER),
                debts = amount(ZakatField.DEBTS),
            ),
            base,
        )
}

/**
 * The calculator. Only the gold and silver prices are fetched; everything typed stays in the zakat preferences
 * file, which no backup takes, and is never sent or logged.
 */
class ZakatViewModel(
    private val zakatRepository: ZakatRepository,
    private val sharedPref: SharedPref,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    private val _state = MutableStateFlow(
        ZakatUiState(
            currency = sharedPref.zakatCurrency ?: currencyOf(sharedPref.countryCode),
            base = sharedPref.zakatNisab?.let { name -> NisabBase.entries.find { it.name == name } } ?: NisabBase.SILVER,
            isInTola = sharedPref.isZakatInTola,
            amounts = sharedPref.zakatAmounts.mapNotNull { (key, value) ->
                ZakatField.entries.find { it.name == key }?.let { it to value }
            }.toMap(),
        )
    )
    val state = _state.asStateFlow()

    private var pricesJob: Job? = null

    init {
        loadPrices()
    }

    fun loadPrices(refresh: Boolean = false) {
        pricesJob?.cancel()
        val currency = _state.value.currency
        pricesJob = viewModelScope.launch {
            _state.update { it.copy(isLoadingPrices = true, pricesError = null) }
            val today = LocalDate.now(clock)
            val answer = zakatRepository.getNisab(currency, today, refresh)
            val nisab = answer.data
            val date = nisab?.prices?.asOf?.let { runCatching { OffsetDateTime.parse(it) }.getOrNull() }
                ?.atZoneSameInstant(clock.zone)?.toLocalDate()
            _state.update {
                it.copy(
                    isLoadingPrices = false,
                    live = nisab,
                    pricesError = answer.message,
                    pricesDate = date,
                    isPriceOld = nisab != null && (nisab.prices.isFallback || date == null || date.plusDays(OLD_AFTER_DAYS) < today),
                )
            }
        }
    }

    /** [value] is the field's number, null when it is empty. */
    fun onTyped(field: ZakatField, value: BigDecimal?) {
        val text = value?.stripTrailingZeros()?.toPlainString()
        if (_state.value.amounts[field] == text) return
        _state.update { it.copy(amounts = if (text == null) it.amounts - field else it.amounts + (field to text)) }
        save()
    }

    /** A price goes back to the market's. */
    fun useLivePrice(field: ZakatField) {
        _state.update { it.copy(amounts = it.amounts - field) }
        save()
    }

    fun choose(base: NisabBase) {
        sharedPref.zakatNisab = base.name
        _state.update { it.copy(base = base) }
    }

    fun setInTola(isInTola: Boolean) {
        sharedPref.isZakatInTola = isInTola
        _state.update { it.copy(isInTola = isInTola) }
    }

    /** New prices in the new currency. The amounts typed stay as they are; prices typed belonged to the old one. */
    fun choose(currency: String) {
        if (currency == _state.value.currency) return
        sharedPref.zakatCurrency = currency
        _state.update {
            it.copy(currency = currency, live = null, amounts = it.amounts - ZakatField.GOLD_PRICE - ZakatField.SILVER_PRICE)
        }
        save()
        loadPrices()
    }

    fun clearAll() {
        sharedPref.clearZakat()
        _state.update { ZakatUiState(currency = it.currency, live = it.live, pricesDate = it.pricesDate, isPriceOld = it.isPriceOld) }
        sharedPref.zakatCurrency = _state.value.currency
    }

    private fun save() {
        sharedPref.zakatAmounts = _state.value.amounts.mapKeys { it.key.name }
    }

    companion object {
        /** Prices older than this many days are said to be old. */
        const val OLD_AFTER_DAYS = 2L

        /** The place's country decides; without a place, the phone's region; USD when the API has no price in it. */
        fun currencyOf(country: String?): String {
            val region = country?.takeIf { it.isNotBlank() } ?: Locale.getDefault().country
            val code = runCatching { Currency.getInstance(Locale.Builder().setRegion(region).build()).currencyCode }.getOrNull()
            return code?.takeIf { it in ZAKAT_CURRENCIES } ?: "USD"
        }
    }
}
