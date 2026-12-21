package com.jhw.noorquran.presentation.settings

import android.text.method.LinkMovementMethod
import android.text.util.Linkify
import android.view.LayoutInflater
import androidx.annotation.RawRes
import androidx.annotation.StringRes
import com.jhw.noorquran.R
import com.jhw.noorquran.databinding.ActivityCreditsBinding
import com.jhw.noorquran.databinding.ItemCreditBinding
import com.jhw.noorquran.domain.entities.QuranTranslation
import com.jhw.noorquran.domain.entities.TafsirEditions
import com.jhw.noorquran.presentation.base.BaseActivity
import com.jhw.noorquran.presentation.components.setUp
import com.jhw.noorquran.presentation.quran.language
import com.jhw.noorquran.presentation.quran.title
import com.jhw.noorquran.utils.applyNavigationBarBottomPadding
import com.jhw.noorquran.utils.onClick
import com.jhw.noorquran.utils.visibleIf

/**
 * Where every text, recording, font and library comes from, and under which terms. All of it is in the app,
 * so it shows without the internet. Only what is known is said; where the API names no source, so does this.
 */
class CreditsActivity : BaseActivity<ActivityCreditsBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityCreditsBinding = ActivityCreditsBinding::inflate
    override val applyDefaultInsets: Boolean = false

    override fun setupViews(): Unit = with(binding) {
        setNavigationBarGround(getColor(R.color.screen_background))
        header.setUp(R.string.settings_credits, ::finish)
        scroll.applyNavigationBarBottomPadding()

        credit(R.string.credits_quran, R.string.credits_quran_body, QURAN)
        credit(
            R.string.credits_translations, R.string.credits_translations_body,
            QuranTranslation.entries.joinToString("\n") { translation ->
                val name = getString(R.string.details_two, getString(translation.title), getString(translation.language.englishName))
                if (translation == QuranTranslation.URDU) "$name: $URDU" else name
            },
        )
        credit(R.string.credits_tafsir, R.string.credits_through_api, TafsirEditions.ALL.joinToString("\n") { it.name })
        credit(R.string.credits_recitations, R.string.credits_recitations_body, AUDIO_HOSTS)
        credit(R.string.credits_hadith, R.string.credits_hadith_body, HADITH)
        credit(R.string.credits_duas_names, R.string.credits_duas_names_body, null)
        credit(R.string.credits_service, R.string.credits_service_body, SERVICE)
        credit(R.string.credits_cities, R.string.credits_cities_body, CITIES)
        credit(R.string.credits_fonts, R.string.credits_fonts_body, FONTS, R.raw.licence_ofl)
        credit(R.string.credits_libraries, R.string.credits_libraries_body, LIBRARIES, R.raw.licence_apache)
    }

    private fun credit(@StringRes title: Int, @StringRes body: Int, details: String?, @RawRes licence: Int? = null) {
        val item = ItemCreditBinding.inflate(layoutInflater, binding.credits, true)
        item.creditTitle.setText(title)
        item.creditBody.setText(body)
        item.creditDetails.visibleIf(details != null)
        item.creditDetails.text = details
        Linkify.addLinks(item.creditDetails, Linkify.WEB_URLS)
        item.creditDetails.movementMethod = LinkMovementMethod.getInstance()
        item.creditLicenceToggle.visibleIf(licence != null)
        if (licence == null) return
        item.creditLicenceToggle.setText(R.string.credits_show_licence)
        item.creditLicenceToggle.onClick {
            val isOpening = item.creditLicence.text.isNullOrEmpty() || !item.creditLicence.isShown
            if (item.creditLicence.text.isNullOrEmpty()) {
                item.creditLicence.text = resources.openRawResource(licence).bufferedReader().use { it.readText() }
            }
            item.creditLicence.visibleIf(isOpening)
            item.creditLicenceToggle.setText(if (isOpening) R.string.credits_hide_licence else R.string.credits_show_licence)
        }
    }

    private companion object {
        const val QURAN = "Tanzil.net\nhttps://tanzil.net\nCreative Commons Attribution 3.0 (CC BY 3.0)\nhttps://creativecommons.org/licenses/by/3.0/"
        const val URDU = "Sayyid Abul A'la Maududi, Tafheem-ul-Quran"
        const val AUDIO_HOSTS = "QuranicAudio: https://download.quranicaudio.com\nEveryAyah: https://everyayah.com\nmp3quran.net: https://mp3quran.net"
        const val HADITH = "fawazahmed0/hadith-api (via jsDelivr CDN)\nhttps://github.com/fawazahmed0/hadith-api"
        const val SERVICE = "UmmahAPI\nhttps://ummahapi.com"
        const val CITIES = "GeoNames: https://www.geonames.org\nCreative Commons Attribution 4.0 (CC BY 4.0)"
        const val FONTS =
            "Amiri Quran: Copyright 2010-2022 The Amiri Quran Project Authors (https://github.com/aliftype/amiri)\n\n" +
                "Amiri: Copyright 2010-2022 The Amiri Project Authors (https://github.com/aliftype/amiri)\n\n" +
                "Noto Nastaliq Urdu: Copyright 2022 The Noto Project Authors (https://github.com/notofonts/nastaliq)\n\n" +
                "Noto Naskh Arabic: Copyright 2014 Google Inc. All Rights Reserved.\n\n" +
                "Manrope: Copyright 2018 The Manrope Project Authors (https://github.com/googlefonts/manrope)\n\n" +
                "SIL Open Font License 1.1: https://openfontlicense.org"
        const val LIBRARIES =
            "Apache License 2.0:\n" +
                "AndroidX (AppCompat, Core, Activity, Fragment, ConstraintLayout, RecyclerView, ViewPager2, Lifecycle, " +
                "Room, WorkManager, Media3), Material Components for Android, Firebase: Google\n" +
                "Kotlin, kotlinx.coroutines, kotlinx.serialization, Ktor: JetBrains\n" +
                "OkHttp, Okio: Square\n" +
                "Koin: Kotzilla and the Koin contributors\n\n" +
                "MIT License:\nsdp-android, ssp-android: Intuit (https://github.com/intuit/sdp)\n\n" +
                "GNU General Public License 2.0 with the Classpath Exception:\n" +
                "desugar_jdk_libs: Google, from OpenJDK (https://github.com/google/desugar_jdk_libs)\n\n" +
                "Android Software Development Kit License:\n" +
                "Google Play services, location; Google Mobile Ads SDK; User Messaging Platform " +
                "(https://developer.android.com/studio/terms)\n\n" +
                "BSD License:\nShimmer for Android: Facebook (https://github.com/facebook/shimmer-android)\n\n" +
                "The ad partners' own terms:\nUnity Ads, Mintegral, Pangle, Meta Audience Network, AppLovin, Yandex Ads"
    }
}
