# Noor Quran: overview

Android app of JointHashWorks. Application id `com.nooreislam.quran` (the company's: Play and Firebase); namespace
and source packages `com.jhw.noorquran`, as in the other JH apps (the code never names the id). Kotlin, XML Views + ViewBinding, Koin, Ktor,
Room, Media3. One `:app` module, layer-first. 11 languages. Light only; the reader has its own Light, Sepia
and Dark pages. The house rules are in CLAUDE.md; this file is only the short overview.

## App flow

```
Splash -> (Language -> Onboarding -> Location and alerts, first run only) -> Home
Tabs: Home · Quran · Prayer · Listen · More
```

## Features

| Area | What it does | From |
|---|---|---|
| Home | Sky that follows the prayer, countdown, last read, daily ayah, dua and hadith, daily goal | Flutter, new design |
| Quran | 114 surahs, 30 juz, Uthmani and IndoPak, 12 translations, word by word, search, saved ayahs | Flutter |
| Tafsir | Ibn Kathir and Ma'arif al-Qur'an (English), Muyassar and Ibn Kathir (Arabic) | new |
| Listen | 13 reciters, background play, offline downloads, speed, repeat, sleep timer | Flutter, reciter bug fixed |
| Prayer | Times, a bell per prayer, 14 days of alarms, method and madhab | Flutter |
| Monthly and Ramadan timetable | Whole month; suhoor and iftar | new |
| Qibla | Compass, works offline | Flutter |
| Duas, hadith, 99 Names | 127 duas, 10 hadith collections, all names | Flutter |
| Tasbeeh, zakat, share as picture | | new |
| Calendar | Hijri, Gregorian and desi dates, events, day adjustment | Flutter |

## Data

UmmahAPI, without a key (docs/api.md). Everything read once stays in Room and works offline.

## Status

Project created in Android Studio (empty template). Stages N1 to N8 and F1 (Firebase) are in
`Claude outputs/noor-quran-prompts.md`.
