# Trio Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fix every bug in the spec, then make Purrcast, Zamoled and Maps and Cats respond in the next frame and share one motion language.

**Architecture:** Part 1 ships bug fixes as patches. Parts 2 to 4 redesign one app each and ship on their own. Logic that can be wrong moves into small pure files with tests; drawing stays where it is.

**Tech Stack:** Java 8 without AndroidX (Purrcast), Kotlin 2.1 and Compose BOM 2024.12.01 (Zamoled), vanilla JS with MapLibre GL JS 4.7.1 in a WebView shell (Maps and Cats).

**Spec:** `docs/superpowers/specs/2026-12-22-trio-redesign-design.md`

**Status:** waiting for the owner's approval. Do not start Task 1 before it.

**Approved 2026-12-22:** the owner approved the animated mock-ups and asked for all of it to be built exactly like them, on the development branch, with nothing left out. The mock-ups decide the look wherever this plan is silent.

**Rulings while building:** fixes and redesign land on one branch, so each app gets one new version (Maps and Cats 3.0.0, Purrcast 3.0.0, Zamoled 9.0.0) instead of a small fix release first. Releasing still waits for the owner's word.

## Global Constraints

- Only build, push to `main` or release when the owner says so. Work stays on the development branch. Pushing `zamoled/**` there starts a CI build, so that needs the owner's word too.
- Purrcast: no lambdas, default methods or AndroidX (dx 11 cannot handle them). minSdk 26.
- Zamoled: no new install permissions. minSdk 29. Maps and Cats: minSdk 24.
- Keep all preference keys, widget class names, provider authorities, package names and signing. An update must keep favourites, streaks, saved places and placed widgets.
- Motion: press 90/120 ms scale .94; switch 160 ms; page and row 200 ms, 6 dp, 20 ms stagger, first five; sheet about 240 ms, critically damped. Curve `cubic-bezier(.2,.8,.2,1)`. No overshoot. Only transform and opacity. Respect "Remove animations".
- Touch targets 48 dp. Teal `#3DF5D0`, black. Emoji: only Noto cats. Icons: only our set.
- A new web file goes in `sw.js` `SHELL` and in the `copyWeb` list in `mapsandcats/android/app/build.gradle.kts`.
- Before any UI task: read `.ux-profile.md` and the matching skill. Before finishing one: `ux-audit`, and check at 375 px and 1280 px (web) or small and large font (Android).
- Docs lookups for any library call not already in the code: Context7.

## Review Focus

1. The network drops in the middle of a trip: guidance goes on with the route it has (Task 1).
2. A stop is passed on the other side of the road, never closer than 25 m: it still counts as passed (Task 1).
3. A phone update from the current version: every favourite, place, streak and widget is still there (Tasks 5, 6, 13, 18).
4. Font size at 200% with the new bottom bar and sheets: nothing is cut off (Tasks 9, 13, 18).
5. A finger lands on a sheet or wallpaper while it is still moving: it stops under the finger (Tasks 9, 17).

---

# Part 1: Fix first (Maps 2.11.1, Purrcast 2.9.1, Zamoled 8.8.2)

### Task 1: Maps, trips with several stops

Fixes M-B1, M-B2, M-B4.

**Files:** Create `mapsandcats/navcore.js`, `mapsandcats/tools/navcore.test.js`. Modify `mapsandcats/app.js` (`fmtDist` 61, `reroute` 1322, `selectAlt` 1367, `navTick` 1433, `routeCoords`), `index.html`, `sw.js`, `android/app/build.gradle.kts`.

**Interfaces (produces):** `NavCore`, loaded like `commute.js` (browser global and `module.exports`):
- `flattenSteps(legs) -> steps[]`: same order as today; an `arrive` that is not in the last leg gets `stop: <leg index + 1>`.
- `isFinal(steps, i) -> boolean`: `i` is the last step and it is an `arrive`.
- `stopsPassed(steps, idx) -> number`: highest `stop` among `steps[0..idx]`, or 0.
- `pointsAhead(me, wps, dest, passed) -> [[lat, lon], …]`: me, then `wps.slice(passed)`, then dest.
- `fmtDist(m) -> string`.

