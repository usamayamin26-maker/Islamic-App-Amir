# UmmahAPI: what the app uses

Base URL `https://ummahapi.com`. All calls below were run on 17 Dec 2026 without a key and answered 200
unless noted. The site's own docs: https://ummahapi.com/api/docs

## Rules

- **No key.** Anonymous limit: 5,000 requests per 15 minutes; 300 per minute for prayer times and Qibla. The
  Flutter app's key sits in its source: it should be revoked, not copied here.
- Envelope: `{ "success": true, "service": "...", "data": {...}, "timestamp": "..." }`
- Error: HTTP 400 and `{ "success": false, "error": "Invalid surah number", "message": "..." }`.
  There is no `status` field, so `ApiData` here is:

```kotlin
@Serializable
data class ApiData<T>(
    val success: Boolean = false,
    val data: T? = null,
    val error: String? = null,
    val message: String? = null,
)
```

- Names are snake_case: keep them with `@SerialName`. `ignoreUnknownKeys = true`.
- Typical answer time 0.1 to 1.5 s; big surahs about 1 s.

## Quran

| Call | Answer | Notes |
|---|---|---|
| `GET /api/quran/surahs` | `data.surahs[114]` | once, then Room |
| `GET /api/quran/surah/{n}?script=&translation=&reciter=` | `data.surah`, `data.audio[13]`, `data.verses[]` | surah 2 is 238 KB with one translation |
| `GET /api/quran/surah/{s}/ayah/{a}` | `data.surah`, `data.verse` | |
| `GET /api/quran/random` | `data.surah`, `data.verse`, `data.audio` | not used since N4: the ayah of the day is a fixed list |
| `GET /api/quran/juz/{n}` | `data.verses_mapping`, `data.verses[]` | 420 to 545 KB; **ignores** translation; no audio |
| `GET /api/quran/search?q=&translation=&limit=` | `data.results[]` | limit is capped at 50; searches Arabic, transliteration and the one translation. Arabic is found only with the Quran's own vowel marks ("الرحمن" gives 0), and several words only as that exact phrase |
| `GET /api/quran/words/{s}` or `/{s}/{a}` | `data.verses[].words[]` or `data.words[]` | `transliteration` is an object `{text, language_name}` |
| `GET /api/quran/page/{n}` | `data.words[]` with `line_number` | 604 pages, 15 lines; not used in version 1 |
| `GET /api/quran/reciters` | `data.reciters[13]` | id, name, name_arabic, style |
| `GET /api/quran/audio/{s}` | `data.reciters[].full_surah_audio` | all 13 |
| `GET /api/quran/audio/{s}/{a}` | `data.reciters[].audio_url` | 11 of 13: not ids 12 and 13 |

`translation=` one key gives `translation` (String) and `translation_source`. Without it, `translations` is a
map of all 12. `translations=a,b` (used by Flutter) is ignored. For two translations, make two calls or save
from the full map once.

Translation keys: `urdu sahih_international yusuf_ali pickthall turkish indonesian french german bengali
spanish malay bosnian`. Scripts: `uthmani indopak tajweed`.

```kotlin
@Serializable
data class Surah(
    val number: Int,
    @SerialName("name_arabic") val nameArabic: String,
    @SerialName("name_english") val nameEnglish: String,
    @SerialName("name_translation") val nameTranslation: String,
    @SerialName("revelation_place") val revelationPlace: String,   // makkah | madinah
    @SerialName("revelation_order") val revelationOrder: Int = 0,
    @SerialName("bismillah_pre") val bismillahPre: Boolean = false,
    @SerialName("verses_count") val versesCount: Int,
    val pages: List<Int> = emptyList(),                             // only in /surahs
)

@Serializable
data class Ayah(
    @SerialName("verse_key") val verseKey: String,                  // "2:255"
    val ayah: Int,
    val arabic: String,
    val transliteration: String? = null,
    val translation: String? = null,
    @SerialName("translation_source") val translationSource: String? = null,
    val translations: Map<String, String> = emptyMap(),
    val audio: AyahAudio? = null,
)

@Serializable
data class AyahAudio(
    @SerialName("reciter_id") val reciterId: Int? = null,           // only with reciter=
    @SerialName("ayah_audio") val ayahAudio: String? = null,
    @SerialName("surah_audio") val surahAudio: String? = null,
)

@Serializable
data class SurahDetail(val surah: Surah, @SerialName("total_verses") val totalVerses: Int, val verses: List<Ayah>)

@Serializable
data class Reciter(
    val id: Int,
    val name: String,
    @SerialName("name_arabic") val nameArabic: String? = null,
    val style: String,                                              // Murattal | Mujawwad
    @SerialName("full_surah_audio") val fullSurahAudio: String? = null,
    @SerialName("audio_url") val ayahAudioUrl: String? = null,
)
```

