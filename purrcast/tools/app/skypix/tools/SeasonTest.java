package app.skypix.tools;

import app.skypix.core.*;

/** The holidays and seasons the widgets dress up for: dates people can check on a calendar, in places with different ones. */
public final class SeasonTest {
    private static int checks, bad;

    private static void is(String want, int ymd, double lat, String cc, boolean cold) {
        String got = Season.on(ymd / 10000, ymd / 100 % 100, ymd % 100, lat, cc, cold);
        checks++;
        if (got.equals(want)) return;
        bad++;
        System.out.println("BAD " + ymd + " " + cc + ": " + got + ", not " + want);
    }

    private static void ok(boolean ok, String what) {
        checks++;
        if (!ok) { bad++; System.out.println("BAD " + what); }
    }

    public static void main(String[] a) {
        double kl = 3.1, sg = 1.3, delhi = 28.6, ny = 40.7, toronto = 43.7, london = 51.5, cape = -33.9, sydney = -33.9, tokyo = 35.7, jeddah = 21.5, sf = 37.8;
        // the same day in different places
        is("xmaswarm", 20261226, kl, "MY", false);
        is("xmas", 20261225, ny, "US", true);
        is("xmaswarm", 20261225, sydney, "AU", false);
        is("", 20261225, jeddah, "SA", false);
        // worldwide
        for (String cc : new String[]{"MY", "US", "ZA", "JP", ""}) {
            is("newyear", 20261231, 10, cc, false);
            is("newyear", 20270101, 10, cc, false);
            is("catday", 20270808, 10, cc, false);
            is("halloween", 20261031, 10, cc, false);
            is("valentine", 20270214, 10, cc, false);
        }
        is("", 20261231 - 2, sf, "US", false);
        // by country
        is("lunar", 20270206, kl, "MY", false);
        is("lunar", 20270205, sg, "SG", false);
        is("", 20270206, sf, "US", false);
        is("eid", 20270309, kl, "MY", false);
        is("eid", 20270311, kl, "MY", false);
        is("", 20270312, kl, "MY", false);
        is("eid", 20270516, jeddah, "SA", false);
        is("", 20270309, ny, "US", false);
        is("diwali", 20271029, delhi, "IN", false);
        is("diwali", 20271028, kl, "MY", false);
        is("halloween", 20271031, kl, "MY", false);
        is("moonfest", 20270915, kl, "MY", false);
        is("national", 20270916, kl, "MY", false);
        is("national", 20270831, kl, "MY", false);
        is("national", 20270704, ny, "US", false);
        is("summer", 20270704, london, "GB", false);
        is("national", 20270809, sg, "SG", false);
        is("catday", 20270808, sg, "SG", false);
        is("thanks", 20271125, ny, "US", false);
        is("thanks", 20261126, ny, "US", false);
        is("thanks", 20271011, toronto, "CA", false);
        is("autumn", 20271011, ny, "US", false);
        is("easter", 20270328, london, "GB", false);
        is("easter", 20270502, 38, "GR", false);
        is("easter", 20260412, 38, "GR", false);
        is("easter", 20260405, ny, "US", false);
        is("", 20270328, kl, "MY", false);
        // seasons turn around at the equator, and near it there are none
        is("spring", 20270415, tokyo, "JP", false);
        is("autumn", 20270415, cape, "ZA", false);
        is("summer", 20270720, ny, "US", false);
        is("winter", 20270720, -45, "NZ", true);
        is("", 20270720, sydney, "AU", false);
        is("summer", 20270115, sydney, "AU", false);
        is("winter", 20270115, toronto, "CA", true);
        is("", 20270115, sf, "US", false);
        for (int m = 1; m <= 12; m++) for (int day = 1; day <= 28; day++) for (boolean cold : new boolean[]{false, true}) {
            String e = Season.on(2027, m, day, kl, "MY", cold);
            ok(!(e.equals("spring") || e.equals("summer") || e.equals("autumn") || e.equals("winter")), "no four seasons in Kuala Lumpur, " + m + "/" + day);
            e = Season.on(2027, m, day, 10, "", cold);
            ok(!(e.equals("eid") || e.equals("lunar") || e.equals("national") || e.equals("easter") || e.equals("thanks") || e.equals("diwali") || e.equals("moonfest")), "nothing local without a country, " + m + "/" + day);
        }
        // the tables have every year
        for (int y = 2026; y <= 2045; y++) {
            String all = "";
            for (int m = 1; m <= 12; m++) for (int day = 1; day <= 30; day++) if (m != 2 || day < 29) all += Season.on(y, m, day, kl, "MY", false) + " ";
            for (String e : new String[]{"lunar", "eid", "diwali", "moonfest", "national", "newyear", "xmaswarm"}) ok(all.contains(e + " "), e + " in " + y);
        }
        // a place saved by an older version has only its country's name
        Place p = new Place();
        for (String[] q : new String[][]{{"Malaysia", "MY"}, {"United States", "US"}, {"United States of America", "US"}, {"South Africa", "ZA"}, {"T\u00fcrkiye", "TR"}, {"", ""}, {"Nowhere", ""}}) {
            p.country = q[0];
            ok(Season.code(p).equals(q[1]), q[0] + " is " + Season.code(p));
        }
        p.code = "sg";
        ok(Season.code(p).equals("SG"), "the code wins over the name");
        p.code = "MY";
        ok(Place.fromJson(p.toJson().toString()).code.equals("MY"), "the code is saved");
        // the date is the place's own: midnight in Auckland comes before midnight in London
        Cards.Data d = Samples.data("clear", false, false);
        d.place.lat = -36.8; d.place.code = "NZ"; d.weather.utcOffset = 13 * 3600;
        d.nowSec = 1798628400L - 1;   // 2026-12-30T10:59:59Z, 23:59:59 on the 30th in Auckland
        ok(Season.of(d).equals("newyear"), "Auckland: " + Season.of(d));
        System.out.println(bad == 0 ? "OK seasons (" + checks + " checks)" : bad + " bad of " + checks);
        if (bad > 0) System.exit(1);
    }
}
