package app.skypix.core;

/** What the sky card shows right now: the scene, its three flat bands, the cat's mood and words that are true for this forecast. */
public final class SkyScene {
    private SkyScene() {}

    public enum Kind { SUNRISE, CLEAR, HOT, OVERCAST, RAIN, SNOW, STORM, HAZE, FOG, SUNSET, NIGHT, NIGHT_CLOUDY }

    /** Minutes either side of sunrise and sunset that count as such. */
    private static final int GOLDEN = 35 * 60;

    public static Kind kind(Weather w, long nowSec) {
        Weather.Now n = w.now(nowSec);
        if (Wmo.isStorm(n.code)) return Kind.STORM;
        if (Wmo.isSnow(n.code)) return Kind.SNOW;
        if (Wmo.isWet(n.code)) return Kind.RAIN;
        if (n.code == 45 || n.code == 48) return Kind.FOG;
        if (w.aqi >= 101 && n.isDay) return Kind.HAZE;
        if (n.code <= 2) {
            int d = w.dayIndex(nowSec);
            if (d >= 0 && d < w.dSunrise.length) {
                if (w.dSunrise[d] > 0 && Math.abs(nowSec - w.dSunrise[d]) <= GOLDEN) return Kind.SUNRISE;
                if (w.dSunset[d] > 0 && Math.abs(nowSec - w.dSunset[d]) <= GOLDEN) return Kind.SUNSET;
            }
        }
        if (!n.isDay) return n.code == 3 ? Kind.NIGHT_CLOUDY : Kind.NIGHT;
        if (feels(n) >= 36) return Kind.HOT;
        return n.code == 3 ? Kind.OVERCAST : Kind.CLEAR;
    }

    private static double feels(Weather.Now n) { return Double.isNaN(n.feels) ? n.temp : n.feels; }

    /** Top, middle and bottom band; every one is 7:1 or better under white text. The middle one also colours the other sky cards. */
    public static int[] bands(Kind k) {
        switch (k) {
            case SUNRISE: return new int[]{0xFF4A2C6B, 0xFF7A3463, 0xFF94393F};
            case HOT: return new int[]{0xFF7D3A00, 0xFF8F3F00, 0xFF963708};
            case OVERCAST: case FOG: return new int[]{0xFF33475F, 0xFF3F5473, 0xFF465770};
            case RAIN: return new int[]{0xFF1C3A57, 0xFF2A4C6E, 0xFF345878};
            case SNOW: return new int[]{0xFF2B4566, 0xFF355172, 0xFF3E5A7A};
            case STORM: return new int[]{0xFF1B1838, 0xFF2B2852, 0xFF3B3A66};
            case HAZE: return new int[]{0xFF574A34, 0xFF5E4E35, 0xFF655438};
            case SUNSET: return new int[]{0xFF3A2560, 0xFF7A2B57, 0xFF9A3412};
            case NIGHT: case NIGHT_CLOUDY: return new int[]{0xFF0B1030, 0xFF141B45, 0xFF1F2A5C};
            default: return new int[]{0xFF0B3F94, 0xFF114DA8, 0xFF1D5799};
        }
    }

    public static boolean dark(Kind k) { return k == Kind.NIGHT || k == Kind.NIGHT_CLOUDY; }

    public static String title(Kind k, int code) {
        switch (k) {
            case SUNRISE: return "Sunrise";
            case SUNSET: return "Sunset";
            case HOT: return "Hot";
            case HAZE: return "Haze";
            case CLEAR: return code == 0 ? "Sunny" : code == 1 ? "Mostly sunny" : Tip.sentence(Wmo.label(code));
            case NIGHT: return code == 0 ? "Clear night" : Tip.sentence(Wmo.label(code));
            default: return Tip.sentence(Wmo.label(code));
        }
    }

    public static String detail(Kind k, Weather w, Units u, long nowSec) {
        return k == Kind.HAZE ? "Air quality " + w.aqi : Tip.skyLine(w, u, nowSec);
    }

