package app.skypix.tools;

import app.skypix.core.Cards;
import app.skypix.core.PlaceLine;
import app.skypix.core.Tip;
import app.skypix.core.Weather;

/** The short lines on the place cards, the tip row and the sky card. */
public final class PlaceLineTest {
    private static int fail;

    private static void check(String name, Object got, Object want) {
        if (!String.valueOf(got).equals(String.valueOf(want))) { System.out.println("FAIL " + name + ": got " + got + " want " + want); fail++; }
    }

    private static String line(String sky) { Cards.Data d = Samples.data(sky, false, false); return PlaceLine.of(d.weather, d.nowSec, -1, false); }

    public static void main(String[] args) {
        Cards.Data clear = Samples.data("clear", false, false);
        check("a new place says so for ten minutes", PlaceLine.of(clear.weather, clear.nowSec, 60_000, false), "Just added");
        check("no weather yet", PlaceLine.of(null, clear.nowSec, -1, false), "Checking the sky\u2026");
        check("night", line("night"), "Night there now");
        check("storm later", line("storm"), "Storm around 5 PM");
        check("snow", line("snow"), "Snowing now");
        check("fog", line("fog"), "Foggy now");

        // a dry afternoon, then rain two hours from now
        Weather w = clear.weather;
        for (int i = 0; i < w.hPop.length; i++) w.hPop[i] = 0;
        check("dry afternoon", PlaceLine.of(w, clear.nowSec, -1, false), "Clear all evening");
        int at = w.hourIndex(clear.nowSec) + 2;
        w.hPop[at] = 80;
        check("rain on the way", PlaceLine.of(w, clear.nowSec, 11 * 60_000, false), "Rain around 5 PM");
        check("rain on the way, 24 hour phone", PlaceLine.of(w, clear.nowSec, -1, true), "Rain around 17:00");

        Cards.Data night = Samples.data("night", false, false);
        check("the night sky card gives the low", Tip.skyLine(night.weather, night.units, night.nowSec).startsWith("Low of "), true);
        check("the day sky card gives what it feels like", Tip.skyLine(clear.weather, clear.units, clear.nowSec).startsWith("Feels like "), true);
        for (String sky : new String[]{"clear", "night", "rain", "storm", "snow", "cloudy", "fog", "partly"}) {
            Cards.Data d = Samples.data(sky, false, false);
            Tip t = Tip.of(d.weather, d.units, d.nowSec);
            if (t.title.isEmpty() || t.detail.isEmpty() || t.icon == null) { System.out.println("FAIL tip for " + sky + " is not complete"); fail++; }
            if (t.title.length() > 40) { System.out.println("FAIL tip for " + sky + " is too long: " + t.title); fail++; }
        }
        System.out.println(fail == 0 ? "PlaceLineTest: all passed" : fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
