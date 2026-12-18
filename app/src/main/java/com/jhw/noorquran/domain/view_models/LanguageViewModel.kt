package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.ViewModel
import com.jhw.noorquran.domain.entities.AppLanguage
import com.jhw.noorquran.utils.SharedPref
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The language with the tick; nothing is stored before Done. */
class LanguageViewModel(private val sharedPref: SharedPref) : ViewModel() {

    private val _selected = MutableStateFlow<AppLanguage?>(null)
    val selected: StateFlow<AppLanguage?> = _selected.asStateFlow()

    /** The first run suggests the phone's own language when the app has it. */
    fun start(phoneLanguages: List<String>) {
        if (_selected.value != null) return
        val stored = if (sharedPref.isLanguageChosen) AppLanguage.of(sharedPref.languageTag) else null
        _selected.value = stored ?: phoneLanguages.firstNotNullOfOrNull(AppLanguage::of) ?: AppLanguage.ENGLISH
    }

    fun onLanguageSelected(language: AppLanguage) {
        _selected.value = language
    }

    /**
     * Stores the choice and answers its tag. On the first run it also sets the first Quran translation;
     * from Settings the translation is the person's own choice and stays.
     */
    fun store(isFirstRun: Boolean): String {
        val language = _selected.value ?: AppLanguage.ENGLISH
        sharedPref.languageTag = language.tag
        if (isFirstRun) sharedPref.translation = language.firstTranslation.key
        return language.tag
    }
}
