#!/usr/bin/env bash
# Draws the app's real screens to PNG on this computer (Robolectric with Android's own graphics, no phone or emulator).
# Usage: scripts/render.sh <outdir> [part]     part: card, moves, today, captain, pages, launch, widgets (default: all of them),
#   or heroes: the widgets' hero cats, 512px, to be reduced to 256 colours before they go into res/drawable-nodpi
set -euo pipefail
cd "$(dirname "$0")/.."
OUT=$(mkdir -p "$1" && cd "$1" && pwd); R=build/robo; M=https://maven-central.storage-download.googleapis.com/maven2
F=android-all-instrumented-14-robolectric-10818077-i7.jar
mkdir -p $R/deps $R/libs $R/classes
if [ ! -s $R/libs/robolectric-4.17.jar ]; then
  mvn -q -f tools/render/pom.xml dependency:copy-dependencies -DoutputDirectory="$PWD/$R/libs"
  for a in $R/libs/*.aar; do unzip -p "$a" classes.jar > "${a%.aar}.jar"; rm "$a"; done
fi
[ -s $R/deps/$F ] || curl -sSfL -o $R/deps/$F $M/org/robolectric/android-all-instrumented/14-robolectric-10818077-i7/$F
[ -n "${NOCOMPILE:-}" ] || scripts/compile.sh
CP="build/classes:$R/classes:$R:$(echo $R/libs/*.jar | tr ' ' ':'):build/deps/json.jar"
mkdir -p $R/com/android/tools
printf 'android_resource_apk=%s\nandroid_merged_manifest=%s\nandroid_merged_assets=%s\nandroid_custom_package=app.skypix.weather\n' "$PWD/build/unsigned.apk" "$PWD/app/src/main/AndroidManifest.xml" "$PWD/$R" > $R/com/android/tools/test_config.properties
javac -nowarn -Xlint:-options -d $R/classes -cp "$CP:build/deps/android-all.jar" tools/app/skypix/tools/Samples.java tools/render/*.java
draw() {
  java -Xmx2g -cp "$CP:build/deps/android-all.jar" -Drender.out="$OUT" -Drender.part="$1" -Drobolectric.offline=true -Drobolectric.dependency.dir="$PWD/$R/deps" \
    --add-opens=java.base/java.lang=ALL-UNNAMED --add-opens=java.base/java.io=ALL-UNNAMED --add-opens=java.base/java.util=ALL-UNNAMED --add-opens=java.base/java.net=ALL-UNNAMED \
    org.junit.runner.JUnitCore app.skypix.android.RenderTest > "$OUT/$1.log" 2>&1 && echo "ok   $1" || { echo "FAIL $1"; grep -A6 "^1) " "$OUT/$1.log"; return 1; }
}
bad=0; jobs=()
for p in ${2:-card moves today captain pages launch widgets}; do draw "$p" & jobs+=($!); done
for j in "${jobs[@]}"; do wait "$j" || bad=1; done
exit $bad
