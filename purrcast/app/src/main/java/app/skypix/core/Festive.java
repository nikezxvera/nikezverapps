package app.skypix.core;

/**
 * Festive 2026 (docs/FESTIVE.md): which window a local calendar date falls in, and the words that go with it.
 * Pure rules, no Android and no network, checked against docs/festive-vectors.json (like the streak vectors).
 *
 * The windows are the 2026 season only (4 Dec 2026 to 3 Jan 2027): the dates and the Friday peaks are fixed by the
 * owner's contract, so any other year is {@link Phase#NONE} until the contract is renewed.
 */
public final class Festive {
    private Festive() {}

    public enum Phase {
        NONE, SEASON, DOOMSDAY, CHRISTMAS, AFTERGLOW;

        /** The name used in docs/festive-vectors.json. */
        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** Where a doomsday or christmas date sits against its Friday peak. */
    public static final String COUNTDOWN = "countdown", PEAK = "peak", AFTER = "after";

    /** Hero cat look numbers (Glyphs.HERO_LOOKS is 8: 0 to 4 are the everyday looks). */
    public static final int LOOK_CLAUS = 5, LOOK_DOOM = 6, LOOK_SANTA = 7;

    public static final class Info {
        public final Phase phase;
        /** "doomsday", "christmas" or null. */
        public final String event;
        /** Days until the peak day (0 on the peak day), or -1 after it and outside the two weeks. */
        public final int daysTo;
        /** COUNTDOWN, PEAK, AFTER or null. */
        public final String stage;
        /** Day of the month, used to rotate the lines. */
        public final int day;

        Info(Phase phase, String event, int daysTo, String stage, int day) {
            this.phase = phase; this.event = event; this.daysTo = daysTo; this.stage = stage; this.day = day;
        }

        public boolean peak() { return PEAK.equals(stage); }
        /** The 4dp card edge and the snow are on in every phase but doomsday. */
        public boolean snowy() { return phase == Phase.SEASON || phase == Phase.CHRISTMAS || phase == Phase.AFTERGLOW; }
    }

    private static final Info NONE_INFO = new Info(Phase.NONE, null, -1, null, 0);

    /** The raw window for a local date (month 1 to 12), ignoring the owner's switches. Never null. */
    public static Info on(int year, int month, int day) {
        int key = year * 10000 + month * 100 + day;
        if (key >= 20261204 && key <= 20261213) return new Info(Phase.SEASON, null, -1, null, day);
        if (key >= 20261214 && key <= 20261220) return event(Phase.DOOMSDAY, "doomsday", 18, day);
        if (key >= 20261221 && key <= 20261227) return event(Phase.CHRISTMAS, "christmas", 25, day);
        if (key >= 20261228 && key <= 20270103) return new Info(Phase.AFTERGLOW, null, -1, null, day);
        return NONE_INFO;
    }

    private static Info event(Phase p, String name, int peakDay, int day) {
        if (day < peakDay) return new Info(p, name, peakDay - day, COUNTDOWN, day);
        if (day == peakDay) return new Info(p, name, 0, PEAK, day);
        return new Info(p, name, -1, AFTER, day);
    }

    /** What the phone shows after the switches: Festive look off means the normal app; Doomsday Week off turns those dates into the season look. */
    public static Info effective(Info raw, boolean festiveOn, boolean doomsdayOn) {
        if (!festiveOn || raw == null) return NONE_INFO;
        if (raw.phase == Phase.DOOMSDAY && !doomsdayOn) return new Info(Phase.SEASON, null, -1, null, raw.day);
        return raw;
    }

    public static boolean active(Info i) { return i != null && i.phase != Phase.NONE; }

    /** The hero cat look for a phase, or -1 for the everyday random one. */
    public static int heroLook(Info i) {
        if (i == null) return -1;
        switch (i.phase) {
            case SEASON: case AFTERGLOW: return LOOK_CLAUS;
            case DOOMSDAY: return LOOK_DOOM;
            case CHRISTMAS: return LOOK_SANTA;
            default: return -1;
        }
    }

    // ---- words (docs/FESTIVE.md, "Copy"). None of these lines claims any weather. -------------------------------

    private static final String[] DOOM_LINES = {
        "Weather: yes. Doom: also yes.",
        "Doom Claus checked the sky. Respect.",
        "Mind the Doom. Mind the tail.",
        "Almost here. Drink water.",
    };

    /** The small caps label of the festive card. */
    public static String cardLabel(Info i) {
        switch (i.phase) {
            case DOOMSDAY: return "DOOMSDAY WEEK";
            case CHRISTMAS: return i.peak() ? "MERRY CHRISTMAS" : "CHRISTMAS WEEK";
            case SEASON: case AFTERGLOW: return "FESTIVE FORECAST";
            default: return "";
        }
    }

    /** The countdown caption, or "" when the phase has none (season, afterglow). */
    public static String caption(Info i) {
        if (i.event == null) return "";
        boolean doom = "doomsday".equals(i.event);
        String name = doom ? "DOOMSDAY" : "CHRISTMAS";
        if (COUNTDOWN.equals(i.stage)) return i.daysTo + (i.daysTo == 1 ? " DAY TO " : " DAYS TO ") + name;
        if (PEAK.equals(i.stage)) return doom ? "DOOMSDAY" : "CHRISTMAS DAY";
        return doom ? "DOOMSDAY WEEK, FINAL DAYS" : "BOXING WEEKEND";
    }

    /** The card's headline. Doomsday lines rotate by day of the month. */
    public static String headline(Info i) {
        switch (i.phase) {
            case SEASON: case AFTERGLOW: return "Santa is napping. Doom Claus is in.";
            case DOOMSDAY: return i.peak() ? "Doomsday Day. Fitting." : DOOM_LINES[Math.floorMod(i.day, DOOM_LINES.length)];
            case CHRISTMAS: return i.peak() ? "Santa Claws was here." : AFTER.equals(i.stage) ? "Leftovers first. Nap second." : "Santa Claws is on the way.";
            default: return "";
        }
    }

    /**
     * The card's second line, or "" for none. {@code now} is the real temperature and condition (for example
     * "31° and partly cloudy"), used on Doomsday Day only; null or empty leaves that line out.
     */
    public static String sub(Info i, String now) {
        switch (i.phase) {
            case SEASON: case AFTERGLOW: return "He brought an umbrella, just in case.";
            case DOOMSDAY: return i.peak() && now != null ? now : "";
            case CHRISTMAS: return i.peak() ? "Check under the tree. The cat did." : "";
            default: return "";
        }
    }

    // ---- the Christmas Week trio art ------------------------------------------------------------------------------

    /** The art name part for the weather cat: Glyphs.catFor, 'walk' (no face drawn) becomes 'plain', and Christmas Day is 'day'. */
    public static String trioMood(String catFor, boolean christmasDay) {
        if (christmasDay) return "day";
        return "walk".equals(catFor) ? "plain" : catFor;
    }

    /** Width over height of the shipped art: trio 680x256, pair 454x256, Santa cat 234x256. */
    public static final float TRIO_ASPECT = 680f / 256f, PAIR_ASPECT = 454f / 256f;
}
