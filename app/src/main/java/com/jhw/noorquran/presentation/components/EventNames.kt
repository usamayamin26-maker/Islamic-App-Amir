package com.jhw.noorquran.presentation.components

import androidx.annotation.StringRes
import com.jhw.noorquran.R
import com.jhw.noorquran.domain.entities.IslamicDay

@get:StringRes
val IslamicDay.label: Int
    get() = when (this) {
        IslamicDay.NEW_YEAR -> R.string.event_new_year
        IslamicDay.ASHURA -> R.string.event_ashura
        IslamicDay.MAWLID -> R.string.event_mawlid
        IslamicDay.ISRA_MIRAJ -> R.string.event_isra_miraj
        IslamicDay.MID_SHABAN -> R.string.event_mid_shaban
        IslamicDay.RAMADAN_START -> R.string.event_ramadan
        IslamicDay.LAYLAT_AL_QADR -> R.string.event_laylat_al_qadr
        IslamicDay.EID_AL_FITR -> R.string.event_eid_al_fitr
        IslamicDay.HAJJ_START -> R.string.event_hajj
        IslamicDay.ARAFAH -> R.string.event_arafah
        IslamicDay.EID_AL_ADHA -> R.string.event_eid_al_adha
    }