### Traps

- **Bismillah:** it is ayah 1 only in surah 1. For the others draw it above the text when `bismillah_pre` is
  true (surah 9: false).
- **Some ayahs start with a space** (78:1, 112:1). Trim the ends only.
- **IndoPak text needs its own font.** Surah 2 has 129 private-use characters (U+E01A to U+E022) plus
  zero-width and BOM marks. With a normal Arabic font they show as boxes.
- **Tajweed** comes as tags: `<tajweed class=madda_obligatory>..</tajweed>` and `<span class=end>`. Not in version 1.
- Audio hosts: download.quranicaudio.com, everyayah.com, server8.mp3quran.net. One sample of surah 112 loaded
  for every reciter. Saad Al-Ghamdi's ayahs are 40 kbps.

## Tafsir

`GET /api/tafsir` lists four: `ibn_kathir`, `maarif` (English), `muyassar`, `ibn_kathir_ar` (Arabic).
No Urdu. `GET /api/tafsir/{key}/surah/{s}/ayah/{a}` gives `data.tafsir.text` as plain text; Ibn Kathir on 2:255
is 14,474 characters, with headings joined to the next word, so it needs a readable layout.

## Prayer times, Ramadan, Qibla

| Call | Answer |
|---|---|
| `GET /api/prayer-times?lat=&lng=&method=&madhab=&timezone=&date=` | `data.prayer_times`, `data.prayer_datetimes` (with offset), `data.current_status` |
| `GET /api/prayer-times/month?...&month=&year=` | `data.days[]` with the same two objects; 14 KB |
| `GET /api/prayer-times/methods` | 27 keys, 4 madhabs |
| `GET /api/ramadan/{gregorian year}?lat=&lng=&method=&madhab=&timezone=` | `ramadan_start`, `ramadan_end`, `days[]` with `suhoor_ends`, `iftar` |
| `GET /api/qibla?lat=&lng=` | `qibla_direction`, `distance_km`; used only in a unit test |

- API defaults are MuslimWorldLeague and Shafi. Always send ours: Pakistan is `Karachi` + `Hanafi`.
- Of the 27 keys, some are aliases (NorthAmerica / ISNA, Turkey / Diyanet) or madhabs (Hanafi, Shafi ...). Show a fixed
  short list.
- `&highLatitudeRule=`: `recommended`, `MiddleOfNight`, `SeventhOfNight`, `TwilightAngle`; anything else is an HTTP 400. Without
  it the API uses MiddleOfNight everywhere. `recommended` is SeventhOfNight above 48 degrees and MiddleOfNight elsewhere. London
  21 June, Fajr and Isha: MiddleOfNight 01:02 and 01:02, SeventhOfNight 03:40 and 22:25, TwilightAngle 02:31 and 23:27. We send
  `recommended`; another one only above 48 degrees.
- `/api/ramadan/1448` fails: it takes the Gregorian year, 2027.
- Compute "now" and "next" on the phone, not from `current_status`.

```kotlin
@Serializable
data class PrayerDay(
    val date: String,                                               // 2026-12-17
    @SerialName("prayer_times") val times: PrayerTimes,
    @SerialName("prayer_datetimes") val datetimes: PrayerTimes,     // 2026-12-17T05:36:00+05:00
)

@Serializable
data class PrayerTimes(
    val imsak: String? = null, val fajr: String, val sunrise: String, val dhuhr: String,
    val asr: String, val maghrib: String, val isha: String,
)
```

Test values, Bahawalpur (29.3956, 71.6836), Karachi, Hanafi, 17 Dec 2026: 05:36, 07:01, 12:10, 15:41,
17:17, 18:42. Qibla 261.91 degrees, 3,308.56 km.

## Calendar

- `GET /api/today-hijri?timezone=Asia/Karachi` : 17 Dec 2026 = 8 Rajab 1448 (Umm al-Qura). Without a time zone it uses UTC.
- `GET /api/gregorian-date?year=1448&month=9&day=1` : 8 Feb 2027.
- `GET /api/islamic-months` (12), `GET /api/islamic-events` (11; keep them in the app, translated).
- On the phone use `java.time.chrono.HijrahDate` (also Umm al-Qura) plus the user's adjustment of -2 to +2 days.
- Desi calendar: fixed start dates, from Flutter's `calendar_date_helper.dart`: Magh 13 Jan, Phagun 12 Feb, Chet 14 Mar,
  Vaisakh 14 Apr, Jeth 15 May, Harh 15 Jun, Sawan 16 Jul, Bhadon 16 Aug, Assu 15 Sep, Katak 15 Oct, Maghar 14 Nov,
  Poh 14 Dec. Year = Gregorian + 57 from Chet, + 56 before. 17 Dec 2026 = 4 Poh 2083.

