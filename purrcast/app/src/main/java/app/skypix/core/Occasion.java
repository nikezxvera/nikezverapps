package app.skypix.core;

/**
 * The Today screen's seasonal card, from the same season engine the widgets use ({@link Season}), so it never runs out of
 * dates. On the owner's word (2 Jan 2027): Doom Claus never returns, a festival that ends hands over to the next one, and
 * when no festival is on the card shows a positive line that fits today's weather instead of going empty.
 * Pure rules, no Android and no network.
 */
public final class Occasion {
    private Occasion() {}

    /** What the card shows: a small caps label, a headline and a second line ("" for none). {@code festival} is true while an event is on. */
    public static final class Card {
        public final String label, headline, sub;
        public final boolean festival;

        Card(String label, String headline, String sub, boolean festival) {
            this.label = label; this.headline = headline; this.sub = sub; this.festival = festival;
        }
    }

    /** The weather in a word, for the positive lines. */
    public static final String CLEAR = "clear", CLOUDY = "cloudy", RAIN = "rain", STORM = "storm", HOT = "hot", MIST = "mist", NIGHT = "night";

    /** From a WMO code, the feels-like temperature in Celsius (NaN when unknown) and whether it is day where the place is. */
    public static String mood(int wmo, double feelsC, boolean isDay) {
        if (wmo >= 95) return STORM;
        if (wmo >= 51 && wmo <= 67 || wmo >= 80 && wmo <= 86) return RAIN;
        if (wmo == 45 || wmo == 48) return MIST;
        if (isDay && !Double.isNaN(feelsC) && feelsC >= 35) return HOT;
        if (!isDay) return NIGHT;
        return wmo <= 1 ? CLEAR : CLOUDY;
    }

    private static final String[] CLEAR_LINES = {"A bright day to start something new.", "Blue skies. A good day to get outside.", "Sunshine on the way. Go enjoy it."};
    private static final String[] CLOUDY_LINES = {"Soft light today. Easy on the eyes.", "Clouds keep it gentle. A good day for a walk.", "A calm sky for a calm day."};
    private static final String[] RAIN_LINES = {"Rain outside, cosy inside.", "A good day for something warm and a window seat.", "The plants are happy. You can be too."};
    private static final String[] STORM_LINES = {"Stay in, stay dry. The cat approves.", "Storm outside, snug inside.", "Big sky show today. Watch it from indoors."};
    private static final String[] HOT_LINES = {"Hot one today. Water first, then everything else.", "Find some shade and take it easy.", "Sunny and warm. Keep cool and carry on."};
    private static final String[] MIST_LINES = {"A soft, misty start. Take it slow.", "Misty out. Good things still ahead."};
    private static final String[] NIGHT_LINES = {"A quiet night. Rest well.", "Stars out, feet up.", "Tomorrow is a fresh start."};

    /** A positive line for the weather, rotated by the day of the year so it changes daily. */
    public static String cheer(String mood, int dayOfYear) {
        String[] lines;
        switch (mood == null ? "" : mood) {
            case CLEAR: lines = CLEAR_LINES; break;
            case CLOUDY: lines = CLOUDY_LINES; break;
            case RAIN: lines = RAIN_LINES; break;
            case STORM: lines = STORM_LINES; break;
            case HOT: lines = HOT_LINES; break;
            case MIST: lines = MIST_LINES; break;
            case NIGHT: lines = NIGHT_LINES; break;
            default: lines = CLOUDY_LINES;
        }
        return lines[Math.floorMod(dayOfYear, lines.length)];
    }

    /** The plain seasons count as no festival: the card keeps its positive line then. */
    static boolean festival(String key) {
        return key != null && key.length() > 0 && !key.equals("spring") && !key.equals("summer") && !key.equals("autumn") && !key.equals("winter");
    }

