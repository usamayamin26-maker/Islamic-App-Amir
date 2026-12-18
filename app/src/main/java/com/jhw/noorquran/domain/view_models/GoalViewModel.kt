package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhw.noorquran.domain.entities.GoalStats
import com.jhw.noorquran.domain.repository.GoalRepository
import com.jhw.noorquran.domain.repository.PlaceRepository
import com.jhw.noorquran.domain.repository.today
import com.jhw.noorquran.utils.GoalMath
import java.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GoalViewModel(
    private val goalRepository: GoalRepository,
    private val placeRepository: PlaceRepository,
    private val clock: Clock = Clock.systemUTC(),
) : ViewModel() {

    private val date = MutableStateFlow(placeRepository.today(clock))

    /** Null until Room has answered. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<GoalStats?> = date.flatMapLatest(goalRepository::observeStats)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** On every return and at midnight. */
    fun refresh() {
        date.value = placeRepository.today(clock)
    }

    /** From today on. */
    fun onTargetChanged(target: Int) {
        refresh()
        viewModelScope.launch { goalRepository.setTarget(date.value, target.coerceIn(GoalMath.TARGETS)) }
    }
}
