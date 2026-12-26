# Purrcast roadmap and ideas (kept on purpose, do not lose)

## Cat Club: the collection game (idea approved by the owner; only the streak counter is built so far)

The owner lives in **Malaysia** (Shah Alam), so the collection must never require weather that doesn't happen there.
Snow / true freezing must stay out of reach of the normal set. Keep this design when building the rest.

### Cats and how to unlock them
Tropical-first set (all achievable in Malaysia):
- Sunny (smile), partly cloudy (grin), cloudy (plain), rain (sad), umbrella cat (sad under an umbrella),
  thunderstorm (weary + bolt), monsoon cat (very heavy rain, about 20 mm/h or more), hot (sweaty), heatwave (feels like 40 or more),
  UV (sunglasses), haze (mask, AQI 100 or more), rainbow cat (sun and rain within a couple of hours),
  sunrise, sunset, night (black cat), sleepy (calm).
Cold cats with realistic triggers:
- Scarf cat unlocks at cool temperatures (about 20 C or lower), so Cameron / Genting Highlands count.
- Snow, true freezing and strong wind become **legendary** so everything else can be completed first.
Ways to unlock without local weather:
- **World tour postcards**: a built-in list of about 30 cities (Tokyo, Oslo, Reykjavik ...). When it is snowing in one right now
  (real Open-Meteo data, only city coordinates sent) the user can "send a postcard" and unlock that cat.
- **Streaks and habits**: open the app 7 days in a row, read the morning briefing, find the secret taps (7 taps on the title) -> costumes
  and accessories (Santa hat ...).
- **Cat of the day**: a daily surprise cat, can also be a widget.

### Collection book
Locked cats show as silhouettes with a hint ("Somewhere it's snowing..."), a progress percentage, and common / rare / legendary tiers.

### Phases
1. Streak counter (DONE, v1.0.8). Next: collection book with tropical + highland unlocks, streak rewards, cat of the day.
2. World tour postcards (saved places and geocoding now exist, so this is mostly a city list plus unlock logic).

## The three pages (v3.0.0, on the development branch until the owner releases it)
- Today, Places and Settings, each built once and then changed in place (`Page.bind`). Never empty a page to draw it again: `NoRebuildTest` checks this.
- Shared pieces: `Kit` (text, cards, rows, buttons), `SheetView` + `Sheets` (everything that used to be a pop-up), `Motion` (press, rise, page, switch), `Work` (one background thread).
- Clock widgets still draw the time into their picture. A live `TextClock` was looked at and left out: launchers stretch the picture to the real widget size, so live text would slide away from the date when the phone is turned sideways.
- Next: check slow frames on a phone (Settings, Log for bug reports, line "frames"), then the plain-Java collection book.

## Built so far (v1.0.8, uncommitted-to-release until built)
- Streak counter (app card: days in a row, last 7 days, cat that gets cooler as the streak grows).
- Rain in minutes (Nowcast from Open-Meteo minutely_15; note: outside Europe/N. America/Japan the 15-minute data is interpolated from hourly, so approximate) + "Rain soon" widget (2x2, 4x2) + "Rain in ~N min: grab the umbrella" alert.
- Official warnings (MET Malaysia): built in v1.0.8, **removed at the owner's request** (the parser, the fetch and the two Settings switches are gone; old stored keys are cleared on start). Warnings now come only from the Open-Meteo forecast (no sign-up, no key; no free keyless provider publishes Malaysian alerts) and use plain wording ("Flood risk", "Strong wind", "Extreme heat") with no "official" label, including the one-line Heads-up widgets.
- Saved places (search via Open-Meteo geocoding, or "save where I am"), and a per-widget place chooser that shows when a widget is added and on long-press reconfigure.
- Material You colours (Android 12+, opt-in in Settings): app palette and widget backgrounds follow the wallpaper.

## Clock widgets (decided by the owner)
Included as widgets: Clock (big thin time + weather), Day clock (cat walking along the day), Sky clock (live sky, sun/moon, stars),
Cat schedule (time + what the cat is doing), Clock (the cat pushes the old minute off the shelf). The Flip clock was removed completely in 4.1.0 on the owner's word: do not bring it back (kind 17 stays unused).
They tick every minute through ACTION_TIME_TICK in the foreground service (no exact-alarm permission needed); the service now also runs when any clock widget exists.
Rejected / archived designs (code still in git history, commits 4ada700 .. 61fee6e): analogue cat clock, rings, word, dot-matrix, pill, neon, poster, LCD, world clock.

