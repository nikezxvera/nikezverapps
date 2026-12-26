package app.skypix.core;

import java.util.List;

/**
 * What every home-screen widget is drawn with: the three flat bands of sky, the weather in them, a shelf, and the cat who sits on it.
 * A widget is laid out on a sheet of {@link #w} by {@link #h} units and scaled to its real size, so one layout serves every cell size.
 * The sizes come from the approved drawings: 338 x 158 for a wide widget, 158 x 158 for a small one.
 */
class SkyArt {
    static final int WHITE = 0xFFFFFFFF, SOFT = 0xFFF4F4F6, WALL = 0xFF0D0D0F, TEAL = 0xFF3DF5D0, TEAL_DIM = 0xFF1FBFA0, INK = 0xFF000200;
    static final int FUR = 0xFFFFC022, STRIPE = 0xFFFF9B31, SUN = 0xFFFFC022, LOW_SUN = 0xFFFF9B4A, RAIN = 0xFF9FD0FF, MOON = 0xFFF4F1DC, CRATER = 0xFFDCD7B8;
    static final int OPEN = 0, WIDE = 1, SHUT = 2, GLAD = 3, BORED = 4, COOL = 5;
    static final int PLAIN = Gfx.FONT_MEDIUM, BOLD = Gfx.FONT_BOLD, BIG = Gfx.FONT_BLACK;
    private static final String DEG = "\u00b0";

    final Gfx g;
    final Cards.Data d;
    final Units un;
    /** The forecast and this moment of it, or null before the first forecast. */
    final Weather wx;
    final Weather.Now n;
    /** The sheet, in drawing units. */
    float w, h;
    boolean wide;
    /** Milliseconds into the unlock animation, or -1 for the still picture. */
    final int t;
    /** Nothing behind the drawing at all (see-through), or black instead of sky (dark theme). */
    final boolean clear, black;
    private final float fill;
    private final boolean shade;
    /** The holiday or season where this place is ({@link Season}), "" for none. */
    final String event;
    /** Snow on the numbers: a cold Christmas and a cold winter, never where it is warm. */
    final boolean frost;
    /** Which widget this is (Cards.NOW ...): each has a cat with his own job. */
    int kind = -1;
    final boolean cats;
    SkyScene.Kind sky;
    int[] bands;
    /** Boxes {left, top, right, bottom} that rain, snow and stars leave empty, because words stand there. */
    float[][] quiet = {};
    private float pawX, pawY, pawS;
    private Pose pawO;
    private boolean pawsDue;

    SkyArt(Gfx g, boolean dark, Cards.Data d) {
        this.g = g;
        this.d = d;
        un = d.units;
        boolean ok = d.ready();
        wx = ok ? d.weather : null;
        n = ok ? wx.now(d.nowSec) : null;
        t = d.anim < 0 ? -1 : Math.round(d.anim * 1000);
        clear = dark && d.transparentDark;
        black = dark && !clear;
        fill = d.transparentDark && !dark ? 0.5f : d.bgAlpha;
        shade = clear || fill < 0.95f;
        event = d.event == null ? "" : d.event;
        frost = ev("xmas") || ev("winter");
        cats = Glyphs.cats;
        scene(ok ? SkyScene.kind(wx, d.nowSec) : SkyScene.Kind.NIGHT);
    }

    void scene(SkyScene.Kind k) {
        sky = k;
        if (d.youTop != 0) {
            int a = d.youTop, b = d.youBottom;
            if (black) { a = mix(a, 0xFF000000, .72f); b = mix(b, 0xFF000000, .78f); }
            else { a = deep(a); b = deep(b); }
            bands = new int[]{a, mix(a, b, .5f), b};
        } else bands = black ? new int[]{0xFF000000, 0xFF000000, 0xFF000000} : SkyScene.bands(k);
    }

    /** A wallpaper colour dark enough for white words (7:1). */
    static int deep(int c) {
        for (int i = 0; i < 20 && 1.05 / (light(c) + .05) < 7.05; i++) c = mix(c, 0xFF000000, .05f);
        return c;
    }

