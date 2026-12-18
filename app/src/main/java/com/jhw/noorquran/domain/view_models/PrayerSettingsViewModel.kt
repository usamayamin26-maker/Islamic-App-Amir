package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.ViewModel
import com.jhw.noorquran.domain.entities.HighLatitudeRule
import com.jhw.noorquran.domain.entities.HijriDate
import com.jhw.noorquran.domain.entities.PrayerMethods
import com.jhw.noorquran.domain.repository.PlaceRepository
import com.jhw.noorquran.domain.repository.PrayerRepository
import com.jhw.noorquran.utils.HijriDates
import com.jhw.noorquran.utils.PrayerDefaults
import com.jhw.noorquran.utils.PrayerRule
import com.jhw.noorquran.utils.SharedPref
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PrayerSettingsUiState(
    val methods: List<String>,
    val method: String,
    /** The place's country (PK) and the method it starts with; null without a place. */
    val country: String?,
    val usualMethod: String?,
    val isHanafi: Boolean,
    val hijriAdjustment: Int,
    val hijriToday: HijriDate,
    /** Null where no rule is needed: the choice is not shown. */
    val highLatitudeRule: HighLatitudeRule?,
)

/** Everything is stored at once; the alerts are planned again by PrayerAlarmScheduler, which watches SharedPref. */
class PrayerSettingsViewModel(
    private val placeRepository: PlaceRepository,
    private val prayerRepository: PrayerRepository,
    private val sharedPref: SharedPref,
    private val clock: Clock = Clock.systemUTC(),
) : ViewModel() {

    private val _state = MutableStateFlow(read())
    val state: StateFlow<PrayerSettingsUiState> = _state.asStateFlow()

    fun refresh() {
        _state.value = read()
    }

    fun onMethodSelected(method: String) = change {
        sharedPref.prayerMethod = method
        markByHand()
    }

    fun onMadhabSelected(isHanafi: Boolean) = change {
        sharedPref.asrMadhab = PrayerMethods.MADHABS[if (isHanafi) 0 else 1]
        markByHand()
    }

    fun onHijriAdjusted(days: Int) = change { sharedPref.hijriAdjustment = days }

    fun onRuleSelected(rule: HighLatitudeRule) = change { sharedPref.highLatitudeRule = rule.key }

    private fun change(store: () -> Unit) {
        store()
        refresh()
    }

    /** Back at the country's own choice, the next country may bring its own again. */
    private fun markByHand() {
        val usual = usual()
        sharedPref.isPrayerMethodByHand = usual != PrayerRule(sharedPref.prayerMethod, sharedPref.asrMadhab)
    }

    private fun usual(): PrayerRule? = placeRepository.getPlace()?.let { PrayerDefaults.of(it.country) }

    private fun read(): PrayerSettingsUiState {
        val place = placeRepository.getPlace()
        val zone = place?.let { ZoneId.of(it.timezone) } ?: ZoneId.systemDefault()
        val adjustment = sharedPref.hijriAdjustment
        return PrayerSettingsUiState(
            methods = prayerRepository.getMethods().map { it.key },
            method = sharedPref.prayerMethod,
            country = place?.country,
            usualMethod = usual()?.method,
            isHanafi = sharedPref.asrMadhab == PrayerMethods.MADHABS[0],
            hijriAdjustment = adjustment,
            hijriToday = HijriDates.of(LocalDate.now(clock.withZone(zone)), adjustment),
            highLatitudeRule = place?.takeIf { HighLatitudeRule.isNeededAt(it.latitude) }?.let {
                HighLatitudeRule.entries.find { rule -> rule.key == sharedPref.highLatitudeRule } ?: HighLatitudeRule.RECOMMENDED
            },
        )
    }
}