- [ ] **Step 1: Write the failing tests** in the `check(what, ok)` style of `commute.test.js`:

```js
const legs = [{steps:[{maneuver:{type:'depart'}},{maneuver:{type:'arrive'}}]},{steps:[{maneuver:{type:'depart'}},{maneuver:{type:'arrive'}}]}];
const s = flattenSteps(legs);
check('first arrive is stop 1', s[1].stop === 1);
check('first arrive is not the end', !isFinal(s, 1));
check('last arrive is the end', isFinal(s, 3) && s[3].stop === undefined);
check('no stop passed yet', stopsPassed(s, 0) === 0);
check('stop 1 passed', stopsPassed(s, 1) === 1);
check('reroute skips passed stops', JSON.stringify(pointsAhead([1,1],[{lat:2,lon:2},{lat:3,lon:3}],{lat:4,lon:4},1)) === '[[1,1],[3,3],[4,4]]');
check('996 m', fmtDist(996) === '1.0 km');
check('994 m', fmtDist(994) === '990 m');
check('3 m', fmtDist(3) === '3 m');
```

- [ ] **Step 2: Run it.** `node mapsandcats/tools/navcore.test.js` → fails, module not found.
- [ ] **Step 3: Implement `navcore.js`** and use it in `app.js`. `reroute` resets `nav.idx`, so keep a running `nav.passed` that adds to it. In `navTick`, end the trip only when `isFinal`. When `idx` moves past a step with `stop`, show and speak "Stop N reached" once and continue.
- [ ] **Step 4: Run it.** All `ok`.
- [ ] **Step 5: Browser test.** Create `mapsandcats/tools/nav.e2e.js` (Playwright, fake route server) with a two-stop route. Assert: with a fix every 10 m and every 50 m the trip is still active after stop 1 and ends at the destination; a line passing 30 m from the stop still counts it; a reroute after stop 1 asks for two points; with the network off after the start, guidance still advances.
- [ ] **Step 6: Commit** `maps: keep navigating after a stop`.

### Task 2: Maps, one way out of navigation and a safe shell

Fixes M-B3, M-B5, M-B6, M-B7.

**Files:** Modify `app.js` (`endNavigation` 1417, `stopNav` 1425), `android/.../MainActivity.java`, the car `NavSession`.

**Interfaces:** `stopNav(silent)` becomes the only exit; `endNavigation()` calls `stopNav(false)` then `clearRoute()`.

- [ ] **Step 1: Add to `nav.e2e.js`:** after `__macBack()` during a trip, `#along`, `#navBanner` and `#tripBar` are hidden, `nav.active` is false and the route is still drawn. Run: `#along` fails.
- [ ] **Step 2: Merge the two functions.** Run: passes.
- [ ] **Step 3: Shell.** Pass `onPause`/`onResume` to the WebView unless navigation is active (voice must go on). Override `onRenderProcessGone`: remove and destroy the WebView, create a new one, reload, return `true`.
- [ ] **Step 4: Car.** Keep the arrival `Runnable` in a field and remove it in `go()` and `endTrip()`. A failed older `go()` must not clear a newer `dest`: compare a request number.
- [ ] **Step 5: Commit** `maps: clean exit from navigation, survive a web process crash`.

### Task 3: Maps, the map never waits for the network

Fixes the 5.2 s start.

**Files:** Modify `app.js` (`buildStyle` 178, `initMap` 267, boot at the end), `nav.e2e.js`.

**Interfaces:** `const BOOT_STYLE = { version: 8, sources: {}, layers: [{ id: 'bg', type: 'background', paint: { 'background-color': <theme background> } }] }`.

- [ ] **Step 1: Test.** With the style server delayed 5 s: `__mac.map` exists and location is requested within 500 ms; the real style is in place after it arrives; route, arrow and pins added in between are still there. Run: fails.
- [ ] **Step 2: Create the map with `BOOT_STYLE`,** call `startLocation()` straight after, then `buildStyle().then(s => map.setStyle(s))`. `onStyleLoad()` must be safe to run twice. If the style fails, keep the black map, show "Map is offline", and retry on `online`.
- [ ] **Step 3: Run it,** plus all node tests. **Commit** `maps: show the map before the style arrives`.

