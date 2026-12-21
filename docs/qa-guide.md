# Noor Quran: guide for testing

Version 1.0 (1), December 2026.

## 1. What the app does

Noor Quran is an Android app for Muslims. It has:

- the Quran in Arabic, with translations, word meanings and tafsir;
- recitations by 13 reciters, to stream or download;
- prayer times with alerts, a monthly timetable, a Ramadan timetable and the Qibla direction;
- duas, hadith collections, the 99 Names of Allah, a tasbeeh counter, an Islamic calendar and a zakat calculator;
- saving ayahs, duas, hadith and names, and sharing them as text or as a picture.

There is no account and no sign-in. Everything the app loads is kept on the phone, so most of it works later
without internet. The app has 11 languages: English, Urdu, Arabic, Indonesian, Turkish, Bengali, French, German,
Spanish, Malay and Bosnian.

## 2. Installing

1. Android 7.0 or newer. Portrait only.
2. Allow "Install unknown apps" for the app you open the file with (Files, Chrome or WhatsApp).
3. Open the APK file you were sent and tap Install.
4. **Uninstall the older test build.** Builds before F1b had another application id (`com.jhw.noorquran`), so the
   phone keeps it next to the new app, also called Noor Quran, with its own prayer alerts: you would get every alert
   twice. In Android Settings, Apps, find both "Noor Quran" entries; the old one shows `com.jhw.noorquran` under App
   details (or is the one installed earlier): uninstall it.
5. For a clean start later: Android Settings, Apps, Noor Quran, Storage, Clear storage.

## 3. Every screen: steps and what should happen

Unless a step says otherwise, the phone is online. "Back" means the back gesture or the back button.

### First start

| Steps | Expected |
|---|---|
| Open the app the first time. | A short splash with a sky, then "Choose language". No language is ticked and Done is faint until you pick one. |
| Pick Urdu. | Every screen turns to Urdu and right to left at once. |
| Go through the three onboarding pages. | Each page has its own sky; Skip works on every page. |
| On "Location and alerts", allow location. | Your city appears; today's prayer times load. |
| Refuse location instead. | A city list opens. Choose a city; no city is chosen silently. |
| Allow notifications, then exact alarms (Android 12 and newer). | Android's own page opens for exact alarms; back in the app the next step comes. |

### Home

| Steps | Expected |
|---|---|
| Look at the top. | The sky matches the current prayer (night sky after Isha), the city, the next prayer and a countdown. |
| Tap the city. | The city list opens. |
| Tap the gear. | Settings opens. |
| Scroll. | Five prayer times, Continue reading, daily goal, tools, the ayah, dua and hadith of the day. |
| Close and open the app on the same day. | The ayah, dua and hadith of the day stay the same all day. |
| Back on Home. | A sheet asks "Close Noor Quran?". |

### Quran

| Steps | Expected |
|---|---|
| Quran tab: Surah, Juz and Saved lists. | 114 surahs, 30 juz, your saved ayahs. Typing in the field filters the list. |
| Open Al-Baqarah. | Arabic with the translation; the place is kept for Continue reading. |
| Tap the settings icon in the reader. | Ayah by ayah or page view, Light / Sepia / Dark page, Arabic size, translations, reciter, Whole Quran offline. |
| Long-press or tap an ayah. | Actions: play, save, copy, share as text, share as picture, word by word, tafsir. |
| Word by word, then Tafsir. | Word meanings in English; tafsir in English or Arabic. |
| Search icon: type "mercy". | Ayahs with the word, highlighted; recent searches are kept. |

### Prayer

| Steps | Expected |
|---|---|
| Prayer tab. | Today's times, the current prayer marked, a bell per prayer. |
| Arrows next to the date. | Other days. |
| Calendar icon. | The month's timetable; it can be shared as text. |
| Gear. | Prayer settings: method, Asr time, Hijri date correction, summer rule (only far north), alerts. |
| "Send a test". | A test notification with sound. |
| More, Ramadan. | Suhoor and iftar for every day of Ramadan. |
| More, Qibla. | A compass with the Kaaba direction. Turn the phone: it says when you face the Qibla. |

