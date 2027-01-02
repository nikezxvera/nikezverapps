#!/usr/bin/env bash
# Builds a signed, installable Skypix APK with only: JDK, aapt, zipalign, apksigner (apt: aapt zipalign apksigner),
# dx 11 (repackaged AOSP dx) and the Android 14 stubs jar (both from Maven Central). No Gradle, no Android Studio, no Google services.
#
#   scripts/build.sh            -> dist/skypix.apk
set -euo pipefail
cd "$(dirname "$0")/.."

# Bump both for every release; the in-app updater compares VERSION_CODE (it must always go up).
VERSION_CODE=37
VERSION_NAME=4.3.0
RELEASE_NOTES="Doom Claus is retired. The Today card now names the next festival where you are with a countdown, and switches to the festival on the day, with a cheerful line that fits the weather. The big temperature on the sky card also rolls to its new value: up when it warms, down when it cools."
UPDATE_BASE=https://raw.githubusercontent.com/nikezxvera/nikezverapps/main/purrcast/dist

DEPS=build/deps
mkdir -p "$DEPS" build/gen build/classes build/dex dist
ANDROID_JAR="$DEPS/android-all.jar"
DX_JAR="$DEPS/dx.jar"
fetch() { [ -s "$2" ] || curl -sSfL -o "$2" "$1"; }
fetch https://repo.maven.apache.org/maven2/org/robolectric/android-all/14-robolectric-10818077/android-all-14-robolectric-10818077.jar "$ANDROID_JAR"
fetch https://repo.maven.apache.org/maven2/com/jakewharton/android/repackaged/dalvik-dx/11.0.0_r3/dalvik-dx-11.0.0_r3.jar "$DX_JAR"
fetch https://repo.maven.apache.org/maven2/org/json/json/20240303/json-20240303.jar "$DEPS/json.jar"

# 1. regenerate widget-picker previews (the app icon is hand-authored vector art) from the real renderer
MODE=previews scripts/preview.sh app/src/main/res/drawable-nodpi

# 2. resources -> R.java + unsigned apk
rm -rf build/gen/* build/classes/* build/dex/*
aapt package -f -m -J build/gen -M app/src/main/AndroidManifest.xml -S app/src/main/res \
  -I "$ANDROID_JAR" --min-sdk-version 26 --target-sdk-version 34 \
  --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" -F build/unsigned.apk

# 3. java -> class -> dex (no lambdas / default methods: dx 11 (repackaged AOSP dx) can't desugar them)
javac -nowarn --release 8 -encoding UTF-8 -classpath "$ANDROID_JAR" -d build/classes \
  $(find app/src/main/java build/gen -name '*.java') 2>&1 | grep -v -E "Picked up|warning: \[options\]|^[0-9]+ warning" || true
java -cp "$DX_JAR" com.android.dx.command.Main --dex --min-sdk-version=26 --output=build/dex/classes.dex build/classes
cp build/dex/classes.dex build/classes.dex
(cd build && aapt add -f unsigned.apk classes.dex >/dev/null)

# 4. align + sign (v1+v2+v3). The signing key lives OUTSIDE this public repo, in the private nikezverapps-keys repo
#    (clone it next to this repo, or point NIKEZ_KEYS at it). Updates only install over each other with the same key.
KEYS="${NIKEZ_KEYS:-$(cd "$(dirname "$0")/../.." && pwd)/../nikezverapps-keys}"
KS="$KEYS/purrcast/purrcast.jks"
[ -f "$KS" ] || { echo "Signing key not found at $KS. Clone the private nikezverapps-keys repo or set NIKEZ_KEYS." >&2; exit 1; }
KPASS="$(cat "$KEYS/purrcast/purrcast.pass")"
zipalign -f -p 4 build/unsigned.apk build/aligned.apk
apksigner sign --ks "$KS" --ks-pass "pass:$KPASS" --key-pass "pass:$KPASS" --out dist/skypix.apk build/aligned.apk
apksigner verify --verbose dist/skypix.apk | head -5
ls -la dist/skypix.apk

# 5. the tiny manifest the in-app updater reads (published next to the APK)
SHA=$(sha256sum dist/skypix.apk | cut -d' ' -f1)
cat > dist/update.json <<JSON
{
  "versionCode": $VERSION_CODE,
  "versionName": "$VERSION_NAME",
  "apkUrl": "$UPDATE_BASE/skypix.apk",
  "sha256": "$SHA",
  "notes": "$RELEASE_NOTES"
}
JSON
cat dist/update.json
