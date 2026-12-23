#!/usr/bin/env bash
# Compiles the shared code with the JDK and runs every *Test. Usage: scripts/test.sh
set -euo pipefail
cd "$(dirname "$0")/.."
JSON_JAR="${JSON_JAR:-build/deps/json.jar}"
mkdir -p build/deps build/tools
[ -s "$JSON_JAR" ] || curl -sSfL -o "$JSON_JAR" https://repo.maven.apache.org/maven2/org/json/json/20240303/json-20240303.jar
rm -rf build/tools/*
javac -nowarn --release 8 -Xlint:-options -d build/tools -encoding UTF-8 -classpath "$JSON_JAR" app/src/main/java/app/skypix/core/*.java tools/app/skypix/tools/*.java
bad=0; names=(); jobs=()
for f in tools/app/skypix/tools/*Test.java; do
  t=$(basename "$f" .java); args=()
  case $t in
    StreakTest) args=(../docs/streak-vectors.json) ;;
    HeroCatTest) args=(../docs/hero-cat-vectors.json) ;;
    SaveCodeTest) args=(../docs/save-code-vectors.json) ;;
    ReactionTest) args=(../docs/reaction-vectors.json) ;;
    PlaceNamesTest) args=(../docs/place-names-vectors.json) ;;
    LiveScenarioTest) args=(tools/fixtures/nominatim-florence-co.json) ;;
    FestiveTest) args=(../docs/festive-vectors.json) ;;
  esac
  java -Djava.awt.headless=true -cp "build/tools:$JSON_JAR" "app.skypix.tools.$t" "${args[@]}" > build/tools/$t.log 2>&1 &
  names+=("$t"); jobs+=($!)
  [ $(( ${#jobs[@]} % 4 )) -ne 0 ] || wait "${jobs[-1]}" || true   # about four at a time
done
for i in "${!jobs[@]}"; do
  t=${names[$i]}
  if wait "${jobs[$i]}"; then echo "ok   $t: $(tail -1 build/tools/$t.log)"
  else echo "FAIL $t"; tail -15 build/tools/$t.log; bad=1; fi
done
exit $bad
