package com.jhw.noorquran.presentation.service

import com.jhw.noorquran.domain.repository.Sleep
import com.jhw.noorquran.utils.SharedPref
import kotlinx.coroutines.flow.MutableStateFlow

/** What the player service and the screens share beside Media3's own session: both live in one process. */
class PlayerSession(sharedPref: SharedPref) {
    val sleep = MutableStateFlow<Sleep>(Sleep.Off)
    val continuesNextSurah = MutableStateFlow(sharedPref.continuesNextSurah)

    /** An ApiError code; null while all is well. */
    val error = MutableStateFlow<String?>(null)
}
