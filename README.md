# Etmal

[![CI](https://github.com/betuloO/etmal/actions/workflows/ci.yml/badge.svg)](https://github.com/betuloO/etmal/actions/workflows/ci.yml)
[![License: GPL v3](https://img.shields.io/badge/license-GPLv3-blue.svg)](LICENSE)

**An analog 24-hour clock widget for Android.** Midnight at the bottom, noon at the top, one turn of the hand per day. The dial is light by day and dark by night, following the real position of the sun at a place you choose.

<p>
  <img src="docs/images/dial-winter.png" width="240" alt="Etmal dial in winter at 14:30: light upper half for daytime, dark lower half for night">
  <img src="docs/images/dial-time-date.png" width="240" alt="Etmal dial with digital time and date">
  <img src="docs/images/dial-dark-red.png" width="240" alt="Etmal dial with a dark red accent color, outline and a tinted hand">
</p>

*Etmal* is a nautical term for the distance a ship covers in 24 hours, traditionally measured from noon to noon.

## Features

- **24-hour dial:** a single hand that turns once a day, which makes it easy to see how much of the day is left.
- **Daylight on the dial:** sunrise, sunset and twilight for one of about 60 cities or your own coordinates. The calculation runs on the device. A classic dial without the sun is available too.
- **World clock:** a widget can show the time of its place instead of the phone's time, with that place's daylight saving time.
- **Your style:** accent color (palette, color picker or hex code), outline for weak contrasts, rim marker for the exact time, hand color.
- **Text areas:** your own lettering, the digital time or the date. They can move out of the hand's way.
- **Tap zones:** tapping the upper or lower half opens your clock app, calendar or any other app.
- **Live preview** while you configure the widget, with a magnifier for the details.
- **Resizable**, works on the lock screen where the launcher supports it, light and dark settings page.
- English and German, follows the phone or can be switched in the app.

## Privacy

Etmal collects no data. It has no internet access and does not ask for your location. All settings stay on your device.

## Install

Requires Android 8.0 or newer.

1. On your phone, open the [latest release](https://github.com/betuloO/etmal/releases/latest) and download `etmal-<version>.apk` (for example `etmal-1.0.0.apk`) under **Assets**. Open the downloaded file. Android asks you once to allow installing apps from your browser or file manager.
2. Long-press the home screen, choose **Widgets** and drag **Etmal** onto the home screen. Choose your settings and tap **Done**.
3. Open the **Etmal** app once and allow **Alarms & reminders**. Without this permission Android may update the widget only every 10 minutes or so.

**Updating:** install the newer APK over the old one. Your settings are kept.

**Battery savers:** some phones stop apps in the background, which freezes the widget. If that happens, set Etmal's battery usage to "Unrestricted" (the Etmal app has a button for this). On Samsung phones, also add Etmal to "Never sleeping apps".

### Permissions

| Permission | Why |
|---|---|
| Alarms & reminders (`SCHEDULE_EXACT_ALARM`) | to move the hand at every full minute |
| Run at startup (`RECEIVE_BOOT_COMPLETED`) | to restart the minute tick after a reboot |

## Settings

<img src="docs/images/settings.png" width="300" align="right" alt="Settings page with preview and magnifier">

- **Sun position:** off (classic dial), a city, or your own coordinates such as `48.8584, 2.2945`. Give them a name and the place stays in the list for all widgets (and can be removed again). New widgets start with a city in your time zone, if the list has one.
- **Time of the place:** by default the place only sets day and night, and the hand, time and date follow your phone's clock: a widget set to Chicago shows when it is light in Chicago in your local time. Tick **Show the time of this place** and the whole widget shows Chicago's time instead, including its own daylight saving time, which makes a stack of widgets a world clock. Your own coordinates get a time zone to choose; the zone of the nearest city is suggested.
- **Display top / bottom:** off, lettering (up to 8 characters), time or date. Option: the display avoids the hand.
- **Rim marker:** line, dot, triangle or off, in sizes from 0.5× to 2×.
- **Outline:** auto (only on weak contrast), on or off, with adjustable width.
- **Accent color:** 10 palette colors, up to 4 custom colors, or a hex code. The page warns if the contrast is weak.
- **Hand color:** from white to the accent color.
- **Tap:** upper and lower half separately.

<br clear="right">

## Building from source (for developers)

Etmal is a plain Kotlin Android app without libraries beyond the Android framework. You build it with the Gradle wrapper that is part of the repository; Android Studio is optional.

### 1. Prerequisites

| What | Version | Check |
|---|---|---|
| JDK | 17 (e.g. [Eclipse Temurin](https://adoptium.net/temurin/releases/?version=17)) | `java -version` shows `17.x` |
| Android SDK | platform `android-34`, build tools `34.0.0` | the folder `platforms/android-34` exists in the SDK folder |
| Git | any | `git --version` |
| Python (optional) | 3.8 or newer, only for `tools/build_apk.py` | `python --version` (Windows: `py --version`) |

**Getting the Android SDK:** the easiest way is [Android Studio](https://developer.android.com/studio): it installs the SDK (on Windows to `%LOCALAPPDATA%\Android\Sdk`) and its SDK Manager adds *Android 14.0 (API 34)*. Without Android Studio, download the *command line tools only* from the same page, unpack them to `<sdk>/cmdline-tools/latest/` and run (`sdkmanager` is in `<sdk>/cmdline-tools/latest/bin/`):

```sh
sdkmanager "platforms;android-34" "build-tools;34.0.0" "platform-tools"
sdkmanager --licenses
```

### 2. Get the code

```sh
git clone https://github.com/betuloO/etmal.git
cd etmal
```

### 3. Tell Gradle where the SDK is

Either set the environment variable `ANDROID_HOME` to the SDK folder, or create a file `local.properties` in the project folder (it is git-ignored):

```properties
# Windows: colons and backslashes must be escaped
sdk.dir=C\:\\Users\\you\\AppData\\Local\\Android\\Sdk
# macOS / Linux
# sdk.dir=/home/you/Android/Sdk
```

Android Studio creates this file for you when you open the project.

### 4. Build and test

Windows (PowerShell):

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

macOS / Linux:

```sh
./gradlew testDebugUnitTest assembleDebug
```

The first run downloads Gradle and the build dependencies and takes a few minutes. The APK ends up in `app/build/outputs/apk/debug/app-debug.apk`.

### 5. Run it

Connect a phone with USB debugging enabled (or start an emulator from Android Studio) and run `.\gradlew.bat installDebug` (Windows) or `./gradlew installDebug`. Then add the widget as described under [Install](#install).

### Commands

On Windows write `.\gradlew.bat` instead of `./gradlew`.

| Task | Command |
|---|---|
| Run the tests (unit and Robolectric) | `./gradlew testDebugUnitTest` |
| Lint (Android Lint) | `./gradlew lintDebug` |
| Build a debug APK | `./gradlew assembleDebug` |
| Install the debug APK on a connected phone or emulator | `./gradlew installDebug` |
| Everything CI runs | `./gradlew lintDebug testDebugUnitTest assembleDebug` |
| Tests + debug APK, copied to `dist/` | `python tools/build_apk.py` |
| Signed release APK `dist/etmal-<version>.apk` | `python tools/build_apk.py --release` |

Reports: tests in `app/build/reports/tests/`, lint in `app/build/reports/lint-results-debug.html`, images of the render tests in `app/build/renders/`.

### Common pitfalls

- **`SDK location not found`:** step 3 is missing, or `sdk.dir` in `local.properties` is not escaped (`C\:\\...`).
- **`Android Gradle plugin requires Java 17`** or `Unsupported class file major version`: Gradle uses another JDK. Check `java -version` and set `JAVA_HOME` to the JDK 17 folder, then open a new terminal.
- **`gradlew` is not recognized (PowerShell):** PowerShell does not run programs from the current folder by name. Write `.\gradlew.bat`.
- **`Failed to install the following Android SDK packages ... licences have not been accepted`:** run `sdkmanager --licenses` and accept them.
- **`python` opens the Microsoft Store (Windows):** use the Python launcher `py tools/build_apk.py`, or turn off the `python.exe` app execution alias in the Windows settings.
- **`INSTALL_FAILED_UPDATE_INCOMPATIBLE` / "App not installed":** a debug build is signed with a different key than the release from GitHub, so it cannot replace it. Uninstall Etmal first (this deletes its widget settings) or test on an emulator.
- **Release build is unsigned:** `assembleRelease` signs only when the signing file exists, see [docs/OVERVIEW.md](docs/OVERVIEW.md#signing).

### Project structure

```
app/src/main/java/io/github/betuloo/etmal/   app code (Kotlin)
app/src/main/res/                            layouts, texts (values/ = English, values-de/ = German), icons
app/src/test/                                unit and Robolectric tests
docs/                                        developer overview and README images
licenses/                                    license texts of bundled third-party code
tools/build_apk.py                           build helper (debug or signed release APK into dist/)
.github/workflows/ci.yml                     CI: lint, tests, debug APK as download
```

[docs/OVERVIEW.md](docs/OVERVIEW.md) explains every source file, the update flow, the non-obvious behavior, signing and the tests. Want to help? See [CONTRIBUTING.md](CONTRIBUTING.md). Changes per version: [CHANGELOG.md](CHANGELOG.md).

## License

Copyright © 2026 betuloO

Etmal is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version. See [LICENSE](LICENSE).

The app includes the Kotlin standard library (Apache License 2.0), see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
