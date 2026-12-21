# CLAUDE.md

## Rules

- Har prompt ke aakhir mein natija docs/last-prompt-result.md mein likho — har dafa ISI file ko
  overwrite karo. Date wali ya nayi file kabhi nahi banani, purani reports archive nahi karni.
- Commit: message mein Claude / AI ka koi zikr nahi (na "Co-Authored-By", na "Generated with",
  na link). Author meri git config wala, badalna nahi. Har commit ke baad `git log -1` dikhao.
- Push kabhi nahi, jab tak main na kahun.
- Code se pehle chhota plan; "go" par code.

Read "Project guidelines" and "Reference implementation" in this file before any work and follow
them strictly. docs/project-guidelines.md is only the short app overview.

docs/last-prompt-result.md is local only (.gitignore). Never stage or commit it.

---

## Project

**Noor Quran** (JointHashWorks), Android only. Application id `com.nooreislam.quran` (the company's, on Play and in
Firebase); namespace and every source package `com.jhw.noorquran`, as in the other JH apps. They differ on purpose:
the id is what Play, Firebase and the phone know, the namespace is only where the code and R live. Code never writes
the id: it uses `packageName` or `${applicationId}`. Quran reader with
audio, prayer times and alerts, Qibla, duas, hadith, 99 Names, tasbeeh, Islamic calendar, Ramadan
timetable and zakat calculator. No account, no backend of our own.

Sources of truth, in this order:

1. **docs/api.md** — every endpoint, checked live on 17 Dec 2026, with its real fields and traps.
   Read it before touching data/remote, domain/entities or a repository.
2. **docs/screens.md** — every screen: class, data, status. Update the status in the task that
   builds a screen; a new screen is added there first.
3. **Claude outputs/Noor Quran Prototype.html** — the visual reference for every screen. There is
   no Figma file.
4. **docs/release-checklist.md** — everything to do before release. Add to it when we find something.

The old Flutter app (MyNoorQuran) is a reference for features only. Never copy its structure, its UI
or the bugs listed below.

### Flutter bugs that must not come back

1. **Wrong reciter.** It guessed audio links from the reciter's name. Rifai, Dosari, Juhany, Baleela
   and Buajan showed their own name and played Alafasy; Abdul Basit Murattal played his Mujawwad.
   Audio links come from the API only, never built in code.
2. **Reciter not in the cache key.** Ayah links were cached with the surah text, so a new reciter kept
   the old voice. Text and audio links are cached apart.
3. **Invented hadith grade.** A hadith without a grade was labelled "Sahih". `grade == null` shows no
   grade at all.
4. **UTC for every GPS position outside Pakistan.** Use `ZoneId.systemDefault()` for GPS, the city's own
   zone for a picked city.
5. **Lahore by default, silently.** Without a location the app asks for a city.
6. **English-only prayer notifications.** They are written in the app's language.
7. **Daily ayah / dua / hadith changed on every open.** One choice per local date, stored in Room.
8. **API key in the source.** The API needs no key for our use; the app carries none.

---

## Project guidelines

The same house rules run AssistiveTouchJHW, LanguageTranslatorJHW and FamilyTrackerJHW (next to this
project). Where a base file already exists there (BaseActivity, BaseFragment, SharedPref,
SerializingHelper, Extensions, NetworkClient, AppDialog, view_inner_header ...), copy it from
**LanguageTranslatorJHW**, change the package and drop what this app does not use. Those projects are
read-only from here.

### Module and package layout

One `:app` module. Layer-first, never feature-first:

