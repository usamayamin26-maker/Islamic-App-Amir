package com.jhw.noorquran.ads

/**
 * Noor Quran's side of the shared ads package (`ads/`, the same in every JH project, copied from All Media
 * Player): the Remote Config parameter and its default JSON, handed to `AdsController.init` in `BaseApp`.
 *
 * [DEFAULT_JSON] lists **every** ads key the app reads and is what runs until the console has the parameter.
 * It is docs/NoorQuranAds.json without its headings; AdPlacesTest keeps the two the same.
 *
 * **Test ads.** Every id is Google's public test id and the flags are on, so that QA sees the ads. Before
 * the release the flags here go to 0 (`all_ads_on` stays 1: it is read before the first fetch) and the ids become
 * the marketer's; see docs/release-checklist.md.
 *
 * Key shapes: `<screen>_<mid|bottom>_banner` (0..5) / `_native` (0..8), `is_show_<screen>_btn_inter` (forward,
 * counter_screen_buttons; the bottom bar uses is_show_home_btn_inter with counter_bottom_nav),
 * `is_show_<screen>_back_inter` (counter_back_btn), `admob_<screen>_banner_id` / `_native_id` (blank = the
 * shared `admob_app_*_id`). `<screen>` is an `AdPlace` in presentation/ads/ScreenAds.kt.
 */
object AppAds {
    /** The Remote Config parameter holding the ads JSON (console value: docs/NoorQuranAds.json). */
    const val REMOTE_CONFIG_KEY = "NoorQuranAds"

    /** Debug builds read their own parameter, and always ask for Google's test ads whatever ids it holds. */
    const val REMOTE_CONFIG_KEY_DEBUG = "NoorQuranAdsDebug"

    /** Build-time master switch. The one in the console is `all_ads_on`. */
    const val ADS_ENABLED = true

