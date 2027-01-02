# Changelog

Newest first. Built from the git history and Zamoled's release notes. Entries for Purrcast and Maps and Cats are summarised from commit messages.

---

## Purrcast

- **4.3.0**: Doom Claus is retired. The Today card names the next festival where you are, with a countdown, and switches to the festival on the day (Hari Raya and Deepavali by their Malaysian names), with a cheerful line that fits the weather. The Doomsday Week and Falling snow switches are gone. The big temperature on the sky card rolls to its new value.
- **4.2.0**: Every widget cat has his own act that follows the weather and the time of day. Widgets dress up for holidays and seasons of the place they show, with one switch (Seasonal look) to keep them plain. The Clock and Sky clock show the place on top, in every size.
- **3.0.0** (not released yet): A new look in three pages at the bottom of the screen: Today, Places and Settings. A big sky card with the cat, one tip that matters today, and a Places page where every saved place shows its own weather.
  - Faster: pages change in place instead of being drawn again, so your scroll position stays. Loading weather, streaks and widgets happens in the background, and cards only animate while you can see them.
  - Sheets you can drag closed replace every pop-up. Adding a place searches as you type. The commute check has two plain switches, one for each trip.
  - Fixed: a refresh loop when offline, streak milestones celebrated twice, no streak reminder without a widget on the home screen, stopped updates that never tried again, an update button stuck on "busy", and crashes from pop-ups opening on a closed screen.
  - The unlock animation reuses its frames when the weather has not changed.
- **2.9.0**: Streak notifications: a gentle nudge at 8 pm on days you haven't opened the app yet (from day 2), and a one-time celebration at 7, 14, 30, 50 and 100 days. The widget service notification is trimmed down.
- **2.8.0**: New weather cats: 23 reactions built from Google Noto cats (a standing cat in perfect weather, sunny patch, cosy rain, rainbow, breezy, windy, hazy, disaster, sleepy and more) replace the old weather faces on every card and widget. The festive looks carry over: Doomsday Week hood and mask, Christmas Week Santa hat. The hero cat stays on the streak card.
- **2.7.0**: Festive 2026: a Doom Claus hero cat, Doomsday Week (14 to 20 Dec) and Christmas Week (21 to 27 Dec) with countdowns and a festive card, falling snow, the plain Noto cat paired with a Santa cat and Santa in Christmas Week. Three switches in Settings: Festive look, Doomsday Week, Falling snow. Ends 3 Jan 2027.
- **2.6.0**: Seven new things: a commute rain check ("Rain at 5:30, leave early" before you set off), a UV safe-sun timeline, a moon phase card and widget, a weekly recap, a Quick Settings tile, a What to wear cat (also in the morning briefing) and Share this weather as a picture. Four new resizable widgets: Moon, UV today, What to wear and Weekly recap.
- **2.5.1**: The status bar icon is now a cat resting on a cloud beside a sun.
- **2.5.0**: The supercat power-up animation on the streak card: it springs in with rings of light the first time each 10-day step shows (not with animations off).
- **2.4.0**: The supercat arrives at a 10 day streak and grows happier each day (still reacting to your weather). If the streak breaks the shield can save it up to 7 days; once it is spent the cat goes back to the plain Noto cat, sad for two days and confident from the third. Widgets show the supercat only from day 10.
- **2.3.0**: A fresh look (soft violet streak ring, rounder cards, a weather-tinted header), the masked hero cat on every widget in five mask looks (a different one each refresh), a Show hero cat switch, save and restore your progress with a short code (notes, screenshot card, calendar, file), and holistic place names: a council is never the place, the title names the state (Shah Alam, Selangor), the closest town is found when the map has none. Small widgets show the whole place name.
- **2.2.1**: The Clock widget shows the whole place name (it wraps over up to three lines instead of cutting it off).
- **2.2.0**: One shared streak (the highest across the three apps), a log for bug reports in About, open-source notices, clearer privacy and alert wording.
- **2.1.0**: A day streak of your own plus the Streak Shield (saves up to 7 missed days when all three apps are installed). MET Malaysia alerts removed; warnings use plain wording from Open-Meteo only. Hero cat art and the weather mood are shared with the other two apps.
- **2.0.0**: New look: snappier taps, smoother cards, a teal edge on every card, clearer text in light mode.
- **1.0.18**: Small under-the-hood tidy-up. Nothing new to see.
- **1.0.17**: Weather refresh retries (up to 3 tries, short back-off) when Open-Meteo is briefly busy (503, 429, timeouts) instead of giving up.
- **1.0.16**: Streak wallpaper: every 10 days of Purrcast streak unlocks a special Zamoled wallpaper, and the streak count is no longer capped at 64 days. Explains how streak, Cat Club and rewards work.
- **1.0.15**: Fixed the settings switches ignoring taps.
- **1.0.14**: Fixed switches not redrawing.
- **1.0.13**: Signing key moved out of the repo into the private keys repo.