```
BaseApp.kt                  the only file in the root package: Koin, font scale 1.0, stored language
ads/                        the JH apps' shared ads package, AppAds (parameter, default JSON)
analytics/                  AppAnalytics (the only door to Analytics and Crashlytics), AnalyticsEvent (events, params, tools, screens), CrashMessages
di/SharedModule.kt          the one Koin module
utils/                      SharedPref, SerializingHelper, Extensions, Constants,
                            QiblaMath, CompassMath, SunMath, GoalMath, HijriDates, DesiCalendar, ZakatMath,
                            LocalNumbers, HtmlText, HadithPaging, CardText, RateUsPrompt (pure, unit tested), RateUs
data/local/                 AppDatabase, dao/, entities/, CityCatalog (assets/cities.json)
data/remote/                NetworkClient, NetworkUtil, RequestType, ApiData, ApiResult
data/repository/            *RepositoryImp
data/mapper/
data/worker/                SurahDownloadWorker, AudioDownloadWorker, PrayerRefreshWorker
domain/entities/            @Serializable classes named as in the JSON
domain/repository/          interfaces
domain/view_models/         ViewModels + UiState / UiEvent
presentation/               MainActivity (tab host), Screens (every intent)
  base/ components/ adapters/ ads/ (ScreenAds)
  onboarding/ home/ quran/ prayer/ listen/ more/ duas/ hadith/ names/ tasbeeh/ calendar/
  zakat/ saved/ settings/
  service/                  PlayerService, PrayerAlarmScheduler, PrayerAlarmReceiver, BootReceiver, AppMessagingService
```

- Kotlin, XML + ViewBinding, Koin, Ktor (OkHttp engine), kotlinx.serialization, Room, WorkManager,
  Media3 for audio. Same versions as FamilyTrackerJHW's version catalog.
- **No Compose, Navigation Component, Hilt, use case classes, DTO classes or `core` package.**
- MainActivity hosts five fragments (Home, Quran, Prayer, Listen, More) with `show()` / `hide()`.
  Every other screen is an activity opened through `presentation/Screens`.
- Java 17, minSdk 24, targetSdk 37. `java.time` needs core library desugaring.
- `SharedPref`: one property per key, no generic put/get. `SerializingHelper` holds the only `Json`.
  `Extensions.kt` is one file.

### Data rules

- **Room first, network after.** A screen shows what is saved at once and refreshes behind it. The
  no-internet state appears only when nothing is saved.
- Repositories return `ApiResult<T>`. A failure's message is a code (NO_INTERNET, SERVER_UNREACHABLE,
  NOT_FOUND, UNKNOWN); the screen maps it to a string. Never show the API's English error text.