### Listen

| Steps | Expected |
|---|---|
| Listen tab, tap a surah. | It plays; a mini player shows above the tabs. |
| Tap the mini player. | The full player: pause, seek, previous and next, speed, sleep timer, reciter. |
| Lock the phone. | Playback goes on; the notification can pause and stop it. |
| Download arrow next to a surah. | Asks first, shows the size, then the progress. Downloads plays without internet. |
| Settings, Downloads. | The list of downloads, their size, Wi-Fi only, delete with a question first. |

### More

| Steps | Expected |
|---|---|
| Duas: open a topic, then a dua. | Arabic, transliteration, meaning, source. Duas said several times have a counter; tap it to count. Swipe for the next dua. |
| Hadith: open Sahih al-Bukhari. | Numbered hadith with grade where there is one; scroll loads more. The number field jumps to a hadith. |
| 99 Names: open a name. | The name large on a night sky, its meaning; swipe through all 99. The marks above and below the letters sit on their letters. |
| Tasbeeh. | Tap the beads to count; the phone vibrates; a target and rounds; choose or make a dhikr. |
| Calendar. | The Hijri month with Islamic dates and the desi (Punjabi) month. |
| Zakat. | Type cash, gold, silver, other assets and debts. The result and whether zakat is due appear at once. Nothing typed leaves the phone. |
| Saved. | Everything you saved, by type; remove with undo. |
| Daily goal. | Ayahs read today against your target, and the last 7 days. |

### Share as picture

| Steps | Expected |
|---|---|
| Share as picture from an ayah, dua, hadith or name. | A preview: five prayer skies or plain, Square or Status, Arabic and/or meaning. |
| Look at the stars on Fajr or Isha. | No star or sun close to any letter. |
| Choose Al-Baqarah 282 as Status. | Three pictures, numbered "1/3" ...; nothing is cut. |
| Share a hadith that needs more than 10 pictures. | A question first: "Share as text" or "Share all pictures". |
| Save to gallery (Android 10 and newer). | The pictures are in Photos, album "Noor Quran". |

### Settings and Sources

| Steps | Expected |
|---|---|
| Settings from the Home gear or the More gear. | Language, translations, reciter, prayer settings and downloads, each with its present value. |
| Change the reading options here. | The reader opens with them. |
| Storage. | Space used by recitations, the offline Quran and other saved texts. |
| Clear saved texts. | A question first. Afterwards hadith, tafsir, word meanings, duas and names load again when opened. Saved items, goals, tasbeeh counts, downloads and the offline Quran stay. |
| Share the app, Rate the app. | Android's share sheet; the Play Store (or its web page). |
| Send feedback. | An email to info@jointhashworks.com with only the app version, Android version and phone model in it. |
| Sources and credits. | Where every text, recitation, font and library comes from, with the licence texts. Works offline. |

### Ads

All ads in this version are **test ads** (marked "Test Ad"); tapping them is safe. The real ones come later.

| Steps | Expected |
|---|---|
| Open the app. | A test ad after the splash screen, then the app. Without internet: no ad, the app opens. |
| Language and onboarding on a fresh install. | A small ad above the title and one at the bottom, neither scrolls; a full-screen ad after "Start". No Skip on the last page. Back never closes the app here. |
| Home, More, Settings, Calendar, Zakat, Saved, Downloads, monthly timetable, the exit sheet. | One ad fixed above the app bar and one fixed at the bottom (exit sheet: bottom only). Home, More, Settings, Calendar and Zakat have a third one that scrolls with the content. Never on top of a button or text. |
| Move between Home, Prayer and More, open tools such as Zakat, go back from them. | A full-screen ad every few times, never each time. |
| Leave the app and come back. | Sometimes a full-screen ad, but never over the screens in the next line. |
| Reader, tafsir, word by word, search, duas, hadith, 99 Names, tasbeeh, Qibla, player, share as picture. | **Never any ad**, and none on the way in. The Quran, Prayer and Listen tabs show none inside. Please report every exception. |
| Play a recitation, then use the app, leave it and come back. | No ad of any kind while it plays. |
| Open the app from a prayer alert. | The Prayer tab, with no full-screen ad before it. |

