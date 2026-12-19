# Changelog

All notable changes to Etmal are listed here. The format follows
[Keep a Changelog](https://keepachangelog.com/), and versions follow
[Semantic Versioning](https://semver.org/).

## [Unreleased]

## [1.1.0] - 2026-12-19

### Added

- World clock: the new option "Show the time of this place" makes the hand, the digital time and the date
  follow the time zone of the widget's place instead of the phone, including that place's daylight saving
  time. Your own coordinates and saved places get a time zone to choose; the zone of the nearest city is
  suggested. The option is off by default, so existing widgets look the same after the update.

## [1.0.0] - 2026-12-19

First public release.

- Analog 24-hour dial: midnight at the bottom, noon at the top, one turn of the hand per day.
- Light and dark parts of the dial follow sunrise, sunset and nautical twilight at one of about
  60 cities or at your own coordinates, calculated on the device. Classic dial without the sun.
- Accent color from a palette, a color picker or a hex code, with a warning on weak contrast;
  automatic outline, rim marker, hand color.
- Text areas with your own lettering, the time or the date; they can move out of the hand's way.
- Tap zones for the upper and lower half: clock app, calendar or any app.
- Settings page with live preview and magnifier, light and dark.
- Minute-accurate updates with the "Alarms & reminders" permission; keeps running after a reboot.
- English and German, switchable in the app.

[Unreleased]: https://github.com/betuloO/etmal/compare/v1.1.0...HEAD
[1.1.0]: https://github.com/betuloO/etmal/compare/v1.0.0...v1.1.0
[1.0.0]: https://github.com/betuloO/etmal/releases/tag/v1.0.0