- Room tables: `surahs`, `ayahs` (surah, ayah, script, text), `ayah_translations` (surah, ayah,
  translation key, text), `last_read`, `daily_goals`, `bookmarks` (type, refId, title, arabic, text),
  `duas`, `dua_categories`, `names_of_allah`, `hadiths`, `tafsirs`, `ayah_words`, `prayer_times` (date,
  lat/lng rounded to 2 decimals, method, madhab, high latitude rule), `daily_content` (date, type, json), `downloads`,
  `tasbeeh`, `dhikrs` (own ones and changed targets), `recent_searches`, `read_ayahs` (date, surah, ayah: what a day's goal has counted).
  Real migrations, never destructive; schemas exported to app/schemas.
- **Version 1 is fixed since the N8 QA build.** app/schemas/.../1.json is what QA phones have: never change
  it or version 1 again. Every later change to an entity, table or index is a new version number with a real
  `Migration`, its exported schema, and a migration test (room-testing `MigrationTestHelper`, from the
  previous schema to the new one, data kept). No `fallbackToDestructiveMigration` of any kind, ever: the
  database holds the user's bookmarks, goals and counts.
- `GET /api/quran/juz/{n}` answers about 500 KB whatever parameters are sent. Build a juz from the
  saved surahs with `verses_mapping`; do not use it as the reader's source.
- **Quran text is never changed**: no trimming inside an ayah, no normalising, no letter replaced. Only
  a leading or trailing space, BOM or zero-width mark may be removed.
- Location, zakat figures and searches are never logged. Zakat inputs never leave the phone.

### Audio

- One `PlayerService` (Media3 `MediaSessionService`): background play, notification, headset buttons,
  audio focus. Foreground service type `mediaPlayback`.
- Surah: `full_surah_audio` from `/api/quran/audio/{surah}`. Ayah by ayah: `audio_url` from
  `/api/quran/audio/{surah}/{ayah}` or the `reciter=` parameter of the surah call. Reciters 12 and 13
  have no ayah audio: in the reader they are not offered.
- Downloads go to `filesDir/audio/<reciterId>/`, through WorkManager, to a temporary file renamed at the
  end. A file plays only when its row in `downloads` says complete.

### Prayer times and alerts

- Times come from the month endpoint, saved per day. Plan 14 days ahead; plan again on app start, after
  a change of city, method, madhab or bell, after boot, time, time zone change and app update.
- `SCHEDULE_EXACT_ALARM` with `canScheduleExactAlarms()`; without it `setAndAllowWhileIdle`. Do not use
  `USE_EXACT_ALARM` (Play limits it to alarm and calendar apps).
- A late alert is shown up to 60 minutes late, never after its prayer has ended (Fajr ends at sunrise).
  More than 5 minutes late it says when the prayer began: "Fajr began at 5:38 AM".
- The "now" prayer ends at sunrise for Fajr. After Isha the next one is tomorrow's Fajr, from tomorrow's
  row, never today's time plus a day.
- Qibla is computed on the phone (great circle to 21.4225, 39.8262) and corrected with
  `GeomagneticField` to true north. Bahawalpur must give 261.9 degrees.

### Languages

Eleven, as in the Flutter app, because each has a Quran translation in the API: en (default), ur, ar,
id, tr, bn, fr, de, es, ms, bs. Every new string goes into all eleven files in the same task. Urdu and
Arabic are right to left: check every screen in Urdu. Brand name `translatable="false"`.

### UI

**Design idea:** noor, light. The sky on Home, Prayer, onboarding and the player follows the prayer:
Fajr, Dhuhr, Asr, Maghrib, Isha. It is one custom view, `components/SkyView`, with the five palettes
below and one skyline. Under it (since UI1): white cards with a fine border and a little depth, soft gradient cards for
the texts of the day, colourful tool tiles with pictures of our own, and the eight-point star pattern
(`components/PatternFrame`), always faint and never behind an ayah.

| Sky | top, middle, bottom | far skyline | near skyline | sun |
|---|---|---|---|---|
| Fajr | 1B2358, 6D5596, F0AC95 | 57477F | 231F4D | FFD9B8 |
| Dhuhr | 1F78B8, 5FB0DC, C3E6F2 | 4F95BD | 17587F | FFF3C4 |
| Asr | 2F74A6, 8FB7BD, F2C883 | 6D93A0 | 1D4A5F | FFE9A8 |
| Maghrib | 39265F, B34A74, F59D58 | 7C3A68 | 2C1A47 | FFCF8A |
| Isha | 081029, 13264F, 2B4A78 | 1C3560 | 060D22 | F3EDD2 (moon) |

Share pictures only (`SkyPalette.DHUHR_PICTURE`, `ASR_PICTURE`): Dhuhr 0A4A7A, 0F5A8C, 17699C, skyline 0B3D63 / 06304F;
Asr 1B4F66, 3F6670, 5A4A5E (at 80 %), 7A4A1E, skyline 2D2628 / 1F1A1C. Deep enough for white text without a shade.

Colours (names by role in colors.xml): `brand` 0B5D4B, `brand_soft` E3F1EB, `brand_selected` D8EFE5,
`accent` F0A93B, `accent_soft` FFE6BD, `on_accent_soft` 744700, `screen_background` F4F7F3,
`card_surface` FFFFFF, `text_primary` 12211C, `text_secondary` 5A6A63, `divider` EDF1ED, `ayah_mark`
C98516. Reader pages: light FFFFFF / 12211C, sepia F9F0DB / 3A2C14, dark 0E1A16 / E6EFE9.

- **UI1 tokens:** `brand_bright` 10805F and `brand_deep` 063B30 (brand gradients), `card_stroke`, `card_*` (soft card
  gradients), `tool_*_start` / `tool_*_end` (tiles), `pattern_on_brand`, `pattern_behind_text`, `icon_gold`. Styles
  `Card.Colored`, `ToolTile`. White text on a tile gradient needs 4.5:1 at its lightest end. Entrances only through
  `components/Entrance` (`enter`, `pop`): they obey "remove animations". Pictures are vectors drawn by us: no people or
  living beings, no brand, no photo.
- **Light only**, as every JH app: no `values-night/`. The reader has its own Light / Sepia / Dark page.
- Sizes: `sdp` only, text `ssp` only, no dimens.xml, no raw dp / sp. The prototype's screen is 368 px
  wide: `sdp = round(px * 300 / 368)`. Screen gutter 14sdp.
- Text roles (from AssistiveTouchJHW): inner header 14ssp, tab title 17, big heading 17-20, card / row
  title 12-13, body 10-12, caption 8-9 (never below 8), buttons 14. Home countdown 36. Arabic in the
  reader is the user's own size.
- Fonts in res/font, one file per weight, named on every TextView: Manrope (interface), Amiri Quran
  (Uthmani ayahs only), Amiri (other Arabic), Noto Naskh Arabic (the 99 Names: Amiri's marks float above large letters), Noto Nastaliq Urdu (Urdu text), IndoPak font: see
  docs/release-checklist.md. Ayah text goes to a TextView only through `utils/AyahText` and gets its size
  from `setAyahSize` (room for the marks); never justified, letter-spaced, hyphenated or cut. Nastaliq is tall: line height at least 2.1 times the text size.
- `start` / `end` only. Ayahs, duas and hadith Arabic: `textDirection="rtl"`. Urdu translation rtl,
  others by their own language.
- Shared `view_inner_header` + `view_back_button`; `AppDialog` for every dialog; cards are
  `MaterialCardView` radius 16sdp; touch targets 48dp; ripple on everything clickable; portrait only.
- No hardcoded text or hex. Prefixes `shape_` `img_` `ic_` `anim_`. Font scale pinned to 1.0.
- Every state is built: loading, empty, error, no internet, permission denied.

**Verification before reporting:** build, install by serial on an emulator, screenshot every new state,
compare with the prototype, check in Urdu (right to left) and once on an API 26 emulator, with the phone
in dark mode too. List every difference with its reason.

### Device testing

Never run `./gradlew installDebug`, `connectedCheck` or anything that installs on every connected device.
Build with `./gradlew :app:assembleDebug` and install by serial on an emulator. The owner's phone is used
only when asked in that same message. Read a device setting before changing it and put it back.

### Logging and commits

`android.util.Log` with a private `TAG` per class, network logs in debug builds only. Commit messages:
short and plain, no mention of Claude or AI, no trailers.

### Firebase, ads, in-app update, Rate Us, in-app purchase

- **Firebase:** Analytics and Crashlytics since F1b (project noor-e-quran-d5e6c; collection on in release builds only
  through the `FIREBASE_COLLECTION` placeholder), Remote Config since UI1 for the ads JSON, Cloud Messaging since 21 Dec 2026.
  Only `analytics/AppAnalytics`, `ads/RemoteConfigManager` and `presentation/service/AppMessagingService` import Firebase. Events, parameters and screens are fixed enums in
  `analytics/AnalyticsEvent`; values are numbers or from fixed lists. Never send location, city, searches, zakat figures,
  own dhikr texts or what someone saved; AppAnalyticsTest checks it. A new event or parameter goes into that test and
  into release-checklist items 9 and 10 and docs/FirebaseEvents.md.
- **Push messages:** channel `general` (`GeneralNotifications`), apart from the prayer alerts' `prayer`. Nothing of a
  message is stored or logged; the token goes to Logcat in debug builds only.
- **Ads (since UI1):** `ads/` is the package shared by the JH apps, copied from All Media Player: do not change it for
  this app alone. Ours are `ads/AppAds.kt` (Remote Config parameter `NoorQuranAds`, debug `NoorQuranAdsDebug`, default
  JSON) and `presentation/ads/ScreenAds.kt` (the app's rules, `AdPlace`). docs/NoorQuranAds.json is the console's value,
  the same keys as the default (AdPlacesTest). The ids are the marketer's; debug builds always ask for Google's test ads: release-checklist item 9b.
- **Placement, as in the other JH apps:** the top slot is fixed above the app bar and the bottom slot fixed at the
  screen's end, both in `components/AdFrame`, never inside the scroll. Only a mid slot scrolls. The top ad lies over the
  screen's own ground: sky and header go on behind it up to the edge, never a strip of another colour. Every ad screen has top
  and bottom keys. Ad ids are the reference's list: only splash, language and onboarding have their own, every other
  screen shares `admob_app_*_id`; no new id per screen. AdPlacesTest checks all of it.
- **Launch screens:** Back never closes the app on Splash, Language, Onboarding and Location; Skip is hidden on the last
  page.
- **No ad on or over, ever:** Reader, Tafsir, Word by word, Translations, Search, Duas and Dua, Hadith, 99 Names and
  Name, Tasbeeh, Qibla, Player, Reciter, Share as picture. No slot in the Quran, Prayer and Listen tabs either. They are
  `ScreenAds.NO_ADS_OVER`; a new screen of worship goes into it. Never an interstitial on the way to one of them.
- No ad of any kind while a recitation plays, and no app open ad within an hour of a prayer alert. Screens go through
  `ScreenAds` (`slots`, `forward`, `back`), never straight to `AdsController`; only the splash, language and onboarding do.
- **In-app update:** `components/InAppUpdateManager` from MainActivity, `in_app_update_type` (0 off, 1 flexible, 2 immediate).
- **Rate Us:** `utils/RateUsPrompt` (the rules, unit tested), `utils/RateUs`, `components/RateUsHost`. A success is a daily
  goal reached, a download done, a picture shared or saved. The sheet comes over Home only, never while a recitation
  plays or within an hour of a prayer alert. Keys `is_show_rate_us_auto`, `rate_us_after_count`, `is_show_rate_us_on_exit`.
  These keys and the update's sit in the ads JSON, but `all_ads_on` does not touch them.
- **First run:** no language has the tick and Done waits for a choice.
- **Not now:** in-app purchase. No dependency and no flag for it until the owner asks.

### Git

Repository: https://github.com/usamayamin26-maker/Islamic-App-Amir.git (origin), branch `main`, since F1a. Commit and
push only when a prompt asks; never force-push. Never commit keystores, keystore.properties, local.properties, APK/AAB,
build folders, "Claude outputs/", docs/last-prompt-result.md or .claude/.

---

## This app's differences from the reference below

The next section is LanguageTranslatorJHW's, copied as-is. Where it names the translator's own features
(dictionary, AI chat, tokens, TranslationRepository, its Room table), the rules above win. Differences:

- `ApiData` has `success`, `data`, `error`, `message` (docs/api.md), not `status`.
- The repeated `when (response)` is one shared `ApiResult<ApiData<T>>.unwrap()`.
- A Failure carries a code, never an exception text or the API's English sentence.
- Timeouts: connect 20 s, socket 30 s, request 45 s.
- No Authorization header and no SessionManager: the API has no sign-in and we send no key.

---

## Reference implementation — network layer, repository and ViewModel pattern

This is the canonical code every project of ours follows. Copy it as-is; the only Android
adaptations allowed are: Ktor `OkHttp` engine, `android.util.Log` instead of `println`, and Koin
bindings.
Do NOT rename methods or classes (`makeNetworkRequest`, `ApiResult.Success/Failure`, `ApiData`).

### data/remote/NetworkUtil.kt
```kotlin
object NetworkUtil {
    const val BASE_URL = "https://example.com" // TODO real backend, if/when one exists
}
```

### data/remote/RequestType.kt
```kotlin
sealed class RequestType(val link: String) {
    data class Get(val url: String) : RequestType(link = url)
    data class Post(val url: String, val body: Any?) : RequestType(link = url)
    data class Delete(val url: String) : RequestType(link = url)
    data class DeleteWithBody(val url: String, val body: Any?) : RequestType(link = url)
    data class UploadFile(
        val url: String,
        val fileBytes: ByteArray,
        val fileName: String,
        val fileParamName: String = "file",
        val formData: Map<String, String> = emptyMap()
    ) : RequestType(link = url)
    data class Multipart(
        val url: String,
        val fields: Map<String, String>,
        val files: Map<String, Pair<ByteArray, String>?> = emptyMap()
    ) : RequestType(link = url)
}
```

### data/remote/SessionManager.kt
```kotlin
sealed interface SessionEvent {
    data object Unauthorized : SessionEvent
}

class SessionManager {
    private val _events = MutableSharedFlow<SessionEvent>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val events = _events.asSharedFlow()

    private var alreadyTriggered = false

    suspend fun notifyUnauthorized() {
        if (alreadyTriggered) return
        alreadyTriggered = true
        _events.emit(SessionEvent.Unauthorized)
    }

    fun reset() {
        alreadyTriggered = false
    }
}
```

### data/remote/ApiData.kt
```kotlin
@Serializable
data class ApiData<T : Any>(
    val status: Boolean = false,
    val message: String = "",
    val data: T? = null,
)
```

### data/remote/ApiResult.kt
```kotlin
sealed class ApiResult<T>(
    val data: T? = null,
    val message: String? = null,
) {
    class Success<T>(data: T) : ApiResult<T>(data = data)
    class Failure<T>(message: String) : ApiResult<T>(message = message)
}
```

### data/remote/NetworkClient.kt
```kotlin
class NetworkClient(val sessionManager: SessionManager) {
    val httpClient = HttpClient {
        install(ContentNegotiation) {
            json(SerializingHelper.getJson())
        }
        val timeOut = 600_000L
        install(HttpTimeout) {
            requestTimeoutMillis = timeOut
            connectTimeoutMillis = timeOut
            socketTimeoutMillis = timeOut
        }
    }
    suspend inline fun <reified T> makeNetworkRequest(
        requestType: RequestType,
        headers: Map<String, String>? = null,
    ): ApiResult<T> {
        return withContext(Dispatchers.Default) {
            try {
                logIt("----------------------------------------------")
                logIt("Network Hit Url : ${requestType.link}")
                logIt("Network Hit Headers : $headers")
                val httpResponse = requestType.getHttpBuilder(headers)
                val statusCode = httpResponse.status.value
                val response: String = httpResponse.body()
                val newResponse: T = if (T::class == String::class) {
                    response as T
                } else {
                    SerializingHelper.getJson().decodeFromString(response)
                }
                logIt("Network Response-1:$response")
                logIt("Network Response-2:$newResponse")
                if (statusCode == 401) sessionManager.notifyUnauthorized()
                ApiResult.Success(newResponse)
            } catch (e: ClientRequestException) {
                val status = e.response.status.value
                if (status == 401) sessionManager.notifyUnauthorized()
                logEx("ClientRequestException: Status: ${e.response.status} Message: ${e.message}")
                ApiResult.Failure(e.message)
            } catch (e: ServerResponseException) {
                logEx("ServerResponseException:Status: ${e.response.status} Message: ${e.message}")
                ApiResult.Failure(e.message)
            } catch (e: Exception) {
                logEx("Network Exception:${e.message}")
                ApiResult.Failure(e.message ?: "Unknown error")
            }
        }
    }
    suspend fun RequestType.getHttpBuilder(
        headers: Map<String, String>? = null
    ): HttpResponse {
        return when (this) {
            is RequestType.Get -> {
                httpClient.get(url) {
                    headers?.forEach {
                        header(it.key, it.value)
                    }
                }
            }
            is RequestType.Post -> {
                httpClient.post(url) {
                    header("Content-Type", "application/json")
                    headers?.forEach {
                        header(it.key, it.value)
                    }
                    setBody((this@getHttpBuilder).body)
                }
            }
            is RequestType.Delete -> {
                httpClient.delete(url) {
                    headers?.forEach {
                        header(it.key, it.value)
                    }
                }
            }
            is RequestType.DeleteWithBody -> {
                httpClient.delete(url) {
                    header("Content-Type", "application/json")
                    headers?.forEach {
                        header(it.key, it.value)
                    }
                    setBody((this@getHttpBuilder).body)
                }
            }
            is RequestType.UploadFile -> {
                httpClient.post(url) {
                    headers?.forEach {
                        header(it.key, it.value)
                    }
                    setBody(
                        MultiPartFormDataContent(
                            formData {
                                append(
                                    key = fileParamName,
                                    value = fileBytes,
                                    headers = Headers.build {
                                        append(
                                            "Content-Disposition",
                                            "form-data; name=\"$fileParamName\"; filename=\"$fileName\""
                                        )
                                        append("Content-Type", "application/octet-stream")
                                    }
                                )
                                formData.forEach { (key, value) ->
                                    append(key, value)
                                }
                            }
                        ))
                }
            }
            is RequestType.Multipart -> {
                httpClient.post(url) {
                    headers?.forEach {
                        header(it.key, it.value)
                    }
                    setBody(
                        MultiPartFormDataContent(
                            formData {
                                fields.forEach { (key, value) ->
                                    append(key, value)
                                }
                                files.forEach { (key, pair) ->
                                    pair?.let { (bytes, name) ->
                                        append(
                                            key = key,
                                            value = bytes,
                                            headers = Headers.build {
                                                append(
                                                    "Content-Disposition",
                                                    "form-data; name=\"$key\"; filename=\"$name\""
                                                )
                                                append("Content-Type", "application/octet-stream")
                                            }
                                        )
                                    }
                                }
                            }
                        )
                    )
                }
            }
        }
    }
    fun logIt(msg: String) {
        println("[NetworkClient] $msg")
    }
    fun logEx(msg: String) {
        println("[NetworkClient ERROR] $msg")
    }
}
```

### Repository pattern — domain/repository (interface) + data/repository (Imp)
```kotlin
interface SubResidentRepository {
    suspend fun getAllSubResidents(token: String): ApiResult<List<SubResident>>
    suspend fun addSubResident(token: String, subResident: SubResidentRequest): ApiResult<SubResident>
}

class SubResidentRepositoryImp(private val networkClient: NetworkClient) : SubResidentRepository {

    override suspend fun getAllSubResidents(token: String): ApiResult<List<SubResident>> {
        val url = "${NetworkUtil.BASE_URL}/api/manager/sub-residents"
        val header = mapOf("Authorization" to "Bearer $token")

        val response = networkClient.makeNetworkRequest<ApiData<List<SubResident>>>(
            requestType = RequestType.Get(url), headers = header
        )

        return when (response) {
            is ApiResult.Failure -> ApiResult.Failure(response.message ?: "Something went wrong")
            is ApiResult.Success -> {
                response.data?.let {
                    if (it.status) {
                        val data = it.data ?: return ApiResult.Failure("No data received, try again")
                        ApiResult.Success(data)
                    } else {
                        ApiResult.Failure(it.message)
                    }
                } ?: ApiResult.Failure("No data received, try again")
            }
        }
    }

    override suspend fun addSubResident(token: String, subResident: SubResidentRequest): ApiResult<SubResident> {
        val url = "${NetworkUtil.BASE_URL}/api/manager/sub-residents"
        val header = mapOf("Authorization" to "Bearer $token")

        val response = networkClient.makeNetworkRequest<ApiData<SubResident>>(
            requestType = RequestType.Post(url, subResident), headers = header
        )

        return when (response) {
            is ApiResult.Failure -> ApiResult.Failure(response.message ?: "Something went wrong")
            is ApiResult.Success -> {
                response.data?.let {
                    if (it.status) {
                        val data = it.data ?: return ApiResult.Failure("No data received, try again")
                        ApiResult.Success(data)
                    } else {
                        ApiResult.Failure(it.message)
                    }
                } ?: ApiResult.Failure("No data received, try again")
            }
        }
    }
}
```
The repeated `when (response)` unwrap may be extracted into a shared helper
(e.g. `ApiResult<ApiData<T>>.unwrap()`) — behaviour must stay identical.

`data/remote/` holds the code above, copied as-is (OkHttp engine, android.util.Log). The one intended
difference: `NetworkClient` logs only when `BuildConfig.DEBUG` (`logIt` / `logEx` return at once in
release), because URLs, headers and bodies carry the user's text (dictionary words, chat messages) and
the backend token. A release build logs nothing from it. `NetworkUtil.BASE_URL`
is the AI chat backend (see "AI chat" in "Project guidelines").

Repositories that wrap a library module or a DAO (Data Access Object) follow the same shape and
return `ApiResult<T>` too:

```kotlin
interface TranslationRepository {
    suspend fun translate(text: String, from: String, to: String): ApiResult<String>
}

class TranslationRepositoryImp(
    private val translator: ai.jhw.translator.domain.repository.TranslatorRepository,
) : TranslationRepository {

    override suspend fun translate(text: String, from: String, to: String): ApiResult<String> =
        when (val result = translator.translate(text, from, to)) {
            is TranslationResult.Success -> ApiResult.Success(result.text)
            is TranslationResult.Failure -> ApiResult.Failure(result.reason.name)
        }
}
```

The activity maps the failure (`EMPTY_TEXT`, `NO_INTERNET`, `SERVICE_UNAVAILABLE`) to a string
resource; the module never returns text the user reads.

`ApiResult` lives in `data/remote/ApiResult.kt`.

### Room — data/local

```kotlin
@Entity(tableName = "saved_translations")
data class SavedTranslationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceText: String,
    val translatedText: String,
    val sourceLanguage: String,
    val targetLanguage: String,
    val createdAt: Long,
)

@Dao
interface SavedTranslationDao {
    @Query("SELECT * FROM saved_translations ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SavedTranslationEntity>>

    @Upsert
    suspend fun upsert(item: SavedTranslationEntity)
}

@Database(entities = [SavedTranslationEntity::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun savedTranslationDao(): SavedTranslationDao
}
```

The database and every DAO are `single { }` in `SharedModule`. DAOs are used by repositories only,
never by a ViewModel or an activity.

### ViewModel pattern — domain/view_models
```kotlin
data class SubResidentListUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val subResidentList: List<SubResident> = emptyList(),
)

class SubResidentListViewModel(
    private val repository: SubResidentRepository,
    private val sharedPref: SharedPref,
) : ViewModel() {

    private val _state = MutableStateFlow(SubResidentListUiState())
    val state = _state.asStateFlow()

    private var job: Job? = null

    init {
        getAllSubResidents()
    }

    fun getAllSubResidents() {
        job?.cancel()
        job = viewModelScope.launch {
            _state.value = state.value.copy(isLoading = true)
            val result = repository.getAllSubResidents(sharedPref.token)
            _state.value = state.value.copy(
                isLoading = false,
                error = result.message,
                subResidentList = result.data ?: emptyList()
            )
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }
}
```
One-shot effects (toast, navigation, copy to clipboard) go through a
`SharedFlow<XUiEvent>` next to the state; activities collect both with `repeatOnLifecycle(STARTED)`.
