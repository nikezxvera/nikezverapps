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
    private static final int PLAIN = Gfx.FONT_MEDIUM, BOLD = Gfx.FONT_BOLD, BIG = Gfx.FONT_BLACK;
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
    /** Santa hat in Christmas Week; snow on the numbers and lights under the shelf in every snowy festive week. */
    final boolean hat, frost;
    final boolean cats;
    SkyScene.Kind sky;
    private int[] bands;
    /** Boxes {left, top, right, bottom} that rain, snow and stars leave empty, because words stand there. */
    float[][] quiet = {};
    private float pawX, pawY, pawS;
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
        hat = d.festive != null && d.festive.phase == Festive.Phase.CHRISTMAS;
        frost = d.festive != null && d.festive.snowy();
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
            case RAIN: p.brolly = !hat; break;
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
        if (hat) {
            g.fillPath("M26 38C28 6 76-14 108 14C120 26 124 40 122 52L108 50C106 40 102 34 98 32L102 40Z", 0xFFE5484D);
            g.fillPath("M24 34Q64 14 104 32Q112 38 106 46Q64 28 26 48Q16 42 24 34Z", WHITE);
            g.fillCircle(117, 55, 10, WHITE);
        } else if (o.muffs) {
            g.strokePath("M15 66Q18 6 64 8Q110 6 113 66", 7, TEAL_DIM);
            g.fillCircle(14, 70, 13, TEAL);
            g.fillCircle(114, 70, 13, TEAL);
        }
        g.pop();
    }

    void paws(float x, float y, float s) {
        if (!cats) return;
        for (int i = 0; i < 2; i++) {
            float a = x + (i == 0 ? 27 : 78) * s;
            g.fillRoundRect(a, y - 8 * s, a + 25 * s, y + 13 * s, 10 * s, FUR);
            g.line(a + 8.5f * s, y + 3 * s, a + 8.5f * s, y + 10 * s, 3 * s, 0xFFF0962A);
            g.line(a + 16.5f * s, y + 3 * s, a + 16.5f * s, y + 10 * s, 3 * s, 0xFFF0962A);
        }
    }

    private void paws() {
        if (pawsDue) paws(pawX, pawY, pawS);
        pawsDue = false;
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
        float e = pop(from), y = floor - 111 * s;
        g.push(0, 0, 1, 1, 0);
        g.clipRect(-20, -200, w + 20, floor);
        if (o.brolly && e >= 1) brolly(x + 64 * s, y + 24 * s, s * 1.3f);
        cat(x, y + (1 - e) * 116 * s, s, o);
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
}
