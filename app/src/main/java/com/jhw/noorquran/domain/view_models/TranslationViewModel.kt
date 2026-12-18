package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.ViewModel
import com.jhw.noorquran.domain.entities.QuranTranslation
import com.jhw.noorquran.utils.SharedPref
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class TranslationUiState(
    val first: QuranTranslation,
    val second: QuranTranslation?,
    val isSecondOpen: Boolean = false,
) {
    /** The second one's list starts with "None" and leaves out the first one. */
    val choices: List<QuranTranslation?>
        get() = if (isSecondOpen) listOf(null) + (QuranTranslation.entries - first) else QuranTranslation.entries
    val selected: QuranTranslation? get() = if (isSecondOpen) second else first
}

/** Each choice is saved at once; the reader reads it on the way back. */
class TranslationViewModel(private val sharedPref: SharedPref) : ViewModel() {

    private val _state = MutableStateFlow(
        TranslationUiState(
            first = find(sharedPref.translation) ?: QuranTranslation.SAHIH_INTERNATIONAL,
            second = find(sharedPref.secondTranslation).takeIf { sharedPref.secondTranslation != sharedPref.translation },
        )
    )
    val state = _state.asStateFlow()

    fun showSecond(isSecond: Boolean) = _state.update { it.copy(isSecondOpen = isSecond) }

    fun choose(translation: QuranTranslation?) {
        _state.update { state ->
            when {
                state.isSecondOpen -> state.copy(second = translation)
                translation == null -> state
                // The second one is now the first: what was first takes its place.
                translation == state.second -> state.copy(first = translation, second = state.first)
                else -> state.copy(first = translation)
            }
        }
        // Only a new first translation is a choice by hand; adding a second one leaves the first following the language.
        if (_state.value.first.key != sharedPref.translation) sharedPref.translation = _state.value.first.key
        sharedPref.secondTranslation = _state.value.second?.key
    }

    private fun find(key: String?) = QuranTranslation.entries.find { it.key == key }
}
