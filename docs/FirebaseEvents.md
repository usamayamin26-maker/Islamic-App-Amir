# Noor Quran: Firebase Analytics events

Every event the app sends, all through `app/src/main/java/com/jhw/noorquran/analytics/AppAnalytics.kt`. The names are
fixed in `AnalyticsEvent.kt`; AppAnalyticsTest checks that nothing else is sent.

| Event | When | Params |
|---|---|---|
| `screen_view` | a screen or tab is shown (the same one twice in a row counts once) | `screen_name`: the list below |
| `onboarding_done` | Home opens for the first time | - |
| `language_changed` | Done with another language than before (picking English on the first run sends nothing) | `language`: en, ur, ar, id, tr, bn, fr, de, es, ms, bs |
| `surah_opened` | a surah opens in the reader | `surah`: 1 to 114 |
| `audio_started` | a recitation starts | `reciter`: the API's number |
| `download_done` | the whole Quran's text, or the queue of audio downloads, is done | - |
| `prayer_alerts_changed` | a prayer's bell is switched | `state`: on, off |
| `share_picture` | Share or Save on "Share as picture" | `kind`: ayah, dua, hadith, name; `format`: square, status |
| `tool_opened` | a tool opens | `tool`: qibla, tasbeeh, calendar, ramadan, zakat, duas, hadith, names |
| `rate_us_shown` | the Rate Us sheet comes | `trigger`: auto, exit |
| `rate_us_submit` | Rate is pressed | `stars`: 1 to 5 |

Firebase adds its own automatic events (`first_open`, `session_start`, `app_update`, `notification_receive`,
`notification_open` ...).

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

## Screens (`screen_view`, 38 names)

| `screen_name` | Screen |
|---|---|
| `splash` | SplashActivity |
| `language` | LanguageActivity |
| `onboarding` | OnboardingActivity |
| `setup` | SetupActivity |
| `home` | MainActivity, the tab |
| `quran` | MainActivity, the tab |
| `prayer` | MainActivity, the tab |
| `listen` | MainActivity, the tab |
| `more` | MainActivity, the tab |
| `reader` | ReaderActivity |
| `search` | SearchActivity |
| `translations` | TranslationActivity |
| `word_by_word` | WordByWordActivity |
| `tafsir` | TafsirActivity |
| `city` | CityPickerActivity |
| `month_times` | MonthTimesActivity |
| `prayer_settings` | PrayerSettingsActivity |
| `qibla` | QiblaActivity |
| `ramadan` | RamadanActivity |
| `player` | PlayerActivity |
| `reciters` | ReciterActivity |
| `downloads` | DownloadsActivity |
| `goal` | GoalActivity |
| `share_picture` | ShareCardActivity |
| `tasbeeh` | TasbeehActivity |
| `calendar` | CalendarActivity |
| `duas` | DuasActivity |
| `dua_list` | DuaListActivity |
| `dua` | DuaDetailActivity |
| `hadith` | HadithActivity |
| `hadith_list` | HadithListActivity |
| `hadith_detail` | HadithDetailActivity |
| `names` | NamesActivity |
| `name` | NameDetailActivity |
| `zakat` | ZakatActivity |
| `saved` | SavedActivity |
| `settings` | SettingsActivity |
| `credits` | CreditsActivity |

## Never sent

Location or city, searches, zakat figures, own dhikr texts, which ayahs, duas, hadith or names someone saved, the text of
a crash.

## In the reports

Params show in reports only after they are registered: Firebase console, Analytics, Custom definitions (`language`, `surah`,
`reciter`, `state`, `kind`, `format`, `tool`, `trigger`, `stars`).