## Widgets are now one resizable widget per design (v1.0.10)
- 18 resizable widgets (see UNIFIED in scripts/gen_widgets.py) with min/max sizes decided by a size stress test (`java -Dkinds=NOW,... Preview sizes <dir>`).
- The old fixed-size widgets are kept as hidden "legacy" providers (widgetCategory=keyguard) so widgets already on home screens keep working; the in-app picker skips them (Variants.LEGACY).
- Touch and hold a widget -> "Widget settings" (reconfigurable config activity PlaceConfigActivity): per-widget background Solid / Glass / Clear with a live preview, plus the place it shows. The Settings screen background choice is only the default.

## Purrcast x Zamoled (owner's idea: the weather app and the wallpaper app work together)
Zamoled = github.com/VK-VfX/nikopickzamoledz (Kotlin/Compose, package com.nikopick.zamoled, default branch claude/hopeful-noether-lcc0fj,
a push to that branch publishes a release, so use a feature branch). It makes seeded AMOLED wallpapers, has a daily-wallpaper worker (AutoWallpaper.kt),
a Material You palette, a "widget-safe" toggle, a Cat Club (12 breeds) and the deep link zamoled://w?k=<recipe>. It only talks to GitHub and has no location.
Plan, in phases:
1. Define a tiny "mood" contract: CLEAR_DAY, CLEAR_NIGHT, DAWN, DUSK, CLOUDY, RAIN, HEAVY_RAIN, STORM, HAZE/FOG, HOT. Only these buckets cross between the apps, never location.
2. Simplest link: Purrcast opens a new Zamoled deep link such as zamoled://weather?mood=RAIN&day=0 (Zamoled picks style + palette, the user taps Apply). Add an action
   "Wallpaper for today" to the morning briefing notification. No permissions between the apps.
3. Automatic: Zamoled "Follow the weather" source for its daily worker, reading a read-only Purrcast ContentProvider (mood only), changing the wallpaper only when the
   mood changes and at most a few times a day.
4. Cat Club link: Purrcast streak / unlocked cats unlock matching Zamoled cat wallpapers (fits the Cat Club collection idea above).
5. "Purrcast x Zamoled look" preset: pitch-black wallpaper + Purrcast Clear widgets + Material You colours.
Refinement (owner, from their real home screen: Zamoled Data Rain wallpaper + Purrcast clear widgets): a dedicated **Purrcast section in Zamoled**.
- "Make room for Purrcast": generalise Zamoled's widget-safe (Core.kt Renderer, SAFE_TOP = 0.2, option letter 's' in the recipe key) from one top band to quiet zones
  (dim the art to about 15% inside rectangles instead of blanking it), so any style, including Data Rain, stays readable behind clear widgets. New option letters keep old keys valid.
- "Match my home screen": in Zamoled's preview, drag boxes showing the real Purrcast widgets (their preview images) to where they sit; the zones are saved with the recipe.
  Owner's layout for reference: clock 4x2 on top (y 8-30%), icon 2x2 mid-left (y 37-50%), heads-up mid-right (y 32-54%).
- Purrcast palettes (cat orange, Google blue, amber) and cat scenes placed to peek over the clock widget.
- Purrcast side: a soft text shadow in Clear/Glass widgets for legibility over busy wallpapers.
Zamoled is Gradle/Compose and may not build in the sandbox: use a feature branch and let its CI compile it.
Rules: no snow-only dependencies (owner is in Malaysia: rain, thunder, haze, heat, night, sunrise/sunset are the common moods); do not add install permissions
(Zamoled was flagged by Play Protect for that); only change wallpapers on a mood change to protect battery.

## Built, waiting for a release (owner approved all seven; next release is a minor bump, 2.6.0)
- **Commute rain check** (`core/Commute.java`, Store `commute*`, `Jobs.scheduleCommuteAlarm`, `Notifier.commute`): set Out and Home times, trip length, weekdays only. A heads-up goes out 45 min before leaving: "Rain at 5:30, leave early" with a leave-by time. Long-press Out or Home in Settings to switch one trip off.
- **UV safe-sun timeline** (`core/UvPlan.java`, card + widget "UV today"): hourly bars, cover-up window, rough burn time for fair skin at the peak.
- **Moon phase** (`core/Moon.java`, card + widget "Moon"): pure maths, no network; lit share, next full/new moon, a stargazing line.
- **Weekly recap** (`core/Recap.java`, card + widget): the last 7 days from Open-Meteo `past_days=7`, cached 6 h (`Updater.fetchRecap`).
- **Quick Settings tile** (`android/QuickTile.java`): temperature, "Rain in 20 min" when rain is close; tap opens Purrcast.
- **What to wear** (`core/Outfit.java`, card + widget, also a line in the morning briefing): tropical first (sunscreen, umbrella), scarf only when it is really cool.
- **Share this weather** (`android/WeatherShare.java`): a portrait picture saved to Pictures/Purrcast and sent to the share sheet (text only below Android 10).
JVM checks: `tools/app/skypix/tools/FeaturesTest.java`; look at the new cards with `MODE=extras scripts/preview.sh build/preview`.

