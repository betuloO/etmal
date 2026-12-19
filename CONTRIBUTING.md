# Contributing to Etmal

Thanks for your interest! Bug reports, ideas and pull requests are welcome.

## Reporting bugs and ideas

Open a [GitHub issue](https://github.com/betuloO/etmal/issues). For bugs, please include your phone
model, the Android version, the Etmal version (shown in the Etmal app), what you did, what you
expected and what happened instead. A screenshot of the widget often helps.

## Setting up

Follow [Building from source](README.md#building-from-source-for-developers) in the README:
JDK 17, the Android SDK (platform 34), then `./gradlew testDebugUnitTest assembleDebug`
(Windows: `.\gradlew.bat ...`). [docs/OVERVIEW.md](docs/OVERVIEW.md) explains the code.

## Making a change

1. Fork the repository (or, as a maintainer, create a branch) and make your change on a branch.
2. Keep it focused: one fix or feature per pull request.
3. Before opening the pull request, run:
   ```
   ./gradlew lintDebug testDebugUnitTest assembleDebug
   ```
   CI runs the same for every pull request and offers the debug APK and the test images as downloads.
4. If you changed the look, check the images in `app/build/renders/`.
5. Add an entry to the "Unreleased" section of [CHANGELOG.md](CHANGELOG.md) if users will notice
   the change.
6. Open the pull request against `main` and describe what you changed and how you tested it.

## Guidelines

- **English** for code, comments and commit messages.
- **UI texts** never go directly into the code. Add them to `app/src/main/res/values/strings.xml`
  (English, the default) and `app/src/main/res/values-de/strings.xml` (German), with the same
  placeholders (`%s`, `%d`, ...). City names go into `cities.xml` in the same folders. Android Lint
  reports texts that are missing in one of the languages. If you don't speak German, add the
  English text to both files and mention it in the pull request.
- **Logic without Android** belongs in `ClockMath.kt`, `SunMath.kt` or `Cities.kt`, so it can be
  tested quickly. Changes there come with a test in `app/src/test/`. Changes to the widget or the
  settings page are tested with Robolectric (see the existing tests).
- **Saved settings:** users' widgets keep their settings across updates. New settings get a default
  in `WidgetPrefs.load`. Never rename or remove an existing key or file name without code that takes
  over the old values; `WidgetPrefsCompatTest` guards the stored format.
- **Privacy:** Etmal has no internet permission and does not use the location. Please keep it that way.
- **No new libraries** without discussing it in an issue first. Etmal deliberately uses only the
  Android framework.
- **Keep it small and simple.** Larger features are best discussed in an issue first.

## Tests and your real phone

The tests run on your computer in a simulated Android (Robolectric); they never touch a phone. To
try a change on a real device, prefer an emulator. A debug build cannot be installed over the
release version from GitHub (different signing key); you would have to uninstall Etmal first, which
deletes its widget settings.

## Releasing (maintainers)

1. On a branch, increase `versionCode` (by 1) and `versionName` in `app/build.gradle.kts`, and move
   the "Unreleased" changelog entries under the new version with today's date. Add a short note for
   app stores in `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` and `de-DE/` (at most
   500 characters; a test checks that it exists). Merge this into `main` via a pull request.
2. On the updated `main`, build the signed release APK:
   ```
   python tools/build_apk.py --release
   ```
   This runs the tests and creates `dist/etmal-X.Y.Z.apk`, signed with the release key (see
   [Signing](docs/OVERVIEW.md#signing)), and prints its SHA-256 checksum.
3. Create a GitHub release with the tag `vX.Y.Z` on `main`, paste the changelog entries and the
   SHA-256 checksum as release notes and attach `etmal-X.Y.Z.apk`.
4. Never replace the files of a published release. If something is wrong, publish a new version.
