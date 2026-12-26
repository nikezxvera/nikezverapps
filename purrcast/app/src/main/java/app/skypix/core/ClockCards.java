package app.skypix.core;

/** The four clock widgets. The digits follow the phone's clock; the sun, moon and weather are those of the saved place. All of them work before the first forecast. */
final class ClockCards extends SkyArt {
    private static final int L = Gfx.LEFT, R = Gfx.RIGHT, PLAIN = Gfx.FONT_MEDIUM, BOLD = Gfx.FONT_BOLD, BIG = Gfx.FONT_BLACK;
    private final int sod;
    private final String date, half;
    private long rise, set;
    private boolean light;

    private ClockCards(Gfx g, boolean dark, Cards.Data d) {
        super(g, dark, d);
        sod = (int) Math.floorMod(d.nowSec + d.tzOffset, 86400L);
        date = Cards.dateText(d, d.tzOffset);
        half = un.h24 ? "" : SkyScene.morning(d.nowSec, d.tzOffset) ? "AM" : "PM";
        if (wx != null) {
            int di = wx.dayIndex(d.nowSec);
            if (di >= 0 && di < wx.dSunrise.length && wx.dSunset[di] > wx.dSunrise[di]) { rise = wx.dSunrise[di]; set = wx.dSunset[di]; }
        }
        // until the sun times are known, a plain 6 to 6 day
        if (rise == 0) { rise = d.nowSec - sod + 6 * 3600; set = rise + 12 * 3600; }
        while (d.nowSec >= rise + 86400) { rise += 86400; set += 86400; }   // an old forecast: the sun still keeps nearly the same hours
        light = d.nowSec >= rise && d.nowSec < set;
        if (wx == null) scene(light ? SkyScene.Kind.CLEAR : SkyScene.Kind.NIGHT);
    }

    static void draw(Gfx g, int kind, float wDp, float hDp, float u, boolean dark, Cards.Data d) {
        ClockCards c = new ClockCards(g, dark, d);
        c.kind = kind;
        c.wide = kind == Cards.CLOCK_DAY || kind == Cards.CLOCK_SCHEDULE || wDp >= 230 || wDp >= 2 * hDp;
        float k = clamp(Math.min(wDp / (c.wide ? wDp < 300 && hDp > 120 ? 300 : 338 : 158), hDp / 158), .55f, 1.35f);
        c.w = wDp / k;
        c.h = hDp / k;
        g.push(0, 0, u, u, 0);
        g.clipRoundRect(0, 0, wDp, hDp, Math.min(28, hDp / 2));
        g.push(0, 0, k, k, 0);
        if (kind == Cards.CLOCK_SKY) c.sky();
        else if (kind == Cards.CLOCK_SCHEDULE) c.schedule();
        else if (kind == Cards.CLOCK_DAY) c.day();
        else c.shelf();
        g.pop();
        g.restoreClip();
        g.pop();
    }

    private String[] split(long sec) { return SkyScene.clock(sec, d.tzOffset, un.h24); }

    private String time() {
        StringBuilder b = new StringBuilder();
        for (String s : split(d.nowSec)) b.append(s);
        return b.toString();
    }

    private String words() { return wx == null ? "" : SkyScene.title(sky, n.code); }

    private String warm() { return wx == null ? "" : deg(n.temp) + "\u00b0"; }

    // ---- the cat who pushes the old minute off the shelf ---------------------------------------------------------

    private static final class Push {
        /** Per digit: moved right, moved down, turned, shown, squashed. */
        final float[] dx = new float[5], dy = new float[5], turn = new float[5], squash = {1, 1, 1, 1, 1};
        final boolean[] gone = new boolean[5];
        float cx, cy, arm = -1;
        boolean busy, next, home = true;
    }