### Task 4: Purrcast, stop the offline loop

Fixes P-B1.

**Files:** Create `core/Backoff.java`, `tools/app/skypix/tools/BackoffTest.java`, `purrcast/scripts/test.sh`. Modify `android/Trio.java:97`, `MainActivity.java:1252`.

**Interfaces:** `static boolean Backoff.due(long fetchedAt, long triedAt, long now)`: true when the last success is over 30 min old and the last try is over 10 min old. A time in the future counts as never.

- [ ] **Step 1: Write `scripts/test.sh`:** compiles core and tools into `build/tools` as `preview.sh` does and runs every `*Test` from `purrcast/` (the reaction test looks for its pictures there), with the vector file each one names. Expected today: all OK.
- [ ] **Step 2: Write `BackoffTest`:** never tried → true; failed 1 min ago → false; failed 11 min ago → true; success 5 min ago → false; success 31 min ago → true; clock set back a day → true. Run: does not compile.
- [ ] **Step 3: Implement.** `Trio.refresh` sets `triedAt` before the request and calls `done` only when `latest` changed. The callback updates the Cat Club card only.
- [ ] **Step 4: Run `scripts/test.sh`** → all OK. **Commit** `purrcast: no refresh loop when offline`.

### Task 5: Purrcast, reminders and jobs that behave

Fixes P-B2 to P-B6.

**Files:** Create `core/SeenKeys.java`, `tools/.../SeenKeysTest.java`. Modify `Store.java:404`, `Jobs.java`, `Notifier.java:197`, `MainActivity.java`.

**Interfaces:** `static Set<String> SeenKeys.trim(Set<String> seen, long today)`: always keeps `streak:milestone:*`; drops `commute:<day>:*` and `streak:remind:<day>` older than 7 days; keeps at most 60 of the rest.

- [ ] **Step 1: Write `SeenKeysTest`:** 80 mixed keys with milestones 7, 14 and 30 → all three remain; a reminder from 8 days ago goes, one from yesterday stays; result has at most 60 keys besides those. Run: does not compile. Implement and use in `markSeen` in place of `seen.clear()`. Run: OK.
- [ ] **Step 2: Reminder.** Move it from the minute tick to an inexact `AlarmManager` alarm at the reminder time, set in `Jobs.sync` and in the existing boot receiver. No new permission. Keep the day key so it can never fire twice.
- [ ] **Step 3: Jobs.** `onStopJob` interrupts the thread and returns `true` so Android tries again later.
- [ ] **Step 4: Screen safety.** One helper, `private boolean alive()` (not finishing, not destroyed), is checked before every dialog and every posted UI update. Clear the update "busy" state in `onResume`. Replace the two emoji with text or our icons.
- [ ] **Step 5: Run `scripts/test.sh`. Commit** `purrcast: reliable streak reminder and safer background work`.

### Task 6: Zamoled, never lose an edit

Fixes Z-B1 to Z-B4, Z-B6.

**Files:** Create `data/AppScope.kt`, `data/FavoriteOrder.kt`, `ui/VariationTrail.kt`, `app/src/test/java/com/nikopick/zamoled/{SpecKeyTest,FavoriteOrderTest,VariationTrailTest}.kt`. Modify `DetailScreen.kt`, `AutoWallpaper.kt`, `Favorites.kt`, `app/build.gradle.kts` (JUnit 4), `.github/workflows/zamoled-build.yml` (run `testReleaseUnitTest` before `assembleRelease`).

**Interfaces:**
- `object AppScope { val io: CoroutineScope }`: `SupervisorJob() + Dispatchers.IO`.
- `class VariationTrail(max: Int = 30)`: `next(now: WallpaperSpec, seed: Long): WallpaperSpec`, `back(): WallpaperSpec?`, `keys(): List<String>`.
- `FavoriteOrder.merge(ordered: List<String>, saved: Set<String>): List<String>`.

