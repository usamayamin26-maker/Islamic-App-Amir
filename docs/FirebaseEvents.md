# Noor Quran: Firebase Analytics events

Every event the app sends to Firebase Analytics. Screens, buttons and popups go through
`app/src/main/java/com/jhw/noorquran/analytics/AppEvents.kt`, as in the other JH apps (All Media Player is the
reference); the app's own five events through `AppAnalytics.kt`. Both end in `AppAnalytics.log`, which keeps to
Firebase's limits. AppAnalyticsTest checks that only fixed names are sent.

**8 event names in total** (Firebase allows 500 per app). Screens, buttons and popups share one event each and are told
apart by params, so a new button is a new `button` value, not a new event.

| Event | When | Params |
|---|---|---|
| `screen_view` | a screen or tab is shown (the same one twice in a row counts once) | `screen_name`: the list below |
| `button_click` | a button, row or item is tapped | `screen` (screen or popup name), `button`, sometimes one more (below) |
| `popup_shown` | a dialog or sheet opens | `popup`, `screen` (the screen under it) |
| `onboarding_done` | Home opens for the first time | - |
| `surah_opened` | a surah opens in the reader | `surah`: 1 to 114 |
| `audio_started` | a recitation starts | `reciter`: the API's number |
| `download_done` | the whole Quran's text, or the queue of audio downloads, is done | - |
| `share_picture` | Share or Save on "Share as picture" | `kind`: ayah, dua, hadith, name; `format`: square, status |

Every event also carries `app_version`. Firebase adds its own automatic events (`first_open`, `session_start`,
`app_update`, `notification_receive`, `notification_open` ...).

Replaced by the pattern above (PIP3): `language_changed` (now `button_click` `done` with `language`),
`prayer_alerts_changed` (`prayer_bell` with `prayer` and `state`), `tool_opened` (the More tile, `tool_*`),
`rate_us_shown` (`popup_shown` `rate_us` with `trigger`), `rate_us_submit` (`button_click` `rate` with `stars`).

## Checking them (QA)

**Debug builds send nothing to Firebase**; they write every event to Logcat:

```
adb logcat -s AppAnalytics
```

A release build does send. To follow it live in Firebase console, Analytics, DebugView:

```
adb shell setprop debug.firebase.analytics.app com.nooreislam.quran
```

Restart the app. Off again with:

```
adb shell setprop debug.firebase.analytics.app .none.
```

## Screens (`screen_view`)

| `screen_name` | Screen |
|---|---|
| `splash`, `language`, `onboarding_1`, `onboarding_2`, `onboarding_3`, `setup` | start flow |
| `home`, `quran`, `prayer`, `listen`, `more` | bottom bar tabs (MainActivity) |
| `settings_language` | the language screen opened from Settings |
| `reader`, `search`, `translations`, `word_by_word`, `tafsir` | Quran |
| `city`, `month_times`, `prayer_settings`, `qibla`, `ramadan` | prayer |
| `player`, `reciters`, `downloads` | listen |
| `goal`, `share_picture`, `tasbeeh`, `calendar`, `zakat`, `saved`, `settings`, `credits` | tools and settings |
| `duas`, `dua_list`, `dua`, `hadith`, `hadith_list`, `hadith_detail`, `names`, `name` | duas, hadith, 99 Names |

The same screen twice in a row is sent once: coming back from an ad or the background sends nothing. Firebase's
automatic screen reporting is off in the manifest, or every screen would count twice.

## Buttons (`button_click`)

Every tap through `onClick` is reported: `button` is the name given at the call, else the view's id (`month_button`),
never its text. A tap inside a dialog or sheet has the popup's name as `screen`.