## Duas, hadith, names

| Call | Answer | Notes |
|---|---|---|
| `GET /api/duas` | 127 duas + 27 categories, 80 KB | one call, then Room |
| `GET /api/hadith/collections` | 10 collections, 36,108 hadith | |
| `GET /api/hadith/{key}?page=&limit=25` | `hadiths[]`, `total`, `total_pages` | |
| `GET /api/hadith/{key}/{number}` | one hadith in `data` | |
| `GET /api/hadith/search?q=&collection=&limit=` | `data.hadiths[]` | not `results` |
| `GET /api/asma-ul-husna` | `data.names[99]`, 17 KB | one call, then Room |

Collection keys: `bukhari muslim abudawud tirmidhi ibnmajah nasai malik nawawi qudsi dehlawi`.

```kotlin
@Serializable
data class Dua(
    val id: Int, val category: String, val title: String, val arabic: String,
    val transliteration: String, val translation: String, val source: String,
    val repeat: Int = 1,
    val reference: String? = null,                                  // null in 9 duas
    @SerialName("authenticity_note") val authenticityNote: String? = null,
    @SerialName("same_as") val sameAs: JsonElement? = null,
)

@Serializable
data class Hadith(
    val id: String, val collection: String,
    @SerialName("collection_name") val collectionName: String,
    @SerialName("hadithnumber") val number: String,                // "402.2": decimals exist (bukhari, muslim)
    val arabic: String, val english: String,
    val grade: String? = null,                                      // null in nawawi: show nothing
)
```

- Grades are free text ("Hasan Sahih", "Sahih Lighairihi"): show as they are.
- Nawawi texts can carry `<br>`: turn it into a line break.
- Show `authenticity_note` wherever a dua has one.
- Dua and hadith translations are English only.

Checked live on 18 Dec 2026, first, middle and last page of each collection (limit 25):

| Collection | Total | Pages | Last page | Seen in those pages |
|---|---|---|---|---|
| bukhari | 7,580 | 304 | 5 (7559-7563) | decimal numbers (402.2); total is above the highest number |
| muslim | 7,360 | 295 | 10 | gaps: page 1 is 3, 4, 15, 93, 94 ...; 7556 then 7558 |
| abudawud | 5,272 | 211 | 22 | |
| tirmidhi | 3,926 | 158 | 1 (3956) | |
| ibnmajah | 4,340 | 174 | 15 | |
| nasai | 5,679 | 228 | 4 | grade "-" on page 114: shown as no grade |
| malik | 1,829 | 74 | 4 | gap: 926 then 928 |
| nawawi | 42 | 2 | 17 | `grade` null; `<br>` in texts |
| qudsi | 40 | 2 | 15 | `grade` null; `<br>` in texts |
| dehlawi | 40 | 2 | 15 | `grade` null |

No empty Arabic or English text was found. Traps:

- `hadithnumber` can be a decimal, so it is kept as text. Numbers have gaps: a page holds the next 25 by
  position, not by number. `GET /api/hadith/{key}/{number}` answers 404 for a missing number (the app says
  so in its own words).
- `total` is the count of rows, not the highest number (Bukhari: 7,580 rows, last number 7563).
- Search: `limit` above 100 is cut to 100.
- The longest hadith is bukhari 4418 (13,080 Arabic and 14,744 English characters): a share picture of it
  takes 68 squares.

## Zakat

`GET /api/zakat/nisab?currency=PKR` gives `gold` and `silver` with `price_per_gram` and `monetary_value`, plus
`prices_used.as_of` and `is_fallback`. On 17 Dec 2026: gold 32,673.28 and silver 383.89 rupees per gram; nisab
85 g gold = 2,777,228.80, 595 g silver = 228,414.55. These are spot prices, not the local market's: let the user
change them. The sum is done in the app (`ZakatMath`), so the POST calculator is not called.

- An unknown currency is not an error: the answer is in USD with a warning. The repository treats a currency
  different from the one asked as NOT_FOUND, so no dollar price is shown as rupees.
- Changing the currency fetches again; prices are never converted in the app.
- Nothing the user types is sent: only the currency code goes to the API.

## Not used in version 1

Mutashabihat, Islamic baby names, moon phases, agricultural zakat, mushaf pages, tajweed colours.
