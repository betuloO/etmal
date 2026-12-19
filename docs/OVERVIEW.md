# Developer overview

Etmal is an Android home screen widget written in Kotlin, with no libraries beyond the Android framework.
Package `io.github.betuloo.etmal` · minimum Android 8.0 (API 26) · target API 34.

## 1. Layout of the repository

```
app/
├─ build.gradle.kts                 version, SDK levels, signing, test setup
└─ src/
   ├─ main/
   │  ├─ AndroidManifest.xml        widget receiver, settings page, start page, permissions
   │  ├─ java/io/github/betuloo/etmal/   all code (see section 2)
   │  └─ res/
   │     ├─ layout/widget_clock.xml       widget layout: one image and two invisible tap areas
   │     ├─ xml/clock_widget_info.xml     widget properties (size, update period, settings page)
   │     ├─ values/strings.xml            English texts (default)
   │     ├─ values/cities.xml             city names
   │     ├─ values-de/                    German texts and city names that differ from English
   │     ├─ values(-night)/theme*.xml     light/dark themes of the settings and start pages
   │     └─ mipmap-anydpi/, drawable/     launcher icon (vector)
   └─ test/                         unit and Robolectric tests (see section 6)
docs/                               this overview and the README images
fastlane/metadata/android/          store texts, icon, screenshots and per-version notes (en-US, de-DE) for app stores such as IzzyOnDroid
licenses/                           license texts of bundled third-party code (see THIRD_PARTY_NOTICES.md)
tools/build_apk.py                  build helper (see section 5)
.github/workflows/ci.yml            CI: lint, tests, debug APK and test images as downloads
```

## 2. Code

| File | Purpose |
|---|---|
| `ClockMath.kt` | Pure calculations: hand angle (0:00 at the bottom, 15° per hour), numerals per size, dodge half, color mixing, HSV, WCAG contrast, hex colors, coordinate parsing, custom color queue, time and date formatting. No Android dependencies |
| `SunMath.kt` | Sunrise, sunset and nautical twilight (−12°) after the NOAA formulas, offline, accurate to 1–2 minutes up to about 72° latitude; polar day and night; brightness curve from 0 (black) to 1 (gray) |
| `Cities.kt` | Built-in places with coordinates and IANA time zone. `forZone()` picks the default city for new widgets from the device's time zone (one `primary` city per zone); unknown zone = classic dial. `nearest()` finds the closest city (its zone is the suggestion for custom coordinates) |
| `WorldTime.kt` | Which clock a widget shows: the phone's zone, or the place's zone with "Show the time of this place". Wall clock time (minute, date, offset at noon for the sun times), the zones offered for custom coordinates and their labels. No Android dependencies |
| `DialColors.kt` | Fixed dial colors, default accent (green) and the palette of 10 accent colors |
| `ClockRenderer.kt` | Draws the dial into a bitmap: day/night ring (a `SweepGradient` with one color stop per degree), ticks, numerals, texts, rim marker, outline, hand. `detail` draws only a part of the dial (used for the magnifier) |
| `ClockWidgetProvider.kt` | Widget lifecycle, the minute alarm, tap zones |
| `ConfigActivity.kt` | Settings page shown when a widget is placed (or reconfigured): builds the page with all options, Cancel/Done, keeps unsaved input across rebuilds |
| `PreviewPanel.kt` | Live preview at the top of the settings page: whole dial and the round magnifier |
| `AccentSection.kt` | Accent color part of the settings page: palette and custom color tiles, hex field, contrast warning |
| `TapZoneSection.kt` | Tap zone part of the settings page (action and app per half); list of launchable apps |
| `ColorPickerDialog.kt` | Color picker for custom accent colors |
| `StartActivity.kt` | Page behind the launcher icon: version, last update, status of the exact alarm permission, link to the battery settings. Opening it redraws all widgets |
| `WidgetPrefs.kt` | Settings per widget in `SharedPreferences`, only on the device; custom colors and saved places are shared by all widgets. Also the draft that keeps unsaved input when Android rebuilds the settings page. Since 1.1.0: `ptime_<id>` (time of the place), `tz_<id>` (zone of custom coordinates), saved places as `lat,lon,name` plus a tab and the zone |
| `AppLanguage.kt` | Language chosen on the start page. Android 13+: handed to the system's per-app language (`LocaleManager`); older versions: stored by the app and applied with `wrap()` to activities and widget rendering |
| `Ui.kt` | Small view helpers: tint for radio buttons and check boxes (set on the views, because some vendor dark themes ignore the theme accent), dropdown adapter, listener shortcuts |
| `AppInfo.kt` | Name and version (the version comes from `versionName` in `app/build.gradle.kts`) |

