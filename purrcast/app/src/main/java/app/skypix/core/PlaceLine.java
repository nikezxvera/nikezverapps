package app.skypix.core;

/** The short line under a place's name: what it is like there right now, in plain words. */
public final class PlaceLine {
    private PlaceLine() {}

    /** @param addedAgoMs how long ago the place was saved */
    public static String of(Weather w, long nowSec, long addedAgoMs, boolean h24) {
        if (addedAgoMs >= 0 && addedAgoMs < 10L * 60 * 1000) return "Just added";
        if (w == null || !w.valid()) return "Checking the sky\u2026";
        Weather.Now n = w.now(nowSec);
        double feels = Double.isNaN(n.feels) ? n.temp : n.feels;
        if (Wmo.isStorm(n.code)) return "Thunderstorm now";
        if (Wmo.isSnow(n.code)) return "Snowing now";
        if (Wmo.isWet(n.code)) return feels < 22 ? "Cool and wet" : "Warm and wet";
        if (!n.isDay) return "Night there now";
        if (n.code == 45 || n.code == 48) return "Foggy now";
        int hi = w.hourIndex(nowSec);
        for (int j = hi + 1; j < w.hTime.length && j <= hi + 8; j++) {
            if (w.hPop[j] >= 50) return (Wmo.isStorm(w.hCode[j]) ? "Storm around " : "Rain around ") + Fmt.time(w.hTime[j], w.utcOffset, h24, false);
        }
        if (feels >= 38) return "Very hot now";
        int hour = Fmt.hour(nowSec, w.utcOffset);
        return (n.code <= 2 ? "Clear" : "Dry") + (hour >= 15 ? " all evening" : " all day");
    }
}
