package app.skypix.core;

import java.util.Locale;

/**
 * Which holiday or season the widgets dress up for, from the date where the place is, its country and how far it is from the equator.
 * No network. Days that move with the moon come from tables that run to 2045 (Lunar New Year and Mid-Autumn from the Chinese calendar, Eid from the
 * Umm al-Qura calendar, Diwali from the new moon over Delhi); a sighting can move Eid by a day, so its look lasts three.
 */
public final class Season {
    private Season() {}

    private static final int[] LUNAR = {20260217, 20270206, 20280126, 20290213, 20300203, 20310123, 20320211, 20330131, 20340219, 20350208, 20360128, 20370215, 20380204, 20390124, 20400212, 20410201, 20420122, 20430210, 20440130, 20450217};
    private static final int[] MOONFEST = {20260925, 20270915, 20281003, 20290922, 20300912, 20311001, 20320919, 20330908, 20340927, 20350916, 20361004, 20370924, 20380913, 20391002, 20400920, 20410910, 20420928, 20430917, 20441005, 20450925};
    private static final int[] EID = {20260320, 20260527, 20270309, 20270516, 20280226, 20280505, 20290214, 20290424, 20300204, 20300413, 20310124, 20310402, 20320114, 20320322, 20330103, 20330312, 20331223, 20340301, 20341212, 20350219, 20351201, 20360208,
            20361119, 20370127, 20371109, 20380116, 20381029, 20390105, 20391019, 20391226, 20401007, 20401215, 20410927, 20411204, 20420916, 20421123, 20430905, 20431112, 20440824, 20441101, 20450814, 20451021};
    private static final int[] DIWALI = {20261108, 20271029, 20281017, 20291105, 20301026, 20311114, 20321102, 20331022, 20341110, 20351030, 20361018, 20371106, 20381027, 20391115, 20401104, 20411024, 20421112, 20431101, 20441020, 20451108};

    private static final String IN_LUNAR = " CN HK MO TW SG MY ID VN KR PH TH BN ", IN_MOONFEST = " CN HK MO TW SG MY VN KR ", IN_DIWALI = " IN NP LK SG MY MU FJ TT GY SR ",
            IN_EID = " MY ID BN SG SA AE QA KW BH OM YE JO LB SY IQ IR PS EG LY TN DZ MA MR SD SO DJ KM TR AZ UZ TM KG TJ KZ AF PK BD MV IN LK PH TH NG NE ML SN GM GN SL TD ET ER KE TZ BA AL XK ",
            IN_EASTER = " US CA MX GT HN SV NI CR PA CU DO PR JM TT BB GY SR BR AR CL UY PY BO PE EC CO VE GB IE FR DE AT CH LI LU BE NL DK NO SE FI IS EE LV LT PL CZ SK HU SI HR IT MT ES PT AD MC AU NZ PG FJ WS TO PH TL ZA NA BW ZM ZW KE UG RW GH NG CM AO ",
            IN_OLD_EASTER = " GR CY RO BG RS ME MK UA RU BY MD GE ET ",
            // no public Valentine's Day, Halloween or Christmas
            NOT_THESE = " AF BN IR SA SO YE ";

    /** Month and day of the national day, by country. */
    private static final String NATIONAL = " MY0831 MY0916 SG0809 ID0817 PH0612 TH1205 VN0902 KR1003 CN1001 TW1010 IN0815 PK0814 BD0326 LK0204 MM0104 KH1109 LA1202 MN0711 KZ1025 UZ0901 SA0923 AE1202 QA1218 KW0225 BH1216 JO0525 LB1122 IQ1003 TR1029"
            + " EG0723 MA1118 TN0320 DZ1101 NG1001 GH0306 KE1212 ZA0427 US0704 CA0701 MX0916 GT0915 HN0915 SV0915 NI0915 CR0915 PA1103 DO0227 JM0806 TT0831 CO0720 VE0705 EC0810 PE0728 BO0806 PY0515 CL0918 AR0709 UY0825 BR0907"
            + " FR0714 DE1003 IT0602 ES1012 PT0610 NL0427 BE0721 LU0623 CH0801 AT1026 IE0317 DK0605 NO0517 SE0606 FI1206 IS0617 EE0224 LV1118 LT0216 PL1111 CZ1028 HU0820 SI0625 HR0530 RS0215 RO1201 BG0303 GR0325 UA0824 RU0612 ";