    /** The event's name as the card shows it, in the words used where the place is. */
    public static String name(String key, String cc) {
        boolean my = "MY".equals(cc) || "SG".equals(cc) || "BN".equals(cc) || "ID".equals(cc);
        switch (key) {
            case "newyear": return "NEW YEAR";
            case "lunar": return "LUNAR NEW YEAR";
            case "valentine": return "VALENTINE'S DAY";
            case "eid": return my ? "HARI RAYA" : "EID";
            case "easter": return "EASTER";
            case "catday": return "CAT DAY";
            case "national": return "NATIONAL DAY";
            case "moonfest": return "MID-AUTUMN FESTIVAL";
            case "thanks": return "THANKSGIVING";
            case "halloween": return "HALLOWEEN";
            case "diwali": return "MY".equals(cc) || "SG".equals(cc) ? "DEEPAVALI" : "DIWALI";
            case "xmas": case "xmaswarm": return "CHRISTMAS";
            default: return key.toUpperCase(java.util.Locale.ROOT);
        }
    }

    /** The headline while an event is on. None of these claims any weather. */
    static String festivalLine(String key) {
        switch (key) {
            case "newyear": return "A fresh year. The cat is ready.";
            case "lunar": return "Lanterns up, good luck in.";
            case "valentine": return "Sending love, and a few purrs.";
            case "eid": return "Wishing you a joyful celebration.";
            case "easter": return "Spring hops in.";
            case "catday": return "A whole day for cats. As it should be.";
            case "national": return "Happy national day.";
            case "moonfest": return "Mooncakes and lanterns tonight.";
            case "thanks": return "Thankful for you, and for snacks.";
            case "halloween": return "Spooky, but friendly.";
            case "diwali": return "Lights on, all the way.";
            case "xmas": case "xmaswarm": return "Season's greetings from the cat.";
            default: return "Something good is happening today.";
        }
    }

    /**
     * The card for a local date at a place ({@code lat}, two-letter {@code cc}, {@code cold} as {@link Season#on}), the weather
     * {@code mood}, and the owner's "Seasonal look" switch. Outside a festival the headline is the positive line and the label
     * names the next festival, found within {@link #LOOK_AHEAD_DAYS}.
     */
    public static Card on(int y, int m, int d, double lat, String cc, boolean cold, String mood, boolean seasonalOn) {
        long today = Season.days(y, m, d);
        int doy = (int) (today - Season.days(y, 1, 1));
        String key = seasonalOn ? Season.on(y, m, d, lat, cc, cold) : "";
        if (festival(key)) return new Card(name(key, cc), festivalLine(key), cheer(mood, doy), true);
        String next = seasonalOn ? next(today, lat, cc, cold) : "";
        if (next.length() == 0) return new Card("TODAY", cheer(mood, doy), "", false);
        int in = daysTo(today, next, lat, cc, cold);
        return new Card("NEXT UP  \u00b7  " + name(next, cc), cheer(mood, doy), in == 1 ? "Starts tomorrow." : "In " + in + " days.", false);
    }

    /** Days from {@code today} to the first day of {@code key}, looking as far as {@link #LOOK_AHEAD_DAYS}. */
    static int daysTo(long today, String key, double lat, String cc, boolean cold) {
        for (int k = 1; k <= LOOK_AHEAD_DAYS; k++) {
            int[] c = Season.civil(today + k);
            if (key.equals(Season.on(c[0], c[1], c[2], lat, cc, cold))) return k;
        }
        return LOOK_AHEAD_DAYS;
    }

    /** How far ahead the next festival is looked for. */
    static final int LOOK_AHEAD_DAYS = 120;

    /** The next festival after {@code today} (days since 1970), or "". */
    static String next(long today, double lat, String cc, boolean cold) {
        String now = "";
        int[] c0 = Season.civil(today);
        String first = Season.on(c0[0], c0[1], c0[2], lat, cc, cold);
        if (festival(first)) now = first;
        for (int k = 1; k <= LOOK_AHEAD_DAYS; k++) {
            int[] c = Season.civil(today + k);
            String key = Season.on(c[0], c[1], c[2], lat, cc, cold);
            if (festival(key) && !key.equals(now)) return key;
        }
        return "";
    }
}
