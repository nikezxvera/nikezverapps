package app.skypix.core;

import java.util.List;

/** The one line that matters today, under the sky card: a title and what to do about it. */
public final class Tip {
    private Tip() {}

    public String title = "", detail = "";
    public Icon icon = Icon.SLEEPY;
    /** The note this came from, or null for a quiet day. */
    public Insights.Insight from;

    public static Tip of(Weather w, Units u, long nowSec) {
        Tip t = new Tip();
        List<Insights.Insight> all = Insights.compute(w, u, nowSec);
        if (all.isEmpty()) {
            Insights.Insight h = Insights.headline(w, u, nowSec);
            t.icon = h.icon;
            t.title = h.title;
            t.detail = h.detail;
            if (w != null && w.valid()) {
                int hi = w.hourIndex(nowSec);
                double pop = 0;
                for (int j = hi; j < w.hTime.length && j <= hi + 12; j++) if (!Double.isNaN(w.hPop[j])) pop = Math.max(pop, w.hPop[j]);
                if (pop < 30) {
                    boolean night = !w.now(nowSec).isDay;
                    t.title = night ? "Dry all night" : "Dry for the next 12 hours";
                    t.detail = "No umbrella needed";
                    if (night) t.icon = Icon.MOON;
                }
            }
            return t;
        }
        return of(all.get(0));
    }

    public static Tip of(Insights.Insight in) {
        Tip t = new Tip();
        t.from = in;
        t.icon = in.icon;
        t.title = in.title;
        t.detail = in.detail;
        if (in.key.startsWith("wet:") && in.title.startsWith("Rain")) {
            t.title = in.title.replace(" expected around ", " around ");
            t.detail = "Bring an umbrella, lah";
        } else if (in.key.startsWith("rain-soon:")) {
            t.detail = "Bring an umbrella, lah";
        } else if (in.key.startsWith("wet-now:") && in.title.contains(" easing around ")) {
            t.title = in.title.replace(" easing around ", " until ");
            t.detail = in.title.startsWith("Snow") ? "Dress warm if you go out" : "Keep the umbrella close";
        }
        return t;
    }

    /** The small line on the sky card: when the rain eases, tonight's low, or what it feels like. */
    public static String skyLine(Weather w, Units u, long nowSec) {
        Weather.Now n = w.now(nowSec);
        if (Wmo.isWet(n.code) || Wmo.isSnow(n.code)) {
            for (Insights.Insight in : Insights.compute(w, u, nowSec)) {
                int at = in.key.startsWith("wet-now:") ? in.title.indexOf(" easing around ") : -1;
                if (at > 0) return "Easing by " + in.title.substring(at + 15);
            }
        } else if (!n.isDay && !Double.isNaN(w.todayMin(nowSec))) {
            return "Low of " + u.temp(Math.min(n.temp, w.todayMin(nowSec)));
        }
        return "Feels like " + u.temp(Double.isNaN(n.feels) ? n.temp : n.feels);
    }

    public static String sentence(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