    /** Closest to the equator the year has a dry and a wet half, not four seasons. */
    static final double FOUR_SEASONS = 28;

    /** For what a widget is about to draw. */
    public static String of(Cards.Data d) {
        if (d.place == null) return "";
        int off = d.weather != null ? d.weather.utcOffset : d.tzOffset;
        int[] c = civil(Math.floorDiv(d.nowSec + off, 86400L));
        double sum = 0;
        int many = 0;
        if (d.weather != null && d.weather.dMax != null) for (double v : d.weather.dMax) if (!Double.isNaN(v)) { sum += v; many++; }
        boolean cold = many > 0 ? sum / many <= 10 : winterHalf(c[1], d.place.lat) && Math.abs(d.place.lat) >= 42;
        return on(c[0], c[1], c[2], d.place.lat, code(d.place), cold);
    }

    /**
     * The event on a date: one of newyear, lunar, valentine, eid, spring, easter, summer, catday, national, moonfest, autumn, thanks, halloween, diwali,
     * xmas (cold), xmaswarm, winter, or "". When two overlap the one whose own day is nearer wins.
     */
    public static String on(int y, int m, int day, double lat, String cc, boolean cold) {
        long now = days(y, m, day);
        Near n = new Near();
        n.now = now;
        String in = " " + cc + " ";
        boolean known = cc.length() == 2, wide = !(known && NOT_THESE.contains(in));
        for (int i = NATIONAL.indexOf(" " + cc); known && i >= 0; i = NATIONAL.indexOf(" " + cc, i + 1)) {
            int md = Integer.parseInt(NATIONAL.substring(i + 3, i + 7));
            n.near("national", days(y, md / 100, md % 100), 1, 0);
        }
        if (known && IN_LUNAR.contains(in)) n.table("lunar", LUNAR, 1, 5);
        if (known && IN_EID.contains(in)) n.table("eid", EID, 0, 2);
        if (known && IN_DIWALI.contains(in)) n.table("diwali", DIWALI, 1, 2);
        if (known && IN_MOONFEST.contains(in)) n.table("moonfest", MOONFEST, 2, 0);
        n.near("newyear", days(y, 1, 1), 0, 1);
        n.near("newyear", days(y + 1, 1, 1), 2, 0);
        n.near("catday", days(y, 8, 8), 0, 0);
        if (wide) {
            n.near("valentine", days(y, 2, 14), 1, 0);
            n.near("halloween", days(y, 10, 31), 6, 0);
            n.near(cold ? "xmas" : "xmaswarm", days(y, 12, 25), 11, 3);
        }
        if (known && IN_EASTER.contains(in)) n.near("easter", easter(y), 2, 1);
        if (known && IN_OLD_EASTER.contains(in)) n.near("easter", oldEaster(y), 2, 1);
        if (cc.equals("US")) n.near("thanks", weekday(y, 11, 4, 4), 2, 1);
        if (cc.equals("CA")) n.near("thanks", weekday(y, 10, 1, 2), 2, 0);
        return n.best != null ? n.best : season(m, day, lat, cold);
    }

    /** The four seasons, each from its first day to the end of its last full month. Winter only where it is cold. */
    private static String season(int m, int day, double lat, boolean cold) {
        if (Math.abs(lat) < FOUR_SEASONS) return "";
        int md = m * 100 + day;
        boolean south = lat < 0;
        if (md >= 320 && md <= 531) return south ? "autumn" : "spring";
        if (md >= 922 && md <= 1130) return south ? "spring" : "autumn";
        boolean mid = md >= 621 && md <= 831, end = md >= 1201 || md <= 229;
        if (mid && !south || end && south) return "summer";
        return (mid || end) && cold ? "winter" : "";
    }

