package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jhw.noorquran.domain.entities.Dua
import com.jhw.noorquran.domain.entities.DuaCategory
import com.jhw.noorquran.domain.repository.DuaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DuaListUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val topic: DuaCategory? = null,
    val duas: List<Dua> = emptyList(),
)

/** The duas of one topic. */
class DuaListViewModel(savedState: SavedStateHandle, private val duaRepository: DuaRepository) : ViewModel() {

    val topicId: String = savedState[KEY_TOPIC] ?: ""

    private val _state = MutableStateFlow(DuaListUiState())
    val state = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            val topics = duaRepository.getCategories()
            val duas = duaRepository.getDuas(topicId)
            _state.update {
                it.copy(
                    isLoading = false,
                    error = topics.message ?: duas.message,
                    topic = topics.data?.find { topic -> topic.id == topicId },
                    duas = duas.data.orEmpty(),
                )
            }
        }
    }

    companion object {
        const val KEY_TOPIC = "topic"
    }
}