- [ ] **Step 1: Write the tests.** `specSurvivesItsKey`: `fromKey(spec.key) == spec` for a spec with every field changed. `shuffleThenBackReturnsTheSamePicture`. `trailKeepsThirty`. `oldFavouritesKeepWorking`: an unordered set with an empty order list returns all of them; a new favourite comes first; a removed one disappears.
- [ ] **Step 2: Implement.** `spec` and the trail use `rememberSaveable` through their keys. Shuffle calls `nextVariation()`. Save, Set and Matching pair run in `AppScope.io` and report with a toast if the screen has gone. The old `favorites` set stays as the source of truth; order goes in a new key, `favorites_order`.
- [ ] **Step 3: Worker.** Load `HeroPack` before `pick`. After three failed attempts (`runAttemptCount`) return `success()` and wait for tomorrow. Drop the `recycle()`. Add the picture to history.
- [ ] **Step 4: Swipe.** Distance is `56.dp`. Tabs, close and edit tabs are at least 48 dp with tab roles.
- [ ] **Step 5: Settings line** under the daily wallpaper switch: "After restarting your phone, open Zamoled once to keep this going." (Decision 2; if the owner chooses the permission instead, remove the `tools:node="remove"` line and skip this text.)
- [ ] **Step 6: Commit** `zamoled: keep edits, saves and favourites safe`. CI runs the tests once the owner allows the push.

### Task 7: Measure, move links, tidy

Fixes T-1. Gives the "before" numbers.

**Files:** Modify `Diag.java`, `Diag.kt`, the update URLs (`AppUpdate.java:39`, `MainActivity.java:1240,1247`, `Trio.java:20-23`, `scripts/build.sh:13`, `SettingsScreen.kt:232,309,312,399`, `Trio.kt:44-45`, `Updates.kt:43`, `app.js:429,483,1821`, Maps `MainActivity.java:96,229`, `ApkUpdater.java:43`), `CHANGELOG.md`, `.gitignore`.

- [ ] **Step 1: Slow frames.** `Window.addOnFrameMetricsAvailableListener` on a background handler counts all frames and those over 16.7 ms, per screen. Shown in the About log as `frames home 1240, slow 61 (4.9%)`. Nothing leaves the phone.
- [ ] **Step 2: Links.** Use `nikezxvera/nikezverapps` first and the old address if that fails. `ApkInstaller.kt` and `ApkUpdater.java` keep accepting both. Read releases by app tag, over two pages if needed.
- [ ] **Step 3: Tidy.** Untrack the 361 build files under `mapsandcats/android` (`git rm --cached`) and ignore them. Add the missing changelog entries (Purrcast 2.9.0, Maps 2.10 and 2.11 if absent).
- [ ] **Step 4: CI.** Add the node tests to `mapsandcats-apk.yml` before the build.
- [ ] **Step 5: Commit** `trio: measure slow frames, use the new repo address`.

### Task 8: Release the fixes (only when the owner says so)

- [ ] Bump Maps to 2.11.1 (`APP_VERSION`, `VERSION`, `version.json`, gradle), Purrcast to 2.9.1 and code 32, Zamoled to 8.8.2 and code 49. Update the README table and changelog in the same push.
- [ ] Build and release each the usual way. Check Purrcast's download has the same SHA-256 as `dist/skypix.apk`.
- [ ] **What to check on the phone:** update over the old version and find favourites, places, streak and widgets still there; a trip with two stops; Purrcast in aeroplane mode for a minute; rotate Zamoled while editing; then send the slow-frames lines from both About logs.

---

# Part 2: Maps and Cats 3.0.0

### Task 9: A panel you can drag

**Files:** Create `mapsandcats/sheet.js`, `tools/sheet.test.js`. Modify `app.css`, `app.js:1814`, `index.html`, `sw.js`, gradle.

**Interfaces (produces):** `Sheet.target(y, velocity, stops) -> index` (nearest stop to `y + velocity * 0.16`); `Sheet.spring(from, to, velocity) -> (tMs) => ({ y, done })` critically damped, rate 26 per second; `Sheet.attach(el, handle, { stops, onStop })`.