    private static boolean winterHalf(int m, double lat) { return lat < 0 ? m >= 6 && m <= 8 : m == 12 || m <= 2; }

    /** The event whose own day is nearest. */
    private static final class Near {
        long now, gap = Long.MAX_VALUE;
        String best;

        void near(String what, long at, int before, int after) {
            if (now < at - before || now > at + after || Math.abs(now - at) >= gap) return;
            gap = Math.abs(now - at);
            best = what;
        }

        void table(String what, int[] dates, int before, int after) {
            for (int v : dates) near(what, days(v / 10000, v / 100 % 100, v % 100), before, after);
        }
    }

    /** Two letters for the place's country. Older saves kept only its name, in the phone's language. */
    public static String code(Place p) {
        if (p.code.length() == 2) return p.code.toUpperCase(Locale.US);
        String name = p.country.trim();
        if (name.length() == 0) return "";
        synchronized (Season.class) {
            if (name.equals(lastName)) return lastCode;
        }
        String found = name.equals("United States of America") ? "US" : name.equals("T\u00fcrkiye") ? "TR" : "";
        for (String cc : Locale.getISOCountries()) {
            if (found.length() > 0) break;
            Locale l = new Locale("", cc);
            if (name.equalsIgnoreCase(l.getDisplayCountry(Locale.ENGLISH)) || name.equalsIgnoreCase(l.getDisplayCountry()) ) found = cc;
        }
        synchronized (Season.class) {
            lastName = name;
            lastCode = found;
        }
        return found;
    }

    private static String lastName = "", lastCode = "";

    // ---- the calendar --------------------------------------------------------------------------------------------

    /** Days since 1970-01-01. */
    static long days(int y, int m, int d) {
        long a = m <= 2 ? y - 1 : y, era = Math.floorDiv(a, 400L), yoe = a - era * 400, doy = (153 * (m + (m > 2 ? -3 : 9)) + 2) / 5 + d - 1;
        return era * 146097 + yoe * 365 + yoe / 4 - yoe / 100 + doy - 719468;
    }

    static int[] civil(long z) {
        z += 719468;
        long era = Math.floorDiv(z, 146097L), doe = z - era * 146097, yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365, doy = doe - (365 * yoe + yoe / 4 - yoe / 100), mp = (5 * doy + 2) / 153;
        int d = (int) (doy - (153 * mp + 2) / 5 + 1), m = (int) (mp < 10 ? mp + 3 : mp - 9);
        return new int[]{(int) (yoe + era * 400 + (m <= 2 ? 1 : 0)), m, d};
    }

    /** The nth given weekday (0 Sunday) of a month. */
    static long weekday(int y, int m, int dow, int nth) {
        long first = days(y, m, 1);
        return first + Math.floorMod(dow - Math.floorMod(first + 4, 7L), 7L) + 7 * (nth - 1);
    }

    static long easter(int y) {
        int a = y % 19, b = y / 100, c = y % 100, h = (19 * a + b - b / 4 - (b - (b + 8) / 25 + 1) / 3 + 15) % 30, l = (32 + 2 * (b % 4) + 2 * (c / 4) - h - c % 4) % 7, k = (a + 11 * h + 22 * l) / 451, q = h + l - 7 * k + 114;
        return days(y, q / 31, q % 31 + 1);
    }

    /** Orthodox Easter: the old calendar's, 13 days later until 2099. */
    static long oldEaster(int y) {
        int d = (19 * (y % 19) + 15) % 30, e = (2 * (y % 4) + 4 * (y % 7) - d + 34) % 7, q = d + e + 114;
        return days(y, q / 31, q % 31 + 1) + 13;
    }
}
