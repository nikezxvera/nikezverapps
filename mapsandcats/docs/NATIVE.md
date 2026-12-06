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
Each stage is a minor release (2.12, 2.13 ...). 3.0.0 is the release where native becomes the main UI and the WebView is removed.

**Order changed (owner decision, after the first car test):** the car screen is parked, phone-native goes first. Reason: a sideloaded Android Auto
navigation app did not appear in Android Auto's launcher on the owner's phone even with Unknown sources on, and there is evidence Android Auto
checks where a navigation app was installed from (see "Car listing" below). Until that is solved the car work cannot be tested, so it waits.

1. **DONE (2.11.0): native car map and guidance engine** (`NativeCarMap`, `nav/Guidance.kt` with JVM tests, `NavSession`, `Osrm`). The pure
   Kotlin core in `nav/` is shared by the phone screens below. Not verified on a head unit (parked).
2. **NEXT: native phone map + navigation (Compose).** First slice: Compose + Kotlin Compose plugin set up, and a `NativeMainActivity` (second launcher
   entry labelled "Maps and Cats (native)" so the web app stays the default) showing the MapLibre map with GPS follow. Then: search box and results
   (Photon/Nominatim), pick a place, route sheet with alternatives and ETA, start navigation using `nav/Guidance`, turn banner, voice via `Speaker`,
   re-centre/compass buttons, avoid highways, walking mode, stops, speed limit, speedometer.
3. **Places and settings native:** Home/Work/favourites/recents, trips list, drawer settings, servers, themes (dark/light/quest accents).
4. **Trip extras:** weather and rain check, fuel/coffee along the route, commute alerts, share/save, progress code.
5. **Quest mode, cat game, festive looks, streaks and XP**, Cat Club (Purrcast and Zamoled links, shared providers, deep links), About card, cat-flavoured voice lines.
6. **Updater, polish, remove the WebView, ship 3.0.0.**
7. **PARKED, car:** search and voice destination on the car, "navigate to ..." by name, car polish. Unpark only when the owner says the app is listed in
   Android Auto (see below). Phone code must keep using the shared `nav/` core so the car can plug in later.

## Car listing (open problem)
Maps and Cats 2.11.0 is not listed in Android Auto > Customise launcher on the owner's phone (Unknown sources on, cache cleared). Reports from another
open-source navigation app ([Vela notes](https://github.com/PimpinPumpkin/Vela/blob/main/docs/ANDROID-AUTO.md), [issue 86](https://github.com/PimpinPumpkin/Vela/issues/86))
say Android Auto logs `CAR.VALIDATOR: Package DENIED` for sideloaded navigation apps. Unconfirmed for this app. Options are in `docs/PLAY-TESTING.md`
(private Google Play test track) and a one-line adb check: `adb logcat | grep CAR.VALIDATOR`, then reconnect Android Auto.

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
