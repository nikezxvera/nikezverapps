package app.skypix.core;

import java.util.List;

/** The 17 weather widgets. Every value comes from the forecast; a value it does not have shows as "--". */
final class WeatherCards extends SkyArt {
    private static final int L = Gfx.LEFT, R = Gfx.RIGHT, MID = Gfx.CENTER, PLAIN = Gfx.FONT_MEDIUM, BOLD = Gfx.FONT_BOLD, BIG = Gfx.FONT_BLACK;
    private static final String[] DAYS = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};

    private WeatherCards(Gfx g, boolean dark, Cards.Data d) { super(g, dark, d); }

    /** Draws the widget at {@code wDp} x {@code hDp}, {@code u} pixels to the dp. */
    static void draw(Gfx g, int kind, float wDp, float hDp, float u, boolean dark, Cards.Data d) {
        WeatherCards c = new WeatherCards(g, dark, d);
        c.kind = kind;
        boolean icon = kind == Cards.ICON, strip = kind == Cards.HEADSUP && hDp < 100, flat = icon && hDp < 100 && wDp >= 100;
        c.wide = !strip && !icon && (wDp >= 230 || wDp >= 2 * hDp);
        float bw = icon ? (wDp < 100 ? 76 : 158) : strip ? 150 : c.wide ? (wDp < 300 && hDp > 120 ? 290 : 338) : 158, bh = icon ? (wDp < 100 ? 86 : flat ? 66 : 158) : strip ? 64 : 158;
        float k = Math.min(wDp / bw, hDp / bh);
        k = icon ? clamp(k, .3f, 2.4f) : strip ? clamp(hDp / bh, .7f, 1.3f) : clamp(k, .55f, 1.35f);
        c.w = wDp / k;
        c.h = hDp / k;
        c.quiet = new float[][]{{0, 0, c.wide ? 170 : c.w * .7f, 46}};
        g.push(0, 0, u, u, 0);
        if (!icon) g.clipRoundRect(0, 0, wDp, hDp, Math.min(28, hDp / 2));
        g.push(0, 0, k, k, 0);
        if (kind == Cards.MOON) c.moonW();                    // the moon needs only the clock
        else if (c.wx == null) c.empty(icon, strip);
        else switch (kind) {
            case Cards.HOURLY: c.hourly(); break;
            case Cards.FORECAST: c.forecast(); break;
            case Cards.DETAILS: c.details(); break;
            case Cards.LOCATION: c.place_(); break;
            case Cards.SUN: c.sunny(); break;
            case Cards.HEADSUP: if (strip) c.strip(); else c.heads(); break;
            case Cards.ICON: c.plate(flat); break;
            case Cards.LINE_HOURLY: c.steps(false); break;
            case Cards.LINE_DAILY: c.steps(true); break;
            case Cards.BIG: c.big(); break;
            case Cards.CLASSIC: c.classic(); break;
            case Cards.RAIN_SOON: c.rain(); break;
            case Cards.UV_SAFE: c.uv(); break;
            case Cards.OUTFIT: c.outfit(); break;
            case Cards.RECAP: c.recap(); break;
            default: c.now(); break;
        }
        g.pop();
        if (!icon) g.restoreClip();
        g.pop();
    }

    // ---- shared bits ---------------------------------------------------------------------------------------------

    private String words() { return SkyScene.title(sky, n.code); }

    private String temp() { return deg(n.temp); }

    private String feels() { return deg(Double.isNaN(n.feels) ? n.temp : n.feels); }

    /** The first hour after now. */
    private int next() { return wx.hourIndex(d.nowSec) + 1; }

    private String hour(int j) { return un.time(wx.hTime[j], wx.utcOffset, false); }

    /** Column i of an hourly widget: 0 is now, the rest are the hours after it. */
    private double hourTemp(int i) { return i == 0 ? n.temp : wx.hTemp[next() + i - 1]; }

    private Icon hourIcon(int i) { return i == 0 ? Wmo.icon(n.code, n.isDay) : Wmo.icon(wx.hCode[next() + i - 1], wx.hDay[next() + i - 1]); }

    private String hourName(int i) { return i == 0 ? "Now" : hour(next() + i - 1); }

    private int hours() { return 1 + Math.max(0, wx.hTime.length - next()); }

    private String dayName(int i) { return i == 0 ? "Today" : DAYS[Fmt.dow(wx.dTime[wx.dayIndex(d.nowSec) + i] + 43200, wx.utcOffset)]; }

    private void bar(float l, float top, float r, float floor, float round, int color) { g.fillRoundRect(l, top, r, floor + 4, round, color); }

    /** The next hours, one per row: hour, cat, temperature. */
    private void rows(float y0, float y1) {
        int many = Math.min(hours() - 1, (int) ((y1 - y0) / 31));
        if (many < 1) return;
        float s = Math.min((y1 - y0) / many, 44), x = wide ? 19 : 14;
        for (int i = 0; i < many; i++) {
            float y = y0 + s * (i + .5f);
            txt(hourName(i + 1), x, y + 5, 13, PLAIN, L, SOFT);
            icon(hourIcon(i + 1), w * .56f, y + 13, 31);
            temp(deg(hourTemp(i + 1)), w - x, y + 6, 17, R, 60);
        }
    }

    /** One shelf of hours, from column {@code from}. */
    private void hourShelf(int from, int many, float floor, float s, boolean first) {
        float c = (w - 20) / many;
        g.push(0, 0, 1, 1, 0);
        g.clipRect(0, 0, w, floor);
        for (int i = first && cats ? 1 : 0; i < many; i++) icon(hourIcon(from + i), 10 + c * (i + .5f), floor + (s + 2) * (1 - pop(200 + i * 110)), s);
        Pose me = mood();
        me.brolly = false;
        me.act = "wave";
        dress(me);
        float ms = s / 128 * .8f, mx = 10 + c * .5f - 58 * ms;
        if (first && cats) cat(mx, floor - 111 * ms, ms, me);
        g.pop();
        for (int i = 0; i < many; i++) temp(deg(hourTemp(from + i)), 10 + c * (i + .5f), floor - s * 1.11f, 17 * Math.min(1.2f, s / 46), MID, c - 2);
        plank(-1, w + 1, floor, true);
        trim(0, w, floor + 5);
        if (first) front(mx, floor, ms, me);
        for (int i = 0; i < many; i++) txt(hourName(from + i), 10 + c * (i + .5f), floor + 23, 13, first && i == 0 ? BOLD : PLAIN, MID, SOFT);
    }

    // ---- no weather yet ------------------------------------------------------------------------------------------

    private void empty(boolean icon, boolean strip) {
        Pose p = new Pose(OPEN);
        p.act = "wave";
        dress(p);
        if (icon) {
            plateAt("--", "", p, false);
            return;
        }
        if (strip) {
            ground(h * 1.2f);
            sit(8, h, .52f, p, 200);
            float x = cats ? 84 : 20;
            fit("Tap to set up", x, h / 2 - 2, 18, 11, BIG, L, WHITE, w - x - 14);
            fit("Allow location for weather", x, h / 2 + 18, 13, 10, PLAIN, L, WHITE, w - x - 14);
            return;
        }
        float fl = h - 58, s = wide ? .62f : .5f;
        ground(fl);
        quiet = new float[0][];
        weather(wide ? w * .5f : 34, 34, wide ? 14 : 11, fl);
        sit(w - 128 * s - 10, fl, s, p, 200);
        shelf(fl);
        big("Tap to set up", wide ? 18 : 14, fl + 28, wide ? 21 : 18);
        txt(pick(13, PLAIN, w - 28, "Allow location for weather", "Allow location"), wide ? 19 : 14, fl + 47, 13, PLAIN, L, SOFT);
    }

    // ---- now -----------------------------------------------------------------------------------------------------

    private void now() {
        boolean two = wide && h >= 290;
        float fl = two ? h - 134 : wide || h < 200 ? h - (wide ? 35 : 34) : 124, q = wide ? clamp(fl / 123, 1, 1.4f) : 1, s = (wide ? .68f : .43f) * q, cx = w - 128 * s - (wide ? 16 : 5);
        ground(fl);
        weather(wide ? w * .55f : w - 28, wide ? 36 * q : 28, (wide ? 16 : 11) * q, fl);
        fit(place(), wide ? 19 : 14, wide ? 30 : 27, 13, 10, BOLD, L, WHITE, wide ? w * .55f - 76 : w - 72);
        temp(temp(), wide ? 17 : 13, fl, (wide ? 92 : 62) * q, L, cats ? cx - (!wide ? 29 : w < 300 ? 40 : 17) : w - 30);
        sit(cx, fl, s, mood(), 200);
        shelf(fl);
        if (wide) {
            float y = fl + 24, lo = w - 20 - hiloW(13.5f), at = 19 + fit(words(), 19, y, 14, 11, BOLD, L, SOFT, lo - 31) + 12;
            String f = "Feels like " + feels() + "\u00b0";
            if (at + tw(f, 13, PLAIN) < lo - 10) txt(f, at, y, 13, PLAIN, L, SOFT);
            hilo(w - 20, y, 13.5f, R);
            if (two) hourShelf(1, Math.min(hours() - 1, 6), h - 30, 46, false);
            return;
        }
        String c = words();
        if (h < 200) {
            hilo(14, h - 11, 13, L);
            float room = w - 28 - hiloW(13) - 8;
            if (tw(c, 12.5f, PLAIN) <= room) txt(c, w - 14, h - 11, 12.5f, PLAIN, R, SOFT);
            return;
        }
        float z = hiloW(12);
        boolean one = tw(c, 13, BOLD) + z + 34 < w;
        fit(c, 14, fl + 25, 13, 11, BOLD, L, SOFT, one ? w : w - 28);
        if (one) hilo(w - 12, fl + 25, 12, R); else hilo(14, fl + 44, 12, L);
        rows(fl + (one ? 34 : 52), h - 8);
    }

    // ---- hourly --------------------------------------------------------------------------------------------------

    private void hourly() {
        if (!wide) {
            float fl = 70;
            ground(fl);
            fit(place(), 14, 25, 13, 10, BOLD, L, WHITE, w - 72);
            temp(temp(), 13, fl, 42, L, w - 78);
            sit(w - 62, fl, .4f, mood(), 200);
            shelf(fl);
            rows(fl + 9, h - 8);
            return;
        }
        int many = Math.min(hours(), (int) clamp((w - 20) / 53, 6, 8));
        boolean two = h >= 270 && hours() >= many * 2;
        float low = h - 35, fl = two ? low - 112 : low;
        ground(fl);
        float x = temp(temp(), w - 20, 34, 27, R, 90) - 9;
        float p = 19 + fit(place(), 19, 30, 13, 10, BOLD, L, WHITE, x * .55f), room = x - p - 14;
        if (tw(words(), 13, PLAIN) <= room) txt(words(), x, 31, 13, PLAIN, R, WHITE);
        float s = clamp((fl - 60) * .73f, 40, Math.min(66, (w - 20) / many * .98f));
        hourShelf(0, many, fl, s, true);
        if (two) hourShelf(many, many, low, 46, false);
    }

    // ---- forecast and details ------------------------------------------------------------------------------------

    private void header(String title, float fl) {
        ground(fl);
        float s = fl / 136, cx = w - 128 * s - 12, x = wide ? 19 : 14, p = x + fit(place(), x, 29, 13, 10, BOLD, L, WHITE, wide ? cx - 130 : cx - 20);
        if (wide && p + 14 + tw(title, 13, PLAIN) < cx - 6) txt(title, Math.max(p + 14, 96), 29, 13);
        Pose o = mood();
        o.brolly = false;
        sit(cx, fl, s, o, 200);
        shelf(fl);
    }

    private void forecast() {
        int di = wx.dayIndex(d.nowSec);
        float fl = 46, y0 = fl + 11;
        int many = Math.max(1, Math.min(Math.min(7, wx.dTime.length - di), (int) ((h - y0 - 6) / (wide ? 35 : 36))));
        float s = Math.min((h - y0 - 8) / many, 52);
        header(many == 1 ? "Today" : "Next " + many + " days", fl);
        double lo = 99, hi = -99;
        for (int i = 0; i < many; i++) {
            if (!Double.isNaN(wx.dMin[di + i])) lo = Math.min(lo, wx.dMin[di + i]);
            if (!Double.isNaN(wx.dMax[di + i])) hi = Math.max(hi, wx.dMax[di + i]);
        }
        lo -= .5;
        hi = Math.max(hi, lo + 6);
        for (int i = 0; i < many; i++) {
            int j = di + i;
            float y = y0 + s * (i + .5f), e = pop(250 + i * 90);
            double a = wx.dMin[j], b = wx.dMax[j];
            Icon ic = Wmo.icon(wx.dCode[j], true);
            txt(dayName(i), wide ? 19 : 14, y + 5, 13.5f, i == 0 ? BOLD : PLAIN, L, SOFT);
            if (!wide) {
                icon(ic, w * .5f, y + 14, 32);
                float lw = Math.max(26, tw(deg(a) + "\u00b0", 12.5f, PLAIN) + 5);
                temp(deg(b), w - 12 - lw, y + 6, 17, R, 60);
                txt(deg(a) + "\u00b0", w - 12, y + 5, 12.5f, PLAIN, R, SOFT);
                continue;
            }
            icon(ic, 96, y + 14, 33);
            txt(deg(a) + "\u00b0", 158, y + 5, 13.5f, PLAIN, R, SOFT);
            float l = 170, r = w - 72, per = (float) ((r - l) / (hi - lo));
            g.fillRoundRect(l, y - 4, r, y + 4, 4, 0xFF2C2C33);
            if (!Double.isNaN(a) && !Double.isNaN(b)) {
                float x0 = l + (float) (a - lo) * per;
                g.fillRoundRect(x0, y - 4, x0 + Math.max(8, (float) (b - a) * per * e), y + 4, 4, SUN);
            }
            if (i == 0 && e > .99f && !Double.isNaN(n.temp)) {
                float x = clamp(l + (float) (n.temp - lo) * per, l + 4, r - 4);
                g.fillCircle(x, y, 7, WALL);
                g.fillCircle(x, y, 4.6f, WHITE);
            }
            temp(deg(b), w - 19, y + 6, 18, R, 52);
        }
    }

    private static String num(double v, String after) { return Double.isNaN(v) ? "--" : Math.round(v) + after; }

    private void details() {
        header("Right now", 46);
        String far = un.distance(n.visibility);
        int sp = far.indexOf(' ');
        if (sp > 0) far = far.substring(0, sp);
        double pop = Double.NaN;
        for (int j = wx.hourIndex(d.nowSec), e = Math.min(j + 24, wx.hPop.length); j < e; j++) if (!Double.isNaN(wx.hPop[j])) pop = Double.isNaN(pop) ? wx.hPop[j] : Math.max(pop, wx.hPop[j]);
        String uv = Weather.uvLabel(n.uv), air = Weather.aqiLabel(wx.aqi);
        String[][] v = {{feels(), "Feels like"}, {num(n.humidity, "%"), "Humidity"}, {Double.isNaN(n.wind) ? "--" : String.valueOf(un.speed(n.wind)), "Wind, " + un.speedUnit(), "Wind " + un.speedUnit(), "Wind"},
                {num(n.uv, ""), Double.isNaN(n.uv) ? "UV" : "UV, " + uv.toLowerCase(java.util.Locale.US), "UV"}, {wx.aqi < 0 ? "--" : String.valueOf(wx.aqi), wx.aqi < 0 ? "Air" : "Air, " + air.toLowerCase(java.util.Locale.US), "Air quality", "Air"},
                {un.pressure(n.pressure), "Pressure, " + un.pressureUnit(), "Pressure"}, {far, un.mph ? "Miles you can see" : "Visibility, km", un.mph ? "Visible, mi" : "Visible, km", un.mph ? "View, mi" : "View, km"},
                {num(n.cloud, "%"), "Cloud cover", "Cloud"}, {num(pop, "%"), "Rain chance"}};
        int cols = wide ? 3 : 2, rows = (int) clamp((h - 46) / 54, 1, 9 / cols);
        float s = (h - 56) / rows, x0 = wide ? 19 : 14, c = (w - x0) / cols;
        for (int i = 0; i < rows * cols; i++) {
            float x = x0 + c * (i % cols), y = 53 + s * (i / cols + .5f);
            if (i == 0) temp(v[i][0], x, y + 2, 23, L, c - 8);
            else fit(v[i][0], x, y + 2, 23, 14, BIG, L, WHITE, c - 6);
            float z = wide ? 13 : 12;
            String[] names = new String[v[i].length - 1];
            System.arraycopy(v[i], 1, names, 0, names.length);
            txt(pick(z, PLAIN, c - 6, names), x, y + 19, z, PLAIN, L, SOFT);
        }
    }

    // ---- location ------------------------------------------------------------------------------------------------

    private void place_() {
        Place p = d.place;
        boolean tall = !wide && h > 200;
        float fl = wide ? h - 35 : tall ? h - 98 : h - 50, q = wide ? clamp(fl / 123, 1, 1.7f) : tall ? clamp(fl / 150, 1, 1.4f) : 1;
        float s = (wide ? .5f : tall ? .42f : .36f) * q, r = 64 * s * 1.22f, x = wide ? w - 23 - r : w - r - 10, y = fl - r * 1.62f - 60 * (1 - pop(250));
        ground(fl);
        quiet = new float[][]{{0, 0, 170, 46}, {0, fl - 62, x - r, fl}};
        weather(wide ? w * .56f : 32, wide ? 34 : tall ? 96 : 58, 12, fl);
        g.fillPolygon(new float[]{x, x - r * .8f, x + r * .8f}, new float[]{y + r * 1.62f, y + r * .6f, y + r * .6f}, TEAL);
        g.fillCircle(x, y, r, TEAL);
        Pose o = mood();
        if (o.face != SHUT || o.pant) o.face = OPEN;
        o.pant = o.brolly = false;
        job(o);
        if (cats) cat(x - 64 * s * .92f, y - 60 * s * .92f, s * .92f, o);
        else g.fillCircle(x, y, r * .4f, WALL);
        shelf(fl);
        if (cats) { g.push(x - 6, fl - 111 * s * 1.1f, s * 1.1f, s * 1.1f, 0); actFront("case"); g.pop(); }
        String name = p.shortName(), up = Double.isNaN(p.altitudeM) ? "" : Math.round(p.altitudeM) + " m up", acc = Float.isNaN(p.accuracyM) ? "" : "\u00b1" + Math.round(p.accuracyM) + " m";
        String under = p.country.length() > 0 && !p.country.equals(name) ? p.country : p.region.equals(name) ? "" : p.region;
        if (wide) {
            boolean sub = under.length() > 0;
            fit(name, 18, fl - (sub ? 30 : 13), 34 * Math.min(q, 1.2f), 17, BIG, L, WHITE, x - r - 26);
            fit(under, 19, fl - 11, 13.5f, 10, PLAIN, L, WHITE, x - r - 26);
            if (p.fixTimeMs > 0) txt("Updated " + un.time(p.fixTimeMs / 1000, wx.utcOffset, true), 19, 30, 13);
            float used = txt(Fmt.coord(p.lat, true) + ", " + Fmt.coord(p.lon, false), 19, h - 11, 13, PLAIN, L, SOFT);
            String both = up.length() > 0 && acc.length() > 0 ? up + ", " + acc : up + acc;
            if (used + tw(both, 13, PLAIN) + 50 < w) txt(both, w - 20, h - 11, 13, PLAIN, R, SOFT);
            return;
        }
        if (holds(name, 17, BIG, w - 24, 1) || !tall) fit(name, 14, 32, 23, 12, BIG, L, WHITE, w - 26);
        else {
            List<String> l = wrap(name, 17, BIG, w - 24, 2);
            for (int i = 0; i < l.size(); i++) big(l.get(i), 14, 30 + i * 19, 17);
            under = "";
        }
        if (tall) fit(under, 14, 50, 12.5f, 10, PLAIN, L, WHITE, w - 26);
        String[] line = tall ? new String[]{Fmt.coord(p.lat, true), Fmt.coord(p.lon, false), up, acc} : new String[]{Fmt.coord(p.lat, true), Fmt.coord(p.lon, false)};
        float s2 = (h - fl - 12) / line.length;
        for (int i = 0; i < line.length; i++) txt(line[i], 14, fl + 8 + s2 * (i + .5f) + (event.length() > 0 ? 6 : 4), 13, PLAIN, L, SOFT);
    }

    // ---- sun and moon --------------------------------------------------------------------------------------------

    private void sunny() {
        int di = wx.dayIndex(d.nowSec);
        long rise = di < wx.dSunrise.length ? wx.dSunrise[di] : 0, set = di < wx.dSunset.length ? wx.dSunset[di] : 0, now = d.nowSec;
        boolean known = rise > 0 && set > rise;
        for (; known && now >= rise + 86400; rise += 86400) set += 86400;   // an old forecast: the sun still keeps nearly the same hours
        boolean day = known && now >= rise && now < set;
        long from = rise, to = set;
        if (known && now < rise) { from = set - 86400; to = rise; }
        else if (known && now >= set) { from = set; to = di + 1 < wx.dSunrise.length && wx.dSunrise[di + 1] > 0 ? wx.dSunrise[di + 1] : rise + 86400; }
        float fl = h - 35, s = wide ? .4f : .32f, H = wide ? clamp(fl * .75f, 60, Math.max(92, fl - 64 * s * 1.3f - 8)) : clamp(fl * .4f, 40, 90), x0 = wide ? 34 : 22, W = w - 2 * x0, base = fl + (wide ? 0 : 4);
        if (!wide) base = Math.min(base, fl + 4);
        ground(fl);
        quiet = new float[][]{{0, 0, w * .72f, 58}, {w * .25f, fl - 62, w * .75f, fl}, {wide ? w * .65f : 0, 0, w, 40}};
        if (!day) stars(w, fl - 4);
        float ends = known ? clamp((now - from) / (float) (to - from), 0, 1) : 0, p = ends * (t < 0 ? 1 : ease(part(t, 200, 1500)));
        int way = day ? SUN : 0xFFC9CCF0;
        g.push(0, 0, 1, 1, 0);
        g.clipRect(-1, -1, w + 1, fl);
        int dots = (int) (W / 8.5f);
        for (int i = (int) Math.ceil(p * dots); i <= dots; i++) g.fillCircle(x0 + W * i / dots, base - (float) Math.sin(Math.PI * i / dots) * H, 1.3f, WHITE);
        for (int i = 0; i < 40; i++) {
            float a = p * i / 40, b = p * (i + 1) / 40;
            g.line(x0 + W * a, base - (float) Math.sin(Math.PI * a) * H, x0 + W * b, base - (float) Math.sin(Math.PI * b) * H, 4, way);
        }
        float cx = x0 + W * p, cy = base - (float) Math.sin(Math.PI * p) * H;
        if (known) {
            if (day) rays(cx, cy, 64 * s, 64 * s * 1.3f, STRIPE);
            else g.fillCircle(cx, cy, 64 * s * 1.18f, MOON);
            if (cats) cat(cx - 64 * s, cy - 66 * s, s, new Pose(day ? GLAD : SHUT));
            else if (day) g.fillCircle(cx, cy, 44 * s, SUN);
            else moon(cx, cy, 64 * s * 1.18f);
        }
        g.pop();
        shelf(fl);
        String left = known ? Fmt.duration(to - now) : "No sun times", what = !known ? "for this place today" : day ? "of daylight left" : "until sunrise";
        if (wide) {
            float half = Math.max(Math.min(tw(left, 30, BIG), W * .7f), tw(what, 13, PLAIN)) / 2, mid = w / 2 - 6, r = 64 * s * 1.3f + 5;
            // the words step aside for the place the cat stops at
            float stop = x0 + W * ends;
            if (known && base - (float) Math.sin(Math.PI * ends) * H + r > fl - 50) mid = clamp(ends < .5f ? Math.max(mid, stop + r + half) : Math.min(mid, stop - r - half), half + 16, w - half - 16);
            fit(left, mid, fl - 27, 30, 18, BIG, MID, WHITE, W * .7f);
            txt(what, mid, fl - 10, 13, PLAIN, MID, WHITE);
            if (ends < .5f) fit(place(), w - 19, 28, 13, 10, BOLD, R, WHITE, w * .32f);   // the corner the sun is not in
            else fit(place(), 19, 28, 13, 10, BOLD, L, WHITE, w * .32f);
        } else {
            fit(left, 14, 34, 23, 14, BIG, L, WHITE, w - 26);
            txt(what, 14, 52, 12.5f);
        }
        if (!known) return;
        String a = un.time(rise, wx.utcOffset, true), b = un.time(set, wx.utcOffset, true);
        float x = wide ? 19 : 14, z = wide ? 13 : 12;
        txt((wide ? "Sunrise " : "") + a, x, h - 12, z, day || now >= set ? PLAIN : BOLD, L, SOFT);
        txt((wide ? "Sunset " : "") + b, w - x, h - 12, z, day ? BOLD : PLAIN, R, SOFT);
    }

    /** The real shape of the moon: lit on the right while it grows, on the left while it shrinks. */
    private void disc(float x, float y, float r, Moon.Phase p) {
        g.fillCircle(x, y, r, black || clear ? 0xFF33333C : 0xFF2C3870);
        if (p.illumination <= .015) return;
        int m = 28;
        double phi = 2 * Math.PI * (p.waxing ? p.fraction : 1 - p.fraction), k = Math.cos(phi);
        float side = p.waxing ? 1 : -1;
        float[] xs = new float[2 * m + 2], ys = new float[2 * m + 2];
        for (int i = 0; i <= m; i++) {
            double a = Math.PI / 2 - Math.PI * i / m;
            xs[i] = x + side * r * (float) Math.cos(a);
            ys[i] = y - r * (float) Math.sin(a);
            xs[m + 1 + i] = x + side * r * (float) (k * Math.cos(a));
            ys[m + 1 + i] = y + r * (float) Math.sin(a);
        }
        g.fillPolygon(xs, ys, MOON);
        float[][] c = {{.42f, -.32f, .18f}, {.58f, .26f, .13f}, {.32f, .42f, .1f}, {-.33f, -.27f, .2f}, {-.2f, .43f, .13f}};
        for (float[] q : c) {
            float lit = q[0] * side;   // only craters that lie in the light
            double edge = k * Math.sqrt(1 - q[1] * q[1]);
            if (q[0] - q[2] > edge) g.fillCircle(x + lit * r, y + q[1] * r, q[2] * r, CRATER);
        }
    }

    private void moonW() {
        Moon.Phase p = Moon.at(d.nowSec);
        scene(SkyScene.Kind.NIGHT);
        float fl = h - (event.length() > 0 ? 53 : 49), r = wide ? clamp(fl * .4f, 38, 74) : clamp(Math.min(w * .24f, fl * .36f), 38, 60), x = w - r - 16, y = r + 14, s = wide ? .72f : clamp(fl * .0042f, .46f, .6f);
        ground(fl);
        quiet = new float[][]{{x - r - 3, 0, w, y + r + 3}};
        stars(w, fl - 4);
        disc(x, y, r, p);
        Pose o = new Pose(OPEN);
        o.gx = 6;
        o.gy = -5;
        sit(wide ? 20 : 6, fl, s, o, 200);
        shelf(fl);
        String lit = Moon.percent(p) + "% lit";
        if (!wide) {
            fit(p.name, 15, h - 25, 17, 11, BIG, L, WHITE, w - 28);
            float a = 15 + txt(lit, 15, h - 9, 12.5f, PLAIN, L, SOFT);
            if (a + 10 + tw(Moon.next(p), 12.5f, PLAIN) < w - 14) txt(Moon.next(p), w - 14, h - 9, 12.5f, PLAIN, R, SOFT);
            return;
        }
        String next = Moon.next(p), note = Moon.skyNote(p);
        float right = Math.max(tw(next, 13, BOLD), tw(note, 12.5f, PLAIN));
        fit(p.name, 19, h - 25, 18, 12, BIG, L, WHITE, w - 50 - right);
        txt(lit, 19, h - 9, 12.5f, PLAIN, L, SOFT);
        txt(next, w - 19, h - 26, 13, BOLD, R, SOFT);
        txt(note, w - 19, h - 9, 12.5f, PLAIN, R, SOFT);
    }

    // ---- heads-up ------------------------------------------------------------------------------------------------

    private void strip() {
        Insights.Insight in = Insights.headline(wx, un, d.nowSec);
        boolean wideStrip = w > 300;
        ground(h * 1.2f);
        boolean face = cats && w > 150;
        Pose o = mood();
        o.brolly = o.muffs = false;
        boolean slim = w < 200;
        o.act = "wave";
        dress(o);
        if (face) {
            float s = slim ? .4f : .52f, cx = slim ? 14 : 18;
            sit(cx, h, s, o, 200);
            if (pop(200) >= 1) front(cx, h, s, o);
        }
        else if (!cats) icon(in.icon, 34, h / 2 + 20, 48);
        float x = face ? slim ? 70 : 94 : cats ? 16 : 64, right = w - (slim ? 12 : 16);
        if (wideStrip) right = temp(temp(), w - 20, h / 2 + 10, 27, R, 90) - 12;
        float room = right - x, z = wideStrip ? 19 : 18;
        while (z > (slim ? 10 : 13) && tw(in.shortTitle, z, BIG) > room) z -= .5f;
        txt(pick(z, BIG, room, in.title, in.shortTitle), x, h / 2 - 2, z, BIG, L, WHITE);
        fit(tw(in.detail, 13, PLAIN) <= room ? in.detail : in.shortDetail, x, h / 2 + 18, 13, slim ? 9 : 11, PLAIN, L, WHITE, room);
    }

    private void heads() {
        Insights.Insight in = Insights.headline(wx, un, d.nowSec);
        boolean tall = h > 200;
        float fl = wide ? (tall ? h - 92 : h - 66) : tall ? 124 : 88, q = clamp(fl / 88, 1, 1.9f), s = .46f * (tall && !wide ? 1.22f : q), x = wide ? 18 : 14;
        ground(fl);
        weather(w - 30, wide ? 28 : 23, wide ? 12 : 9, fl);
        fit(place(), x, 27, 13, 10, BOLD, L, WHITE, w - 90);
        float cx = w - 128 * s - (wide ? 60 : 48 * s);   // room for what he holds
        temp(temp(), x - 1, fl, wide ? 50 * Math.min(q, 1.6f) : tall ? 50 : 44, L, cats ? cx - x - 2 : w - 80);
        sit(cx, fl, s, mood(), 200);
        shelf(fl);
        float room = w - 2 * x, z = 20, y = fl + 32, line = 23;
        int max = tall ? 2 : 1;
        String title = in.title;
        if (!holds(title, z, BIG, room, max) || !tall && !wide) title = holds(in.title, 17, BIG, room, max) ? in.title : in.shortTitle;
        while (z > 14 && !holds(title, z, BIG, room, max)) z -= .5f;
        for (String l : wrap(title, z, BIG, room, max)) { big(l, x, y, z); y += line; }
        y -= 2;
        int left = Math.max(1, (int) ((h - 9 - y) / 18) + 1);
        String more = holds(in.detail, 13, PLAIN, room, left) ? in.detail : in.shortDetail;
        for (String l : wrap(more, 13, PLAIN, room, left)) { txt(l, x, y, 13, PLAIN, L, SOFT); y += 18; }
    }

    // ---- the weather icon ----------------------------------------------------------------------------------------

    private void plate(boolean flat) { plateAt(temp(), words(), job(mood()), flat); }

    /** No sky at all: the cat sits on a dark plate with the temperature. */
    private void plateAt(String temp, String words, Pose m, boolean flat) {
        boolean one = w < 100, big = !one && !flat;
        float H = one ? 34 : big ? 50 : 28, s = one ? .46f : big ? .96f : .36f, tz = one ? 18 : big ? 24 : 20;
        float head = 111 + hatTop(m);
        if (cats) s = Math.min(s, (h - H - 1) / head);   // room for a tall hat
        float W = one ? Math.max(62, tempW(temp, tz) + 22) : big ? 150 : Math.min(w, 190), x = (w - W) / 2, tall = s * head, y = Math.min(h - H, h / 2 + (tall + H) / 2 - H), cx = one || big ? w / 2 - 64 * s : x + 10;
        float e = pop(0);
        g.fillRoundRect(x, y, x + W, y + H, H / 2, WALL);
        if (cats) {
            g.push(0, 0, 1, 1, 0);
            g.clipRect(-20, -20, w + 20, y + 2);
            if (e >= 1) back(cx, y + 3 * s, s, m);
            cat(cx, y - 108 * s + (1 - e) * 110 * s, s, m);
            g.pop();
            if (e >= 1) front(cx, y + (one ? 0 : 3), s, m);
        } else if (wx != null) icon(Wmo.icon(n.code, n.isDay), cx + 64 * s, y, 150 * s);
        if (one) temp(temp, w / 2 + tz * .1f, y + 27, tz, MID, W - 10);
        else {
            float a = temp(temp, x + (big ? 20 : 64), y + (big ? 41 : 21), tz);
            float right = x + W - (big ? 20 : 15), room = right - a - 6;
            // too long: the last word says enough ("Mostly clear" is "Clear")
            if (tw(words, 9.5f, BOLD) > room && words.indexOf(' ') > 0) words = Character.toUpperCase(words.charAt(words.lastIndexOf(' ') + 1)) + words.substring(words.lastIndexOf(' ') + 2);
            fit(words, right, y + (big ? 39 : 19), big ? 14 : 13, 8.5f, BOLD, R, WHITE, room);
        }
    }

    // ---- steps, the old lines ------------------------------------------------------------------------------------

    /** The warmest day. */
    private static int hotDay(double[] v) { int b = 0; for (int i = 1; i < v.length; i++) if (v[i] > v[b]) b = i; return b; }

    private void steps(boolean day) {
        int di = wx.dayIndex(d.nowSec), have = day ? wx.dTime.length - di : hours(), many = Math.max(1, Math.min(have, wide ? (day ? 7 : (int) clamp(w / 56, 6, 8)) : (int) clamp(w / 52, 3, 5)));
        float c = w / many, low = h - 54, top = Math.min(low - 20, Math.max(h > 200 ? 120 : wide ? 82 : 84, low - 110));
        double[] v = new double[many];
        double hi = -99, lo = 99;
        for (int i = 0; i < many; i++) {
            v[i] = day ? wx.dMax[di + i] : hourTemp(i);
            if (!Double.isNaN(v[i])) { hi = Math.max(hi, v[i]); lo = Math.min(lo, v[i]); }
        }
        ground(h);
        float r = temp(temp(), w - (wide ? 19 : 12), wide ? 33 : 31, wide ? 25 : 20, R, 80), x = wide ? 19 : 14, p = x + fit(place(), x, 29, 13, 10, BOLD, L, WHITE, wide ? r - 150 : r - x - 8);
        String title = day ? "Highs this week" : "Next hours";
        if (wide && p + 14 + tw(title, 13, PLAIN) < r - 8) txt(title, Math.max(96, p + 14), 29, 13);
        for (int i = 0; i < many; i++) {
            Pose star = null;
            float starX = 0;
            float full = low - (float) ((low - top) * (1 - (Double.isNaN(v[i]) ? 1 : (hi - v[i]) / Math.max(4, hi - lo)))), y = low - (low - full) * pop(150 + i * 90), a = i * c;
            boolean hero = cats && (day ? i == hotDay(v) : i == 0);
            if (!hero) icon(day ? Wmo.icon(wx.dCode[di + i], true) : hourIcon(i), a + c / 2, y + 1, wide ? 36 : 38);
            else {
                float ks = .27f, up = day ? 0 : 13 + (t < 0 ? 0 : 7 * swing(800)), kx = a + c / 2 - 64 * ks + (day ? 0 : 5);
                boolean warm = day && v[i] >= 22;
                Pose o = new Pose(warm ? COOL : GLAD);
                o.act = warm ? "lolly" : day ? "wave" : "";
                dress(o);
                if (!day) {
                    g.push(kx, y - 111 * ks - up, ks, ks, -8); tail(-1); g.pop();
                    for (int q = 0; q < 3; q++) g.line(a + c * .3f + q * 6, y - 3, a + c * .3f + q * 6, y - 8 + q, 1.6f, WHITE);
                }
                cat(kx, y - 111 * ks - up, ks, o);
                if (day) { star = o; starX = kx; } else paws(kx, y - up, ks);
            }
            wall(a, y + 5, a + c + (i == many - 1 ? 1 : .5f), h + 1);
            g.fillRect(a, y, a + c + .5f, y + 5, i == 0 ? TEAL : SOFT);
            if (star != null) front(starX, y, .27f, star);   // his lolly goes over the step he sits on
            temp(deg(v[i]), a + c / 2 + 1, y + 26, 18, MID, c - 4);
            fit(day ? dayName(i) : hourName(i), a + c / 2 + (i == 0 ? 2.5f : i == many - 1 ? -2.5f : 0), h - 11, 12.5f, 9, i == 0 ? BOLD : PLAIN, MID, SOFT, c - 8);
        }
    }

    // ---- big number and classic ----------------------------------------------------------------------------------

    private void big() {
        float fl = h - 35, q = clamp(fl / 123, 1, wide ? 1.9f : 1.5f), z = (wide ? 118 : 88) * q, most = w - (wide ? 60 : 26);
        String s = temp();
        while (z > 30 && tempW(s, z) > most) z -= 1;
        float k = z / (wide ? 118 : 88) * .42f * (hatRoom() < 1 ? .68f : 1), top = fl - z * .675f, W = tw(s, z, BIG), x = (w - W) / 2 - (wide ? 0 : 6), cx = x + W * .72f - 64 * k, e = pop(500);
        ground(fl);
        quiet = new float[][]{{cx, 0, cx + 128 * k, top}};
        weather(wide ? 74 : 30, wide ? 42 : 32, wide ? 18 : 12, fl);
        Pose o = null;
        if (cats) {
            o = job(mood());
            g.push(0, 0, 1, 1, 0);
            g.clipRect(0, 0, w, top + 5);
            back(cx, top + 5, k, o);
            cat(cx, top - 88 * k + (1 - e) * 90 * k, k, o);
            g.pop();
        }
        temp(s, x, fl, z);
        if (e >= 1 && o != null) front(cx, top + 2, k, o);
        shelf(fl);
        float a = wide ? 19 : 14, lo = wide ? w - 20 - hiloW(13.5f) : w - 14, p = a + fit(place(), a, h - 11, 13, 10, BOLD, L, SOFT, wide ? lo - a - 12 : w - 28);
        String c = words();
        if (wide) {
            if (p + 12 + tw(c, 13, PLAIN) < lo - 8) txt(c, Math.max(p + 12, 92), h - 11, 13, PLAIN, L, SOFT);
            hilo(w - 20, h - 11, 13.5f, R);
        } else if (p + 10 + tw(c, 12.5f, PLAIN) <= lo) txt(c, lo, h - 11, 12.5f, PLAIN, R, SOFT);
    }

    private void classic() {
        ground(h);
        boolean tall = !wide && h > 200;
        quiet = new float[][]{{0, 0, w * .7f, 96}, {0, h - 50, w * .75f, h}};
        weather(wide ? w * .52f : tall ? 46 : w - 28, wide ? 40 : tall ? 140 : 28, wide ? 16 : tall ? 12 : 10, h);
        float q = wide ? 1 : tall ? .8f : .45f, bx = w - 98 * q - (wide || tall ? 10 : 4);
        if (cats) {
            float by = (wide ? 92 : tall ? 150 : 106) + 2 * swing(1600), ks = .46f * q;
            Pose o = job(new Pose(SHUT));
            if (o.wear.length() == 0 && SkyScene.dark(sky)) o.wear = "nightcap";
            o.act = "nap";
            cloud(bx + 6 * q, by + 20 * q, 1.0f * q, mix(bands[1], WHITE, .28f));
            g.push(bx + 4 * q, by - 47 * q, ks, ks, 0); actBack("nap"); g.pop();
            cat(bx + 4 * q, by - 47 * q, ks, o);
            cloud(bx + 4 * q, by + 27 * q, 1.08f * q, mix(bands[1], WHITE, .4f));
            paws(bx + 4 * q, by + 6 * q, ks);
            g.push(bx + 4 * q, by - 47 * q, ks, ks, 0); actFront("nap"); g.pop();
        }
        fit(place(), 15, 29, 14, 10, BOLD, L, WHITE, wide ? w * .52f - 45 : tall ? w - 28 : w - 73);
        temp(temp(), 13, 91, 66, L, w - (wide ? 160 : 20));
        fit(words(), 15, h - 34, 14, 10, BOLD, L, WHITE, wide || tall || !cats ? w - 28 : bx - 24);
        hilo(15, h - 14, 13.5f, L);
    }

    // ---- rain soon -----------------------------------------------------------------------------------------------

    private void rain() {
        Nowcast.Result nc = Nowcast.compute(wx, d.nowSec);
        boolean starts = nc != null && nc.state == Nowcast.STARTS, raining = nc == null ? Wmo.isWet(n.code) : nc.state == Nowcast.RAINING, wet = starts || raining;
        if (wet) scene(SkyScene.Kind.RAIN);
        else if (sky == SkyScene.Kind.RAIN || sky == SkyScene.Kind.STORM) scene(n.isDay ? SkyScene.Kind.OVERCAST : SkyScene.Kind.NIGHT_CLOUDY);
        String a, b, one, sub;
        if (nc == null) {
            one = raining ? "Raining now" : "No rain nearby";
            a = raining ? "Raining" : "No rain";
            b = raining ? "now" : "nearby";
            sub = "By the hour. No minutes for this place.";
        } else if (starts) {
            b = Nowcast.minutesText(nc.minutes);
            a = "Rain in";
            one = a + " " + b;
            sub = Nowcast.intensity(nc.peakRate) + ". Bring the umbrella.";
        } else if (raining) {
            boolean ends = nc.minutes > 0;
            a = ends ? "Stops in" : "Raining,";
            b = ends ? Nowcast.minutesText(nc.minutes) : "may last";
            one = a + " " + b;
            sub = Nowcast.intensity(nc.peakRate) + " right now.";
        } else {
            int hrs = Math.max(1, Math.min(nc.windowMinutes, 240) / 60);
            a = "Dry for";
            b = hrs == 1 ? "1 hour" : hrs + " hours";
            one = a + " " + b;
            sub = "Dry paws. Gone fishing.";
        }
        int bins = wide ? 12 : 8;
        double[] v = new double[bins];
        double most = 2.5;
        if (nc != null) {
            int cur = wx.mTime.length;
            for (int i = 0; i < wx.mTime.length; i++) if (d.nowSec < wx.mTime[i]) { cur = i; break; }
            for (int i = 0; i < bins && cur + i < wx.mPrecip.length; i++) v[i] = Math.max(0, wx.mPrecip[cur + i]) * 4;
        } else {
            int j = wx.hourIndex(d.nowSec);
            for (int i = 0; i < bins && j + i / 4 < wx.hPrecip.length; i++) v[i] = Double.isNaN(wx.hPrecip[j + i / 4]) ? 0 : wx.hPrecip[j + i / 4];
        }
        for (double q : v) most = Math.max(most, q);
        float fl = h - 32, x0 = wide ? 112 : 66, bw = (w - x0 - (wide ? 18 : 12)) / bins, tallest = clamp(fl - 70, wide ? 40 : 40, 150), s = (wide ? .48f : .38f) * (wide ? clamp(fl / 126, 1, 1.25f) : 1);
        ground(fl);
        quiet = new float[][]{{0, 0, wide ? 262 : 100, 66}};
        if (wet) weather(w - 38, 34, 12, fl);
        if (wide) {
            fit(one, 18, 35, 23, 15, BIG, L, WHITE, w - (wet ? 100 : 36));
            txt(pick(13, PLAIN, w - 38, sub), 19, 55, 13);
        } else {
            fit(a, 14, 31, 20, 14, BIG, L, WHITE, w - 26);
            fit(b, 14, 53, 20, 14, BIG, L, WHITE, w - 26);
        }
        Pose o = new Pose(wet ? OPEN : SHUT);
        o.brolly = wet;
        sit(wide ? 22 : 5, fl, s * hatRoom(), o, 200);
        for (int i = 0; i < bins; i++) {
            float x = x0 + i * bw;
            if (v[i] < .1) g.fillCircle(x + bw / 2 - 2, fl - 8, 2.4f, WHITE);
            else bar(x, fl - Math.max(5, (float) (v[i] / most) * tallest) * pop(250 + i * 60), x + bw - 4, fl, Math.min(4, (bw - 4) / 2), RAIN);
        }
        shelf(fl);
        for (int i = 0; i * 4 < bins; i++) txt(i == 0 ? "Now" : i + " h", x0 + i * 4 * bw, h - 10, 12.5f, i == 0 ? BOLD : PLAIN, L, SOFT);
    }

    // ---- UV ------------------------------------------------------------------------------------------------------

    private void uv() {
        UvPlan.Plan p = UvPlan.today(wx, d.nowSec);
        float fl = h - 32, x = wide ? 18 : 14, y = 35;
        boolean up = n.isDay;
        ground(fl);
        quiet = new float[][]{{0, 0, w, 74}};
        if (dark()) stars(w, fl - 4);
        if (p.empty()) {
            big("No UV data yet", x, y, wide ? 23 : 17);
            sit(wide ? 12 : 5, fl, wide ? .6f : .38f, mood(), 200);
            shelf(fl);
            return;
        }
        String head = UvPlan.headline(p, un, wx.utcOffset, d.nowSec);
        if (wide) {
            fit(head, x, y, 23, 15, BIG, L, WHITE, w - 36);
            y = 55;
            txt("UV is " + num(n.uv, "") + " now, " + Weather.uvLabel(n.uv).toLowerCase(java.util.Locale.US), 19, y, 13);
            String more = UvPlan.detail(p);
            int room = h >= 200 ? 2 : h >= 184 ? 1 : 0;   // the whole sentence or none of it
            if (room > 0 && more.length() > 0 && holds(more, 13, PLAIN, w - 38, room)) for (String l : wrap(more, 13, PLAIN, w - 38, room)) txt(l, 19, y += 18, 13);
        } else {
            float z = 18;
            while (z > 13 && !holds(head, z, BIG, w - 26, 2)) z -= .5f;
            y = 29;
            for (String l : wrap(head, z, BIG, w - 26, 2)) { big(l, x, y, z); y += z + 3; }
            y -= z;
        }
        int many = p.slots.size();
        float x0 = wide ? (cats ? 106 : 20) : (cats ? 58 : 14), bw = (w - x0 - (wide ? 16 : 10)) / many, gap = bw > 9 ? 4 : 1.6f, tallest = clamp(fl - y - 16, 24, 170), k = wide ? .6f * clamp(fl / 126, 1, 1.2f) : .38f;
        Pose o = new Pose(!up ? SHUT : p.peakUv >= 3 ? COOL : GLAD);
        sit(wide ? 12 : up ? 4 : 8, fl, k, o, 200);
        float peak = x0;
        for (int i = 0; i < many; i++) {
            UvPlan.Slot s = p.slots.get(i);
            float a = x0 + i * bw;
            boolean cur = d.nowSec >= s.at && d.nowSec < s.at + 3600;
            if (s.at == p.peakAt) peak = a + bw / 2;
            bar(a, fl - (4 + (float) (Math.max(0, s.uv) / Math.max(9, p.peakUv)) * (tallest - 4)) * pop(250 + i * 50), a + bw - gap, fl, Math.min(4, (bw - gap) / 2), cur ? SUN : s.level == UvPlan.HIGH ? 0xFFE3A6FF : 0xFFA9C7F2);
        }
        shelf(fl);
        String a = un.time(p.slots.get(0).at, wx.utcOffset, false), b = un.time(p.slots.get(many - 1).at, wx.utcOffset, false), c = "Peak " + Math.round(p.peakUv);
        float ax = wide ? x0 : 14, aw = txt(a, ax, h - 10, 12.5f, PLAIN, L, SOFT), rx = w - (wide ? 18 : 12), rw = txt(b, rx, h - 10, 12.5f, PLAIN, R, SOFT), cw = tw(c, 12.5f, BOLD);
        if (ax + aw + cw + 16 < rx - rw) txt(c, clamp(peak, ax + aw + 8 + cw / 2, rx - rw - 8 - cw / 2), h - 10, 12.5f, BOLD, MID, SOFT);
    }

    private boolean dark() { return SkyScene.dark(sky); }

    // ---- what to wear --------------------------------------------------------------------------------------------

    private void outfit() {
        Outfit.Pick o = Outfit.today(wx, un, d.nowSec);
        int more = h > 200 ? (int) clamp((h - (wide ? 158 : 168)) / 19, 0, o.items.size() - 1) : 0;
        float fl = h - 35 - more * 19, s = wide ? .76f * clamp(fl / 123, 1, 1.35f) : clamp(fl * .0042f, .44f, .62f), cx = w - 128 * s - (wide ? 14 : 6), x = wide ? 19 : 14;
        ground(fl);
        quiet = new float[][]{{0, 0, wide ? cx - 6 : w, wide ? fl : 74}};
        weather(wide ? w * .55f : 28, wide ? 32 : 96, wide ? 13 : 10, fl);
        Pose p = new Pose(o.cat == Icon.MASK ? BORED : n.isDay && (o.cat == Icon.SWEAT || o.cat == Icon.SHADES || o.cat == Icon.SUN) ? COOL : GLAD);
        p.brolly = o.cat == Icon.UMBRELLA && sky != SkyScene.Kind.SNOW;
        p.muffs = !p.brolly && (o.cat == Icon.SHIVER || sky == SkyScene.Kind.SNOW);
        p.mask = o.cat == Icon.MASK;
        float room = wide ? cx - 26 : w - 26, z = wide ? 26 : 19;
        while (z > 14 && !holds(o.title, z, BIG, room, 2)) z -= .5f;
        List<String> l = wrap(o.title, z, BIG, room, 2);
        if (wide) {
            bold("What to wear", 19, 30, 13);
            for (int i = 0; i < l.size(); i++) big(l.get(i), 18, fl - 11 - (l.size() - 1 - i) * z, z);
        } else for (int i = 0; i < l.size(); i++) big(l.get(i), x, 30 + i * (z + 2), z);
        sit(cx, fl, s, p, 200);
        shelf(fl);
        String max = deg(wx.todayMax(d.nowSec)) + "\u00b0 at most";
        float y = fl + 24, side = wide ? w - 19 - txt(max, w - 19, y, 13, PLAIN, R, SOFT) - 12 : w - 12;
        // as many things as fit on the first line, then one a line
        String line = o.items.isEmpty() ? "" : o.items.get(0);
        int used = 1;
        while (more == 0 && used < o.items.size()) {
            String q = o.items.get(used), next = line + ", " + Character.toLowerCase(q.charAt(0)) + q.substring(1);
            if (tw(next, 13.5f, PLAIN) > side - x) break;
            line = next;
            used++;
        }
        fit(line, x, y, 13.5f, 11, PLAIN, L, SOFT, side - x);
        for (int i = 0; i < more; i++) fit(o.items.get(used + i), x, y + 19 * (i + 1), 13.5f, 11, PLAIN, L, SOFT, w - 2 * x);
    }

    // ---- last week -----------------------------------------------------------------------------------------------

    private void recap() {
        Recap rc = d.recap;
        float fl = h - 32, x = wide ? 18 : 14, y = 35;
        ground(fl);
        quiet = new float[][]{{0, 0, w, 70}};
        if (dark()) stars(w, fl - 4);
        if (rc == null || !rc.usable()) {
            for (String l : wrap(rc == null ? "Gathering last week" : "Not enough days yet", wide ? 23 : 17, BIG, w - 28, 2)) { big(l, x, y, wide ? 23 : 17); y += 21; }
            sit(wide ? w - 110 : w - 72, fl, wide ? .7f : .48f, mood(), 200);
            shelf(fl);
            return;
        }
        if (wide) {
            float a = 18 + fit(rc.headline(), 18, 35, 23, 16, BIG, L, WHITE, w - 36);
            if (a + 14 + tw("Last 7 days", 13, PLAIN) < w - 19) txt("Last 7 days", w - 19, 32, 13, PLAIN, R, WHITE);
            int room = h >= 200 ? 2 : h >= 184 ? 1 : 0;
            if (room > 0 && holds(rc.summary(un), 13, PLAIN, w - 38, room)) {
                y = 37;
                for (String l : wrap(rc.summary(un), 13, PLAIN, w - 38, room)) txt(l, 19, y += 18, 13);
            }
        } else {
            float z = 18;
            while (z > 13 && !holds(rc.headline(), z, BIG, w - 26, 2)) z -= .5f;
            y = 29;
            for (String l : wrap(rc.headline(), z, BIG, w - 26, 2)) { big(l, x, y, z); y += z + 3; }
            y -= z + 3;
        }
        int many = rc.day.length, hot = rc.hottest();
        double hi = -99, lo = 99, rainy = 12;
        for (int i = 0; i < many; i++) {
            if (Double.isNaN(rc.max[i])) continue;
            hi = Math.max(hi, rc.max[i]);
            lo = Math.min(lo, rc.max[i]);
        }
        for (double q : rc.rain) if (!Double.isNaN(q)) rainy = Math.max(rainy, q);
        lo -= 2;
        float edge = wide ? 14 : 8, c = (w - 2 * edge) / many, k = Math.min(.3f, c / 44 * .3f), tallest = clamp(fl - y - 60 * k * (cats ? 1 : 0) - 14, 34, 170);
        double span = Math.max(8, hi - lo);
        for (int i = 0; i < many; i++) {
            float e = pop(200 + i * 80), a = edge + i * c, gap = Math.min(3, c * .08f), l = a + gap, r = a + c - gap;
            if (Double.isNaN(rc.max[i])) continue;
            float H = (20 + (float) ((rc.max[i] - lo) / span) * (tallest - 20)) * e;
            if (i == hot) {
                Pose p = new Pose(SHUT);
                p.pant = true;
                sit(a + c / 2 - 64 * k, fl - H, k, p, 700);
                bar(l, fl - H, r, fl, Math.min(5, (r - l) / 3), SUN);
                if (pop(700) >= 1) front(a + c / 2 - 64 * k, fl - H, k, p);
            } else bar(l, fl - H, r, fl, Math.min(5, (r - l) / 3), 0xFFF2B27A);
            double mm = rc.rain[i];
            if (!Double.isNaN(mm) && mm >= 1) g.fillRect(l, fl - (3 + (float) (mm / rainy) * 9) * e, r, fl + 1, RAIN);
            String s = deg(rc.max[i]);
            float z = 14;
            while (z > 9 && tw(s, z, BIG) > r - l - 2) z -= .5f;
            if (H > 24 && tw(s, z, BIG) <= r - l) txt(s, a + c / 2, fl - H + z + 1, z, BIG, MID, 0xFF1A1206);
        }
        noPaws();
        shelf(fl);
        for (int i = 0; i < many; i++) txt(rc.dayName(i).substring(0, 1), edge + (i + .5f) * c, h - 10, 12.5f, i == many - 1 ? BOLD : PLAIN, MID, SOFT);
    }
}