- [ ] **Step 1: Tests.** Stops `[170, 410, 552]`: slow release at 300 → 410; same place with a fast flick up → 170; fast flick down → 552; the spring from rest never passes its target; it is within 1 px by 300 ms.
- [ ] **Step 2: Implement** with pointer events and `transform`. The list scrolls only at full height; dragging down from the top of the list moves the panel. Handle: button with a 48 px target, `aria-expanded`, arrow keys.
- [ ] **Step 3: Replace every CSS animation of `bottom`, width, `box-shadow` and `drop-shadow`** with transform and opacity. Put the motion values in one `:root` block and delete the overrides they replace.
- [ ] **Step 4: Browser check** at 375 and 1280 px: grab it while moving and it stops under the finger; 200% text; reduced motion. **Commit** `maps: draggable panel`.

### Task 10: Smooth navigation

**Files:** Create `mapsandcats/glide.js`, `tools/glide.test.js`. Modify `app.js` (arrow 190 to 255, `trimTravelled` 753, `navTick`), the car renderer.

**Interfaces (produces):** `Glide.nearest(line, point, fromIndex, window) -> { index, dist, along }` (searches 40 segments around the last one, the whole line only when that is over 60 m away); `Glide.at(a, b, t) -> { along, bearing }` (bearing takes the short way round).

- [ ] **Step 1: Tests.** Windowed search equals the full search on a 2,000 point line; a jump of 5 km still finds the right segment; 350° to 10° passes through 0°.
- [ ] **Step 2: Arrow.** Replace the `me3d` source and 70 ms timer with one `Marker` moved in `requestAnimationFrame`, gliding along the route from the last fix to the new one. No loop when standing still.
- [ ] **Step 3: Travelled line.** The selected route gets its own source with `lineMetrics: true`. Progress sets `line-gradient` with a `step` on `line-progress` instead of `setData`. Alternatives stay in the old source.
- [ ] **Step 4: Car.** Same windowed search; cache the style file; camera eases last as long as the gap between fixes.
- [ ] **Step 5: Measure in Chromium** with a 20 km route at 1 fix per second: `setData` calls on the route after the start = 0; record the frame rate before and after. Run `nav.e2e.js`. **Commit** `maps: gliding arrow and light route line`.

### Task 11: Quick everything else

**Files:** Modify `app.js` (`refreshTrio` 475, `updateClusters` 550, `updateScale` 287, `webSearch` 1098), `icons.js`, `app.css`, `index.html`, `assets/`.

- [ ] **Step 1: Cached first.** The trio card draws from storage, then refreshes at most every 30 min. Search shows saved and recent matches at once, waits 250 ms before asking the network, drops old answers with its `signal`, and keeps old results on screen instead of flashing skeletons.
- [ ] **Step 2: Less work per move.** Cluster markers are reused by id and updated on `idle` only. The scale bar updates at most once per frame. The steps list is built when opened.
- [ ] **Step 3: M-B8.** Turn arrows drawn from the icon set for every manoeuvre `arrow()` handles; remove `user-scalable=no`; the rain banner sits above panels with a 48 px close button.
- [ ] **Step 4: Assets.** Re-encode oversized pictures at the size they are shown. Precache only the shell and today's cats; fetch the rest when first needed, then keep them. Offline must still show a cat.
- [ ] **Step 5: Views.** Screens change with the 200 ms page motion and leave in 120 ms.
- [ ] **Step 6: Browser check** at both sizes, `ux-audit`, all tests. **Commit** `maps: instant search, lighter start, our own arrows`.

### Task 12: Shell and release 3.0.0

- [ ] **Step 1: Shell.** targetSdk 35 with edge-to-edge insets passed to CSS; `OnBackInvokedCallback` in place of `onBackPressed` on Android 13 and up; black splash with the icon; `uiMode` in `configChanges`. Test on a real phone: nothing hides under the bars.
- [ ] **Step 2: Release when the owner says so,** as in Task 8. **What to check:** drag and flick the panel, start with mobile data off, a real drive with one stop, Android Auto, dark and light.

---

# Part 3: Purrcast 3.0.0

