package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhw.noorquran.domain.entities.Dhikr
import com.jhw.noorquran.domain.entities.TasbeehCount
import com.jhw.noorquran.domain.repository.PlaceRepository
import com.jhw.noorquran.domain.repository.TasbeehRepository
import com.jhw.noorquran.domain.repository.today
import com.jhw.noorquran.utils.SharedPref
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TasbeehUiState(
    val dhikrs: List<Dhikr> = emptyList(),
    val selected: Dhikr? = null,
    /** Null until Room has answered. */
    val count: TasbeehCount? = null,
    /** Seven days, today last. */
    val week: List<Int> = emptyList(),
    val isVibrating: Boolean = true,
    val isOnVolumeKeys: Boolean = false,
)

/**
 * Every tap changes the state at once and is written behind it, so fast tapping waits for nothing. The day is
 * looked at again with each tap: one after midnight belongs to the new day, which starts at zero.
 */
class TasbeehViewModel(
    private val tasbeehRepository: TasbeehRepository,
    private val placeRepository: PlaceRepository,
    private val sharedPref: SharedPref,
    private val clock: Clock = Clock.systemUTC(),
) : ViewModel() {

    private val _state = MutableStateFlow(
        TasbeehUiState(isVibrating = sharedPref.isTasbeehVibrating, isOnVolumeKeys = sharedPref.isTasbeehOnVolumeKeys)
    )
    val state: StateFlow<TasbeehUiState> = _state.asStateFlow()

    private var day: LocalDate = today()
    private var loading: Job? = null

    /** Taps that came before Room had answered. */
    private var early = 0

    init {
        viewModelScope.launch {
            tasbeehRepository.observeDhikrs().collect { dhikrs ->
                val key = _state.value.selected?.key ?: sharedPref.dhikr
                val selected = dhikrs.find { it.key == key } ?: dhikrs.first()
                val isOther = selected.key != _state.value.selected?.key
                _state.update { it.copy(dhikrs = dhikrs, selected = selected, count = it.count?.takeUnless { isOther }) }
                if (isOther) load() else applyTarget()
            }
        }
    }

    /** True when this tap has reached the target. */
    fun onCounted(): Boolean {
        onTimePassed()
        val old = _state.value.count ?: run {
            early++
            return false
        }
        val new = old.plusOne()
        change(new)
        return new.isRoundFull
    }

    /** A new day has begun: the screen may have been open over midnight. */
    fun onTimePassed() {
        val today = today()
        if (today == day) return
        day = today
        load()
    }

    fun onDhikrSelected(dhikr: Dhikr) {
        if (dhikr.key == _state.value.selected?.key) return
        sharedPref.dhikr = dhikr.key
        early = 0
        _state.update { it.copy(selected = dhikr) }
        load()
    }

    fun onReset() {
        val count = _state.value.count ?: return
        change(TasbeehCount(count.day, count.dhikr, count.target))
    }

    /** A null [key] adds a new one, which is then the one that is counted. */
    fun onDhikrSaved(key: String?, text: String, target: Int) {
        val old = _state.value.dhikrs.find { it.key == key }
        val dhikr = Dhikr(
            key = key ?: "$OWN${clock.millis()}",
            text = if (old?.isOwn == false) old.text else text.trim(),
            target = target.coerceIn(Dhikr.TARGETS),
            isOwn = old?.isOwn ?: true,
        )
        viewModelScope.launch {
            tasbeehRepository.saveDhikr(dhikr)
            if (key == null) onDhikrSelected(dhikr)
        }
    }

    fun onDhikrDeleted(key: String) {
        viewModelScope.launch { tasbeehRepository.deleteDhikr(key) }
    }

    fun onVibrationChanged(isOn: Boolean) {
        sharedPref.isTasbeehVibrating = isOn
        _state.update { it.copy(isVibrating = isOn) }
    }

    fun onVolumeKeysChanged(isOn: Boolean) {
        sharedPref.isTasbeehOnVolumeKeys = isOn
        _state.update { it.copy(isOnVolumeKeys = isOn) }
    }

    private fun load() {
        loading?.cancel()
        val dhikr = _state.value.selected ?: return
        val day = day
        _state.update { it.copy(count = null) }
        loading = viewModelScope.launch {
            val saved = tasbeehRepository.getDay(day).find { it.dhikr == dhikr.key }
            val week = tasbeehRepository.getWeek(dhikr.key, day)
            // It may have got a new one meanwhile.
            val target = _state.value.selected?.target ?: dhikr.target
            var count = (saved ?: TasbeehCount(day, dhikr.key, target)).withTarget(target)
            val isNew = early > 0
            repeat(early) { count = count.plusOne() }
            early = 0
            _state.update { it.copy(week = week) }
            if (isNew) change(count) else show(count)
        }
    }

    private fun applyTarget() {
        val state = _state.value
        val count = state.count ?: return
        val new = count.withTarget(state.selected?.target ?: return)
        if (new != count) change(new)
    }

    private fun change(count: TasbeehCount) {
        show(count)
        tasbeehRepository.save(count)
    }

    private fun show(count: TasbeehCount) =
        _state.update { it.copy(count = count, week = it.week.dropLast(1) + count.count) }

    private fun today(): LocalDate = placeRepository.today(clock)

    private companion object {
        const val OWN = "own-"
    }
}