## Zamoled

- **10.2.0**: Numbers that roll: the "pixels off" number on a wallpaper and your Cat Club streak roll to their new value, with the trio's quick, no-bounce timing (they just change with Remove animations on). Doom Claus is retired: the Cat Club weather cat always wears its everyday look.
- **10.1.0**: Chat Pattern becomes Doodle Wall: 42 new hand-drawn illustrations, random sizes from small to large, tight packing with tiny stars in the gaps; Detail goes from a few doodles here and there (Minimal) to edge to edge (Dense). Lab's line look gets the same sizes and stars.
- **10.0.1**: Every Customize tool now changes the picture. Chat Pattern looks more like a chat background (three sizes, packed closer, near upright) and gets the Arrangement row; Lab pages in the chat look follow it too. Christmas designs offer only arrangements they really draw, with Classic and Mirror for the three scenes.
- **10.0.0**: The wallpapers, redrawn. Doodle and Lab in a clean sticker style (flat colour, a crisp band of shade, a gloss highlight, an even outline), 16 new doodles, and new Doodle styles: Chat Pattern (line doodles packed under a soft colour gradient, like a chat background), Kawaii, Line Art and Neon. Every Lab topic has 10 to 12 icons and many pages use the chat look. A new Art world: Mandala, Rose Window, Ridgelines, Line Waves and Bauhaus. Skyline, Night Highway and Fireflies are redrawn and the other worlds are bolder. Night Photos are gone.
- **9.0.0** (not released yet): A full redesign. A wallpaper grows out of the card you tap, follows your finger sideways to the next one and closes when you pull it down. Three pages (Explore, Categories, Favorites), one Customize sheet, and your own words on any wallpaper.
  - Fixed: edits lost when turning the phone, Back after Shuffle, saves and sets that stopped when you left the screen, favourites in a random order, and the daily wallpaper giving up after a failed try.
  - Lighter: pictures are looked up and drawn in the background, neighbours are ready before you swipe, and Settings opens at once.
