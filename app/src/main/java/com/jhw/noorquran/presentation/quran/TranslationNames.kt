package com.jhw.noorquran.presentation.quran

import androidx.annotation.StringRes
import com.jhw.noorquran.R
import com.jhw.noorquran.domain.entities.AppLanguage
import com.jhw.noorquran.domain.entities.QuranTranslation

/** The translator where a language has several, the language's own name otherwise. */
@get:StringRes
val QuranTranslation.title: Int
    get() = when (this) {
        QuranTranslation.SAHIH_INTERNATIONAL -> R.string.translation_sahih_international
        QuranTranslation.YUSUF_ALI -> R.string.translation_yusuf_ali
        QuranTranslation.PICKTHALL -> R.string.translation_pickthall
        else -> language.nativeName
    }

val QuranTranslation.language: AppLanguage
    get() = requireNotNull(AppLanguage.of(languageTag))