### Rate Us, updates and messages

| Steps | Expected |
|---|---|
| Three times in all: share or save a picture, reach the daily goal, or finish a download. Then go to Home. | "How do you like Noor Quran?" with three of five stars. Only over Home, never while a recitation plays or within an hour of a prayer alert. |
| 4 or 5 stars, Rate. | The Play Store page. 1 to 3 stars: an email to the company. Afterwards the sheet never comes by itself again. |
| "Maybe later", then Back on Home. | The sheet once more, then "Close Noor Quran?". Not again until the app is opened anew and three more are done. |
| A message sent from the Firebase console, app open and app closed. | A notification with the book icon; a tap opens the app. Android's settings show "General messages" apart from "Prayer alerts". |
| Any bottom sheet on Android 7 to 9 with three buttons. | Back, Home and Recents are clearly visible below it. |

### Without internet

| Steps | Expected |
|---|---|
| Use the app online once, then switch on airplane mode and open every screen. | What was opened before shows. Nothing stays blank or spins for ever. |
| Fresh install, airplane mode, open every screen. | A clear "no internet" message with "Try again" wherever data is needed; tasbeeh, calendar, Qibla (with a city), zakat inputs and settings work. |

## 4. What only real phones can show

The developers tested on Android emulators. Please test these on real phones:

1. **Location on old phones.** With "approximate location" only, Android 11 and older need network location ("High
   accuracy" or "Battery saving"). With GPS only, no position is found and the app offers the city list.
2. **Audio.** A Bluetooth headset and its buttons, unplugging headphones, Android Auto, and phones that stop apps in
   the background (Xiaomi, Oppo, Vivo, Huawei): play for 30 minutes with the screen off.
3. **Prayer alerts.** On phones that stop background apps (Xiaomi, Oppo, Vivo, Huawei, Samsung "deep sleeping apps"):
   an alert the next morning without opening the app, with the app swiped away, and after a restart. Listen to the
   sound. Prayer settings, "Alerts come late?" opens the battery page.
4. **Without the exact alarm permission** (new installs on Android 14 and newer): alerts can come up to an hour late
   while the phone lies still. An alert is shown up to 60 minutes late, never after its prayer has ended, and from 5
   minutes late it says when the prayer began.
5. **Qibla.** Compare with a known mosque or another compass on three or more phones, one without a gyroscope, with
   and without a magnetic case. Try it with TalkBack.
6. **Tasbeeh vibration.** 25 ms per count and 250 ms at the target; weak motors may not show the short one.
7. **Share pictures.** WhatsApp Status with a 1080 x 1920 picture, and a long set of pictures.
8. **Feedback email.** That your mail app fills in the address, subject and the three lines.

## 5. Known limits of this version

- Duas, hadith, word meanings and the dua and hadith of the day are in English in every language: there is no other
  language for them yet. Tafsir is in English and Arabic only.
- The IndoPak script is not offered yet.
- Arabic search finds words only when typed with the Quran's own vowel marks.
- Ads are test ads. No purchases in this version. In-app updates work only for an app installed from Google Play.
- Crashes are reported to us by themselves (no personal data in them). Please still report every crash by hand (below),
  with what you were doing: that tells us more than the report.
- The privacy policy and terms of use have no address yet, so they are not in Settings.
- The app's text does not grow with Android's font size setting; the Arabic size is set in the reader.
- Light design only; the reader has its own dark page.

## 6. How to report a bug

One report per problem, with:

1. **Title**: what is wrong, in one line ("Isha alert did not come on Xiaomi Redmi Note 12").
2. **Phone**: maker, model, Android version (Settings, About phone), app language.
3. **Steps**: numbered, from opening the app, so someone else can do the same.
4. **Expected** and **what happened**.
5. **Screenshot or screen recording.** For a crash, also the time it happened.
6. **How often**: every time, sometimes (how often), once.
7. Whether the phone was online, in airplane mode, or on battery saver.

Send it to info@jointhashworks.com, or use Settings, "Send feedback" in the app, which adds the version, Android
version and phone model for you.
