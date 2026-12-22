package com.jhw.noorquran.presentation.zakat

import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.text.method.DigitsKeyListener
import android.view.LayoutInflater
import android.view.View
import com.jhw.noorquran.R
import com.jhw.noorquran.data.remote.ApiError
import com.jhw.noorquran.databinding.ActivityZakatBinding
import com.jhw.noorquran.databinding.ViewZakatFieldBinding
import com.jhw.noorquran.domain.entities.ZakatField
import com.jhw.noorquran.domain.view_models.ZakatUiState
import com.jhw.noorquran.domain.view_models.ZakatViewModel
import com.jhw.noorquran.presentation.ads.AdPlace
import com.jhw.noorquran.presentation.ads.ScreenAds
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.AppDialog
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.utils.LocalNumbers
import com.jhw.noorquran.utils.NisabBase
import com.jhw.noorquran.utils.ZakatMath
import com.jhw.noorquran.utils.appLocale
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.formatNumber
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.visibleIf
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormatSymbols
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

/**
 * Zakat on what is typed here, worked out while typing. Only the gold and silver prices come from the internet;
 * the amounts stay on the phone, in a file no backup takes.
 */
class ZakatActivity : BaseActivity<ActivityZakatBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityZakatBinding = ActivityZakatBinding::inflate
    override val applyDefaultInsets: Boolean = false

    private val viewModel: ZakatViewModel by viewModel()
    private val screenAds: ScreenAds by inject()
    private val fields by lazy {
        with(binding) {
            mapOf(
                ZakatField.CASH to cash, ZakatField.GOLD to gold, ZakatField.SILVER to silver,
                ZakatField.OTHER to other, ZakatField.DEBTS to debts,
                ZakatField.GOLD_PRICE to goldPrice, ZakatField.SILVER_PRICE to silverPrice,
            )
        }
    }

    override fun setupViews(): Unit = with(binding) {
        setNavigationBarGround(getColor(R.color.screen_background))
        header.setUp(R.string.tool_zakat, screenAds.back(this@ZakatActivity, AdPlace.ZAKAT))
        screenAds.slots(this@ZakatActivity, this@ZakatActivity, AdPlace.ZAKAT, adSlotTop, adSlotMid, adSlotBottom)
        scroll.applyNavigationBarBottomPadding()
        nisabChoice.setUp(R.string.zakat_by_silver, R.string.zakat_by_gold) {
            viewModel.choose(if (it == 0) NisabBase.SILVER else NisabBase.GOLD)
        }
        unitChoice.setUp(R.string.zakat_grams, R.string.zakat_tola) { viewModel.setInTola(it == 1) }
        other.fieldHint.visibleIf(true)
        other.fieldHint.setText(R.string.zakat_other_hint)
        debts.fieldHint.visibleIf(true)
        debts.fieldHint.setText(R.string.zakat_debts_hint)
        fields.forEach { (field, view) -> setUpField(field, view) }
        debts.fieldInput.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE or android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
        silverPrice.fieldInput.imeOptions = debts.fieldInput.imeOptions
        goldPrice.fieldLink.onClick { forcing { viewModel.useLivePrice(ZakatField.GOLD_PRICE) } }
        silverPrice.fieldLink.onClick { forcing { viewModel.useLivePrice(ZakatField.SILVER_PRICE) } }
        currencyRow.onClick {
            currencySheet(this@ZakatActivity, viewModel.state.value.currency) { forcing { viewModel.choose(it) } }.show()
        }
        pricesRetry.onClick { viewModel.loadPrices(refresh = true) }
        clearAll.onClick {
            AppDialog.show(
                this@ZakatActivity,
                popup = "zakat_clear",
                getString(R.string.zakat_clear_title),
                getString(R.string.zakat_clear_message),
                getString(R.string.zakat_clear),
                getString(R.string.action_cancel),
                onPrimary = { forcing(viewModel::clearAll) },
            )
        }
    }

    /**
     * Digits of every script the app's languages use, and the separators, are taken; the text is grouped as the
     * language writes numbers while typing, the cursor staying after the same digit.
     */
    private fun setUpField(field: ZakatField, view: ViewZakatFieldBinding) = with(view.fieldInput) {
        // Zero in the digits the results use: Bengali ০ in Bengali, 0 where the language writes Western digits.
        hint = formatNumber(0)
        val symbols = DecimalFormatSymbols.getInstance(appLocale)
        val accepted = "0123456789٠١٢٣٤٥٦٧٨٩۰۱۲۳۴۵۶۷۸۹০১২৩৪৫৬৭৮৯.,٫٬'   " +
            symbols.groupingSeparator + symbols.decimalSeparator
        keyListener = DigitsKeyListener.getInstance(accepted)
        // The number keyboard, though the listener takes more than ASCII digits.
        setRawInputType(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL)
        addTextChangedListener(object : TextWatcher {
            private var isGrouping = false

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit

            override fun afterTextChanged(editable: Editable) {
                if (isGrouping) return
                val typed = editable.toString()
                val digits = LocalNumbers.digitsBefore(typed, selectionEnd)
                val grouped = LocalNumbers.group(typed, appLocale, maxFractionDigits = maxFractionOf(field))
                if (grouped != typed) {
                    isGrouping = true
                    editable.replace(0, editable.length, grouped)
                    isGrouping = false
                    // A point just typed with no digit after it: the cursor stays after it.
                    val cursor = if (grouped.endsWith(symbols.decimalSeparator) && selectionEnd >= grouped.length - 1) {
                        grouped.length
                    } else LocalNumbers.indexAfterDigits(grouped, digits)
                    setSelection(cursor.coerceIn(0, grouped.length))
                }
                if (!isSettingText) viewModel.onTyped(field, LocalNumbers.parse(grouped, appLocale))
            }
        })
        // Left empty, a price shows the market's again.
        setOnFocusChangeListener { _, hasFocus -> if (!hasFocus) showAmount(view, field, viewModel.state.value, force = true) }
    }

    /** The screen itself is writing a field: that is not typing. */
    private var isSettingText = false

    /** Clear all, a new currency, back to the live price: every field shows the state, typed in or not. */
    private var isForcing = false

    private fun forcing(action: () -> Unit) {
        isForcing = true
        action()
        show(viewModel.state.value)
        isForcing = false
    }

    private fun maxFractionOf(field: ZakatField) = when (field) {
        ZakatField.GOLD, ZakatField.SILVER -> WEIGHT_FRACTION
        else -> MONEY_FRACTION
    }

    override fun observeState() = viewModel.state.collectState(::show)

    private fun show(state: ZakatUiState) = with(binding) {
        nisabChoice.selected = if (state.base == NisabBase.SILVER) 0 else 1
        unitChoice.selected = if (state.isInTola) 1 else 0
        currencyValue.text = currencyName(state.currency)
        val unit = getString(if (state.isInTola) R.string.zakat_unit_tola else R.string.zakat_unit_grams)
        cash.fieldLabel.text = getString(R.string.zakat_cash, state.currency)
        gold.fieldLabel.text = getString(R.string.zakat_gold, unit)
        silver.fieldLabel.text = getString(R.string.zakat_silver, unit)
        other.fieldLabel.text = getString(R.string.zakat_other, state.currency)
        debts.fieldLabel.text = getString(R.string.zakat_debts, state.currency)
        goldPrice.fieldLabel.text = getString(R.string.zakat_gold_price, state.currency)
        silverPrice.fieldLabel.text = getString(R.string.zakat_silver_price, state.currency)
        fields.forEach { (field, view) -> showAmount(view, field, state, isForcing) }
        goldPrice.fieldLink.visibleIf(state.isEdited(ZakatField.GOLD_PRICE) && state.live != null)
        silverPrice.fieldLink.visibleIf(state.isEdited(ZakatField.SILVER_PRICE) && state.live != null)
        showPrices(state)
        showResult(state)
    }

    /**
     * What is in a field changes from here only when it is not the one being typed in, or when [force]d. A price not
     * typed shows the market's.
     */
    private fun showAmount(view: ViewZakatFieldBinding, field: ZakatField, state: ZakatUiState, force: Boolean = false) {
        val input = view.fieldInput
        if (input.hasFocus() && !force) return
        val value: BigDecimal? = when {
            state.isEdited(field) -> state.amount(field)
            field == ZakatField.GOLD_PRICE -> state.goldPrice
            field == ZakatField.SILVER_PRICE -> state.silverPrice
            else -> null
        }
        val shown = LocalNumbers.parse(input.text.toString(), appLocale)
        if (if (value == null) shown == null else shown != null && shown.compareTo(value) == 0) return
        val fraction = maxFractionOf(field)
        val text = value?.let { LocalNumbers.format(it.setScale(fraction, RoundingMode.HALF_UP), appLocale, fraction) }.orEmpty()
        isSettingText = true
        input.setText(text)
        isSettingText = false
        if (input.hasFocus()) input.setSelection(input.length())
    }

    private fun showPrices(state: ZakatUiState) = with(binding) {
        val date = state.pricesDate?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(appLocale))
        pricesInfo.text = when {
            state.live == null && state.isLoadingPrices -> getString(R.string.zakat_prices_loading)
            state.live == null -> getString(R.string.zakat_prices_none)
            date != null -> getString(R.string.zakat_prices_info, date)
            else -> getString(R.string.zakat_prices_info_undated)
        }
        val warning = when {
            state.live == null && state.pricesError == ApiError.NOT_FOUND -> getString(R.string.zakat_prices_no_currency)
            state.live?.prices?.isFallback == true -> getString(R.string.zakat_prices_fallback)
            state.isPriceOld -> getString(R.string.zakat_prices_old)
            else -> null
        }
        pricesWarning.visibleIf(warning != null)
        pricesWarning.text = warning
        pricesRetryRow.visibleIf(state.isLoadingPrices || (state.live == null && state.pricesError != null))
        pricesProgress.visibility = if (state.isLoadingPrices) View.VISIBLE else View.GONE
        pricesRetry.visibleIf(!state.isLoadingPrices)
    }

    private fun showResult(state: ZakatUiState) = with(binding) {
        val result = state.result
        if (!state.hasPrice) {
            resultLabel.setText(R.string.zakat_result_no_price)
            resultAmount.text = getString(R.string.zakat_dash)
            resultDetails.text = getString(R.string.zakat_net, money(result.netWealth, state.currency))
            resultRate.visibleIf(false)
            return@with
        }
        resultLabel.setText(if (result.isDue) R.string.zakat_due else R.string.zakat_not_due)
        resultAmount.text = money(result.due, state.currency)
        resultDetails.text = getString(
            R.string.zakat_result_details,
            money(result.netWealth, state.currency),
            money(result.nisab, state.currency),
            getString(if (state.base == NisabBase.GOLD) R.string.zakat_by_gold else R.string.zakat_by_silver),
        )
        resultRate.visibleIf(true)
        resultRate.text = getString(
            if (result.isDue) R.string.zakat_rate else R.string.zakat_below_nisab,
            formatNumber(ZakatMath.RATE_PERCENT, maxFractionDigits = 1, minFractionDigits = 1),
        )
    }

    /** "PKR 12,345.50" in the app's digits, two decimals only where there are cents. */
    private fun money(amount: BigDecimal, currency: String): String {
        val hasCents = amount.stripTrailingZeros().scale() > 0
        val number = formatNumber(amount, maxFractionDigits = 2, minFractionDigits = if (hasCents) 2 else 0, isGrouped = true)
        return getString(R.string.zakat_money, currency, number)
    }

    private companion object {
        const val MONEY_FRACTION = 2
        const val WEIGHT_FRACTION = 3
    }
}
