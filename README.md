# Etmal

**An analog 24-hour clock widget for Android.** Midnight at the bottom, noon at the top, one turn of the hand per day. The dial is light by day and dark by night, following the real position of the sun at a place you choose.

*Deutsch: [README.de.md](README.de.md)*

<p>
  <img src="docs/images/dial-winter.png" width="240" alt="Etmal dial in winter at 14:30: light upper half for daytime, dark lower half for night">
  <img src="docs/images/dial-time-date.png" width="240" alt="Etmal dial with digital time and date">
  <img src="docs/images/dial-yellow.png" width="240" alt="Etmal dial with a yellow accent color and outline">
</p>

*Etmal* is a nautical term for a period of 24 hours.

## Features

- **24-hour dial:** a single hand that turns once a day, which makes it easy to see how much of the day is left.
- **Daylight on the dial:** sunrise, sunset and twilight for one of about 60 cities or your own coordinates. The calculation runs on the device. A classic dial without the sun is available too.
- **Your style:** accent color (palette, color picker or hex code), outline for weak contrasts, rim marker for the exact time, hand color.
- **Text areas:** your own lettering, the digital time or the date. They can move out of the hand's way.
- **Tap zones:** tapping the upper or lower half opens your clock app, calendar or any other app.
- **Live preview** while you configure the widget, with a magnifier for the details.
- **Resizable**, works on the lock screen where the launcher supports it, light and dark settings page.
- English and German, follows the phone or can be switched in the app.

## Privacy

Etmal collects no data. It has no internet access and does not ask for your location. All settings stay on your device.

## Install

1. Download `etmal-<version>.apk` from [Releases](https://github.com/betuloO/etmal/releases) on your phone and open it. Android will ask you to allow installing apps from your browser or file manager.
2. Long-press the home screen, choose **Widgets** and drag **Etmal** onto the home screen. Choose your settings and tap **Done**.
3. Open the **Etmal** app once and allow **Alarms & reminders**. Without this permission Android may update the widget only every 10 minutes or so.

Requires Android 8.0 or newer.

**Battery savers:** some phones stop apps in the background, which freezes the widget. If that happens, set Etmal's battery usage to "Unrestricted" (the Etmal app has a button for this). On Samsung phones, also add Etmal to "Never sleeping apps".

### Permissions

| Permission | Why |
|---|---|
| Alarms & reminders (`SCHEDULE_EXACT_ALARM`) | to move the hand at every full minute |
| Run at startup (`RECEIVE_BOOT_COMPLETED`) | to restart the minute tick after a reboot |

## Settings

<img src="docs/images/settings.png" width="300" align="right" alt="Settings page with preview and magnifier">

- **Sun position:** off (classic dial), a city, or your own coordinates such as `48.8584, 2.2945`. Give them a name and the place stays in the list for all widgets (and can be removed again). New widgets start with a city in your time zone, if the list has one.
- **Display top / bottom:** off, lettering (up to 8 characters), time or date. Option: the display avoids the hand.
- **Rim marker:** line, dot, triangle or off, in sizes from 0.5× to 2×.
- **Outline:** auto (only on weak contrast), on or off, with adjustable width.
- **Accent color:** 10 palette colors, up to 4 custom colors, or a hex code. The page warns if the contrast is weak.
- **Hand color:** from white to the accent color.
- **Tap:** upper and lower half separately.

<br clear="right">

## Build from source

You need JDK 17 and the Android SDK (platform 34).

```sh
./gradlew testDebugUnitTest assembleDebug
```

The APK ends up in `app/build/outputs/apk/debug/`. See [docs/OVERVIEW.md](docs/OVERVIEW.md) for the code structure, signing, tests and the helper script `tools/build_apk.py`.

## License

Copyright © 2026 betuloO

Etmal is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version. See [LICENSE](LICENSE).
