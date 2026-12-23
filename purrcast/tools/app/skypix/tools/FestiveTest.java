package app.skypix.tools;

import app.skypix.core.Festive;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.json.JSONArray;
import org.json.JSONObject;

/** Runs every case in docs/festive-vectors.json through Festive.on, plus the switch rules and the copy. Usage: FestiveTest path/to/festive-vectors.json */
public final class FestiveTest {
    private static int fail, checks;

    private static void check(String name, String what, Object got, Object want) {
        checks++;
        if (!String.valueOf(got).equals(String.valueOf(want))) {
            System.out.println("FAIL " + name + ": " + what + " got " + got + " want " + want);
            fail++;
        }
    }

    public static void main(String[] args) throws Exception {
        String text = new String(Files.readAllBytes(new File(args[0]).toPath()), StandardCharsets.UTF_8);
        JSONArray cases = new JSONObject(text).getJSONArray("cases");
        for (int i = 0; i < cases.length(); i++) {
            JSONObject c = cases.getJSONObject(i);
            String date = c.getString("date");
            String[] p = date.split("-");
            Festive.Info f = Festive.on(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]));
            check(date, "phase", f.phase.id(), c.getString("phase"));
            check(date, "event", f.event, c.isNull("event") ? null : c.getString("event"));
            check(date, "daysTo", f.daysTo < 0 ? null : f.daysTo, c.isNull("daysTo") ? null : c.getInt("daysTo"));
            check(date, "stage", f.stage, c.isNull("stage") ? null : c.getString("stage"));
        }
        check("vectors", "case count", cases.length(), 37);

        // other years are never festive
        check("2025-12-20", "phase", Festive.on(2025, 12, 20).phase.id(), "none");
        check("2027-12-20", "phase", Festive.on(2027, 12, 20).phase.id(), "none");

        // switches
        Festive.Info doom = Festive.on(2026, 12, 15), xmas = Festive.on(2026, 12, 22), season = Festive.on(2026, 12, 5);
        check("festive off", "phase", Festive.effective(xmas, false, true).phase.id(), "none");
        check("festive off", "active", Festive.active(Festive.effective(xmas, false, true)), false);
        check("doomsday off", "phase", Festive.effective(doom, true, false).phase.id(), "season");
        check("doomsday off", "event", Festive.effective(doom, true, false).event, null);
        check("doomsday off", "look", Festive.heroLook(Festive.effective(doom, true, false)), 5);
        check("doomsday off, christmas", "phase", Festive.effective(xmas, true, false).phase.id(), "christmas");
        check("doomsday on", "look", Festive.heroLook(Festive.effective(doom, true, true)), 6);
        check("season", "look", Festive.heroLook(season), 5);
        check("christmas", "look", Festive.heroLook(xmas), 7);
        check("afterglow", "look", Festive.heroLook(Festive.on(2026, 12, 30)), 5);
        check("none", "look", Festive.heroLook(Festive.on(2026, 11, 1)), -1);
        check("null", "look", Festive.heroLook(null), -1);

        // copy (docs/FESTIVE.md)
        check("caption", "4 doom", Festive.caption(Festive.on(2026, 12, 14)), "4 DAYS TO DOOMSDAY");
        check("caption", "1 doom", Festive.caption(Festive.on(2026, 12, 17)), "1 DAY TO DOOMSDAY");
        check("caption", "doom peak", Festive.caption(Festive.on(2026, 12, 18)), "DOOMSDAY");
        check("caption", "doom sat", Festive.caption(Festive.on(2026, 12, 19)), "DOOMSDAY WEEK, FINAL DAYS");
        check("caption", "doom sun", Festive.caption(Festive.on(2026, 12, 20)), "DOOMSDAY WEEK, FINAL DAYS");
        check("caption", "4 xmas", Festive.caption(Festive.on(2026, 12, 21)), "4 DAYS TO CHRISTMAS");
        check("caption", "1 xmas", Festive.caption(Festive.on(2026, 12, 24)), "1 DAY TO CHRISTMAS");
        check("caption", "xmas peak", Festive.caption(Festive.on(2026, 12, 25)), "CHRISTMAS DAY");
        check("caption", "boxing", Festive.caption(Festive.on(2026, 12, 26)), "BOXING WEEKEND");
        check("caption", "season", Festive.caption(season), "");
        check("label", "season", Festive.cardLabel(season), "FESTIVE FORECAST");
        check("label", "doom", Festive.cardLabel(doom), "DOOMSDAY WEEK");
        check("label", "xmas", Festive.cardLabel(xmas), "CHRISTMAS WEEK");
        check("label", "xmas day", Festive.cardLabel(Festive.on(2026, 12, 25)), "MERRY CHRISTMAS");
        check("headline", "season", Festive.headline(season), "Santa is napping. Doom Claus is in.");
        check("headline", "xmas", Festive.headline(xmas), "Santa Claws is on the way.");
        check("headline", "after xmas", Festive.headline(Festive.on(2026, 12, 26)), "Leftovers first. Nap second.");
        check("headline", "xmas day", Festive.headline(Festive.on(2026, 12, 25)), "Santa Claws was here.");
        check("headline", "doom day", Festive.headline(Festive.on(2026, 12, 18)), "Doomsday Day. Fitting.");
        check("sub", "doom day", Festive.sub(Festive.on(2026, 12, 18), "31° and partly cloudy"), "31° and partly cloudy");
        check("sub", "doom day no data", Festive.sub(Festive.on(2026, 12, 18), null), "");
        check("sub", "xmas day", Festive.sub(Festive.on(2026, 12, 25), null), "Check under the tree. The cat did.");
        check("sub", "season", Festive.sub(season, null), "He brought an umbrella, just in case.");
        // the app is for everyone: no Malay words and no single city in any line of the season
        for (int k = 4; k <= 34; k++) {
            Festive.Info i = k <= 31 ? Festive.on(2026, 12, k) : Festive.on(2027, 1, k - 31);
            String all = Festive.cardLabel(i) + " " + Festive.caption(i) + " " + Festive.headline(i) + " " + Festive.sub(i, null);
            check("for everyone", "day " + k, java.util.regex.Pattern.compile("(?i)\\b(lah|mamak|selamat|natal|shah alam|malaysia)\\b|0% snow").matcher(all).find(), false);
        }
        // doomsday lines rotate by day and are four different lines across the week
        java.util.HashSet<String> seen = new java.util.HashSet<String>();
        for (int d = 14; d <= 20; d++) if (d != 18) seen.add(Festive.headline(Festive.on(2026, 12, d)));
        check("rotation", "distinct doom lines", seen.size(), 4);
        // no snow in doomsday, snow elsewhere
        check("snowy", "doom", doom.snowy(), false);
        check("snowy", "xmas", xmas.snowy(), true);
        check("snowy", "season", season.snowy(), true);
        // art names
        check("trio", "walk", Festive.trioMood("walk", false), "plain");
        check("trio", "day", Festive.trioMood("cry", true), "day");
        check("trio", "plain", Festive.trioMood("kiss", false), "kiss");

        System.out.println(fail == 0 ? "FestiveTest OK (" + checks + " checks)" : "FestiveTest FAILED: " + fail);
        if (fail != 0) System.exit(1);
    }
}
