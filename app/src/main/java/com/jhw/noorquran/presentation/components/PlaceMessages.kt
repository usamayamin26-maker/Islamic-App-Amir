package com.jhw.noorquran.presentation.components

import androidx.annotation.StringRes
import com.jhw.noorquran.R
import com.jhw.noorquran.domain.entities.PlaceError

/** What a failed "use my location" says. */
@StringRes
fun placeErrorText(code: String): Int =
    if (code == PlaceError.LOCATION_OFF) R.string.location_off else R.string.location_not_found
