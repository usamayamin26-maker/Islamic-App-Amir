package com.jhw.noorquran.domain.view_models

import androidx.lifecycle.ViewModel
import com.jhw.noorquran.analytics.AppAnalytics
import com.jhw.noorquran.domain.entities.AppLanguage
import com.jhw.noorquran.utils.SharedPref
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The language with the tick; nothing is stored before Done. */
class LanguageViewModel(private val sharedPref: SharedPref) : ViewModel() {

    private val _selected = MutableStateFlow<AppLanguage?>(null)
    val selected: StateFlow<AppLanguage?> = _selected.asStateFlow()

    /** The language chosen before; on the first run none, so that the person picks one, as in the other JH apps. */
    init {
        if (sharedPref.isLanguageChosen) _selected.value = AppLanguage.of(sharedPref.languageTag)
    }

    fun onLanguageSelected(language: AppLanguage) {
        _selected.value = language
    }

    /**
     * Stores the choice and answers its tag, or null before a choice. The Quran translation follows by itself (SharedPref.translation) until
     * the person picks one by hand; a translation picked by hand stays.
     */
    fun store(): String? {
        val language = _selected.value ?: return null
        if (language.tag != sharedPref.languageTag) AppAnalytics.languageChanged(language)
        sharedPref.languageTag = language.tag
        return language.tag
    }
}
