# Festive 2026 (shared contract for Purrcast, Zamoled, Maps and Cats)

Owner decisions (Dec 2026): Doom Claus look in Purrcast and Maps and Cats, a Doomsday Week and a Christmas Week, pitch-black Christmas wallpapers in Zamoled.
No network: everything is decided by the phone's local calendar date. Windows and expected results: `docs/festive-vectors.json` (checked in each app's tests, like the streak vectors).

## Windows (local date, inclusive)
| Dates | Phase | Look |
|---|---|---|
| 4 to 13 Dec | season | Doom Claus hero cat (iron mask, green hood, Santa peak), festive card, snow |
| Mon 14 to Sun 20 Dec | doomsday | Doomsday cat (iron mask, green hood, NO Santa), teal and iron only, no snow dots. Countdown to Fri 18 |
| Mon 21 to Sun 27 Dec | christmas | Red hero cat in a Santa hat, holly red, snow, plain Noto cat + Santa cat + Santa trio. Countdown to Fri 25 |
| 28 Dec to 3 Jan 2027 | afterglow | same as season, no countdowns |
| otherwise | none | normal app |

## Switches (Settings, each app that has the feature)
- **Festive look** (default on): master switch. Off means the normal app in every phase.
- **Doomsday Week** (default on, Purrcast and Maps and Cats): off means the doomsday dates fall back to the season look.
- **Falling snow** (default on): snow dots; also off whenever the system "remove animations" is on (still dots or nothing).
- Zamoled has only the Christmas wallpaper category (visible until 3 Jan 2027 inclusive, then hidden; saved favourites and shared links of those styles keep opening).

## Look rules
- Pure black stays. Teal #3DF5D0 stays the action colour. Holly red #FF6B6B (light theme #B3261E) is a decorative garnish: one 4dp card edge per screen, ribbon, route dots. No gradients, no glow in UI.
- Doomsday Week: no holly red garnish (the existing red warning rows stay, they mean danger). Teal edge and iron grey #B7BDC8 only. Doom green and gold are art-only.
- Contrast on black must stay >= 7:1 for text. Targets 48dp. Respect remove-animations and font scale 200%.
- Emoji: only Noto cats, plus (owner decision, Christmas Week only) the Noto Santa Claus figure as drawn art. Santa and Santa cat are never emoji characters in text; notification text keeps one plain cat emoji.
- In-app wording uses "Doomsday Week" only: no film title, studio name or logos. Art is our own homage.

## Copy (keep short; for everyone: plain English, no Malay words, no single city)
- These are Purrcast's lines (Dec 2026). Maps and Cats (`mapsandcats/festive.js`) still has the older ones.
- season card: label FESTIVE FORECAST, "Santa is napping. Doom Claus is in.", sub "He brought an umbrella, just in case."
- doomsday caption: "4 DAYS TO DOOMSDAY" ... "1 DAY TO DOOMSDAY"; Fri 18 "DOOMSDAY"; Sat-Sun "DOOMSDAY WEEK, FINAL DAYS". Card label DOOMSDAY WEEK; rotate lines that do not claim any weather: "Weather: yes. Doom: also yes.", "Doom Claus checked the sky. Respect.", "Mind the Doom. Mind the tail.", "Almost here. Drink water."; Fri 18: "Doomsday Day. Fitting." with the real temperature and condition as sub.
- christmas caption: "4 DAYS TO CHRISTMAS" ... "1 DAY TO CHRISTMAS"; Fri 25 "CHRISTMAS DAY"; Sat-Sun "BOXING WEEKEND". Card label CHRISTMAS WEEK; "Santa Claws is on the way." (Sat-Sun "Leftovers first. Nap second.") ; Fri 25 label MERRY CHRISTMAS, "Santa Claws was here.", sub "Check under the tree. The cat did."
- Maps and Cats: Doomsday Day (Fri 18): rare Doom Claus cat, "Doom Claus cats everywhere", 5x spawn that day, +90 XP each. Christmas Day (Fri 25): rare Santa cat "Santa cat is out for a walk", gift drop (+90 XP) at every catch.

## Art contract (made by the art step, `trio-art`)
- Hero cat looks 5, 6, 7 next to the five existing ones, all 9 emotions, same file naming as today: look 5 = claus (season), 6 = doom (Doomsday Week), 7 = santa (Christmas Week).
- Santa trio art in `trio-art/santa/` (plain cat, Santa cat, Santa) per weather mood; credits in the NOTICE files.
- The art step also copies the final PNGs into each app's asset folder and lists names and sizes in `docs/FESTIVE-ASSETS.md`.
