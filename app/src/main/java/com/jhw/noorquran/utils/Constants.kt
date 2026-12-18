package com.jhw.noorquran.utils

object Constants {
    const val DB_NAME = "noor_quran.db"
    const val PREF_NAME = "NoorQuran"

    /** What is typed into the zakat calculator, on its own: backup_rules and data_extraction_rules leave it out. */
    const val ZAKAT_PREF_NAME = "ZakatInputs"

    /** What was streamed lately stays this long at most; downloads are not part of it. */
    const val STREAM_CACHE_BYTES = 200L * 1024 * 1024

    /** The bundled city list (data/local/CityCatalog). */
    const val CITIES_ASSET = "cities.json"

    /** The company's address for feedback. */
    const val FEEDBACK_EMAIL = "info@jointhashworks.com"

    /** Not given yet (docs/release-checklist.md): an empty address hides its row in Settings. */
    const val PRIVACY_POLICY_URL = ""
    const val TERMS_URL = ""

    const val PLAY_STORE_APP = "market://details?id="
    const val PLAY_STORE_WEB = "https://play.google.com/store/apps/details?id="
}