    /** One timeline: duck, glide under the shelf, pop up, stare, push, the digits fall, the new ones land, back home. */
    private Push push(int i, float[] X, float end, float s, float home, float gap) {
        Push r = new Push();
        r.cx = home;
        if (t < 0) { r.next = true; return r; }
        float spot = Math.max(home, X[i] - gap), go = spot > home + 2 ? 220 + (spot - home) * 1.4f : 0, tot = end + 4 * s - X[i];
        boolean walks = go > 0;
        float duck = 200, glide = duck + (walks ? 150 : 0), up = glide + go, stare = up + (walks ? 170 : 0), reach = stare + 420, shove = reach + 110, fall = shove + (i == 4 ? 420 : 420 + tot * 1.8f), now = fall + 440;
        float down = now + 420, back = walks ? now + 150 : now, there = Math.max(down, back + go);
        r.home = !walks || t < duck || t > there;
        r.busy = t >= stare && t < now;
        float p = part(t, shove, fall - shove);
        if (i != 4) p = ease(p);
        if (t >= reach && t < now) r.arm = X[i] - 16 * s - 18 * s * (1 - part(t, reach, 110)) + tot * p;
        if (walks) {
            r.cy = t < duck ? 0 : t < glide ? part(t, duck, 150) : t < up ? 1 : t < stare ? 1 - part(t, up, 170) : t < now ? 0 : t < back ? part(t, now, 150) : t < there ? 1 : 1 - part(t, there, 190);
            float moved = i < 4 ? tot : 0;
            r.cx = t < up ? home + (spot - home) * ease(part(t, glide, go)) : t < back ? spot + moved * p : spot + moved + (home - spot - moved) * ease(part(t, back, go));
        }
        for (int q = i; q < 5; q++) {
            if (t >= now) {
                float from = now + (q - i) * 60, k = part(t, from, 220);
                r.dy[q] = (X[0] != 0 ? -46 : -14) * s * (1 - k * k);
                r.gone[q] = t < from;
                r.squash[q] = 1 - .13f * (float) Math.sin(Math.PI * part(t, from + 220, 160));
                continue;
            }
            float x = tot * p, over = X[q] + x - end - 3 * s;
            if (over <= 0) { r.dx[q] = x; continue; }
            float f = Math.min(1, t >= fall ? part(t, fall, 440) : over / (90 * s));
            r.dx[q] = end + 3 * s - X[q] + 9 * f * s;
            r.dy[q] = 150 * s * f * f;
            r.turn[q] = 14 + 86 * f;
            r.gone[q] = f >= 1;
        }
        r.next = t >= now;
        return r;
    }

    private void shelf() {
        String[] now = split(d.nowSec), old = split(d.nowSec - 60);
        float floor = h - (wide ? 36 : 31), end = w - (wide ? 26 : 16), Z = Math.min(floor * .62f, wide ? 76 : 63), s = Z / 50, cs = wide ? Math.min(w < 310 ? .54f : .62f, floor / 190) * hatRoom() : .42f;
        float[] base = {-114, -86, -65.5f, -45, -17}, X = new float[5];
        for (int i = 0; i < 5; i++) X[i] = end + base[i] * s;
        float upper = wide ? 0 : Math.round(floor * .5f) + 1;
        ground(floor);
        quiet = new float[][]{{0, 0, wide ? 180 : 70, 48}, {X[0] - 20 * s, floor - Z * .8f, end, floor}, {wide ? w : X[3] - 20 * s, 0, w, floor}};
        if (wide) weather(end - 24, 30, 15, floor); else weather(32, 62, 11, floor);
        int i = 4;
        if (t >= 0) while (i > 0 && !allSame(now, old, i)) i--;
        if (!wide && i < 3) i = 3;
        float[] at = wide ? X : new float[]{0, 0, 0, X[3], X[4]};
        Push v = push(i, at, end, s, wide ? w < 310 ? 6 : 14 : 5, (wide ? 14 : 15) * s + 110 * cs);
        for (int q = 0; q < 5; q++) {
            if (!wide && q < 3) {
                if (q < 2) digit(now[q], X[q + 3], upper, Z, 0, 1);   // the hour has its own shelf
                continue;
            }
            if (!v.gone[q]) digit(v.next || q < i ? now[q] : old[q], X[q] + v.dx[q], floor + v.dy[q], Z, v.turn[q], v.squash[q]);
        }
        if (!wide) plank(w - 100, w + 1, upper, false);
        if (cats) {
            if (v.arm >= 0) {
                g.line(v.cx + 64 * cs, floor - 17 * s, v.arm, floor - 17 * s, 22.5f * cs, FUR);
                fist(v.arm - 3 * cs, floor - 17 * s, 1.02f * cs, 90);
            }
            float y = floor - 111 * cs + v.cy * 116 * cs;
            Pose o = mood();
            if (!v.busy && v.home) job(o); else dress(o);
            boolean open = o.brolly && v.home && !v.busy;
            o.brolly = false;
            if (v.busy) { o.face = BORED; o.pant = false; }
            g.push(0, 0, 1, 1, 0);
            g.clipRect(0, 0, w, floor);
            if (open) brolly(v.cx + 64 * cs, y + 24 * cs, cs * 1.3f);
            cat(v.cx, y, cs, o);
            g.pop();
        }
        plank(-1, end, floor, false);
        wall(-1, floor + 5, end, h + 1);
        trim(0, end, floor + 5);
        if (v.home && v.cy == 0 && v.arm < 0) paws(v.cx, floor, cs);
        float by = h - (event.length() > 0 ? 6 : wide ? 10 : 8), z = wide ? 13 : 12, a = wide ? 20 : 16;
        String day = wide ? date : date.substring(date.indexOf(',') + 2), side = half.length() > 0 ? half : wide ? words() : "";
        float right = end - 8 - txt(side, end - 8, by, z, BOLD, R, SOFT);
        fit(day, a, by, z, 9, PLAIN, L, SOFT, right - a - 8);
        if (wx == null) return;
        // the place comes first, on its own line or with the temperature after it, and only a very long name is ever cut
        if (!wide) {
            fit(place(), 14, 19, 12.5f, 9.5f, BOLD, L, WHITE, w - 30);
            temp(deg(n.temp), 14, 42, 21, L, w - 110);
        } else if (h > 200) {
            fit(place(), 19, 34, 18, 13, BOLD, L, WHITE, end - 92 - 19);
            temp(deg(n.temp), 18, 74, 40, L, 120);
        } else {
            float e = 19 + fit(place(), 19, 35, 16, 12, BOLD, L, WHITE, end - 160) + 10;
            temp(deg(n.temp), e, 37, 25, L, 80);
        }
    }

