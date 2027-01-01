package app.skypix.tools;

import app.skypix.core.Occasion;

/** The Today screen's seasonal card: festivals from the season engine, the next one named, positive lines, never Doom Claus. Usage: OccasionTest */
public final class OccasionTest {
    private static int fail, checks;

    private static void check(String name, Object got, Object want) {
        checks++;
        if (!String.valueOf(got).equals(String.valueOf(want))) {
            System.out.println("FAIL " + name + ": got " + got + " want " + want);
            fail++;
        }
    }

    public static void main(String[] args) {
        // Shah Alam, warm all year
        double lat = 3.07;
        check("2 Jan is still New Year", Occasion.on(2027, 1, 2, lat, "MY", false, Occasion.CLOUDY, true).label, "NEW YEAR");
        Occasion.Card jan5 = Occasion.on(2027, 1, 5, lat, "MY", false, Occasion.CLOUDY, true);
        check("5 Jan is not a festival", jan5.festival, false);
        check("5 Jan names Lunar New Year next", jan5.label, "NEXT UP  \u00b7  LUNAR NEW YEAR");
        check("5 Jan has a positive headline", jan5.headline.length() > 0, true);
        check("5 Jan counts down to the eve of Lunar New Year (5 Feb)", jan5.sub, "In 31 days.");
        check("the day before says tomorrow", Occasion.on(2027, 2, 4, lat, "MY", false, Occasion.CLOUDY, true).sub, "Starts tomorrow.");
        Occasion.Card lny = Occasion.on(2027, 2, 6, lat, "MY", false, Occasion.CLEAR, true);
        check("6 Feb 2027 is Lunar New Year in Malaysia", lny.label, "LUNAR NEW YEAR");
        check("a festival card carries a cheer too", lny.sub.length() > 0, true);
        check("Eid in Malaysia is Hari Raya", Occasion.on(2027, 3, 9, lat, "MY", false, Occasion.RAIN, true).label, "HARI RAYA");
        check("Eid elsewhere is Eid", Occasion.name("eid", "AE"), "EID");
        check("Diwali in Malaysia is Deepavali", Occasion.name("diwali", "MY"), "DEEPAVALI");
        // Seasonal look off: only the positive line
        Occasion.Card off = Occasion.on(2027, 2, 6, lat, "MY", false, Occasion.CLEAR, false);
        check("seasonal look off: no festival", off.festival, false);
        check("seasonal look off: plain label", off.label, "TODAY");
        // moods
        check("storm", Occasion.mood(95, 30, true), Occasion.STORM);
        check("rain", Occasion.mood(61, 30, true), Occasion.RAIN);
        check("mist", Occasion.mood(45, 30, true), Occasion.MIST);
        check("hot", Occasion.mood(2, 40, true), Occasion.HOT);
        check("night", Occasion.mood(1, 40, false), Occasion.NIGHT);
        check("clear", Occasion.mood(0, 28, true), Occasion.CLEAR);
        check("cloudy", Occasion.mood(3, 28, true), Occasion.CLOUDY);
        check("unknown feels", Occasion.mood(0, Double.NaN, true), Occasion.CLEAR);
        // every card for a whole year, in several places and weathers: never Doom, never empty
        String[] ccs = {"MY", "US", "GB", "IN", "AE", "AU", "JP", ""};
        double[] lats = {3.07, 40.7, 51.5, 28.6, 25.2, -33.9, 35.7, 0};
        String[] moods = {Occasion.CLEAR, Occasion.RAIN, Occasion.HOT, Occasion.NIGHT, Occasion.STORM, Occasion.MIST, Occasion.CLOUDY};
        int doom = 0, empty = 0;
        for (int p = 0; p < ccs.length; p++) {
            for (int day = 0; day < 366; day += 3) {
                int[] ymd = ymd(2027, day);
                Occasion.Card c = Occasion.on(ymd[0], ymd[1], ymd[2], lats[p], ccs[p], Math.abs(lats[p]) > 40 && (ymd[1] <= 2 || ymd[1] == 12), moods[day % moods.length], true);
                String all = c.label + " " + c.headline + " " + c.sub;
                if (all.toLowerCase().contains("doom")) doom++;
                if (c.label.isEmpty() || c.headline.isEmpty()) empty++;
            }
        }
        check("no Doom anywhere", doom, 0);
        check("no empty card", empty, 0);
        System.out.println(fail == 0 ? "OccasionTest OK (" + checks + " checks)" : "OccasionTest FAILED: " + fail);
        if (fail != 0) System.exit(1);
    }

    private static int[] ymd(int y, int dayOfYear) {
        java.time.LocalDate d = java.time.LocalDate.of(y, 1, 1).plusDays(dayOfYear);
        return new int[]{d.getYear(), d.getMonthValue(), d.getDayOfMonth()};
    }
}