- **8.8.1**: Fixes "Unexpected download address" when updating in the app (the repo moved to a new GitHub name). Install it by hand once.
- **8.8.0**: The Cat Club card shows Purrcast's new weather cat for the weather Purrcast last saw, in the festive look of the day (Doomsday hood and mask, Christmas Santa hat). Needs Purrcast 2.8.0.
- **8.7.0**: A pitch-black Christmas wallpaper category with 13 styles (Snowfall, Crystals, Star of Night, Frosted Crystal, Falling Gold, Glass Baubles, Snow Globe Night, Northern Ribbon, Aurora Ridge, Bokeh Lights, Moon Forest and richer Snowfall and Crystals). Every control works on every style. Listed until 3 Jan 2027; saved favourites keep opening.
- **8.6.0**: A fresher look for every wallpaper: a soft glow around the brightest parts (moons, fire, lines, lit windows, code) with the rest of the screen still pure black, and 16 retuned palettes. Crisp styles (doodles, pixel art, photos, words, Glance) keep their edges.
- **8.5.0**: The supercat power-up animation in the Cat Club card: it springs in with rings of light the first time each 10-day step shows (not with remove-animations on).
- **8.4.0**: The supercat rules (day 10, happier each day, sad then confident plain cat after a spent shield), and a brand new Supercat streak wallpaper: a big portrait in a halo of light, rays, rings and stars that grows richer every 10 days. Hero Club unlocks only while the supercat is out.
- **8.3.0**: A fresh look (violet streak ring, rounder cards), the hero cat in the Cat Club card, Hero Club wallpapers (when all three apps are installed), a pixels-off badge on every wallpaper card, a richer lock-screen preview, and save and restore your progress with a short code.
- **8.2.1**: The Windows zip now carries the licences of the fonts and libraries it ships (THIRD-PARTY.txt). Nothing else changes.
- **8.2.0**: One shared streak (the highest across the three apps), a log for bug reports in About (shows why an update install failed), open-source notices.
- **8.1.0**: Your own day streak and the Streak Shield, shown in the Cat Club card. Hero cat art is bundled for what comes next.
- **8.0.0**: Night Photos world, short editor tabs, calmer buttons, denser or airier doodles. "For Pixel" removed.
- **6.5.0**: New Space world: Ascent (a shuttle climbing away from the planet's edge), Lone Satellite and Comet. Star field, one small subject, a thin edge of light, over 95% of pixels off.
- **6.4.0**: The trio. Cat Club numbers shared with Purrcast and Maps and Cats, a wallpaper for the weather (sent by Purrcast), and a special Cat Club wallpaper for every 10 days of Purrcast streak.
- **6.3.0**: Updates install inside the app: Settings → Check for updates → Install. Favorites stay.
- **6.2.1**: About card, Telegram and sibling-app rows readable again (dark text on a dark card). Shared teal accent and the trio list.
- **6.0.2**: Safer and quieter. Removed the "install apps" permission and built-in installer after Play Protect warnings, HTTPS only, backups off, no code scrambling, release-only builds, SHA-256 listed on every release.
- **6.0.1**: Smooth scrolling in the wallpaper feed (background previews, lighter cards, baseline profile). First Windows version.
- **6.0**: In-app updates, a new look (condensed headings, mono captions, leaf-shaped cards, floating dock), Pixel Galaxy, Cat Club toys, Space Doodles characters, Corrupted code effects, black-level presets.

(There is no 6.1 / 6.2.0 note in the repo.)

## Zamoled for Windows

- **1.0.0**: Now released on its own (tag `zamoled-windows-v<version>`), separately from the Android app, so a phone update no longer means a Windows update. Same generators and the same look as Zamoled 8.2.1.

## Maps and Cats

- **3.1.0**: Smoother motion: map moves glide on the same curve as the rest of the app (Bezier Easing), and the speedometer, XP and level numbers roll when they change. Doom Claus is retired: no Doom Claus card, switch, look or rare cat.
- **3.0.0** (not released yet): A full redesign. The bottom panel follows your finger and settles at three heights. The arrow glides along the road instead of jumping, and the road behind you fades. Own icons for places and turns, saved and recent places the moment you type, drive and walk times side by side, coffee, fuel and rest stops with the minutes they add. Fixes: navigation goes on after a stop, one clear way out of it, the map no longer waits for a slow server, Android Auto keeps its map style. Asks the new project address for updates first.
- **2.11.0**: Android Auto uses a native map and native turn-by-turn guidance.
- **2.10.0**: Android Auto: navigate on the car screen (sideloaded), with a natural voice that turns your music down while it speaks.
- **2.9.1**: Fixes "Unexpected download address" when updating in the app (the repo moved to a new GitHub name). Install it by hand once.
- **2.9.0**: The Cat Club block shows Purrcast's new weather cat for the weather Purrcast last saw, in the festive look of the day (Doomsday hood and mask, Christmas Santa hat). Needs Purrcast 2.8.0.
- **2.8.0**: Festive 2026: Doom Claus hero cat, Doomsday Week and Christmas Week cards with countdowns, falling snow, festive route dots, a snowflake catch puff, a rare Doom Claus cat on Fri 18 Dec and a rare Santa cat on Fri 25 Dec. Three switches in Settings. Ends 3 Jan 2027.
- **2.7.0**: Weather chips on destinations, Home and Work, and a commute rain check: about 45 minutes before you leave it says "Rain at 5:30, leave early" (also while the app is closed on Android).
- **2.6.0**: The supercat power-up animation: it pops in with rings of light the first time each 10-day step shows (not with reduced motion on).
- **2.5.0**: The supercat arrives at a 10 day streak and grows happier each day; before that, or after a spent shield, the plain Noto cat (sad for two days, confident from the third).
- **2.4.0**: Search and results point at the real town and the state (never a council; a council typed as a place is searched as the place it governs), "Near you" names where you are, route time chips on the map, a catch burst in Quest mode, the hero cat and its walking parade, save and restore your progress with a short code, a violet streak ring and a rounder look.
- **2.3.0**: One shared streak, a log for bug reports in About, open-source notices, navigation and privacy wording. Web search now uses Wikipedia only; typing searches Photon, Enter also asks Nominatim.
- **2.2.0**: Your own day streak and the Streak Shield, shown in the Cat Club line. Hero cat art is bundled for what comes next.
- **2.1.0**: Green Start and red End buttons, honest time ranges (no live traffic), 3D switch moved to Settings, clearer map buttons.
- **1.1.0**: Waze-style navigation (snaps to the road, smooth arrow, earlier voice prompts, route-distance turns, speed-adaptive voice, turn zoom, auto re-center, overview, ETA from observed speed). Fully open-source search plus real web search (DuckDuckGo/Bing + Wikipedia) that reads coordinates off pages; paste coordinates or map links. Results as numbered pins on the map with a card strip. Quest mode gets the same search and navigation, and auto-enters walking mode when GPS detects walking.
- **1.0.6**: 3D navigation arrow with a choice of vehicles (arrow, hatchback, sports car, plane, cat), stops along the route, speed limit sign, cat co-pilot voice, rain at the destination, speed-aware camera, trip bar.
- **1.0.5**: Speedometer and a meow at 80 km/h (adjustable). Screen stays on during navigation and Quest walks.
- **1.0.4**: True AMOLED black map, warm light map, 3D buildings and 3D navigation camera. Traffic feature removed.
- **1.0.3**: The trio: Cat Club, place link and weather here shared with the other two apps.
- **1.0.2**: Updates install inside the app, like Purrcast.
- **1.0.1**: Not in the history. The release signing key now comes from secrets.