    /** True when everything left of place i stayed as it was and i is where the change begins. */
    private static boolean allSame(String[] a, String[] b, int i) {
        for (int q = 0; q < i; q++) if (!a[q].equals(b[q])) return false;
        return true;
    }

    // ---- sky clock -----------------------------------------------------------------------------------------------

    private void sky() {
        long now = d.nowSec, from = light ? rise : now < rise ? set - 86400 : set, to = light ? set : now < rise ? rise : rise + 86400;
        scene(!light ? SkyScene.Kind.NIGHT : now - rise < 3600 ? SkyScene.Kind.SUNRISE : set - now < 3600 ? SkyScene.Kind.SUNSET : SkyScene.Kind.CLEAR);
        float p = clamp((now - from) / (float) (to - from), 0, 1), q = p * (t < 0 ? 1 : ease(part(t, 200, 1300)));
        boolean tall = !wide && h > 200;
        float extra = h - 158, Z = wide ? 74 : 56, ty = wide ? h - 36 : tall ? h - 100 : h - 58;
        ground(h);
        quiet = new float[][]{{0, ty - Z * .75f, wide ? w * .62f : w, ty + 8}, {0, wide ? 0 : ty, wide ? w * .6f : 72, wide ? 40 : h}, {0, 0, wide ? 0 : w, 24}};
        if (!light) stars(w, h * .8f);
        float x = 26 + (w - 52) * q, y = (wide ? 81 : 50) + extra * .3f - (float) Math.sin(Math.PI * q) * (wide ? 30 : 14) * (1 + extra / 158), r = (wide ? 15 : 11) * (1 + extra / 320);
        if (light) {
            g.fillCircle(x, y, r, sky == SkyScene.Kind.CLEAR ? SUN : LOW_SUN);
            if (!clear) cloud(wide ? w * .7f : 34, wide ? 40 : 48, wide ? .5f : .42f, black ? 0xFF26262B : d.youTop != 0 ? mix(d.youTop, WHITE, .2f) : sky == SkyScene.Kind.CLEAR ? 0xFF2E66B4 : sky == SkyScene.Kind.SUNSET ? 0xFF8E3A66 : 0xFF8E4676);
        } else moon(x, y, r);
        float x0 = wide ? 18 : 14, c = wide ? .736f : tall ? .7f : .5f * hatRoom(), cx = wide ? w - 128 * c - 14 : w - 147 * c - 5, cy = h - (wide ? 94 : 92) * c;
        float dx = x - cx - 64 * c, dy = y - cy - 66 * c, dd = Math.max(1, (float) Math.hypot(dx, dy));
        Pose o = new Pose(OPEN);
        o.gx = 7 * dx / dd;
        o.gy = 6 * dy / dd;
        o.act = "reach";
        season(h);
        dress(o);
        cat(cx, cy, c, o);
        if (cats) { g.push(cx, cy, c, c, 0); actFront("reach"); g.pop(); }
        if (wide) cx -= 14 * c;   // the words stay clear of his paw
        float room = wide ? cx - x0 - (half.length() > 0 ? 30 : 6) : w - x0 - 10;
        while (Z > 30 && tw(time(), Z, BIG) > room) Z -= 1;
        float W = big(time(), x0, ty, Z);
        if (wide) {
            if (half.length() > 0) bold(half, x0 + W + 6, ty, 13);
            txt(date, x0 + 2, h - 14, 13);
            if (wx != null) { float e = x0 + 2 + fit(place(), x0 + 2, 31, 15, 12, BOLD, L, WHITE, w * .6f) + 9; temp(deg(n.temp), e, 32, 19, L, 60); }
        } else {
            if (wx != null) fit(place(), x0, 20, 12.5f, 9.5f, BOLD, L, WHITE, w - 2 * x0 - 2);
            bold(half.length() > 0 ? half : warm(), x0 + 2, ty + 22, 13);
            fit(date.substring(date.indexOf(',') + 2), x0 + 2, tall ? ty + 38 : h - 16, 13, 9, PLAIN, L, WHITE, (cats && !tall ? cx - 20 * c : w - 14) - x0);
        }
    }