## Built, waiting for a release: Festive 2026 (owner said build; version 2.7.0, code 29)
Contract: `docs/FESTIVE.md`, vectors `docs/festive-vectors.json`, art list `docs/FESTIVE-ASSETS.md`. Decided by the phone's local date only; the windows are the 2026 season (4 Dec 2026 to 3 Jan 2027), any other year is the normal app.
- **Rules** (`core/Festive.java`, JVM test `tools/.../FestiveTest.java`): phase none|season|doomsday|christmas|afterglow, event, daysTo, stage, plus the copy, the hero look per phase and the trio art names.
- **Settings** (Store `festive_on`, `doomsday_on`, `snow_on`, all default on, also in the backup): Festive look (master), Doomsday Week (off = those dates use the season look), Falling snow (also off when `ANIMATOR_DURATION_SCALE` is 0, and never in Doomsday Week).
- **Hero cat**: `Glyphs.HERO_LOOKS` is 8; `HERO_RANDOM_LOOKS` (5) is what a random pick may use, so outside the festive weeks nothing changes. `Glyphs.festiveLook` (set by `Store.applyHero` and each widget refresh) forces look 5 (season, afterglow), 6 (Doomsday Week) or 7 (Christmas Week) wherever the hero cat shows (streak card, widgets), under the unchanged unlock rules.
- **Today**: `Ui.FestiveCard` (label, headline, sub; 4dp edge, holly red, teal in Doomsday Week with iron grey text and no red), the countdown caption under the temperature on the Now wide card (`Cards.Data.festiveCaption`), `Ui.Snow` (24 flat dots, own layer, no touches).
- **Christmas Week trio**: the weather cat (plain Noto) with Santa cat and Santa (`cat_trio_<mood>`, or `cat_pair_<mood>` when the slot is narrow) on the Now wide card and the 4x2 widget (static art, `Gfx.emojiFit`), a small pair in the saved-places rows, `cat_santacat_<mood>` as the notification large icon (not on emergency alerts). Fri 25 Dec uses the `day` art.
- Help: the Cat Club "How it works" dialog has a Festive weeks section.
- Not done on purpose: Zamoled and Maps and Cats (own contract), the Cat Club provider (no new column), a new widget size.
- Checks: `FestiveTest`, `MODE=festive scripts/preview.sh build/preview` (Now wide per phase and the hero looks). Not yet on a real phone: the festive card, snow layer, settings rows and notification icon are Android views.

## Released: the redesign (4.0.0, code 34)
- **Sky card** (`android/SkyCard.java` for the words, `android/SkyStage.java` for the picture): three flat bands of sky, one drawing per weather, and a clock on a shelf. The weather cat pushes the old minute off the edge: 1.9 s before each minute, on a tap, and once after opening; five quick taps clear the whole clock. Rules in `core/SkyScene.java` (which sky, colours at 7:1, words that never claim more than the forecast says) and `core/Shove.java` (the timeline). About 30 frames a second while waiting, full rate while pushing, nothing when off screen; with "Remove animations" it is a still picture that follows the minute. A saved place in another time zone shows the time there.
- **Captain Whiskers** (`android/Captain.java`): the hero cat with a checked cape, one check per streak day up to 50, and a pose per weather. Eight cloths, same numbers as the old looks (5 season, 6 Doomsday Week, 7 Christmas). Unlock rules unchanged. The widgets use pictures of him, `res/drawable-nodpi/cat_hero_<mood>_<look>.png`, made with `scripts/render.sh <dir> heroes`. Zamoled and Maps and Cats still have the old hero pictures.
- **Fonts**: Anybody (headings, numbers) and Recursive (the rest) in `res/font`, set in `Kit`; type sizes are smaller everywhere. Home-screen widgets use them too since 4.1.0.
- **Checks**: `scripts/test.sh` (`SkySceneTest`), `scripts/render.sh <dir>` draws the real screens to PNG on a computer: every sky, the whole push, five taps, 288 to 600dp, 200% text, light theme, no animations, no cats. Not on a real phone yet: smoothness, battery, TalkBack.

