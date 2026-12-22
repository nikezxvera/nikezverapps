# Trio redesign: snappier, smoother, fixed

Status: waiting for the owner's approval. Nothing here is built.
Code scanned at `3e892cd` (Purrcast 2.9.0, Zamoled 8.8.1, Maps and Cats 2.11.0).
Touchable mock: "Trio motion mock" (private artifact, link in the chat).

## Intent

The owner asked for a full redesign of the three apps: animations, UI optimisation and every bug fix, so they feel and run snappier. The slowness has a few big causes, not a hundred small ones: Purrcast rebuilds its whole page for every change, Zamoled draws the full-size picture before showing anything, and Maps and Cats waits for the network before it shows a map. Fix those, then give all three the same motion.

## Goals

1. A tap shows a response in the next frame, always. Work happens after, off the main thread.
2. One motion language in all three apps (below). Every movement can be interrupted and continues from where it is.
3. Every bug in the list below is fixed, each with a test where a test can reach it.
4. Same look: black, teal `#3DF5D0`, condensed headings, mono captions, the existing icon set and Noto cats.

## Non-goals

- No new features, wallpaper styles, widgets or accounts.
- No rewrite into another framework. Purrcast stays plain Java without AndroidX, Maps and Cats stays a web app in a shell.
- No MapLibre GL JS upgrade in this redesign. Version 5 has breaking changes (WebGL options move to `canvasContextAttributes`, `map.on()` returns a subscription), so it gets its own task afterwards.

It has failed if it looks new but still stutters, if a saved widget, favourite or streak is lost, or if the settings are harder to find than today.

## Approaches

| | What | Trade-off |
|---|---|---|
| A | Fix-only: patch the bugs and slow paths, keep every screen | Safest and smallest, but Purrcast keeps one endless page and Maps keeps a tap-only panel, so it never feels new |
| B | **Fix first, then redesign one app at a time** | Bug fixes reach phones early; each redesign can be judged on its own. More releases to install |
| C | Redesign all three together in one release | One big reveal, but a fault in one app holds up the others and nobody can tell which change caused it |

Recommended: **B**. Order: fixes for all three, then Maps and Cats 3.0.0, Purrcast 3.0.0, Zamoled 9.0.0. Maps and Cats goes first because its worst bug ends a trip early and because it can be tested in a browser here.

## Motion

| Use | Time | Curve |
|---|---|---|
| Press down / release | 90 / 120 ms, scale .94 | ease-out |
| Switch, colour, icon | 160 ms | `cubic-bezier(.2,.8,.2,1)` |
| Page change, list row | 200 ms, 6 dp rise, 20 ms stagger for the first five rows | same |
| Sheet, wallpaper, dialog | about 240 ms | critically damped spring, starts at the finger's speed |
| Leaving | 60 to 120 ms | ease-in, always quicker than arriving |

- No bounce or overshoot. Celebrations (streak step, milestone) may use rings and colour, not wobble.
- Only transform and opacity move. Never width, height, `bottom`, shadow or blur.
- A list animates in once per visit, not after every refresh.
- With "Remove animations" on, everything jumps to its end state and still works.
- Nothing loops forever unless it is on screen and means something.

## What changes on screen

**Purrcast.** One endless page becomes three: Today (weather cards and streak), Places, Settings (settings, widgets, updates, progress, about), with a bottom bar. Pages are built once and then updated in place, so a switch slides instead of the page flashing. The plain system dialogs become bottom sheets in our look. The hidden long-press for turning a commute off becomes a visible switch.

**Zamoled.** Tapping a wallpaper grows it from its card at once using the picture already drawn, then sharpens it. Swiping follows the finger, with the next one already waiting. Pulling down, or the back gesture, shrinks it back into its card. Settings scrolls as a proper list.

**Maps and Cats.** The panel drags with the finger to three heights and can be flicked. The map appears straight away and the style fills in. While navigating, the arrow glides between GPS fixes instead of jumping, and the travelled part of the line dims. Turn arrows come from our icon set.

## Bugs

"Reproduced" means seen happening in Chromium with fake servers. "Read" means found in the code and not yet seen on a phone: its task starts by proving it.

