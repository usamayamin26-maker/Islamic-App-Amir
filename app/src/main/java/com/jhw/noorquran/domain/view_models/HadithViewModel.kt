package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhw.noorquran.domain.entities.HadithCollection
import com.jhw.noorquran.domain.repository.HadithRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HadithUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val collections: List<HadithCollection> = emptyList(),
)

/** The ten collections. */
class HadithViewModel(private val hadithRepository: HadithRepository) : ViewModel() {

    private val _state = MutableStateFlow(HadithUiState())
    val state = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            val answer = hadithRepository.getCollections()
            _state.update { it.copy(isLoading = false, error = answer.message, collections = answer.data.orEmpty()) }
        }
    }
}