### Task 13: Three pages, built once

**Files:** Create `android/{TodayPage,PlacesPage,SettingsPage,TabBar}.java`, `core/Tabs.java`, `tools/.../TabsTest.java`. Modify `MainActivity.java`.

**Interfaces (produces):** `interface Page { View view(); void bind(Cards.Data d); void tick(long now); }`; `MainActivity.show(int tab)`; `static int Tabs.forCard(int kind)` for links from widgets and notifications.

- [ ] **Step 1: Tests.** Every link used by a widget or notification opens the right page; an unknown one opens Today.
- [ ] **Step 2: Move, do not rewrite.** `addCard`, `addBanners` and the streak go to Today; `addPlaces` and commute to Places; `addSettings`, `addWidgetPicker`, `addPlacedWidgets`, `addUpdates`, `addProgress` and `addAbout` to Settings. A page is built the first time it is opened.
- [ ] **Step 3: Replace `rebuild()`.** `bind` compares and changes only what differs. The minute ticker calls `tick` on the visible page only. Scroll position, focus and open sheets survive. Delete `rebuild()` when nothing calls it.
- [ ] **Step 4: Tab bar.** 72 dp, 24 dp icons, labels, tab roles for TalkBack, moving pill, Back goes to Today first. Check at 200% text.
- [ ] **Step 5: Guard.** `tools/.../NoRebuildTest` scans `MainActivity.java` and fails if `removeAllViews` appears outside page building. **Commit** `purrcast: three pages that update in place`.

### Task 14: Nothing slow on the main thread

**Files:** Create `android/Work.java`. Modify `Store.java`, `Places.java`, `WidgetUpdater.java`, `Jobs.java`, `MainActivity.java`.

**Interfaces (produces):** `Work.run(Runnable)` (one background thread), `Work.debounce(String key, long ms, Runnable)`; `Store.data(Context)` returns a cached object until `fetched` or a setting that changes it does.

- [ ] **Step 1: Cache** the parsed forecast for the main place and each saved place. Clear it on write.
- [ ] **Step 2: Move off main:** streak providers, `applyHero`, `Jobs.sync`, sibling lookups and widget counts from `onResume`; all `WidgetUpdater.updateAll` calls through `Work.debounce("widgets", 300, …)`.
- [ ] **Step 3: Check** with `StrictMode` in a debug build: opening the app and flipping each switch logs no disk or network use on the main thread. **Commit** `purrcast: background work stays in the background`.

### Task 15: Light drawing and the new motion

**Files:** Modify `Ui.java` (`CardView` 47, `RimSurface` 180, `Btn` 234, `RefreshButton` 303, `StreakCard` 415, `Snow` 592, `SkyTint` 684), `AndroidGfx.java`. Create `android/Motion.java`.

**Interfaces (produces):** `Motion.press(View)`, `Motion.rise(View, int index)`, `Motion.page(View out, View in)`, `Motion.off(Context)`.

- [ ] **Step 1: Reuse.** One `AndroidGfx` per view; gradients made only on size or colour change; typefaces cached.
- [ ] **Step 2: Cards** animate only while visible and on the shown page, then stop. Snow pauses with the page and during scrolling.
- [ ] **Step 3: Motion.** Switches slide in 160 ms; rows rise once, first five; refresh changes only the numbers that changed; the streak celebration loses its overshoot.
- [ ] **Step 4: Compare pictures.** Run `scripts/preview.sh` before and after: the cards must be identical. Check slow frames on a phone. **Commit** `purrcast: lighter cards, shared motion`.

### Task 16: Sheets, widgets and release 3.0.0

- [ ] **Step 1: Sheets.** Create `android/SheetView.java` (drag to close, Back closes, 28 dp corners) and use it for every `AlertDialog`, text field and time picker. The commute long-press becomes a visible switch.
- [ ] **Step 2: Widgets.** Clock widgets use `TextClock` where the design allows, so they need no redraw each minute. The unlock animation draws frames at the size shown, keeps the last set when nothing changed, and looks up pictures once. Bounded picture caches. Compare every widget with `preview.sh`.
- [ ] **Step 3: Release when the owner says so,** as in Task 8. **What to check:** every widget already on the home screen, each switch, dark and light, morning briefing, streak reminder with no widget placed.