    // ---- what the cat is up to -----------------------------------------------------------------------------------

    /** His day, hour by hour. Rain keeps him inside in the morning. */
    static String plan(int hour, boolean wet) {
        return hour < 5 ? "Zoomies hour" : hour < 7 ? "Breakfast o'clock" : hour < 11 ? wet ? "Indoor cat day" : "Sunbeam patrol" : hour < 15 ? "Nap o'clock"
                : hour < 17 ? "Window watching" : hour < 19 ? "Dinner o'clock" : hour < 22 ? "Cuddle time" : "Night patrol";
    }

    /** Who sits on the shelf; his paws come after it. */
    private Pose sitter;

    private void schedule() {
        int hr = sod / 3600;
        boolean wet = wx != null && Wmo.isWet(n.code), nap = hr >= 11 && hr < 15, zoom = hr < 5;
        String plan = plan(hr, wet);
        float floor = h - 40, cs = .74f * clamp(floor / 118, 1, 1.35f), cx = w - 128 * cs - 12, Z = 72 * clamp(floor / 118, 1, 1.1f);
        int face = zoom || hr >= 22 ? WIDE : hr < 7 ? OPEN : hr < 11 ? wet ? BORED : COOL : nap ? SHUT : hr < 17 ? BORED : GLAD;
        ground(floor);
        quiet = new float[][]{{0, 0, 170, 46}, {0, floor - Z * .8f, cx, floor}};
        weather(w * .56f + 6, 28, 12, floor);
        while (Z > 40 && tw(time(), Z, BIG) > cx - 20) Z -= 1;
        big(time(), 17, floor, Z);
        float a = 19 + (half.length() > 0 ? bold(half, 19, 34, 13) + 9 : 0);
        txt(date, a, 34, 13);
        if (cats) {
            if (zoom) for (int i = 0; i < 3; i++) g.line(cx - 18 - (i == 1 ? 8 : i == 2 ? -2 : 0), floor - 128 * cs + 56 + 14 * i, cx - 4, floor - 128 * cs + 56 + 14 * i, 3, WHITE);
            Pose o = new Pose(face);
            o.act = wet && hr >= 7 && hr < 11 ? "yarn" : hr >= 5 && hr < 7 || hr >= 17 && hr < 19 ? "bowl" : nap ? "nap" : hr >= 15 && hr < 17 ? "butterfly" : hr >= 19 && hr < 22 ? "mug" : hr >= 22 ? "torch" : "";
            if (o.act.equals("torch")) cx -= 30;
            if (nap) o.wear = "nightcap";
            if (hr >= 19 && hr < 22) o.wear = "scarf";
            dress(o);
            sitter = o;
            o.lick = hr >= 5 && hr < 7 || hr >= 17 && hr < 19;
            o.gy = 4;
            float run = zoom && t >= 0 ? -60 * Math.abs((float) Math.sin(Math.PI * t / 800)) : 0, doze = nap ? 9 + (t < 0 ? 0 : 2 * (float) Math.sin(Math.PI * t / 800)) : 0;
            g.push(0, 0, 1, 1, 0);
            g.clipRect(-1, -1, w + 1, floor);
            if (nap) back(cx, floor, cs, o);
            cat(cx + run, floor - 112 * cs + doze, cs, o);
            g.pop();
            if (nap) { g.push(cx, floor - 111 * cs, cs, cs, 0); actFront("nap"); g.pop(); }
        }
        plank(-1, w + 1, floor, true);
        trim(0, w, floor + 5);
        if (!nap && !(zoom && t >= 0) && sitter != null) front(cx, floor, cs, sitter);
        float used = 18 + bold(plan, 18, h - 13, 15);
        if (wx == null) return;
        String s = pick(13, PLAIN, w - 34 - used, warm() + " " + words(), warm());
        txt(s, w - 18, h - 13, 13, PLAIN, R, SOFT);
    }