    /** The highest chance of rain from now until {@code hours} later, 0 when unknown. */
    private static double pop(Weather w, long nowSec, int hours) {
        double p = 0;
        int i = w.hourIndex(nowSec);
        for (int j = i; j < w.hPop.length && j <= i + hours; j++) if (!Double.isNaN(w.hPop[j])) p = Math.max(p, w.hPop[j]);
        return p;
    }

    /** True when every hour until the next sunrise (at most 12 hours) is clear or nearly so. */
    private static boolean clearNight(Weather w, long nowSec) {
        int i = w.hourIndex(nowSec);
        for (int j = i; j < w.hCode.length && j <= i + 12; j++) {
            if (j > i && w.hDay[j]) break;
            if (w.hCode[j] > 1) return false;
        }
        return true;
    }

    /** Hours left until dusk, at least 1. */
    private static int daylight(Weather w, long nowSec) {
        int i = w.hourIndex(nowSec), j = i;
        while (j + 1 < w.hDay.length && w.hDay[j + 1] && j < i + 14) j++;
        return Math.max(1, j - i);
    }

    /** The cat's advice on the shelf front. It never promises weather the forecast does not have. */
    public static String caption(Kind k, Weather w, long nowSec) {
        Weather.Now n = w.now(nowSec);
        boolean wind = (!Double.isNaN(n.wind) && n.wind >= 35) || (!Double.isNaN(n.gust) && n.gust >= 55);
        switch (k) {
            case RAIN: return feels(n) <= 2 ? "Icy paws. Go slow." : "Bring the umbrella.";
            case SNOW: return "Cold paws. Wear the boots.";
            case STORM: return "Stay in. Hide under the bed.";
            case HAZE: return "Windows shut, mask on.";
            case FOG: return "Can't see far. Use whiskers.";
            case HOT: return "Too hot. Find some shade.";
            default:
        }
        if (wind) return "Windy. Hold on to your hat.";
        if (dark(k)) {
            if (w.aqi >= 101) return "Hazy air. Windows shut.";
            if (pop(w, nowSec, 9) >= 50) return "Rain tonight. Stay cozy.";
            if (k == Kind.NIGHT && clearNight(w, nowSec)) return "Clear all night. Go look up.";
            return "Quiet night. Curl up.";
        }
        if (k == Kind.SUNRISE) return "Up early? Stretch first.";
        if (k == Kind.SUNSET) return pop(w, nowSec, 3) >= 50 ? "Pretty now. Rain later." : "Best seat is outside.";
        boolean wet = pop(w, nowSec, daylight(w, nowSec)) >= 30;
        if (k == Kind.OVERCAST) return wet ? "Cloudy. Rain may drop in." : "Cloudy, but holding.";
        if (wet) return "Nice now. Rain may drop in.";
        return feels(n) <= 12 ? "Bright but cold. Find a lap." : "Dry all day. Nap in the sun.";
    }

    /** Where the sun stands: 0 at sunrise, 1 at sunset. */
    public static float sun(Weather w, long nowSec) {
        int d = w.dayIndex(nowSec);
        if (d < 0 || d >= w.dSunrise.length || w.dSunset[d] <= w.dSunrise[d]) return .42f;
        return Math.max(.03f, Math.min(.97f, (nowSec - w.dSunrise[d]) / (float) (w.dSunset[d] - w.dSunrise[d])));
    }

    /** The clock's five places: hour tens, hour, colon, minute tens, minute. "" is an empty place. */
    public static String[] clock(long epochSec, int offsetSec, boolean h24) {
        int m = (int) Math.floorMod((epochSec + offsetSec) / 60, 1440L), h = m / 60;
        m %= 60;
        if (!h24) h = h % 12 == 0 ? 12 : h % 12;
        return new String[]{h > 9 || h24 ? String.valueOf(h / 10) : "", String.valueOf(h % 10), ":", String.valueOf(m / 10), String.valueOf(m % 10)};
    }

    public static boolean morning(long epochSec, int offsetSec) { return Math.floorMod(epochSec + offsetSec, 86400L) < 43200; }
}
