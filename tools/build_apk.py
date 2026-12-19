#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Builds the Etmal APK and puts it into the folder dist/ of the project.

Usage (from anywhere inside the project):
    python tools/build_apk.py                 run the tests, build a debug APK, open dist/
    python tools/build_apk.py --release       run the tests, build the signed release APK
                                              dist/etmal-<version>.apk (the file for GitHub releases)
    python tools/build_apk.py --skip-tests    without tests (faster)
    python tools/build_apk.py --install       also install on a phone connected via USB (adb)
    python tools/build_apk.py --no-open       do not open the folder dist/

Requirements: JDK 17 and the Android SDK (ANDROID_HOME, or sdk.dir in local.properties).
A release build also needs the signing key, see "Signing" in docs/OVERVIEW.md.
Uses only the Python standard library.
"""
import argparse
import hashlib
import os
import re
import shutil
import subprocess
import sys
from datetime import datetime
from pathlib import Path

WIN = os.name == "nt"


def fail(msg):
    print(f"\nERROR: {msg}")
    sys.exit(1)


def find_root():
    """Searches upwards from this script's folder and the current folder for settings.gradle.kts."""
    for start in (Path(__file__).resolve().parent, Path.cwd().resolve()):
        for folder in (start, *start.parents):
            if (folder / "settings.gradle.kts").exists():
                return folder
    return None


ROOT = find_root()
if ROOT is None:
    fail("settings.gradle.kts not found. Run the script inside the project folder.")

DIST = ROOT / "dist"
SIGNING = Path(os.environ.get("ETMAL_SIGNING", Path.home() / ".etmal-signing" / "keystore.properties"))


def run(cmd, env):
    """Runs a command in the project folder and shows its output live."""
    print("\n> " + " ".join(str(c) for c in cmd), flush=True)
    result = subprocess.run([str(c) for c in cmd], cwd=ROOT, env=env)
    if result.returncode != 0:
        fail(f"Command failed (code {result.returncode}). See the messages above.")


def sdk_from_local_properties():
    props = ROOT / "local.properties"
    if not props.exists():
        return None
    m = re.search(r"^sdk\.dir=(.*)$", props.read_text(encoding="utf-8"), re.M)
    return m and m.group(1).strip().replace("\\:", ":").replace("\\\\", "\\")


def prepare_env():
    """Checks Java and the Android SDK and returns the environment for Gradle."""
    env = os.environ.copy()
    sdk = env.get("ANDROID_HOME") or env.get("ANDROID_SDK_ROOT") or sdk_from_local_properties()
    if not sdk:
        fail("Android SDK not found. Set ANDROID_HOME or add sdk.dir to local.properties.")
    if not Path(sdk).is_dir():
        fail(f"SDK folder not found: {sdk}")
    env["ANDROID_HOME"] = sdk
    if not shutil.which("java") and not env.get("JAVA_HOME"):
        fail("Java not found. Install JDK 17.")
    return env


def version_name():
    m = re.search(r'versionName\s*=\s*"([^"]+)"', (ROOT / "app" / "build.gradle.kts").read_text(encoding="utf-8"))
    return m.group(1) if m else "unknown"


def main():
    parser = argparse.ArgumentParser(description="Build the Etmal APK")
    parser.add_argument("--release", action="store_true", help="signed release APK instead of debug")
    parser.add_argument("--skip-tests", action="store_true", help="skip the unit tests")
    parser.add_argument("--install", action="store_true", help="install the APK via adb")
    parser.add_argument("--no-open", action="store_true", help="do not open the folder dist/")
    args = parser.parse_args()

    print(f"Project folder: {ROOT}")
    env = prepare_env()
    wrapper = ROOT / ("gradlew.bat" if WIN else "gradlew")
    if args.release and not SIGNING.exists():
        fail(f"Signing file not found: {SIGNING}\nSet ETMAL_SIGNING or see docs/OVERVIEW.md.")

    build = "assembleRelease" if args.release else "assembleDebug"
    # testDebugUnitTest instead of test: otherwise every test runs twice (debug and release)
    tasks = [build] if args.skip_tests else ["testDebugUnitTest", build]
    run([wrapper, *tasks], env)

    kind = "release" if args.release else "debug"
    src = ROOT / "app" / "build" / "outputs" / "apk" / kind / f"app-{kind}.apk"
    if not src.exists():
        fail(f"APK not found: {src}")

    DIST.mkdir(exist_ok=True)
    if args.release:
        target = DIST / f"etmal-{version_name()}.apk"
        shutil.copy2(src, target)
        sha256 = hashlib.sha256(target.read_bytes()).hexdigest()
        print(f"\nDONE. Release APK:\n  {target}\nSHA-256 (for the release notes):\n  {sha256}")
    else:
        stamp = datetime.now().strftime("%Y%m%d-%H%M")
        target = DIST / "etmal-debug-latest.apk"
        shutil.copy2(src, DIST / f"etmal-debug-{stamp}.apk")
        shutil.copy2(src, target)
        print(f"\nDONE. Debug APK:\n  {target}")

    if args.install:
        adb = Path(env["ANDROID_HOME"]) / "platform-tools" / ("adb.exe" if WIN else "adb")
        if not adb.exists():
            print("\nNote: adb not found (platform-tools missing), installation skipped.")
        else:
            run([adb, "install", "-r", target], env)

    if WIN and not args.no_open:
        os.startfile(DIST)


if __name__ == "__main__":
    main()
