package com.jhw.noorquran.domain.entities

import androidx.annotation.StringRes
import com.jhw.noorquran.R

/** The app's own languages. [firstTranslation] is the Quran translation each one starts with. */
enum class AppLanguage(
    val tag: String, // BCP 47
    @param:StringRes val nativeName: Int,
    @param:StringRes val englishName: Int,
    val firstTranslation: QuranTranslation,
) {
    ENGLISH("en", R.string.language_en, R.string.language_en_english, QuranTranslation.SAHIH_INTERNATIONAL),
    URDU("ur", R.string.language_ur, R.string.language_ur_english, QuranTranslation.URDU),
    ARABIC("ar", R.string.language_ar, R.string.language_ar_english, QuranTranslation.SAHIH_INTERNATIONAL),
    INDONESIAN("id", R.string.language_id, R.string.language_id_english, QuranTranslation.INDONESIAN),
    TURKISH("tr", R.string.language_tr, R.string.language_tr_english, QuranTranslation.TURKISH),
    BENGALI("bn", R.string.language_bn, R.string.language_bn_english, QuranTranslation.BENGALI),
    FRENCH("fr", R.string.language_fr, R.string.language_fr_english, QuranTranslation.FRENCH),
    GERMAN("de", R.string.language_de, R.string.language_de_english, QuranTranslation.GERMAN),
    SPANISH("es", R.string.language_es, R.string.language_es_english, QuranTranslation.SPANISH),
    MALAY("ms", R.string.language_ms, R.string.language_ms_english, QuranTranslation.MALAY),
    BOSNIAN("bs", R.string.language_bs, R.string.language_bs_english, QuranTranslation.BOSNIAN);

    companion object {
        fun of(tag: String): AppLanguage? = entries.find { it.tag == tag.substringBefore('-') }
    }
}