Flow of one update: alarm → `ClockWidgetProvider` → `WidgetPrefs` → `WorldTime` (which zone, wall clock time) → `SunMath` (light/dark) and `ClockMath` (hand) → `ClockRenderer` (bitmap) → `RemoteViews`.

## 3. Behavior worth knowing

- **Minute tick.** One alarm per minute that reschedules itself on every tick (schedule first, then draw, so a drawing error never breaks the chain). With the "Alarms & reminders" permission (`SCHEDULE_EXACT_ALARM`) the alarm is exact (`setExact`, type `RTC`, which does not wake the device). Without it the app falls back to `setWindow`, which Android 12+ stretches to at least 10 minutes. As a safety net, `updatePeriodMillis` (30 minutes) triggers `onUpdate`. Reboot, time and time zone changes, app updates and granting the permission also redraw.
- **Light and dark.** In the morning the ring goes from black (start of nautical twilight) to gray (sunrise), in the evening the other way round. If the sun never reaches −12°, its lowest position is the edge. Polar day: all gray; polar night: all black. Sun times are computed in the wall clock time of the zone the widget shows (the phone's, or the place's), including daylight saving time.
- **World clock.** With "Show the time of this place" everything on the dial uses the place's zone: hand, digital time, date and day/night, so Chicago at 03:00 Berlin time shows 20:00 on the day before. Zones, not fixed offsets, are stored, so each place switches to and from daylight saving time on its own dates (the device's time zone data). Built-in cities bring their zone; custom coordinates and saved places store a chosen one (suggestion: the nearest city's zone, replaced while the user has not picked another). An unknown or missing zone falls back to the phone's time. The minute tick needs no change: all zones change at full minutes.
- **Tap zones.** "Clock app" and "Calendar" start the app that handles the clock or calendar intents, like the launcher would. Asking for a specific page (`SHOW_ALARMS`) is avoided: Samsung's clock refuses it without the `SET_ALARM` permission. The launcher applies updates to the existing layout, so a tap zone set to "Nothing" must be cleared explicitly (`setOnClickPendingIntent(id, null)`).
- **Size.** The dial size comes from the widget's maximum dimensions; a smaller real widget only scales the image down. Bitmaps are capped at 720 px because widget images travel through the binder.
- **Contrast.** One threshold (`ClockMath.LOW_CONTRAST` = 3.0) drives both the warning on the settings page and the automatic outline. All palette colors are above it.
- **Language and date format.** English is the default (`res/values`, declared in `res/resources.properties`); the build generates the locale config for Android 13+ per-app languages. Dates follow the phone's region, not the app language (`AppLanguage.dateLocale()`): en-GB shows 15/12, en-US 12/15, German 15.12.
- **Lock screen.** The widget category includes `keyguard`, and on Android 12+ a placed widget can be reconfigured (`widgetFeatures="reconfigurable"`).
- **Permissions.** `RECEIVE_BOOT_COMPLETED` and `SCHEDULE_EXACT_ALARM`. No internet, no location. The `<queries>` entry in the manifest only lists launchable apps for the tap zone app picker.

## 4. Common changes

| What | Where |
|---|---|
| Dial colors, palette, default accent | `DialColors.kt` |
| Hand shape, numerals, rim marker | `ClockRenderer.kt` |
| Numerals per widget size | `ClockMath.labelStep` |
| Places | `Cities.kt` plus a name in `res/values/cities.xml` (and `values-de/cities.xml` if the German name differs) |
| Texts | `res/values/strings.xml` and `res/values-de/strings.xml` |
| Default lettering, maximum length, number of custom colors | `WidgetPrefs.kt` |
| Version | `versionCode` and `versionName` in `app/build.gradle.kts` |
| Own font | put `etmal_font_regular.ttf` (and optionally `etmal_font_bold.ttf`) into `app/src/main/res/font/`; mind the font's license |

Translations: add a folder `res/values-xx/` with `strings.xml` (and `cities.xml` for names that differ).

## 5. Building

Requirements: JDK 17 and the Android SDK (platform 34). Point Gradle to the SDK with `ANDROID_HOME` or `sdk.dir` in `local.properties`. Step-by-step setup and common pitfalls: [README](../README.md#building-from-source-for-developers).

```sh
./gradlew testDebugUnitTest assembleDebug        # tests + debug APK
./gradlew lintDebug                              # lint
python tools/build_apk.py                        # the same, copies the APK to dist/
python tools/build_apk.py --release              # signed release APK as dist/etmal-<version>.apk (+ SHA-256)
python tools/build_apk.py --install              # also install via adb
```

### Signing

Release builds read `~/.etmal-signing/keystore.properties` (or the file named by the environment variable `ETMAL_SIGNING`):

```properties
storeFile=/path/to/etmal-release.jks
storePassword=...
keyAlias=etmal
keyPassword=...
```

Without that file, `assembleRelease` produces an unsigned APK. The key is never part of the repository (`.gitignore` excludes `*.jks`, `*.keystore` and `keystore.properties`). Keep a backup of the key: updates to an installed app must be signed with the same key.

## 6. Tests

`./gradlew testDebugUnitTest` runs everything. Robolectric simulates Android on the JVM with real (native) graphics.

| File | Checks |
|---|---|
| `ClockMathTest.kt` | hand angle, numerals, colors (hex, HSV, contrast), coordinate input (including N/S/E/W), size, time and date formats |
| `SunMathTest.kt` | sun times (Berlin, Munich, New York, Reykjavik, Sydney, Tromsø), polar day/night, brightness valid worldwide |
| `CitiesTest.kt` | unique keys, valid time zones, longitude plausible for the zone, one primary city per zone |
| `WorldTimeTest.kt` | phone or place zone, fallback, Chicago/Berlin/Sydney daylight saving dates, Tokyo, Kolkata (+5:30), zone list and labels, nearest city |
| `RenderTest.kt` | hand direction, day/night ring, magnifier, place time in `renderNow`; writes an image gallery to `app/build/renders/` (`sheet_*.png` for an overview) |
| `WidgetBehaviorTest.kt` | exact and fallback alarm, tap zones (including clearing), defaults per time zone, world clock and place zones stored, cleanup, palette contrast |
| `AppLanguageTest.kt` | language choice on Android 13+ and on Android 11 (stored and applied by the app) |
| `ConfigActivityTest.kt` | Done saves, Cancel discards, invalid input, rotation and rebuild keep input, saved places (add, remove, cancel), time of the place and zone choice, preview, German UI; writes `settings.png` |
| `StartActivityTest.kt` | writes the start page in light and dark mode to `start_light.png` / `start_night.png` |
| `FastlaneMetadataTest.kt` | a store changelog exists for the current `versionCode` in every language; store text lengths |
| `WidgetPrefsCompatTest.kt` | the stored formats of 1.0.0 and 1.1.0 (file names and keys written out) are still read |

After changes to the look, check the images in `app/build/renders/` (CI offers them as the `widget-renders` download).

The tests run in Robolectric's simulated Android on the computer; they never touch a phone or its data.
