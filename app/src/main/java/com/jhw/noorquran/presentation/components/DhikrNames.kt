package com.jhw.noorquran.presentation.components

import android.content.Context
import androidx.annotation.StringRes
import com.jhw.noorquran.R
import com.jhw.noorquran.domain.entities.Dhikr
import com.jhw.noorquran.domain.entities.DhikrPreset

@get:StringRes
val DhikrPreset.label: Int
    get() = when (this) {
        DhikrPreset.SUBHAN_ALLAH -> R.string.dhikr_subhan_allah
        DhikrPreset.ALHAMDULILLAH -> R.string.dhikr_alhamdulillah
        DhikrPreset.ALLAHU_AKBAR -> R.string.dhikr_allahu_akbar
        DhikrPreset.ASTAGHFIRULLAH -> R.string.dhikr_astaghfirullah
        DhikrPreset.LA_ILAHA_ILLALLAH -> R.string.dhikr_la_ilaha
        DhikrPreset.DUROOD -> R.string.dhikr_durood
    }

/** The app's own in the app's language, the person's as they wrote it. */
fun Dhikr.name(context: Context): String = preset?.let { context.getString(it.label) } ?: text