    private static double light(int c) {
        double l = 0;
        for (int i = 0; i < 3; i++) {
            double v = ((c >> 16 - 8 * i) & 255) / 255.0;
            l += (i == 0 ? .2126 : i == 1 ? .7152 : .0722) * (v <= .03928 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4));
        }
        return l;
    }

    // ---- numbers -------------------------------------------------------------------------------------------------

    static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }

    static int mix(int a, int b, float f) {
        f = clamp(f, 0, 1);
        int r = 0xFF;
        for (int s = 16; s >= 0; s -= 8) r = r << 8 | Math.round(((a >> s) & 255) + (((b >> s) & 255) - ((a >> s) & 255)) * f);
        return r;
    }

    private int see(int c) { return Math.round((c >>> 24) * fill) << 24 | (c & 0xFFFFFF); }

    static float rnd(int i, int k) {
        double v = Math.sin(i * 127.1 + k * 311.7) * 43758.5453;
        return (float) (v - Math.floor(v));
    }

    static float ease(float k) { return k < .5f ? 2 * k * k : 1 - (float) Math.pow(-2 * k + 2, 2) / 2; }

    static float part(float t, float from, float ms) { return clamp((t - from) / ms, 0, 1); }

    /** Up from 0 to 1 once {@code from} has passed, and 1 in the still picture. */
    float pop(float from) { return t < 0 ? 1 : 1 - (float) Math.pow(1 - part(t, from, 450), 3); }

    /** Which picture of a short loop shows: things that keep moving repeat, so a flipbook needs few different pictures and each can be sharper. */
    float beat(int pictures) { return t < 0 ? 0 : t / 100f % pictures; }

    // ---- words ---------------------------------------------------------------------------------------------------

    float tw(String s, float size, int font) { return g.textWidth(s, size, font); }

    float txt(String s, float x, float y, float size, int font, int align, int color) {
        if (s.length() == 0) return 0;
        if (shade && (color & 0xFF) > 0x60) {   // light words get a soft dark halo, so they read on any wallpaper
            float o = 1.1f;
            for (int i = 0; i < 4; i++) g.text(s, x + (i % 2 == 0 ? o : -o), y + (i < 2 ? o : -o), size, font, align, 0x50000000);
            g.text(s, x, y + o * 1.8f, size, font, align, 0x80000000);
        }
        g.text(s, x, y, size, font, align, color);
        return tw(s, size, font);
    }

    float txt(String s, float x, float y, float size) { return txt(s, x, y, size, PLAIN, Gfx.LEFT, WHITE); }

    float bold(String s, float x, float y, float size) { return txt(s, x, y, size, BOLD, Gfx.LEFT, WHITE); }

    float big(String s, float x, float y, float size) { return txt(s, x, y, size, BIG, Gfx.LEFT, WHITE); }

    /** Smaller first (down to {@code min}), and only then cut with dots. Returns the width used. */
    float fit(String s, float x, float y, float size, float min, int font, int align, int color, float room) {
        while (size > min && tw(s, size, font) > room) size -= .5f;
        return txt(cut(s, size, font, room), x, y, size, font, align, color);
    }

    String cut(String s, float size, int font, float room) {
        if (tw(s, size, font) <= room) return s;
        while (s.length() > 1 && tw(s + "\u2026", size, font) > room) s = s.substring(0, s.length() - 1);
        return s.trim() + "\u2026";
    }

    /** The first wording that fits, or the last one cut. */
    String pick(float size, int font, float room, String... words) {
        for (String s : words) if (tw(s, size, font) <= room) return s;
        return cut(words[words.length - 1], size, font, room);
    }

    /** Whole words over at most {@code max} lines; the last line is cut if it must be. */
    List<String> wrap(String s, float size, int font, float room, int max) {
        List<String> out = lines(s, size, font, room, max);
        if (font != BIG || max != 2 || out.size() != 2 || out.get(1).endsWith("\u2026")) return out;
        // a heading in two lines is split evenly, so no single word is left alone
        for (float r = room - 4; r > room * .4f; r -= 4) {
            List<String> l = lines(s, size, font, r, 2);
            if (l.size() != 2 || l.get(1).endsWith("\u2026") || tw(l.get(0), size, font) > r) break;
            out = l;
        }
        return out;
    }

    private List<String> lines(String s, float size, int font, float room, int max) {
        List<String> out = new java.util.ArrayList<String>();
        String line = "";
        for (String word : s.trim().replaceAll("(\\d) (AM|PM)\\b", "$1\u00a0$2").split(" +")) {   // "5 PM" stays on one line
            word = word.replace('\u00a0', ' ');
            String next = line.length() == 0 ? word : line + " " + word;
            if (line.length() > 0 && out.size() < max - 1 && tw(next, size, font) > room) {
                out.add(line);
                line = word;
            } else line = next;
        }
        out.add(cut(line, size, font, room));
        return out;
    }

    /** True when the whole text shows without dots in {@code max} lines. */
    boolean holds(String s, float size, int font, float room, int max) {
        List<String> l = wrap(s, size, font, room, max);
        for (String q : l) if (q.endsWith("\u2026") || tw(q, size, font) > room) return false;
        return true;
    }

    String place() { return d.place == null ? "" : d.place.shortName(); }

    String deg(double c) { return Double.isNaN(c) ? "--" : String.valueOf(un.temp(c)); }

    /** Width of a temperature with its ring. */
    float tempW(String s, float size) { return tw(s, size, BIG) + size * .3f; }

    /** A temperature in the heading font with its own small ring for the degree; it shrinks to {@code room}. Returns the x where it ends (or starts, when right aligned). */
    float temp(String s, float x, float y, float size, int align, float room) {
        while (size > 10 && tempW(s, size) > room) size -= 1;
        float W = tempW(s, size), x0 = align == Gfx.RIGHT ? x - W : align == Gfx.CENTER ? x - W / 2 : x, num = W - size * .3f;
        big(s, x0, y, size);
        ring(x0 + num + size * .165f, y - size * .57f, size * .1f, size * .075f, WHITE);
        return align == Gfx.RIGHT ? x0 : x0 + W;
    }

    float temp(String s, float x, float y, float size) { return temp(s, x, y, size, Gfx.LEFT, 999); }

    void ring(float cx, float cy, float r, float line, int color) { g.strokeRoundRect(cx - r, cy - r, cx + r, cy + r, r, line, color); }

    private String[] hiLo() { return new String[]{deg(wx.todayMax(d.nowSec)) + DEG, deg(wx.todayMin(d.nowSec)) + DEG}; }

    float hiloW(float z) {
        String[] q = hiLo();
        return tw(q[0], z, BOLD) + tw(q[1], z, BOLD) + 2 * (z * .62f + 4) + 9;
    }

    /** Today's high and low, each behind a small triangle. */
    void hilo(float x, float y, float z, int align) {
        String[] q = hiLo();
        float p = align == Gfx.RIGHT ? x - hiloW(z) : x, side = z * .62f, m = y - z * .36f, a = side / 2;
        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? 1 : -1;
            g.fillPolygon(new float[]{p, p + side, p + a}, new float[]{m + s * a * .8f, m + s * a * .8f, m - s * a * .9f}, i == 0 ? SUN : RAIN);
            p += side + 4;
            p += txt(q[i], p, y, z, BOLD, Gfx.LEFT, SOFT) + 9;
        }
    }

    // ---- sky -----------------------------------------------------------------------------------------------------

    /** Three flat bands down to the shelf. */
    void ground(float floor) {
        if (clear) return;
        float[] at = {0, Math.round(floor * .37f), Math.round(floor * .67f), h + 1};
        for (int i = 0; i < 3; i++) g.fillRect(-1, i == 0 ? -1 : at[i], w + 1, at[i + 1], see(bands[i]));
    }

    private boolean calm(float x, float y) {
        for (float[] q : quiet) if (x > q[0] - 4 && x < q[2] && y > q[1] && y < q[3]) return false;
        return true;
    }

    void stars(float width, float height) {
        if (clear) return;
        for (int i = 0; i < Math.round(width * height / 1700); i++) {
            float x = rnd(i, 5) * width, y = rnd(i, 6) * height;
            if (!calm(x, y)) continue;
            // every fourth star blinks, all in two beats
            boolean dim = t >= 0 && i % 4 == 0 && (t / 400 + i / 4) % 2 == 0;
            g.fillCircle(x, y, 1 + (i % 3) * .3f, dim ? 0x66FFFFFF : 0xD9FFFFFF);
        }
    }

    void cloud(float x, float y, float s, int c) {
        g.fillCircle(x, y, 17 * s, c);
        g.fillCircle(x + 24 * s, y - 10 * s, 22 * s, c);
        g.fillCircle(x + 50 * s, y - 2 * s, 18 * s, c);
        g.fillRoundRect(x - 17 * s, y - 2 * s, x + 68 * s, y + 17 * s, 9 * s, c);
    }

    void moon(float x, float y, float r) {
        g.fillCircle(x, y, r, MOON);
        g.fillCircle(x - .33f * r, y - .27f * r, .2f * r, CRATER);
        g.fillCircle(x + .3f * r, y + .17f * r, .27f * r, CRATER);
        g.fillCircle(x - .2f * r, y + .43f * r, .13f * r, CRATER);
    }

    /** A disc with 12 short rays that turns while the widget plays. */
    void rays(float x, float y, float in, float out, int color) {
        float[] xs = new float[24], ys = new float[24];
        for (int i = 0; i < 24; i++) {
            double a = (i + beat(8) / 4f) / 24 * 2 * Math.PI;
            float r = i % 2 == 0 ? out : in;
            xs[i] = x + (float) Math.cos(a) * r;
            ys[i] = y + (float) Math.sin(a) * r;
        }
        g.fillPolygon(xs, ys, color);
    }

    private int grey(int color, int onBlack) { return black ? onBlack : d.youTop != 0 ? mix(bands[0], WHITE, .2f) : color; }

    /** The weather itself around (x, y): sun, moon or cloud of size r, and whatever falls down to the shelf. */
    void weather(float x, float y, float r, float floor) {
        real(x, y, r, floor);
        season(floor);
    }

    private void real(float x, float y, float r, float floor) {
        if (clear) return;
        switch (sky) {
            case NIGHT:
                stars(w, floor - 4);
                moon(x, y, r);
                return;
            case NIGHT_CLOUDY:
                cloud(x - r * 1.9f, y + r * .1f, r / 21, grey(0xFF2C3870, 0xFF2C2C32));
                cloud(x - r * 4, y + r * .8f, r / 27, grey(0xFF283468, 0xFF26262B));
                return;
            case HOT:
                rays(x, y, r * 1.25f, r * 1.55f, black ? 0xFF4A2206 : 0xFFA8480A);
                g.fillCircle(x, y, r, SUN);
                return;
            case CLEAR: case SUNRISE: case SUNSET:
                g.fillCircle(x, y, r, sky == SkyScene.Kind.CLEAR ? SUN : LOW_SUN);
                cloud(x - r * 2.4f, y + r * .75f, r / 38, grey(sky == SkyScene.Kind.CLEAR ? 0xFF2E66B4 : sky == SkyScene.Kind.SUNSET ? 0xFF8E3A66 : 0xFF8E4676, 0xFF26262B));
                return;
            case HAZE: case FOG:
                boolean fog = sky == SkyScene.Kind.FOG;
                int bar = grey(fog ? 0xFF5C7189 : 0xFF7A6745, 0xFF33333A);
                if (!fog) g.fillCircle(x, y, r, 0xFFC98A3C);
                g.fillRoundRect(x - r * 3.4f, y + r * .15f, x + r * .7f, y + r * .5f, r * .18f, bar);
                g.fillRoundRect(x - r * 2.2f, y + r * .85f, x + r * 1.7f, y + r * 1.2f, r * .18f, bar);
                if (fog) g.fillRoundRect(x - r * 2.6f, y - r * .55f, x + r * 1.2f, y - r * .2f, r * .18f, bar);
                return;
            default:
        }
        boolean rain = sky == SkyScene.Kind.RAIN, storm = sky == SkyScene.Kind.STORM, snow = sky == SkyScene.Kind.SNOW;
        cloud(x - r * 1.9f, y + r * .1f, r / 21, grey(rain ? 0xFF48688A : snow ? 0xFF5E7C9E : storm ? 0xFF4B4878 : 0xFF5C7189, 0xFF2C2C32));
        if (sky == SkyScene.Kind.OVERCAST) cloud(x - r * 4, y + r * .8f, r / 27, grey(0xFF6B8099, 0xFF3A3A41));
        if (storm) {
            float[] bx = {8, -6, 3, -4, 18, 8, 18}, by = {10, 34, 33, 58, 26, 27, 10};
            for (int i = 0; i < 7; i++) { bx[i] = x - 6 + bx[i] * r / 20; by[i] = y + by[i] * r / 20; }
            g.fillPolygon(bx, by, 0xFFFFD34D);
        }
        float drop = floor - 50;
        if ((rain || storm) && drop > 4) {
            for (int i = 0; i < w / 9; i++) {
                float px = (i + rnd(i, 1)) * 9, py = 46 + (rnd(i, 2) * 400 + beat(4) * .5f * drop) % drop;
                if (calm(px, py) && calm(px, py - 8)) g.line(px, py, px + 1.8f, py - 8, 1.6f, rain ? RAIN : 0xFFA9B4F0);
            }
        }
        if (snow) {
            int many = (int) (w / 20);   // columns of flakes 48 apart, so the fall repeats every 16 pictures
            for (int i = 0; i < many; i++) {
                float px = (i + rnd(i, 3)) * w / many;
                for (float py = rnd(i, 4) * 48 + beat(16) * 3 - 48; py < floor - 4; py += 48) if (py > 0 && calm(px, py)) g.fillCircle(px, py, 1.3f + (i % 3) * .5f, 0xE6FFFFFF);
            }
        }
    }

    // ---- shelf ---------------------------------------------------------------------------------------------------

    void wall(float x0, float y0, float x1, float y1) { if (!clear) g.fillRect(x0, y0, x1, y1, see(WALL)); }

    /** The white board, with the dark wall below it when {@code wall} is set. */
    void plank(float x0, float x1, float y, boolean wall) {
        if (wall) wall(x0, y + 5, x1, h + 1);
        g.fillRect(x0, y, x1, y + 5, SOFT);
    }

    /** A shelf across the whole widget, then the paws of whoever sits on it. */
    void shelf(float y) {
        plank(-1, w + 1, y, true);
        trim(0, w, y + 5);
        paws();
    }

    void lights(float x0, float x1, float y) {
        int many = Math.max(1, (int) ((x1 - x0) / 40));
        float s = (x1 - x0) / many;
        for (int i = 0; i < many; i++) {
            g.push(x0 + i * s, y, s / 40, 1, 0);
            g.strokePath("M0 0Q20 9 40 0", 1.2f, 0xFF5B6472);
            g.pop();
            g.fillCircle(x0 + (i + .5f) * s, y + 6, 3, i % 2 == 1 ? WHITE : 0xFFFF6B6B);
        }
    }

    // ---- the cat -------------------------------------------------------------------------------------------------

    /** Extras a cat can wear or do. */
    static final class Pose {
        int face = OPEN;
        boolean pant, lick, muffs, brolly, mask;
        float gx, gy;
        /** What his paws are doing, what he has on, and a second thing he has on. */
        String act = "", wear = "", wear2 = "";
        /** Already dressed: {@link #sit} leaves him as he is. */
        boolean ready;

        Pose(int face) { this.face = face; }
    }

    /** How he feels about the sky right now. */
    Pose mood() {
        Pose p = new Pose(OPEN);
        switch (sky) {
            case HOT: p.face = SHUT; p.pant = true; break;
            case OVERCAST: case FOG: p.face = BORED; break;
            case HAZE: p.face = BORED; p.mask = true; break;
            case STORM: p.face = WIDE; break;
            case NIGHT: case NIGHT_CLOUDY: p.face = SHUT; break;
            case SNOW: p.muffs = true; break;
            case RAIN: p.brolly = true; break;
            default:
        }
        return p;
    }

    /** The Noto cat head on its own 128 grid, at (x, y) and s times that size. */
    void cat(float x, float y, float s, Pose o) {
        if (!cats) return;
        g.push(x, y, s, s, 0);
        g.fillPath("M53.72 42.6C46.3 23.4 30.1 10.34 23.87 8.39c-2.35-.74-5.3-.81-6.63 1.35-3.36 5.45-7.66 22.95 1.85 47.78zM79.9 29.22c8.08-12.41 19.38-20.75 24.07-22.24 2.32-.74 5.02-.62 6.34 1.55 3.32 5.45 6.13 22.24-.42 45.75L85.96 42.74z", FUR);
        g.fillPath("M114.67 70.19C112.71 44.22 94.44 26.3 64 26.3S15.25 45.33 13.45 71.31c-1.05 15.14 4.58 28.63 15.91 36.32 7.46 5.07 17.88 7.88 34.77 7.88 17.18 0 27.03-3.71 34.49-8.73 12.43-8.35 17.18-21.67 16.05-36.59z", FUR);
        g.fillPath("M36.12 34.21c1.54-1.29 2.29-2.55.6-5.16-2.62-4.05-7.33-8.78-9.16-10.23-3-2.38-5.32-3.18-6.21.65-1.65 7.08-1.52 16.69.25 21.99.62 1.87 2.54 2.86 4.02 1.57zM97.55 38.23c2.43 2.43 4.41 4.06 5.84 5.61.95 1.03 2.69.56 2.97-.82 2.45-11.8 1.67-21.86 0-24.5-.8-1.26-2.29-1.59-3.65-1.13-2.44.81-8.66 5.45-13.05 12.22-.51.79-.32 1.85.46 2.38 1.58 1.07 4.34 3.14 7.43 6.24z", 0xFFFFD1D1);
        g.fillPath("M54.12 45.02c1.13.96 3.42.82 4.75-.72 1.61-1.87 3.29-8.17 2.24-17.91-4.67.17-9.09.84-13.21 1.97 3.33 5.46 4.13 14.88 6.22 16.66zm19.76 0c-1.13.96-3.42.82-4.75-.72-1.61-1.87-3.29-8.17-2.24-17.91 4.67.17 9.09.84 13.21 1.97-3.33 5.46-4.13 14.88-6.22 16.66z", STRIPE);
        g.strokePath("M6.7 71.03c.34.41 4.41.35 14.36 5.07M2.9 82.86s6.42-2.24 17.46-.28M8.81 92.29s2.74-1.38 12.67-2.25m99.39-22.53s-3.41.33-13.94 6.34m15.49 4.64s-5.09-.36-16.05 1.97m14.08 8.59s-4.83-1.71-14.78-2.25", 3, 0xFF9E9E9E);
        switch (o.face) {
            case WIDE:
                for (int i = 0; i < 2; i++) { g.fillCircle(41 + 47.5f * i, 65, 13, WHITE); g.fillCircle(41 + 47.5f * i, 65, 4, INK); }
                break;
            case SHUT: g.strokePath("M31 65Q41 74 51 65M78.5 65Q88.5 74 98.5 65", 4.5f, INK); break;
            case GLAD: g.strokePath("M31 70Q41 58 51 70M78.5 70Q88.5 58 98.5 70", 4.5f, INK); break;
            case BORED:
                g.fillPath("M33 64A8.5 8.5 0 0 0 49.5 64ZM80.5 64A8.5 8.5 0 0 0 97 64Z", INK);
                g.strokePath("M30 63.5H52M77.5 63.5H99.5", 4, INK);
                break;
            case COOL:
                g.fillPath("M22 55H107V60Q107 80 90 80Q75 80 70 64H59Q54 80 39 80Q22 80 22 60Z", INK);
                g.strokePath("M31 62L38 71M80 62L87 71", 3, WHITE);
                break;
            default:
                for (int i = 0; i < 2; i++) {
                    float e = 41 + 47.5f * i + o.gx;
                    g.push(e, 66 + o.gy, 7.4f, 9, 0);
                    g.fillCircle(0, 0, 1, INK);
                    g.pop();
                    g.fillCircle(e - 2.5f, 62.5f + o.gy, 2.3f, WHITE);
                }
        }
        if (o.wear2.length() > 0) wear(o.wear2);
        g.fillPath("M55.67 77.75c-.05-3.08 4.37-4.55 8.54-4.62 4.18-.07 8.68 1.29 8.73 4.37.05 3.08-5.22 7.13-8.54 7.13-3.31 0-8.67-3.81-8.73-6.88z", INK);
        if (o.mask) {
            g.strokePath("M16 78L38 82M112 78L90 82", 3, 0xFFE8ECF2);
            g.fillPath("M36 78Q64 68 92 78L88 104Q64 116 40 104Z", 0xFFE8ECF2);
            g.strokePath("M42 87H86M43 95H85", 2.5f, 0xFFAEB6C4);
        } else if (o.lick) {
            g.strokePath("M45 87Q55 97 64.2 88Q73 97 83 87", 4.4f, INK);
            g.fillPath("M66 92Q75 94 81 89Q86 101 77 104Q68 104 66 92Z", 0xFFEF7F9D);
        } else if (o.pant) {
            g.fillPath("M45 86Q64 94 83 86Q82 101 64 101Q46 101 45 86Z", 0xFF5A2222);
            g.fillPath("M55 95Q64 90 73 95V105Q64 113 55 105Z", 0xFFEF7F9D);
        } else g.strokePath("M45 87Q55 98 64.2 88Q73 98 83 87", 4.4f, INK);
        if (o.muffs) {
            g.strokePath("M15 66Q18 6 64 8Q110 6 113 66", 7, TEAL_DIM);
            g.fillCircle(14, 70, 13, TEAL);
            g.fillCircle(114, 70, 13, TEAL);
        }
        if (o.wear.length() > 0) wear(o.wear);
        g.pop();
    }

    void paws(float x, float y, float s) { paws(x, y, s, 0); }

    void paws(float x, float y, float s, int busy) {
        if (!cats) return;
        for (int i = 0; i < 2; i++) {
            if ((busy >> i & 1) == 1) continue;
            float a = x + (i == 0 ? 27 : 78) * s;
            g.fillRoundRect(a, y - 8 * s, a + 25 * s, y + 13 * s, 10 * s, FUR);
            g.line(a + 8.5f * s, y + 3 * s, a + 8.5f * s, y + 10 * s, 3 * s, 0xFFF0962A);
            g.line(a + 16.5f * s, y + 3 * s, a + 16.5f * s, y + 10 * s, 3 * s, 0xFFF0962A);
        }
    }

    private void paws() {
        if (pawsDue) front(pawX, pawY, pawS, pawO);
        pawsDue = false;
    }

    /** What he does with his paws, over the shelf at {@code y}: the busy ones do the act, the others rest. */
    void front(float x, float y, float s, Pose o) {
        if (!cats) return;
        paws(x, y, s, busy(o.act));
        g.push(x, y - 111 * s, s, s, 0);
        actFront(o.act);
        g.pop();
    }

    /** What is behind him: a tail, a box. */
    void back(float x, float floor, float s, Pose o) {
        if (!cats) return;
        g.push(x, floor - 111 * s, s, s, 0);
        actBack(o.act);
        g.pop();
    }

    /** For a cat who lies on something other than the shelf. */
    void noPaws() { pawsDue = false; }

    /** The umbrella above a cat whose middle is at {@code cx}. */
    void brolly(float cx, float y, float s) {
        if (!cats) return;
        g.push(cx - 54 * s, y - 216 * s, s, s, 0);
        g.line(54, 188, 54, 236, 3, 0xFFB7BDC8);
        g.fillPath("M6 216C10 178 98 178 102 216Q94 209 86 216Q78 209 70 216Q62 209 54 216Q46 209 38 216Q30 209 22 216Q14 209 6 216Z", TEAL);
        g.fillPath("M38 216Q42 194 54 187.5Q66 194 70 216Q62 209 54 216Q46 209 38 216Z", TEAL_DIM);
        g.pop();
    }

    /** A cat behind the shelf at {@code floor}, who climbs up when the phone is unlocked. His paws come with {@link #shelf}. */
    void sit(float x, float floor, float s, Pose o, float from) {
        if (!cats) return;
        job(o);
        pawO = o;
        float e = pop(from), y = floor - 111 * s;
        g.push(0, 0, 1, 1, 0);
        g.clipRect(-20, -200, w + 20, floor);
        if (o.brolly && e >= 1) brolly(x + 64 * s, y + 24 * s, s * 1.3f);
        if (e >= 1) back(x, floor, s, o);
        cat(x, y + (1 - e) * 116 * s + (o.act.equals("box") ? 6 * s : 0), s, o);
        g.pop();
        pawsDue = e >= 1;
        pawX = x;
        pawY = floor;
        pawS = s;
    }

    /** A number of the clock standing at (x, y), with snow on top on snowy days and in the festive weeks. */
    void digit(String c, float x, float y, float z, float turn, float squash) {
        if (c.length() == 0) return;
        g.push(x, y, 1, squash, turn);
        txt(c, 0, 0, z, BIG, Gfx.CENTER, WHITE);
        if ((frost || sky == SkyScene.Kind.SNOW) && !c.equals(":")) {
            float s = z / 50 * .66f;
            g.push(0, -z * .675f - 214 * s, s, s, 0);
            g.fillPath("M-18 217Q-20 208-11 208Q-7 201 1 204Q9 200 12 207Q21 207 18 217Q13 221 8 217Q3 223-3 217Q-9 221-18 217Z", WHITE);
            g.strokePath("M-18 217Q-9 221-3 217Q3 223 8 217Q13 221 18 217", 2.5f, 0xFF9DB4E8);
            g.pop();
        }
        g.pop();
    }

    // ---- the small cats ------------------------------------------------------------------------------------------

    /** Where the feet are in a small cat picture, as a part of its height. Measured from the pictures (cat_rx_<state>_<look>.png). */
    static float feet(String art, String look) {
        if (art.equals("cozy") || art.equals("night") || art.equals("perfect")) return .918f;
        if (art.equals("sunpatch")) return .969f;
        if (look.equals("s") || look.equals("d")) return 1;
        if (look.equals("x")) return .91f;
        if (art.equals("snowy")) return .926f;
        if (art.equals("chilly")) return .902f;
        if (art.equals("rainy") || art.equals("foggy") || art.equals("storm") || art.equals("windy") || art.equals("disaster")) return .87f;
        return art.equals("haze") ? .828f : .816f;
    }

    /** One of the small weather cats, s wide, standing at (cx, base); with cats off, the plain weather drawing. */
    void icon(Icon ic, float cx, float base, float s) {
        String art = Reaction.art(ic), name = Reaction.name(ic, Glyphs.festiveLook);
        if (cats && art != null && g.hasEmoji(name)) {
            float f = feet(art, Reaction.look(Glyphs.festiveLook)), z = f == 1 ? s * .9f : s;   // the dressed cats fill their picture
            g.emoji(name, cx - z / 2, base - z * f, z);
        } else Glyphs.draw(g, ic, cx - s * .36f, base - s * .76f, s * .72f, -1);
    }

    // ---- paws ----------------------------------------------------------------------------------------------------
    // The beans show only when the open palm faces you. Holding something shows the back of the paw, wrapped around it: arm, thing, fist.

    static final int RED = 0xFFE5484D, CORAL = 0xFFFF6B6B, GOLD = 0xFFFFD34D, GREEN = 0xFF4CC38A, PURPLE = 0xFF8E6BE8, ORANGE = 0xFFFF8A3D, PINK = 0xFFFFA9C6, DARK = 0xFF2C2C33, STEEL = 0xFFB7BDC8, BROWN = 0xFF9A5B2E, SKYB = 0xFF9FD0FF;

    boolean ev(String s) { return event.equals(s); }

    /** A whole season rather than a few days: it decorates, and the weather still decides what he does. */
    private boolean longSeason() { return ev("spring") || ev("summer") || ev("autumn") || ev("winter"); }

    float swing(float ms) { return t < 0 ? 0 : (float) Math.sin(2 * Math.PI * t / ms); }

    /** An arm on its own: what he holds goes over it, and his paw over that. */
    void arm(float x0, float y0, float x1, float y1) { g.line(x0, Math.min(y0, 101), x1, y1, 21, FUR); }

    /** An arm with an open palm towards you: the only time the beans show. */
    void palm(float x0, float y0, float x1, float y1) {
        arm(x0, y0, x1, y1);
        beans(x1, y1, 1.06f, (float) Math.toDegrees(Math.atan2(y1 - Math.min(y0, 101), x1 - x0)) + 90);
    }

    /** The back of a paw: his palm is against something. The toes point to {@code turn}, 0 is up. */
    void fist(float x, float y, float k, float turn) {
        g.push(x, y, k, k, turn);
        g.push(0, 2, 13, 12, 0); g.fillCircle(0, 0, 1, FUR); g.pop();
        for (int i = -1; i <= 1; i++) g.fillRoundRect(i * 7.6f - 5, i == 0 ? -13.5f : -11.5f, i * 7.6f + 5, 4, 5, FUR);
        for (int i = -1; i <= 1; i += 2) g.line(i * 4, -9.5f, i * 4, -2.5f, 2.6f, 0xFFE58A1C);
        g.pop();
    }

    static final int BEAN = 0xFFFF7FA8;

    /** One paw, palm towards you: four toes, four toe beans and the big heart-shaped one. */
    void beans(float x, float y, float k, float turn) {
        g.push(x, y, k, k, turn);
        g.push(0, 1.5f, 14, 12.6f, 0); g.fillCircle(0, 0, 1, FUR); g.pop();
        float[] tx = {-10.4f, -3.9f, 3.9f, 10.4f}, ty = {-4.6f, -10, -10, -4.6f};
        for (int i = 0; i < 4; i++) g.fillCircle(tx[i], ty[i], 5.4f, FUR);
        for (int i = 0; i < 4; i++) { g.push(tx[i] * .97f, ty[i] + .2f, 2.7f, 3.5f, tx[i] * 1.8f); g.fillCircle(0, 0, 1, BEAN); g.pop(); }
        g.fillPath("M0 -3.4C3.4 -3.4 8 1.6 8 5C8 8.6 4.4 9.4 0 7.8C-4.4 9.4 -8 8.6 -8 5C-8 1.6 -3.4 -3.4 0 -3.4Z", BEAN);
        g.pop();
    }

    void tail(int side) {
        float k = swing(1600) * 5;
        String a = side > 0 ? "M100 108C134 116 138 96 " + (131 + k) + " 80S" + (128 + k) + " 56 " + (139 + k) + " 52" : "M28 108C-10 116 -14 92 " + (-8 + k) + " 76S" + (-10 + k) + " 52 " + (-21 + k) + " 48";
        g.strokePath(a, 12, FUR);
        g.fillCircle(side > 0 ? 139 + k : -21 + k, side > 0 ? 52 : 48, 6.1f, STRIPE);
    }

    void heart(float x, float y, float s, int c) {
        g.push(x, y, s, s, 0);
        g.fillPath("M0 9C-14 -1 -8 -11 0 -5C8 -11 14 -1 0 9Z", c);
        g.pop();
    }

    void star(float x, float y, float r, int c) {
        float[] a = new float[10], b = new float[10];
        for (int i = 0; i < 10; i++) { double q = -Math.PI / 2 + i * Math.PI / 5; float z = i % 2 == 0 ? r : r * .45f; a[i] = x + (float) Math.cos(q) * z; b[i] = y + (float) Math.sin(q) * z; }
        g.fillPolygon(a, b, c);
    }

    void leaf(float x, float y, float s, float turn, int c) {
        g.push(x, y, s, s, turn);
        g.fillPath("M0 -9C8 -6 8 4 0 9C-8 4 -8 -6 0 -9Z", c);
        g.line(0, -5, 0, 12, 1.3f, 0x66000000);
        g.pop();
    }

    void lantern(float x, float y, float s, int c) {
        g.line(x, y - 26 * s, x, y - 11 * s, 1.4f, STEEL);
        g.fillRoundRect(x - 6 * s, y - 13 * s, x + 6 * s, y - 9 * s, 1.5f * s, GOLD);
        g.push(x, y, 13 * s, 10.5f * s, 0); g.fillCircle(0, 0, 1, c); g.pop();
        g.push(x, y, 5.5f * s, 10.5f * s, 0); g.fillCircle(0, 0, 1, mix(c, WHITE, .22f)); g.pop();
        g.fillRoundRect(x - 6 * s, y + 8.5f * s, x + 6 * s, y + 12.5f * s, 1.5f * s, GOLD);
        g.line(x, y + 12 * s, x + swing(1600) * 2 * s, y + 21 * s, 2 * s, GOLD);
    }

    void lamp(float x, float y, float s) {   // a pierced metal lamp
        g.line(x, y - 30 * s, x, y - 15 * s, 1.4f, STEEL);
        g.fillPolygon(new float[]{x - 9 * s, x, x + 9 * s}, new float[]{y - 7 * s, y - 17 * s, y - 7 * s}, TEAL_DIM);
        g.fillRoundRect(x - 10 * s, y - 8 * s, x + 10 * s, y + 10 * s, 3 * s, TEAL_DIM);
        g.fillRoundRect(x - 6 * s, y - 5 * s, x + 6 * s, y + 7 * s, 5 * s, GOLD);
        g.line(x, y - 5 * s, x, y + 7 * s, 1.6f * s, TEAL_DIM);
        g.fillPolygon(new float[]{x - 7 * s, x, x + 7 * s}, new float[]{y + 9 * s, y + 16 * s, y + 9 * s}, TEAL_DIM);
    }

    void crescent(float x, float y, float r) {
        g.push(x, y, r / 10, r / 10, -20);
        g.fillPath("M3 -10A10 10 0 1 0 3 10A8 8 0 1 1 3 -10Z", MOON);
        g.pop();
        star(x + r * .72f, y - r * .1f, r * .42f, GOLD);
    }

    void pumpkin(float x, float base, float s) {
        g.push(x, base, s, s, 0);
        for (int i = -1; i <= 1; i++) { g.push(i * 10, -14, 11, 14, 0); g.fillCircle(0, 0, 1, i == 0 ? 0xFFFFA25C : ORANGE); g.pop(); }
        g.fillRoundRect(-2.5f, -34, 3.5f, -26, 2, GREEN);
        g.fillPolygon(new float[]{-11, -7, -3}, new float[]{-14, -21, -14}, INK);
        g.fillPolygon(new float[]{3, 7, 11}, new float[]{-14, -21, -14}, INK);
        g.fillPath("M-12 -10Q0 -4 12 -10Q9 -1 0 -1Q-9 -1 -12 -10Z", INK);
        g.pop();
    }

    void bat(float x, float y, float s) {
        float f = 1 - .25f * Math.abs(swing(400));
        g.push(x, y, s, s * f, 0);
        g.fillPath("M0 -2L-3 -7L-4 -2C-10 -9 -18 -8 -22 -3C-17 -3 -15 0 -14 4C-10 1 -6 2 0 8C6 2 10 1 14 4C15 0 17 -3 22 -3C18 -8 10 -9 4 -2L3 -7Z", 0xFF9A86E0);
        g.pop();
    }

    void firework(float x, float y, float r, int c, float from) {
        float k = t < 0 ? 1 : ((t + from) % 1600) / 1600f, q = (float) Math.sqrt(k), in = Math.max(0, k * 1.5f - .7f);
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            float ca = (float) Math.cos(a), sa = (float) Math.sin(a), z = i % 2 == 0 ? r : r * .7f;
            g.line(x + ca * z * Math.max(.38f, in) * q, y + sa * z * Math.max(.38f, in) * q, x + ca * z * q, y + sa * z * q, 2.4f, i % 2 == 0 ? c : GOLD);
        }
    }

    void egg(float x, float base, float s, int c, int band) {
        g.push(x, base, s, s, 0);
        g.fillPath("M0 -26C9 -26 13 -14 13 -9C13 -2 7 0 0 0C-7 0 -13 -2 -13 -9C-13 -14 -9 -26 0 -26Z", c);
        g.strokePath("M-11 -12L-6 -8L0 -12L6 -8L11 -12", 3, band);
        g.pop();
    }

    void gift(float x, float base, float s, int c, int ribbon) {
        g.push(x, base, s, s, 0);
        g.fillRoundRect(-15, -24, 15, 0, 3, c);
        g.fillRect(-3, -24, 3, 0, ribbon);
        g.strokePath("M0 -25C-14 -40 -16 -24 0 -25C16 -24 14 -40 0 -25", 3.4f, ribbon);
        g.pop();
    }

    void diya(float x, float base, float s) {
        g.push(x, base, s, s, 0);
        g.fillPath("M-16 -11H16Q13 0 0 0Q-13 0 -16 -11Z", BROWN);
        g.fillRect(-16, -13, 16, -10, GOLD);
        float f = 1 + .12f * swing(400);
        g.push(0, -13, 1, f, 0);
        g.fillPath("M0 -20C7 -11 6 0 0 0C-6 0 -7 -11 0 -20Z", ORANGE);
        g.fillPath("M0 -12C3.6 -7 3 0 0 0C-3 0 -3.6 -7 0 -12Z", GOLD);
        g.pop();
        g.pop();
    }

    private int[] confetti() {
        return ev("newyear") ? new int[]{GOLD, TEAL, CORAL, WHITE} : ev("autumn") || ev("thanks") ? new int[]{ORANGE, RED, 0xFFE0A93A} : new int[]{PINK, 0xFFFFD3E2};
    }

    /** What drifts through the sky, and what hangs in it. Never on words, and never pretending to be weather: no snow where it is warm. */
    void season(float floor) {
        if (event.length() == 0) return;
        boolean falls = ev("newyear") || ev("autumn") || ev("thanks") || ev("spring") || ev("valentine");
        if (falls) {
            int[] c = confetti();
            int many = (int) (w / 26);
            for (int i = 0; i < many; i++) {
                float px = (i + rnd(i, 13)) * w / many;
                for (float py = rnd(i, 14) * 64 + beat(16) * 4 - 64; py < floor - 8; py += 64) {
                    float x = px + 5 * (float) Math.sin(py / 13 + i);
                    if (py < 6 || !calm(x, py) || !calm(x + 8, py + 8)) continue;
                    int k = c[(i + Math.round((py + 640) / 64)) % c.length];
                    if (ev("newyear")) { g.push(x, py, 1, 1, i * 50 + py * 3); g.fillRect(-2.4f, -1.3f, 2.4f, 1.3f, k); g.pop(); }
                    else if (ev("valentine")) heart(x, py, .45f, k);
                    else leaf(x, py, ev("spring") ? .42f : .62f, i * 60 + py * 2, k);
                }
            }
        }
        if (!wide && kind != Cards.CLOCK_SKY) return;   // the small ones have words where things would hang
        float a = wide ? w * .47f : w * .5f, b = wide ? w * .62f : w * .8f, m = h > 200 ? 1.15f : .85f;
        if (h < 200 && wide) { a = w * .40f; b = w * .66f; }
        if (kind == Cards.CLOCK_BIG) { a = w * (wide ? .62f : .5f); b = w * (wide ? .73f : .72f); }
        if (kind == Cards.CLOCK_SKY) { a = w * .72f; b = w * .88f; }
        if (kind == Cards.CLOCK_DAY) { a = w * .535f; b = -60; }
        if (kind == Cards.LOCATION) { a = w * .455f; b = w * .655f; }
        if (kind == Cards.HEADSUP) { a = w * .43f; b = w * .55f; }
        if (ev("lunar") || ev("moonfest")) { lantern(a, 24 * m + 6, m, RED); lantern(b, 38 * m + 6, m * .85f, ev("lunar") ? RED : ORANGE); }
        if (ev("eid")) { lamp(a, 28 * m, m * .95f); lamp(b, 40 * m, m * .8f); }
        if (ev("newyear")) { firework(a, 34 * m, 22 * m, CORAL, 0); firework(b, 56 * m, 17 * m, TEAL, 700); }
        if (ev("halloween")) { bat(a, 26 * m + 3 * swing(800), .9f * m); bat(b, 48 * m - 3 * swing(800), .65f * m); }
        if (ev("diwali")) { firework(b, 34 * m, 15 * m, PINK, 300); }
    }

    /** The string under the shelf. */
    void trim(float x0, float x1, float y) {
        if (event.length() == 0) return;
        int many = Math.max(1, (int) ((x1 - x0) / 34));
        float s = (x1 - x0) / many;
        boolean bunting = ev("national") || ev("catday");
        for (int i = 0; i < many; i++) {
            g.push(x0 + i * s, y, s / 40, 1, 0);
            g.strokePath("M0 0Q20 4 40 0", 1.1f, 0xFF5B6472);
            g.pop();
            float x = x0 + (i + .5f) * s, q = y + 3.4f;
            int c = i % 2 == 0 ? CORAL : WHITE;
            if (ev("lunar")) { g.fillRoundRect(x - 4, q - 2.5f, x + 4, q + 2.5f, 2.5f, RED); g.fillRect(x - 2, q + 2.5f, x + 2, q + 4, GOLD); }
            else if (ev("moonfest")) { g.fillRoundRect(x - 4, q - 2.5f, x + 4, q + 3.5f, 3, i % 2 == 0 ? RED : ORANGE); }
            else if (ev("eid")) star(x, q, 4.2f, i % 2 == 0 ? GOLD : TEAL);
            else if (ev("valentine")) heart(x, q, .42f, i % 2 == 0 ? CORAL : PINK);
            else if (ev("halloween")) g.fillCircle(x, q, 3.2f, i % 2 == 0 ? ORANGE : PURPLE);
            else if (ev("autumn") || ev("thanks")) leaf(x, q + .5f, .46f, 20, i % 3 == 0 ? RED : i % 3 == 1 ? ORANGE : 0xFFE0A93A);
            else if (ev("spring") || ev("easter")) { for (int k = 0; k < 5; k++) g.fillCircle(x + 2.6f * (float) Math.cos(k * 1.257), q + 2.6f * (float) Math.sin(k * 1.257), 2, i % 2 == 0 ? PINK : WHITE); g.fillCircle(x, q, 1.6f, GOLD); }
            else if (bunting) g.fillPolygon(new float[]{x - 5, x + 5, x}, new float[]{y + .5f, y + .5f, y + 8}, new int[]{0xFF4C7DF0, GOLD, RED}[i % 3]);
            else if (ev("summer")) g.fillCircle(x, q, 3, i % 2 == 0 ? GOLD : SKYB);
            else if (ev("diwali")) g.fillCircle(x, q, 3, i % 2 == 0 ? GOLD : PINK);
            else g.fillCircle(x, q, 3, ev("winter") ? i % 2 == 0 ? SKYB : WHITE : c);
        }
    }

    /** Room for a tall hat. */
    float hatRoom() {
        if (!cats) return 1;
        String c = costume(); return c.equals("witch") || c.equals("party") || c.equals("bunny") ? .8f : 1;
    }

    /** How far his hat rises above his ears, on his own grid. */
    static float hatTop(Pose p) { return p.wear.equals("witch") ? 42 : p.wear.equals("bunny") ? 36 : p.wear.equals("party") ? 34 : p.wear.equals("beanie") || p.wear.equals("nightcap") ? 12 : p.wear.length() > 0 ? 8 : 0; }

    /** Clothes for the event. Lunar New Year, Eid, Diwali and Mid-Autumn dress the shelf and the sky, never the cat. */
    private String costume() {
        return ev("newyear") ? "party" : ev("easter") ? "bunny" : ev("halloween") ? "witch" : ev("xmas") || ev("xmaswarm") ? "santa" : ev("catday") ? "crown" : ev("spring") ? "flower"
                : ev("autumn") || ev("thanks") ? "leafy" : ev("summer") && n != null && n.isDay ? "sunhat" : ev("winter") ? "beanie" : "";
    }

    /** One piece of clothing, on the cat's own grid. */
    private void wear(String s) {
        switch (s) {
            case "party":
                g.push(64, 30, 1, 1, -8);
                g.fillPolygon(new float[]{-22, 0, 22}, new float[]{2, -46, 2}, PURPLE);
                g.strokePath("M-15 -12L10 -22M-19 -2L16 -10", 5, GOLD);
                g.fillCircle(0, -47, 8, TEAL);
                g.pop();
                break;
            case "bunny":
                for (int i = 0; i < 2; i++) {
                    g.push(46 + 36 * i, 28, 1, 1, i == 0 ? -10 : 14 + swing(800) * 4);
                    g.push(0, -24, 11, 32, 0); g.fillCircle(0, 0, 1, WHITE); g.pop();
                    g.push(0, -22, 5, 23, 0); g.fillCircle(0, 0, 1, PINK); g.pop();
                    g.pop();
                }
                g.strokePath("M18 44Q64 10 110 44", 6, WHITE);
                break;
            case "witch":
                g.fillPath("M30 26L70 -34L78 -22L98 26Z", 0xFF5B3FA8);
                g.fillPath("M32 16Q64 26 95 14L98 26Q64 38 28 27Z", ORANGE);
                g.push(64, 28, 56, 9, 0); g.fillCircle(0, 0, 1, 0xFF5B3FA8); g.pop();
                g.fillPath("M32 14Q64 24 94 13L97 23Q64 34 29 24Z", ORANGE);
                break;
            case "santa":
                g.fillPath("M26 38C28 6 76-14 108 14C120 26 124 40 122 52L108 50C106 40 102 34 98 32L102 40Z", RED);
                g.fillPath("M24 34Q64 14 104 32Q112 38 106 46Q64 28 26 48Q16 42 24 34Z", WHITE);
                g.fillCircle(117, 55, 10, WHITE);
                break;
            case "crown":
                g.fillPath("M36 32L32 2L49 16L64 -6L79 16L96 2L92 32Q64 22 36 32Z", GOLD);
                g.fillCircle(64, 18, 4.5f, RED); g.fillCircle(47, 22, 3.2f, TEAL); g.fillCircle(81, 22, 3.2f, TEAL);
                break;
            case "flower":
                for (int i = 0; i < 5; i++) {
                    float fx = 28 + 18 * i, fy = 33 - (i == 2 ? 11 : i % 4 == 0 ? 0 : 8);
                    for (int k = 0; k < 5; k++) g.fillCircle(fx + 6 * (float) Math.cos(k * 1.257), fy + 6 * (float) Math.sin(k * 1.257), 5, i % 2 == 0 ? PINK : WHITE);
                    g.fillCircle(fx, fy, 3.8f, GOLD);
                }
                break;
            case "leafy":
                leaf(76, 20, 2.1f, 38, ORANGE);
                leaf(58, 22, 1.5f, -30, RED);
                break;
            case "sunhat":
                g.push(64, 32, 66, 13, 0); g.fillCircle(0, 0, 1, 0xFFEBCB8B); g.pop();
                g.fillPath("M34 30C34 -8 94 -8 94 30Q64 40 34 30Z", 0xFFF3DBA6);
                g.fillPath("M34 22Q64 33 94 22V31Q64 41 34 31Z", CORAL);
                break;
            case "beanie":
                g.fillPath("M26 38C26 -2 102 -2 102 38Z", TEAL_DIM);
                g.fillRoundRect(21, 28, 107, 44, 8, TEAL);
                for (int i = 0; i < 6; i++) g.line(32 + 13 * i, 31, 32 + 13 * i, 41, 2.4f, TEAL_DIM);
                g.fillCircle(64, 3, 10, WHITE);
                break;
            case "nightcap":
                g.fillPath("M24 40C26 8 74 -16 112 10Q134 28 " + (134 + 3 * swing(1600)) + " 60Q118 42 100 40Z", 0xFF5B6BD6);
                star(62, 17, 7, GOLD); star(90, 21, 5, GOLD);
                g.fillPath("M22 36Q64 16 104 34Q110 41 104 47Q64 30 25 49Q15 43 22 36Z", WHITE);
                g.fillCircle(133 + 3 * swing(1600), 62, 9, WHITE);
                break;
            case "explorer":
                g.push(64, 33, 58, 10, 0); g.fillCircle(0, 0, 1, 0xFFC39A5B); g.pop();
                g.fillPath("M36 31C34 -4 60 2 64 6C68 2 94 -4 92 31Q64 40 36 31Z", 0xFFD9B377);
                g.fillPath("M35 22Q64 32 93 22V31Q64 41 35 31Z", BROWN);
                break;
            case "hood":
                g.strokePath("M14 98C-2 40 26 10 64 10S130 40 114 98", 17, TEAL);
                g.fillPath("M8 92Q64 128 120 92V130H8Z", TEAL);
                g.line(64, 108, 64, 130, 3, TEAL_DIM);
                break;
            case "scarf":
                g.fillPath("M18 92Q64 122 110 92L108 112Q64 134 20 112Z", RED);
                g.fillPath("M84 106L104 100L112 134L92 138Z", 0xFFC93A40);
                g.strokePath("M36 104L34 116M56 110L55 122M76 110L77 122", 4, WHITE);
                break;
            case "glasses":
                for (int i = 0; i < 2; i++) { g.fillCircle(41 + 47.5f * i, 66, 17, 0x33FFFFFF); ring(41 + 47.5f * i, 66, 17, 4, INK); }
                g.line(58, 64, 71, 64, 4, INK);
                break;
            case "cream":
                g.fillPath("M50 71Q64 66 78 71L76 78Q64 73 52 78Z", WHITE);
                g.fillRoundRect(18, 82, 34, 88, 3, WHITE); g.fillRoundRect(94, 82, 110, 88, 3, WHITE);
                break;
            default:
        }
    }

    /** Behind the cat, on his grid. */
    void actBack(String a) {
        switch (a) {
            case "butterfly": case "nap": case "bat": case "strut": tail(1); break;
            case "telescope": case "fish": tail(-1); break;
            case "box": g.fillRoundRect(-6, 40, 134, 114, 3, 0xFF8A5A33); break;
            default:
        }
    }

    /** Which resting paws an act needs: 1 left, 2 right, 3 both. */
    static int busy(String a) {
        switch (a) {
            case "butterfly": case "yarn": case "flake": case "fan": case "wave": case "flag": return 1;
            case "bat": case "glass": case "telescope": case "fish": case "torch": case "lolly": case "megaphone": case "balloon": case "yarnR": return 2;
            case "binoculars": case "news": case "reach": case "box": case "mug": case "map": return 3;
            default: return 0;
        }
    }

    /** In front of the cat and the shelf, on his grid; the top of the shelf is at 111. */
    void actFront(String a) {
        float q = swing(800);
        switch (a) {
            case "butterfly": {
                palm(16, 116, 2, 70 - 9 * q);
                float bx = -12 + 7 * swing(1600), by = 22 + 6 * q, f = 1 - .45f * Math.abs(swing(400));
                g.push(bx, by, f, 1, 12);
                g.fillPath("M0 0C-6 -20 -24 -18 -21 -4C-20 3 -8 4 0 0C-10 4 -16 14 -7 16C-2 16 0 8 0 0Z", TEAL);
                g.fillPath("M0 0C6 -20 24 -18 21 -4C20 3 8 4 0 0C10 4 16 14 7 16C2 16 0 8 0 0Z", TEAL);
                g.fillCircle(-12, -8, 3, WHITE); g.fillCircle(12, -8, 3, WHITE);
                g.pop();
                g.line(bx, by - 7, bx, by + 9, 3.4f, INK);
                break;
            }
            case "lolly":
                arm(112, 118, 119, 94 - 3 * q);
                g.line(118, 98 - 3 * q, 118, 66 - 3 * q, 5, 0xFFEBCB8B);
                fist(119, 93 - 3 * q, .95f, -80);
                g.fillRoundRect(104, 22 - 3 * q, 132, 70 - 3 * q, 13, CORAL);
                g.fillRoundRect(104, 56 - 3 * q, 132, 70 - 3 * q, 3, GREEN);
                g.fillCircle(113, 38 - 3 * q, 2, INK); g.fillCircle(122, 46 - 3 * q, 2, INK); g.fillCircle(121, 32 - 3 * q, 2, INK);
                break;
            case "boat":
                g.push(-30 + 3 * swing(1600), 111, 1, 1, 5 * q);
                g.fillPath("M-26 -14L26 -14L17 0H-17Z", WHITE);
                g.fillPath("M0 -36L17 -14H-17Z", 0xFFD6E6F7);
                g.pop();
                break;
            case "flake": {
                palm(16, 116, -2, 74 - 6 * q);
                g.push(-6, 40 + 4 * q, 1, 1, 20 * q);
                for (int i = 0; i < 3; i++) { double r = i * Math.PI / 3; float x = 15 * (float) Math.cos(r), y = 15 * (float) Math.sin(r); g.line(-x, -y, x, y, 3.6f, WHITE); }
                g.fillCircle(0, 0, 4, SKYB);
                g.pop();
                break;
            }
            case "box":
                g.fillRect(-10, 86, 138, 112, 0xFFC08A55);
                g.fillPath("M-10 84L-34 66L-26 58L-6 74ZM138 84L152 68L145 62L134 74Z", 0xFFA87443);
                g.strokePath("M50 98H78", 5, 0xFF8A5A33);
                break;
            case "megaphone":
                g.fillPath("M100 86L142 " + (58 + 2 * q) + "V" + (118 + 2 * q) + "L100 100Z", CORAL);
                g.fillRoundRect(86, 84, 102, 102, 4, WHITE);
                g.fillRoundRect(140, 56 + 2 * q, 147, 120 + 2 * q, 3, WHITE);
                arm(110, 122, 112, 108);
                fist(109, 101, .95f, -35);
                g.strokePath("M156 76Q162 88 156 100M166 68Q175 88 166 108", 4 , q > -.3f ? GOLD : 0x55FFD34D);
                break;
            case "fan":
                arm(16, 118, 2, 94);
                g.push(2, 88, 1, 1, -18 + 16 * q);
                g.fillPath("M0 0L-34 -34Q-4 -62 26 -36Z", SKYB);
                g.strokePath("M0 0L-20 -44M0 0L-3 -50M0 0L14 -44", 2.4f, WHITE);
                g.line(0, 14, 0, -6, 5, WHITE);
                g.pop();
                fist(1, 92, .95f, 75);
                break;
            case "mug":
                g.strokePath("M94 92Q112 90 108 104Q104 112 92 110", 6, CORAL);
                g.fillRoundRect(44, 82, 96, 120, 7, CORAL);
                heart(70, 101, 1.1f, WHITE);
                arm(24, 122, 36, 104); arm(116, 122, 106, 104);
                fist(43, 103, .95f, 82); fist(98, 103, .95f, -82);
                g.strokePath("M58 74Q52 66 58 58T58 44M82 74Q76 66 82 58T82 44", 3.4f, 0xAAFFFFFF);
                break;
            case "torch":
                g.fillPath("M122 78L190 " + (30 + 6 * q) + "L200 " + (92 + 6 * q) + "Z", 0x66FFD34D);
                g.push(116, 86, 1, 1, -22);
                g.fillRoundRect(-6, -8, 8, 8, 3, DARK); g.fillRoundRect(4, -12, 18, 12, 3, STEEL);
                g.pop();
                arm(116, 120, 112, 98);
                fist(110, 91, .95f, -40);
                break;
            case "binoculars":
                arm(8, 118, 18, 84); arm(120, 118, 111, 84);
                g.fillRoundRect(50, 58, 80, 70, 4, DARK);
                for (int i = 0; i < 2; i++) { g.fillCircle(41 + 47.5f * i, 66, 21, DARK); g.fillCircle(41 + 47.5f * i, 66, 14, SKYB); g.line(34 + 47.5f * i + 3 * q, 66, 42 + 47.5f * i + 3 * q, 58, 4, WHITE); }
                fist(20, 76, .9f, 68); fist(110, 76, .9f, -68);
                break;
            case "glass":
                arm(116, 120, 118, 102);
                g.line(103, 82, 114, 98, 8, BROWN);
                g.fillCircle(89, 66, 22, 0xFFFFE9B0); g.push(89 + 2 * q, 67, 11, 13.5f, 0); g.fillCircle(0, 0, 1, INK); g.pop(); g.fillCircle(85, 61, 4, WHITE);
                ring(89, 66, 22, 6, STEEL);
                fist(116, 100, .92f, -65);
                break;
            case "telescope":
                g.push(92, 62, 1, 1, -36 + 3 * q);
                g.fillRoundRect(-8, -9, 26, 9, 3, DARK); g.fillRoundRect(22, -12, 58, 12, 3, TEAL_DIM); g.fillRoundRect(54, -15, 66, 15, 3, TEAL);
                g.pop();
                arm(110, 120, 114, 78);
                fist(116, 64, .95f, -58);
                break;
            case "fish": {
                float yy = 50 + 5 * q;
                g.line(112, 104, 158, 12, 5, BROWN);
                g.line(158, 12, 160, yy, 1.8f, WHITE);
                g.push(160, yy + 12, 1, 1, 90 + 12 * q);
                g.fillPath("M-13 0C-6 -11 10 -10 14 0C10 10 -6 11 -13 0Z", TEAL);
                g.fillPath("M10 0L24 -9V9Z", TEAL_DIM); g.fillCircle(-6, -2.4f, 2, INK);
                g.pop();
                arm(112, 122, 118, 98);
                fist(117, 93, .95f, -72);
                break;
            }
            case "news":
                g.push(64, 100, 1, 1, 2 * q);
                g.fillRoundRect(-50, -22, 50, 24, 2, SOFT);
                g.fillRect(-42, -15, 42, -8, INK);
                for (int i = 0; i < 3; i++) { g.line(-42, 0 + 7 * i, -6, 0 + 7 * i, 2.6f, 0xFF9AA0AA); g.line(6, 0 + 7 * i, 42, 0 + 7 * i, 2.6f, 0xFF9AA0AA); }
                g.pop();
                fist(13, 103, .9f, 78); fist(115, 103, .9f, -78);
                break;
            case "map":
                g.push(64, 102, 1, 1, 0);
                g.fillPath("M-48 -20L-16 -14L16 -20L48 -14V20L16 14L-16 20L-48 14Z", 0xFFEFE3C2);
                g.strokePath("M-36 6Q-20 -10 -4 2T30 -4", 3, CORAL); g.strokePath("M-16 -14V20M16 -20V14", 1.6f, 0xFFC9B98E);
                g.strokePath("M28 -10L38 0M38 -10L28 0", 3.6f, RED);
                g.pop();
                fist(15, 103, .9f, 78); fist(113, 103, .9f, -78);
                break;
            case "case":
                g.strokePath("M-28 84V77H-12V84", 4, 0xFF6E4320);
                g.fillRoundRect(-42, 84, 2, 112, 4, BROWN);
                g.fillRect(-34, 84, -30, 112, 0xFFD9B377); g.fillRect(-10, 84, -6, 112, 0xFFD9B377);
                break;
            case "yarn": case "yarnR": {
                boolean r = a.endsWith("R");
                float cx = r ? 158 + 6 * swing(1600) : -30 + 6 * swing(1600), cy = 95;
                g.fillCircle(cx, cy, 16, CORAL);
                g.push(cx, cy, 1, 1, 50 * swing(1600));
                g.strokePath("M-13 -7Q0 -14 12 -8M-15 2Q0 -6 15 1M-12 10Q0 2 12 9M-4 -15Q-10 0 -3 15", 2.4f, 0xFFFFB3B3);
                g.pop();
                if (r) { arm(112, 118, 138, 88 - 3 * q); fist(143, 84 - 3 * q, .95f, 78); } else { arm(16, 118, -10, 88 - 3 * q); fist(-15, 84 - 3 * q, .95f, -78); }
                break;
            }
            case "bat": palm(112, 116, 136 + 5 * q, 84 - 4 * q); break;
            case "wave": palm(16, 116, 0 + 6 * q, 62); break;
            case "reach": palm(10, 116, -4 + 4 * q, 44 - 5 * q); palm(118, 116, 132 + 4 * q, 40 + 5 * q); break;
            case "cream":
                g.fillRoundRect(118, 76, 142, 112, 6, ORANGE); g.fillRoundRect(124, 66, 136, 77, 3, WHITE); g.fillRect(118, 88, 142, 99, WHITE); g.fillCircle(130, 93.5f, 4, GOLD);
                break;
            case "bowl":
                g.fillPath("M30 92H98L90 118H38Z", TEAL_DIM); g.fillRoundRect(26, 88, 102, 96, 4, TEAL);
                for (int i = 0; i < 4; i++) g.fillCircle(40 + 16 * i, 87, 7, BROWN);
                break;
            case "nap":
                txt("z", -4, 40 - 4 * q, 26, BIG, Gfx.CENTER, WHITE); txt("z", 12, 18 - 4 * q, 18, BIG, Gfx.CENTER, WHITE);
                break;
            case "balloon":
                g.strokePath("M118 96Q" + (124 + 3 * q) + " 60 " + (120 + 4 * q) + " 22", 2.4f, STEEL);
                heart(120 + 4 * q, 2, 2.5f, RED);
                arm(112, 120, 118, 98);
                fist(118, 94, .95f, -78);
                break;
            case "pumpkin": pumpkin(-26, 112, 1.25f); break;
            case "eggs": egg(-42, 112, 1.05f, PINK, WHITE); egg(-18, 112, 1.25f, TEAL, 0xFFFFFFFF); break;
            case "gift": gift(-26, 112, 1.25f, RED, GOLD); break;
            case "diya": diya(-26, 112, 1.35f); break;
            case "envelope":
                g.push(-24, 92, 1, 1, -8 + 4 * q); g.fillRoundRect(-15, -22, 15, 20, 3, RED); g.strokePath("M-15 -12Q0 4 15 -12", 3, GOLD); g.fillCircle(0, -2, 6, GOLD); g.pop();
                break;
            case "mooncake":
                g.fillRoundRect(-48, 94, -6, 112, 6, 0xFFB8742F); g.fillRoundRect(-48, 90, -6, 98, 5, 0xFFD9974A); star(-27, 93, 5, 0xFFB8742F);
                break;
            case "ball":
                g.push(-28, 91, 1, 1, 40 * swing(1600)); g.fillCircle(0, 0, 21, WHITE); g.fillPath("M0 0L-6 -20A21 21 0 0 1 14 -15.6ZM0 0L20 4A21 21 0 0 1 4 20.6ZM0 0L-12 17A21 21 0 0 1 -21 -2Z", CORAL); g.fillCircle(0, 0, 4.5f, SKYB); g.pop();
                break;
            case "snowman":
                g.fillCircle(-28, 96, 16, WHITE); g.fillCircle(-28, 72, 11.5f, WHITE); g.fillCircle(-32, 70, 1.8f, INK); g.fillCircle(-24, 70, 1.8f, INK); g.fillPolygon(new float[]{-28, -28, -40}, new float[]{73, 77, 76}, ORANGE);
                g.fillPath("M-37 60L-40 50L-33 55H-23L-16 50L-19 60Z", WHITE);
                break;
            case "flag":
                arm(16, 116, -6, 84);
                g.line(-8, 104, -8, 26, 4, STEEL);
                fist(-9, 84, .95f, 78);
                g.push(-8, 28, 1, 1, 0);
                g.fillPath("M0 0Q-14 " + (-5 + 4 * q) + " -26 0T-50 0V10Q-38 " + (15 - 4 * q) + " -26 10T0 10Z", 0xFF4C7DF0);
                g.fillPath("M0 10Q-14 " + (5 + 4 * q) + " -26 10T-50 10V20Q-38 " + (25 - 4 * q) + " -26 20T0 20Z", GOLD);
                g.fillPath("M0 20Q-14 " + (15 + 4 * q) + " -26 20T-50 20V30Q-38 " + (35 - 4 * q) + " -26 30T0 30Z", RED);
                g.pop();
                break;
            case "acorn":
                g.fillPath("M-38 90H-14Q-16 110 -26 114Q-36 110 -38 90Z", 0xFFC98A3C); g.fillRoundRect(-41, 80, -11, 93, 7, BROWN); g.line(-26, 80, -26, 73, 4, BROWN);
                break;
            case "duck":
                g.push(148, 108 + 2 * q, 1, 1, 4 * q); g.fillPath("M-20 -14Q-6 -8 0 -16Q8 -20 18 -14Q20 2 0 3Q-18 3 -20 -14Z", GOLD); g.fillCircle(8, -24, 11, GOLD); g.fillPath("M17 -26L28 -22L17 -18Z", ORANGE); g.fillCircle(11, -27, 2, INK); g.pop();
                break;
            default:
        }
    }

    /** The job this widget's cat has, by weather, hour and event. */
    Pose job(Pose p) {
        if (p.ready) return p;
        boolean night = sky == SkyScene.Kind.NIGHT || sky == SkyScene.Kind.NIGHT_CLOUDY, hot = sky == SkyScene.Kind.HOT, rain = sky == SkyScene.Kind.RAIN, storm = sky == SkyScene.Kind.STORM, snow = sky == SkyScene.Kind.SNOW;
        switch (kind) {
            case Cards.NOW: case Cards.NOW_WIDE:
                p.act = night ? "nap" : hot ? "lolly" : rain ? "boat" : storm ? "box" : snow ? "flake" : "butterfly";
                if (night) p.wear = "nightcap";
                if (hot) { p.face = COOL; p.pant = false; }
                if (snow) { p.muffs = false; p.wear = "beanie"; p.lick = true; }
                if (!night && !hot && !rain && !storm && !snow) { p.face = OPEN; p.gx = -6; p.gy = -5; }
                break;
            case Cards.FORECAST: p.act = night ? "nap" : "binoculars"; if (night) p.wear = "nightcap"; break;
            case Cards.DETAILS: p.act = "glass"; if (p.face == SHUT || p.face == BORED) p.face = OPEN; p.pant = false; break;
            case Cards.LOCATION: p.wear = "explorer"; p.act = "case"; break;
            case Cards.HEADSUP:
                p.act = night ? "torch" : hot ? "fan" : snow ? "mug" : storm ? "box" : "megaphone";
                if (night) p.face = OPEN;
                if (rain) { p.brolly = false; p.wear = "hood"; }
                if (snow) { p.muffs = false; p.wear = "scarf"; p.face = SHUT; }
                break;
            case Cards.BIG:
                p.act = night ? "nap" : hot ? "" : "bat"; if (night) p.wear = "nightcap"; if (rain) p.wear = "hood"; if (snow) { p.wear = "scarf"; p.muffs = false; } p.brolly = false;
                if (!night && !hot && !storm) { p.face = OPEN; p.gx = 6; } break;
            case Cards.RAIN_SOON: p.act = rain ? "duck" : "fish"; if (!rain) p.face = OPEN; p.gx = rain ? 0 : 6; break;
            case Cards.UV_SAFE: if (!night) { p.act = "cream"; p.wear = "cream"; p.face = GLAD; } else { p.act = "nap"; p.wear = "nightcap"; } break;
            case Cards.OUTFIT: p.wear = p.brolly ? "hood" : p.muffs ? "beanie" : p.face == COOL ? "sunhat" : p.wear; if (p.muffs) p.wear2 = "scarf"; p.brolly = p.muffs = false; break;
            case Cards.RECAP: p.act = "news"; p.wear = "glasses"; p.face = OPEN; p.pant = false; break;
            case Cards.MOON: p.act = "telescope"; break;
            case Cards.ICON:
                p.act = night ? "nap" : hot ? "lolly" : "wave";
                if (night) p.wear = "nightcap";
                if (hot) { p.face = COOL; p.pant = false; }
                if (rain) p.wear = "hood";
                if (snow) { p.wear = "beanie"; p.wear2 = "scarf"; p.muffs = false; }
                p.brolly = false;
                break;
            default:
        }
        dress(p);
        boolean weatherWins = longSeason() && (night || hot || rain || storm || snow && !ev("winter"));
        if (event.length() > 0 && !weatherWins && (kind == Cards.NOW || kind == Cards.NOW_WIDE)) {
            p.act = eventAct(p.act);
            if (p.wear.equals("nightcap")) p.wear = "";
            if (ev("eid")) { p.gx = -4; p.gy = -7; p.face = OPEN; }
            p.lick = false;
            if (p.face == BORED || p.face == SHUT) p.face = GLAD;
        }
        if (event.length() > 0 && !longSeason() && kind == Cards.CLOCK_BIG && (p.face == BORED || p.face == SHUT)) p.face = GLAD;
        return p;
    }

    private String eventAct(String usual) {
        switch (event) {
            case "newyear": return "wave";
            case "lunar": return "envelope";
            case "valentine": return "balloon";
            case "easter": return "eggs";
            case "halloween": return "pumpkin";
            case "xmas": case "xmaswarm": return "gift";
            case "diwali": return "diya";
            case "moonfest": return "mooncake";
            case "summer": return "ball";
            case "winter": return "snowman";
            case "autumn": case "thanks": return "acorn";
            case "catday": return "yarn";
            case "spring": return "butterfly";
            case "national": return "flag";
            case "eid": return "gaze";
            default: return usual;
        }
    }

    /** Puts the clothes of the event on him, over or together with what the weather asks for. */
    Pose dress(Pose p) {
        p.ready = true;
        String c = costume();
        boolean needs = p.wear.equals("cream") || p.wear.equals("glasses") || p.wear.equals("scarf");
        if (c.length() > 0 && !(longSeason() && p.wear.length() > 0 && !needs)) {
            if (needs) p.wear2 = c; else p.wear = c;
            p.muffs = false;
            if (!longSeason() || c.equals("sunhat")) p.brolly = false;
        }
        if ((ev("xmaswarm") || ev("summer")) && n != null && n.isDay && (sky == SkyScene.Kind.CLEAR || sky == SkyScene.Kind.HOT)) { p.face = COOL; p.pant = false; }
        return p;
    }
}