| ID | App | Problem | Evidence | Severity |
|---|---|---|---|---|
| M-B1 | Maps | Trip ends at the first stop when there are several (`navTick`, `app.js:1433`) | Reproduced | High |
| M-B2 | Maps | Rerouting after a stop sends you back to it (`reroute`, `app.js:1322`) | Reproduced | High |
| M-B3 | Maps | Back while navigating leaves the "along the route" card on screen (`stopNav`, `app.js:1425`) | Reproduced | Medium |
| M-B4 | Maps | 996 m reads "1000 m" (`fmtDist`, `app.js:61`) | Reproduced | Low |
| M-B5 | Maps | If Android kills the map's web process, the app dies with it (no `onRenderProcessGone`) | Read, Android docs | Medium |
| M-B6 | Maps | Page keeps animating in the background (no `onPause`/`onResume` passed to the WebView) | Read | Medium |
| M-B7 | Maps | Car: the "end trip" timer from one trip can end the next | Read | Medium |
| M-B8 | Maps | Turn arrows are text symbols; zooming is blocked; rain banner button under 48 px and can sit behind panels | Read | Low |
| P-B1 | Purrcast | Offline, the page rebuilds and retries the network without end (`Trio.refresh` calls back even when it failed) | Read | High |
| P-B2 | Purrcast | Streak reminder only works if a clock or animated widget is placed (it hangs on the minute tick) | Read | High |
| P-B3 | Purrcast | Old milestone alerts can fire again after about 60 notices (`Store.markSeen` clears everything) | Read | Medium |
| P-B4 | Purrcast | Weather job is not stopped when Android asks (`onStopJob`) | Read | Medium |
| P-B5 | Purrcast | A dialog or rebuild can run after the screen has closed (crash risk) | Read | Medium |
| P-B6 | Purrcast | Update button can stay "busy" after the install screen closes; two emoji that are not Noto cats | Read | Low |
| Z-B1 | Zamoled | Shuffle cannot be undone by swiping back (`DetailScreen.kt:383`) | Read | Medium |
| Z-B2 | Zamoled | Edits are lost on rotation or when Android closes the app (`spec` is only `remember`ed) | Read | High |
| Z-B3 | Zamoled | Save or Set stops if you leave the screen quickly | Read | High |
| Z-B4 | Zamoled | Daily wallpaper shows the wrong picture for a favourite hero style (worker never loads `HeroPack`), and retries forever | Read | Medium |
| Z-B5 | Zamoled | After a reboot the daily wallpaper may wait until the app is opened (boot permission removed on purpose) | Read, WorkManager docs | Decision 2 |
| Z-B6 | Zamoled | Favourites are in random order; swipe distance is in pixels, so it differs by phone; tabs and close under 48 dp | Read | Low |
| T-1 | All | Update links still use the old account name and rely on GitHub's redirect | Read | Medium |

Checks that pass today: all seven Maps and Cats node tests, and the Purrcast rule tests (streak, reactions, hero cat, save code, festive, place names, progress, features, mood).

## Where the time goes

| App | Cause | Fix |
|---|---|---|
| Purrcast | `MainActivity.rebuild()` recreates every view each minute, on every return and on most toggles | Build once, then bind |
| Purrcast | Forecast JSON is parsed again on the main thread several times per rebuild | Keep the parsed forecast in memory until it changes |
| Purrcast | Settings toggles redraw every widget on the main thread | One background worker, 300 ms debounce |
| Purrcast | Cards create paints and gradients every frame; off-screen cards animate too | Reuse them; animate only what is visible |
| Zamoled | Detail draws full size first and leaves old drawings running | Show the thumbnail, then a sharp version; cancel old work |
| Zamoled | File checks and hashing on the main thread for every card | Move to the thumbnail pool |
| Zamoled | Shimmer runs forever; springs bounce; home is thrown away when a wallpaper opens | Run only while loading; shared motion; keep home |
| Zamoled | Baseline profile is a wildcard, not measured | Generate one from real journeys (Android docs: about 30% faster code from first launch) |
| Maps | Map and GPS wait for the online style: 5.2 s with a 5 s slow server, 0.3 to 0.4 s with a fast one | Start with a built-in black style, swap when ready |
| Maps | Arrow redrawn as map data about 14 times a second; route line resent on every fix (MapLibre docs: `setData` reloads the source's tiles) | Arrow as a marker; dim the travelled part with a paint change |
| Maps | CSS animates `bottom`, width and shadows; search and trio card wait on the network | Transform only; show cached content first |

## Targets

Measured before and after with the same steps, on the owner's phone.

- Slow frames (over 16.7 ms) while scrolling or swiping: under 5% in each app.
- Purrcast: no full rebuild after the first draw. A switch starts moving in the next frame.
- Zamoled: tap to first movement within 50 ms; sharp picture within 600 ms.
- Maps and Cats: map visible within 500 ms of the page being ready, whatever the network does.

The number to measure with is a new "slow frames" line in the About log of Purrcast and Zamoled (Task 7). Maps and Cats is measured in Chromium.

## Decisions for the owner

1. **Fixes first, or wait for the redesign?** Recommended: release the fixes first as 2.11.1, 2.9.1 and 8.8.2.
2. **Zamoled after a reboot.** Bringing the boot permission back makes the daily wallpaper reliable, but breaks the "no new install permissions" rule. Recommended: keep the rule and say in Settings that the app must be opened once after a restart.
3. **Purrcast tabs.** Three pages instead of one long scroll is the biggest visible change. It is in the mock.

## Left to the builder

Exact spacing inside existing tokens, helper names not listed in the plan, and how pages are split into files.
