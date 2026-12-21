# Screens

Every screen of the app, from `Claude outputs/Noor Quran Prototype.html` (open it, "All screens" lists them by the same names).
Update the Status column in the task that builds a screen; add a new screen here first.

Status: `todo`, or the stage that built it (`N2` ...).

## Navigation

- First run: Splash, Language, Onboarding, Location and alerts, Home. After that: Splash, Home.
- Five tabs in MainActivity, as fragments: Home, Quran, Prayer, Listen, More. Back on another tab goes to Home; back on Home shows the exit sheet.
- The mini player sits above the bottom bar on every tab and at the bottom of the reader.
- Everything else is its own activity with the shared inner header.


## Start

| Screen | Class | From Flutter? | Endpoints | On the phone | Stage | Status |
|---|---|---|---|---|---|---|
| Splash | SplashActivity | In Flutter, improved | - | SharedPref.onboardingSeen | N2 | N2 |
| Language | LanguageActivity | Was in Flutter | - | SharedPref.languageTag | N2 | N2 |
| Onboarding | OnboardingActivity (ViewPager2) | In Flutter, improved | - | SharedPref.onboardingSeen | N2 | N2 |
| Location and alerts | SetupActivity; PermissionRequester | In Flutter, improved | GET /api/prayer-times | SharedPref.cityName, latitude, longitude, timezone | N2 | N2 |

## Home