---

# Part 4: Zamoled 9.0.0

### Task 17: The wallpaper follows your finger

**Files:** Create `ui/Pager.kt`, `app/src/test/.../PagerTest.kt`. Modify `DetailScreen.kt`, `App.kt`, `Motion.kt`, `Thumbnails.kt`.

**Interfaces (produces):** `fun settle(offsetPx: Float, velocityPx: Float, widthPx: Float): Int` (-1, 0 or 1: past 32% of the width or faster than 450 dp per second); `Motion.settle(): SpringSpec` damping 1.

- [ ] **Step 1: Tests** for `settle`: small drag → 0; 40% → next; short fast flick → next; flick back against the drag → 0.
- [ ] **Step 2: Open** with the card's own thumbnail as the shared element, damping 1. Draw the sharp picture after the movement and fade it in over 160 ms. A new choice cancels the old drawing.
- [ ] **Step 3: Swipe** between previous, current and next, with the neighbours drawn at thumbnail size ahead of time. Pull down past 110 dp closes.
- [ ] **Step 4: Back gesture.** `PredictiveBackHandler` drives the same shrink; on `CancellationException` return to full size and rethrow. Set `enableOnBackInvokedCallback`.
- [ ] **Step 5: Keep Home alive** under the detail so its scroll position and pictures stay. Recents and hero cards join the shared element with unique keys. **Commit** `zamoled: open, swipe and close by hand`.

### Task 18: A quiet, quick home and settings

**Files:** Modify `Motion.kt`, `HomeScreen.kt`, `Noir.kt`, `Components.kt`, `SettingsScreen.kt`, `Thumbnails.kt:85-115`, `MainActivity.kt`, `Theme.kt`.

- [ ] **Step 1: Motion.** Remove `bouncy()`; `enterOnce` becomes 6 dp, 200 ms, 20 ms stagger, first five. Shimmer runs only while a visible card is loading.
- [ ] **Step 2: Thumbnails.** Key hashing, `exists()` and `setLastModified` move to `thumbPool`; hashes are remembered. No 90 ms wait when nothing is scrolling.
- [ ] **Step 3: Drawing.** Rim and gradients use `drawWithCache`. Remember interaction sources and converted pictures. Search keeps the same seeds while typing.
- [ ] **Step 4: Start.** Streak and hero refresh run once per visit, in the background.
- [ ] **Step 5: Settings** becomes a `LazyColumn` with keys and `contentType`; provider, package and disk reads load in the background. Lists end above the dock. Fix the stale copy, the unclipped ripple and the orange fallback colour on Android 10 and 11. Purrcast "Get" opens the download.
- [ ] **Step 6:** `ux-audit`, 200% text. **Commit** `zamoled: calmer motion, faster lists`.

### Task 19: Measured start-up profile and release 9.0.0

**Files:** Create module `zamoled/baselineprofile`. Modify the gradle files. Create `.github/workflows/zamoled-profile.yml` (manual start only).

- [ ] **Step 1: Generator** using the `androidx.baselineprofile` plugin and a managed Pixel 6 API 31 device: start, scroll home, open a wallpaper, swipe twice, close, open Settings. Look up the plugin version that matches AGP 8.7.3 first.
- [ ] **Step 2: Replace the wildcard `baseline-prof.txt`** with the result. Compare cold start with and without it in the same workflow; keep it only if it is faster.
- [ ] **Step 3: Release when the owner says so,** as in Task 8. **What to check:** open, swipe, pull down, back gesture half way and let go, rotate, set a wallpaper and leave at once, daily wallpaper the next morning.

---

# Part 5: Afterwards

### Task 20: Festive clean-up (not before 4 Jan 2027)

- [ ] Remove Festive 2026 code, vectors and pictures from all three apps once the season has ended on 3 Jan 2027. Keep a missing picture from ever crashing. Ship with the next release, not alone.

Later, each with its own plan: MapLibre GL JS 5, targetSdk 35 for Purrcast.
