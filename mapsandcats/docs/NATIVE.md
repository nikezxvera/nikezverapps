# Maps and Cats: going fully native

Owner decisions: Kotlin + Jetpack Compose. Every existing web feature is ported. Saved progress does not need to migrate.
The Essgoo head unit (Android Auto from the phone, no Android on the unit) is the first test bench.

## Stack
- Kotlin, Compose (same look as Zamoled: teal #3DF5D0, black, ~24dp cards, condensed bold headings + mono captions).
- MapLibre Native Android (same engine and OpenFreeMap tiles as the web map).
- Car App Library, with MapLibre drawing straight onto the car surface (no off-screen WebView).
- Same package `app.mapsandcats`, same signing key, so every stage installs over the last and the in-app updater keeps working.
- OSRM routing, Photon/Nominatim search: unchanged servers.

## How it grows (the web app stays the phone UI until native has caught up)
Each stage is a minor release (2.11, 2.12 ...). 3.0.0 is the release where native becomes the main UI and the WebView is removed.

1. **Native car map.** MapLibre on the car surface, native route/guidance engine (port of navTick: snap to route, off-route, reroute),
   Android Auto banner and ETA, voice via Speaker. The web shell pushes Home/Work/favourites/recents to a native store so "Where to?" works.
2. **Car search.** Photon/Nominatim search natively, voice search on the car, "navigate to ..." from the assistant by name, not only by coordinates.
3. **Phone map + navigation in native** (Compose): map, follow camera, search, route sheet, alternatives, stops, avoid highways, walk mode,
   speed limit, speedometer, weather + rain check, fuel/coffee along the route, commute alerts.
4. **Quest mode, cat game, festive looks, streaks and XP**, Cat Club (Purrcast and Zamoled links, shared providers, deep links).
5. **Settings, updater, About card, data import, polish.** Remove the WebView. Ship 3.0.0.

## Test loop
After each stage the owner tries it on the phone and the Essgoo and reports; the next stage starts from that.
Cannot be tested from the cloud: car rendering, frame rate, GPS in motion.

## Known risks
- Android 14 may refuse to start the location foreground service while the phone is locked (CarKeepAlive). Watch for guidance stalling.
- Android Auto can change rules for sideloaded navigation apps.
- Public OSRM has fair-use limits; a self-hosted server is the fix if it ever throttles.

## Progress log
- **Stage 1 (2.11.0, on branch, not released):** native MapLibre map on the car surface (`NativeCarMap`), native guidance engine
  (`nav/Guidance.kt`, ported from navTick and covered by JVM tests that drive a real OSRM route), OSRM client, GPS (`NavSession`),
  voice via `Speaker` with per-script language segments. The phone page hands saved places and settings over through `Env`.
  Not yet verified on a head unit. Left for later stages: cat-flavoured voice lines, alternatives, lane/speed-limit info on the car.