    // ---- the day as a line ---------------------------------------------------------------------------------------

    private void day() {
        float y = h - 38, l = 14, r = w - 14, sun0 = Math.floorMod(rise + d.tzOffset, 86400L) / 86400f, sun1 = Math.floorMod(set + d.tzOffset, 86400L) / 86400f, k = t < 0 ? 1 : part(t, 150, 1700), f = sod / 86400f * k;
        float extra = h - 158, cs = .46f * clamp(1 + extra / 200, 1, 1.7f), walk = t >= 0 && k < 1 ? Math.abs((float) Math.sin(t / 110f)) * 5 : 0;
        ground(h);
        quiet = new float[][]{{0, 0, w, 62}};
        if (SkyScene.dark(sky)) stars(w, y - 10);
        else if (h > 190) weather(w * .5f, 92, 15, y);
        season(y);
        float W = big(time(), 17, 54, 52);
        if (half.length() > 0) bold(half, 17 + W + 6, 54, 13);
        txt(date, w - 18, 30, 13, BOLD, R, WHITE);
        if (wx != null) fit(warm() + " " + place(), w - 18, 49, 13, 9, PLAIN, R, WHITE, w - W - 70);
        wall(-1, y + 3, w + 1, h + 1);
        g.fillRect(-1, y, w + 1, y + 7, 0xFF8C9BE8);
        // a place on the other side of the world can have its day across midnight on this phone's clock
        if (sun0 < sun1) g.fillRect(l + (r - l) * sun0, y, l + (r - l) * sun1, y + 7, SUN);
        else {
            g.fillRect(-1, y, l + (r - l) * sun1, y + 7, SUN);
            g.fillRect(l + (r - l) * sun0, y, w + 1, y + 7, SUN);
        }
        float x = l + (r - l) * f;
        if (cats) {
            float dx = clamp(x - 64 * cs, 4 + 16 * cs, w - 178 * cs - 4);
            Pose o = new Pose(light ? GLAD : SHUT);
            o.act = light ? "yarnR" : "nap";
            dress(o);
            if (!light && o.wear.length() == 0) o.wear = "nightcap";
            g.push(dx, y - 111 * cs, cs, cs, 0); tail(-1); g.pop();
            cat(dx, y - 114 * cs - walk, cs, o);
            front(dx, y, cs, o);
        }
        else g.fillCircle(x, y + 3, 8, WHITE);
        long to = light ? set : d.nowSec < rise ? rise : wx != null && wx.dayIndex(d.nowSec) + 1 < wx.dSunrise.length ? wx.dSunrise[wx.dayIndex(d.nowSec) + 1] : rise + 86400;
        String left = wx == null ? plan(sod / 3600, false) : (light ? "Sunset in " : "Sunrise in ") + Fmt.duration(to - d.nowSec);
        float used = 18 + txt(left, 18, h - 12, 13, PLAIN, L, SOFT);
        if (tw(words(), 13, PLAIN) + used + 30 < w) txt(words(), w - 18, h - 12, 13, PLAIN, R, SOFT);
    }
}