| `screen` | `button` |
|---|---|
| `language`, `settings_language` | `language_item`, `done` (both with `language`, e.g. `en`) |
| `onboarding_1` … `onboarding_3` | `next`, `skip`, `get_started` (last page) |
| `splash`, `setup` | `splash_start`; `location_button`, `city_row`, `alerts_button`, `open_app` |
| `bottom_nav` | `home`, `quran`, `prayer`, `listen`, `more` |
| `mini_player` | `open`, `play_pause`, `close` |
| `home` | `search`, `city_button`, `hero_message_button`, `prayers_card`, `continue_card`, `ayah_play`, `ayah_save`, `ayah_share`, `dua_card`, `dua_more`, `dua_share`, `hadith_card`, `hadith_more`, `hadith_share`, `tool_qibla`, `tool_duas`, `tool_hadith`, `tool_tasbeeh`, `all_tools`, `state_button` |
| `quran` | `surah_item`, `juz_item`, `verse_item`, header icons, `search_clear` |
| `prayer` | `previous_day`, `next_day`, `day_button`, `month_button`, `settings_button`, `city_button`, `qibla_box`, `ramadan_box`, `alerts_notice`, `moved_notice`, `saved_notice`, `prayer_bell` (with `prayer`: fajr … isha, `state`: on, off) |
| `listen` | `reciter_card`, `surah_item`, `audio_download`, header icons, `search_clear` |
| `more` | `settings`, `tool_qibla`, `tool_duas`, `tool_hadith`, `tool_names`, `tool_tasbeeh`, `tool_calendar`, `tool_ramadan`, `tool_zakat`, `tool_saved`, `tool_goal` |
| `reader` | `ayah_item`, `button_previous`, `button_next`, `to_playing`, header icons |
| `player` | `back_button`, `toggle`, `previous`, `next`, `repeat`, `speed`, `sleep`, `reciter`, `error` |
| `calendar` | `previous_month`, `next_month`, `today`, `day_item`, `event_item`, `adjust_less`, `adjust_more` |
| `month_times` | `previous_month`, `next_month`, `action_share` |
| `zakat` | `currency_row`, `field_link`, `prices_retry`, `clear_all` |
| `saved` | `saved_item`, `saved_remove`, `cell` (the type filter) |
| `downloads` | `download_item`, `download_remove`, `wifi_row` |
| `settings`, `prayer_settings`, `tasbeeh` | the row's title name (`settings_language`, `settings_rate` …), `choice_item`, `chip`, `edit_button` |
| `dua`, `hadith_detail`, `name` | `previous`, `next`, `copy`, `share_text`, `counter`, `counter_reset`, header icons |
| lists | `topic_item`, `dua_item`, `collection_item`, `hadith_item`, `name_item`, `reciter_item`, `translation_item`, `city_item`, `use_location`, `recent_search`, `recent_delete`, `recent_clear`, `jump_button`, `edge_retry` |
| any | `back_button`, `state_button` (try again), header icons by their label (`action_share`, `action_search` …) |

## Popups (`popup_shown`, and their buttons)

| `popup` | `button` |
|---|---|
| `exit` | `stay`, `exit_app` |
| `rate_us` (with `trigger`: auto, exit) | `rate` (with `stars`: 1 to 5), `later` |
| `ayah_actions` | `play`, `words`, `tafsir`, `save`, `copy`, `share` |
| `reader_settings` | `reciter_row`, `translation_row`, `download_button`, `continue_row`, `chip`, `cell` |
| `sleep_timer` | `sleep_item`, `continue_row` |
| `dhikr` | `usual_target`, `dhikr_save`, `dhikr_delete` |
| `currency` | `currency_item`, `search_clear` |
| `clear_data`, `tasbeeh_reset`, `dhikr_delete`, `share_many`, `download_delete`, `download_ask`, `permission_settings`, `exact_alarm`, `zakat_clear` | `confirm`, `cancel` |

## Never sent

Location or city, searches, zakat figures, own dhikr texts, which ayahs, duas, hadith or names someone saved, the text of
a crash.

## In the reports

Params show in reports only after they are registered: Firebase console, Analytics, Custom definitions (`screen`,
`button`, `popup`, `app_version`, `language`, `prayer`, `state`, `trigger`, `stars`, `surah`, `reciter`, `kind`, `format`).