    const val DEFAULT_JSON = """
        {
          "all_ads_on": 1,
          "is_show_admob_resume_app_open": 1,
          "counter_bottom_nav": 4,
          "counter_screen_buttons": 3,
          "counter_back_btn": 3,
          "splash_ad_preference": 1,
          "is_show_admob_splash_app_open": 1,
          "is_show_admob_splash_inter": 1,
          "is_show_splash_continue_btn": 0,
          "splash_bottom_banner": 0,
          "splash_bottom_native": 0,
          "is_show_admob_language_done_btn_inter": 0,
          "language_bottom_banner": 0,
          "language_bottom_native": 1,
          "is_show_onboarding_skip_btn": 1,
          "is_show_admob_onboarding_skip_btn_inter": 0,
          "is_show_admob_onboarding_full_screen_native": 0,
          "is_show_admob_onboarding_get_started_inter": 1,
          "onboarding_1_bottom_banner": 1,
          "onboarding_1_bottom_native": 0,
          "onboarding_2_bottom_banner": 1,
          "onboarding_2_bottom_native": 0,
          "onboarding_3_bottom_banner": 1,
          "onboarding_3_bottom_native": 0,
          "home_mid_banner": 0,
          "home_mid_native": 4,
          "home_bottom_banner": 4,
          "home_bottom_native": 0,
          "is_show_home_btn_inter": 1,
          "more_bottom_banner": 1,
          "more_bottom_native": 0,
          "is_show_more_btn_inter": 1,
          "settings_bottom_banner": 0,
          "settings_bottom_native": 1,
          "is_show_settings_back_inter": 1,
          "settings_language_bottom_banner": 1,
          "settings_language_bottom_native": 0,
          "calendar_bottom_banner": 0,
          "calendar_bottom_native": 1,
          "is_show_calendar_back_inter": 1,
          "zakat_bottom_banner": 0,
          "zakat_bottom_native": 1,
          "is_show_zakat_back_inter": 1,
          "saved_bottom_banner": 1,
          "saved_bottom_native": 0,
          "is_show_saved_back_inter": 0,
          "downloads_bottom_banner": 1,
          "downloads_bottom_native": 0,
          "month_times_bottom_banner": 1,
          "month_times_bottom_native": 0,
          "is_show_month_times_back_inter": 1,
          "exit_bottom_banner": 0,
          "exit_bottom_native": 3,
          "native_ad_tag_text_color": "",
          "native_ad_tag_bg_color": "",
          "native_ad_tag_border_color": "",
          "native_heading_text_color": "",
          "native_description_text_color": "",
          "native_button_text_color": "",
          "native_button_bg_color": "",
          "native_ad_bg_color": "",
          "native_ad_border_color": "",
          "app_id": "ca-app-pub-3940256099942544~3347511713",
          "admob_app_banner_id": "ca-app-pub-3940256099942544/6300978111",
          "admob_app_native_id": "ca-app-pub-3940256099942544/2247696110",
          "admob_app_inter_id": "ca-app-pub-3940256099942544/1033173712",
          "admob_splash_app_open_id": "ca-app-pub-3940256099942544/9257395921",
          "admob_splash_inter_id": "ca-app-pub-3940256099942544/1033173712",
          "admob_splash_second_time_inter_id": "ca-app-pub-3940256099942544/1033173712",
          "admob_resume_app_open_id": "ca-app-pub-3940256099942544/9257395921",
          "admob_language_done_btn_inter_id": "ca-app-pub-3940256099942544/1033173712",
          "admob_onboarding_get_started_inter_id": "ca-app-pub-3940256099942544/1033173712",
          "admob_onboarding_full_screen_native_id": "ca-app-pub-3940256099942544/2247696110",
          "admob_splash_banner_id": "ca-app-pub-3940256099942544/6300978111",
          "admob_splash_native_id": "ca-app-pub-3940256099942544/2247696110",
          "admob_language_banner_id": "ca-app-pub-3940256099942544/6300978111",
          "admob_language_native_id": "ca-app-pub-3940256099942544/2247696110",
          "admob_onboarding_banner_id": "ca-app-pub-3940256099942544/6300978111",
          "admob_onboarding_native_id": "ca-app-pub-3940256099942544/2247696110",
          "admob_onboarding_1_banner_id": "ca-app-pub-3940256099942544/6300978111",
          "admob_onboarding_1_native_id": "ca-app-pub-3940256099942544/2247696110",
          "admob_onboarding_2_banner_id": "ca-app-pub-3940256099942544/6300978111",
          "admob_onboarding_2_native_id": "ca-app-pub-3940256099942544/2247696110",
          "admob_onboarding_3_banner_id": "ca-app-pub-3940256099942544/6300978111",
          "admob_onboarding_3_native_id": "ca-app-pub-3940256099942544/2247696110",
          "admob_home_banner_id": "ca-app-pub-3940256099942544/6300978111",
          "admob_home_native_id": "ca-app-pub-3940256099942544/2247696110",
          "admob_more_banner_id": "ca-app-pub-3940256099942544/6300978111",
          "admob_more_native_id": "ca-app-pub-3940256099942544/2247696110",
          "admob_settings_banner_id": "ca-app-pub-3940256099942544/6300978111",
          "admob_settings_native_id": "ca-app-pub-3940256099942544/2247696110",
          "admob_settings_language_banner_id": "ca-app-pub-3940256099942544/6300978111",
          "admob_settings_language_native_id": "ca-app-pub-3940256099942544/2247696110",
          "admob_calendar_banner_id": "ca-app-pub-3940256099942544/6300978111",
          "admob_calendar_native_id": "ca-app-pub-3940256099942544/2247696110",
          "admob_zakat_banner_id": "ca-app-pub-3940256099942544/6300978111",
          "admob_zakat_native_id": "ca-app-pub-3940256099942544/2247696110",
          "admob_saved_banner_id": "ca-app-pub-3940256099942544/6300978111",
          "admob_saved_native_id": "ca-app-pub-3940256099942544/2247696110",
          "admob_downloads_banner_id": "ca-app-pub-3940256099942544/6300978111",
          "admob_downloads_native_id": "ca-app-pub-3940256099942544/2247696110",
          "admob_month_times_banner_id": "ca-app-pub-3940256099942544/6300978111",
          "admob_month_times_native_id": "ca-app-pub-3940256099942544/2247696110",
          "admob_exit_banner_id": "ca-app-pub-3940256099942544/6300978111",
          "admob_exit_native_id": "ca-app-pub-3940256099942544/2247696110"
        }
    """
}
