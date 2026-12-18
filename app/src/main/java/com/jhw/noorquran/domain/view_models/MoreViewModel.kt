package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhw.noorquran.domain.entities.DailyGoal
import com.jhw.noorquran.domain.repository.GoalRepository
import com.jhw.noorquran.domain.repository.PlaceRepository
import com.jhw.noorquran.domain.repository.today
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

/** Only the daily goal's tile has something to say. */
class MoreViewModel(
    private val goalRepository: GoalRepository,
    private val placeRepository: PlaceRepository,
) : ViewModel() {

    private val date = MutableStateFlow(today())

    @OptIn(ExperimentalCoroutinesApi::class)
    val goal: StateFlow<DailyGoal?> = date.flatMapLatest(goalRepository::observeGoal)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** On every return: it may be another day, or another city's day. */
    fun refresh() {
        date.value = today()
    }

    private fun today(): LocalDate = placeRepository.today(Clock.systemUTC())
}
