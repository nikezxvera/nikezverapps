#!/usr/bin/env bash
# Quick compile of the app without signing anything: build/unsigned.apk (resources) and build/classes. Usage: scripts/compile.sh
set -euo pipefail
cd "$(dirname "$0")/.."
J=build/deps/android-all.jar
rm -rf build/gen build/classes; mkdir -p build/gen build/classes
aapt package -f -m -J build/gen -M app/src/main/AndroidManifest.xml -S app/src/main/res -I $J --min-sdk-version 26 --target-sdk-version 34 --version-code 1 --version-name dev -F build/unsigned.apk
javac -nowarn --release 8 -Xlint:-options -encoding UTF-8 -classpath $J -d build/classes $(find app/src/main/java build/gen -name '*.java')