## Released: the widget redesign (4.1.0, code 35)

The owner approved the mock of 4 clocks and 17 weather widgets.

- **Drawing**: `core/SkyArt` (sky bands, weather, shelf, cat, words), `core/WeatherCards`, `core/ClockCards`. `Cards.render` only picks one. Layouts are in the mock's units (338 x 158 wide, 158 x 158 small) and scaled, so one layout serves every cell size. Outlines are SVG path text read by `core/PathText`, the same on Android and in the previews.
- **Settings kept**: dark (black sky), see-through (no sky, words with a halo), frosted, Material You (darkened to 7:1), units, 24 h, cats off, festive (Santa hat in Christmas Week; snow on the digits and lights in snowy weeks).
- **Unlock animation**: 46 pictures, 0.1 s apart; anything that keeps moving repeats within 16 pictures, equal pictures are sent once, so they can be sharp. The minute tick waits while it plays. Clocks play too, also before the first forecast.
- **Checks**: `WidgetsTest` (no word leaves a widget or lands on another, all sizes and settings, missing numbers, the animation ends still); `scripts/render.sh <dir> widgets` draws them with Android's own graphics and runs the unlock animation. `WidgetBoard` makes a sheet of any widget, size, sky and look.
- **Changed content**: wide Now shows feels-like instead of humidity; Details has no dew point, air temperature or wind direction; Location has no signal bars. The masked super cat is no longer on widgets, only in the app.

## Released: busy cats and seasons (4.2.0, code 36)

The owner approved the mock (name on top, a different act per widget, seasonal look, paw rules).

- **Acts**: `SkyArt.job` picks what the cat of each widget does from the weather and the hour (Now bats at a butterfly, Forecast has binoculars, Rain soon goes fishing ...); `actBack`/`actFront` draw it, `dress` adds the clothes.
- **Paw rule (owner)**: the pink beans show only when the open palm faces you (`palm`). Holding something shows the back of the paw wrapped around it (`arm`, the thing, `fist`), and a paw resting on a shelf is `paws`.
- **Seasons**: `core/Season.java` turns the date at the place, its country and its latitude into one event. Moon-based days come from tables to 2045; Eid can be a day off. No four seasons closer than 28 degrees to the equator, no winter or snow where the coming days are warmer than 10 on average. Lunar New Year, Eid, Diwali and Mid-Autumn decorate the sky and shelf, never the cat. National days use a made-up flag. When two overlap, the one whose own day is nearer wins.
- **Switch**: "Seasonal look" is the old "Festive look" (`festive_on`), so anyone who had turned that off gets plain widgets. In Doomsday Week the widgets have no other event. The Today screen still follows `core/Festive.java` only.
- **Places** store the two-letter country (`cc`). Older saves are matched by the country's name until the next lookup.
- **Small sizes**: things that hang from the sky are left out where words stand there.
- **Checks**: `SeasonTest` (dates per country), `WidgetsTest` (every event on every widget and size, ordinary place names never cut, both main clocks say where). Not on a real phone yet.

## Other ideas not built yet
- Pollen / allergy levels.
- Ongoing notification or lock-screen line.
- Mascot widget that reacts (asleep at night, awake at sunrise, purrs when petted), more costumes.
- OTA polish: changelog screen, Wi-Fi only installs, rollback. Translations, settings backup/restore.

## The trinity: Purrcast, Zamoled, Maps and Cats
Three apps by the same owner that open each other. Done: each app has a "The trio" list that opens the others when installed
(package ids `app.skypix.weather`, `com.nikopick.zamoled`, `app.mapsandcats`, declared in `<queries>`) or falls back to their GitHub page.
Maps and Cats side is NOT done yet: it needs push access to `VK-VfX/Not-An-Ordinary-Alarm-Clock` (a web app packaged with Capacitor, `android/` module, `app.js`).
Ideas: Maps and Cats gets a weather chip and cat from Purrcast; Zamoled wallpapers from Maps and Cats trips; shared cat set across all three;
deep links (`zamoled://w?k=...`, a future `purrcast://`, `mapsandcats://`).

## Trio links built (see /docs/TRIO.md in the repo root)
Cat Club read-only counts in all three apps, place hand-offs (Purrcast <-> Maps and Cats), "Wallpaper for this weather" (Purrcast -> Zamoled),
sibling version lines. Not built yet: weather chip on a Maps and Cats destination (own forecast call), Zamoled daily wallpaper by weather mood,
commute rain alerts from Maps and Cats Home/Work, walk-to-wallpaper from Quest stats.