| Screen | Class | From Flutter? | Endpoints | On the phone | Stage | Status |
|---|---|---|---|---|---|---|
| Home | HomeFragment in MainActivity; SkyView (custom view) | In Flutter, improved | GET /api/prayer-times; GET /api/today-hijri; GET /api/quran/surah/{s}/ayah/{a} (fixed list, docs/daily-ayahs.md); GET /api/duas/random; GET /api/hadith/collections and /nawawi?page=1,2 (Nawawi's 42, once); GET /api/asma-ul-husna/random | Room: prayer_times, last_read, daily_goals, daily_content | N2 | N2 |
| Daily goal | GoalActivity; WeekBarsView | Was in Flutter | - | Room: daily_goals | N6 | N6 |
| Share as picture | ShareCardActivity; ShareCardRenderer, SkyPainter, SkyStars, CardText, ShareSets | New feature | - | cacheDir/share/<set> (JPEG; a shared set stays 24 hours, the rest go when the screen opens) + FileProvider; MediaStore Pictures/Noor Quran on Android 10+ | N7 | N7 |

## Quran

| Screen | Class | From Flutter? | Endpoints | On the phone | Stage | Status |
|---|---|---|---|---|---|---|
| Quran library | QuranFragment; SurahAdapter, JuzAdapter, SavedAyahAdapter | In Flutter, improved | GET /api/quran/surahs | Room: surahs, last_read, bookmarks | N3 | N3 |
| Reader | ReaderActivity; ReaderAdapter, ReaderPlaces, AyahSheet, ReaderSettingsSheet; SurahDownloadWorker | In Flutter, improved | GET /api/quran/surah/{n}?script=&translation= (a juz is built from its surahs) | Room: ayahs, ayah_translations, last_read, daily_goals, read_ayahs, bookmarks | N3 | N3 |
| Translations | TranslationActivity | Was in Flutter | GET /api/quran (translations_available) | SharedPref.translation (stored only when picked by hand; until then the app language's own, following a change of language, F1a), secondTranslation | N3 | N3 |
| Word by word | WordByWordActivity | Was in Flutter | GET /api/quran/words/{surah}; GET /api/quran/words/{surah}/{ayah} | Room: ayah_words | N3 | N3 |
| Tafsir | TafsirActivity; TafsirText (headings and paragraphs the API glued together are split, N8) | New feature | GET /api/tafsir; GET /api/tafsir/{key}/surah/{s}/ayah/{a} | Room: tafsirs | N3 | N3 |
| Search | SearchActivity | In Flutter, improved | GET /api/quran/search?q=&translation=&limit=50; GET /api/hadith/search?q=&collection=&limit= | Room: recent_searches | N3 | N3 |

## Prayer

| Screen | Class | From Flutter? | Endpoints | On the phone | Stage | Status |
|---|---|---|---|---|---|---|
| Prayer times | PrayerFragment; PrayerAlarmScheduler, PrayerAlarmReceiver, BootReceiver, PrayerRefreshWorker | In Flutter, improved | GET /api/prayer-times/month (with highLatitudeRule) | Room: prayer_times; SharedPref.alert* per prayer, isPlaceFromGps, lastAlert | N5 | N5 |
| Monthly timetable | MonthTimesActivity | New feature | GET /api/prayer-times/month?month=&year= | Room: prayer_times | N5 | N5 |
| Prayer settings | PrayerSettingsActivity | Was in Flutter | - (a fixed choice of 12 methods) | SharedPref.prayerMethod, asrMadhab, hijriAdjustment, highLatitudeRule | N5 | N5 |
| City | CityPickerActivity | In Flutter, improved | - | assets/cities.json; SharedPref.cityName, latitude, longitude, timezone | N2 | N2 |
| Ramadan | RamadanActivity | New feature | GET /api/prayer-times/month (the same times as /api/ramadan, tested) | Room: prayer_times; SharedPref.hijriAdjustment | N5 | N5 |
| Qibla | QiblaActivity; QiblaView, QiblaCompass (rotation vector sensor) | In Flutter, improved | GET /api/qibla?lat=&lng= (used only to check our own maths) | SharedPref.latitude, longitude | N6 | N6 |
| Prayer notification | PrayerAlarmReceiver, PrayerNotifications | In Flutter, improved | - | Notification channels: prayer, player | N5 | N5 |

## Listen

| Screen | Class | From Flutter? | Endpoints | On the phone | Stage | Status |
|---|---|---|---|---|---|---|
| Listen | ListenFragment; AudioSurahAdapter, MiniPlayer; PlayerService (Media3) | Flutter bug fixed | GET /api/quran/reciters; GET /api/quran/audio/{surah} (full_surah_audio for all 13) | Room: surahs, downloads, audio_links; SharedPref.reciterId | N4 | N4 |
| Player | PlayerActivity; PlayerService (Media3 MediaSessionService) | In Flutter, improved | GET /api/quran/audio/{surah}; GET /api/quran/audio/{surah}/{ayah} | filesDir/audio when downloaded, else cacheDir/audio (200 MB); SharedPref.lastTrack, lastPositionMs, playbackSpeed, continuesNextSurah | N4 | N4 |
| Reciters | ReciterActivity | Flutter bug fixed | GET /api/quran/reciters | SharedPref.reciterId, ayahReciterId | N4 | N4 |
| Downloads | DownloadsActivity; AudioDownloadWorker (WorkManager) | In Flutter, improved | GET /api/quran/audio/{surah}; the files themselves (links from the API only) | Room: downloads; filesDir/audio; SharedPref.isWifiOnly | N4 | N4 |

## More

| Screen | Class | From Flutter? | Endpoints | On the phone | Stage | Status |
|---|---|---|---|---|---|---|
| More | MoreFragment | In Flutter, improved | - | - | N2 | N2 |
| Duas | DuasActivity | Was in Flutter | GET /api/duas (everything in one call) | Room: duas, dua_categories | N7 | N7 |
| Dua topic | DuaListActivity | Was in Flutter | - | Room: duas | N7 | N7 |
| Dua | DuaDetailActivity (ViewPager2) | In Flutter, improved | - | Room: duas, bookmarks; counter in the ViewModel only | N7 | N7 |
| Hadith collections | HadithActivity | Was in Flutter | GET /api/hadith/collections | Room: hadith_collections | N7 | N7 |
| Hadith list | HadithListActivity (paged by position; HadithPaging) | Was in Flutter | GET /api/hadith/{collection}?page=&limit=25 | Room: hadiths; SharedPref place per collection | N7 | N7 |
| Hadith | HadithDetailActivity | Flutter bug fixed | GET /api/hadith/{collection}/{number} | Room: bookmarks, hadiths | N7 | N7 |
| 99 Names | NamesActivity | Was in Flutter | GET /api/asma-ul-husna | Room: names_of_allah | N7 | N7 |
| Name detail | NameDetailActivity (ViewPager2) | Was in Flutter | - | Room: names_of_allah, bookmarks | N7 | N7 |
| Tasbeeh | TasbeehActivity; BeadsView, DhikrSheet | New feature | - | Room: tasbeeh (day, dhikr, target, count, rounds, inRound), dhikrs (own ones and changed targets) | N6 | N6 |
| Islamic calendar | CalendarActivity | In Flutter, improved | - (HijriDates and DesiCalendar on the phone; the API only checks them in tests) | SharedPref.hijriAdjustment | N6 | N6 |
| Zakat calculator | ZakatActivity; CurrencySheet, ZakatMath, LocalNumbers | New feature | GET /api/zakat/nisab?currency= (the country's currency, changeable) | ZakatInputs prefs file, excluded from cloud backup and device transfer | N7 | N7 |
| Saved | SavedActivity | Was in Flutter | - | Room: bookmarks (type, refId, texts), the same rows as the Quran tab's Saved | N7 | N7 |
| Settings | SettingsActivity | In Flutter, improved | - (reciter names from Room) | SharedPref; Room sizes and "Clear saved texts" (StorageDao); filesDir/audio, cacheDir/audio | N8 | N8 |
| Sources | CreditsActivity | New feature | - (what the API gave in docs/api.md, written into the app) | res/raw licence texts (SIL OFL 1.1, Apache 2.0) | N8 | N8 |

## States

| Screen | Class | From Flutter? | Endpoints | On the phone | Stage | Status |
|---|---|---|---|---|---|---|
| No internet | view_offline_banner, view_empty_state | In Flutter, improved | - | Room first, network after | N2 | N2 |

## Sheets and dialogs inside screens

- Reader: ayah actions sheet, reading settings sheet (Ayah by ayah / Page view, page colour, translations, Arabic size, whole Quran offline; no script choice until checklist 4).
- Player: sleep timer (15, 30, 45, 60 minutes, end of surah).
- Tasbeeh: reset dialog. Downloads: delete dialog. Home: exit sheet; Rate Us sheet (after 3 successes, once per start; once more before the exit sheet when declined). Settings: "Clear saved texts" dialog.
- Share as picture: more than 10 pictures, a dialog offers "Share as text" first, then "Share all pictures".
- Permission dialogs (location, notifications, exact alarms): explain, ask, then open Settings after a permanent no.

## Ad places

The pattern of the other JH apps (All Media Player, Battery Emoji, Downloader):

```
+---------------+
|  TOP AD       |  fixed, above the app bar
+---------------+
|  App bar      |
+---------------+
|  content      |
|  [ MID AD ]   |  the only one that scrolls
|  content      |
+---------------+
|  BOTTOM AD    |  fixed (in the tabs above the bottom bar)
+---------------+
```

`components/AdFrame` holds the two fixed slots. The top ad lies over the screen's ground: the sky or the header goes on
behind it up to the edge. Each slot is one banner or native, chosen in the console
(`<screen>_<top|mid|bottom>_banner` / `_native`).

| Screen | Top | Mid | Bottom | Full screen |
|---|---|---|---|---|
| Splash | yes | - | yes | app open, else interstitial, after consent |
| Language (first run) | yes | - | yes | Done (off) |
| Onboarding 1-3 | yes | - | yes | Start (on), Skip (off), native between page 2 and 3 (off) |
| Home | yes | after the daily goal | yes | bottom bar to Home, Prayer, More; to Calendar, daily goal, Settings |
| More | yes | after six tools | yes | to Calendar, Ramadan, Zakat, Saved, daily goal, Settings |
| Calendar, Zakat | yes | yes | yes | back |
| Settings | yes | yes | yes | to Language and Downloads; back |
| Language from Settings, Saved, Downloads, Monthly timetable | yes | - | yes | back |
| Exit sheet | - | - | yes | - |
| Return to the app | - | - | - | app open, not over the screens below |

Launch: `first_time_language_screen`, `first_time_onboarding_screen` (1) and `second_time_*` (0), in
`onboarding/LaunchFlow`. Skip is hidden on the last page. Back does nothing on Splash, Language, the first onboarding
page and Location and alerts: it never closes the app.

Ad ids: Splash, Language and Onboarding (1-3) have their own, every other screen shares `admob_app_*_id`.

Never: Reader, Tafsir, Word by word, Translations, Search, Duas, Dua, Hadith, 99 Names, Name, Tasbeeh, Qibla, Player,
Reciter, Share as picture; the Quran, Prayer and Listen tabs have no slot. Nothing while a recitation plays, no app open
ad within an hour of a prayer alert. Interstitials come every few clicks (`counter_*`), never before a screen of this list.
