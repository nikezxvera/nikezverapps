package app.skypix.core;

/**
 * Draws every Purrcast card/widget. Coordinates are in dp; {@code u} is pixels per dp.
 * Light system theme => deep, near-opaque cards. Dark system theme => translucent glass cards.
 */
public final class Cards {
    private Cards() {}

    public static final int NOW = 0, NOW_WIDE = 1, HOURLY = 2, FORECAST = 3, DETAILS = 4, LOCATION = 5, SUN = 6, HEADSUP = 7, ICON = 8,
            LINE_HOURLY = 9, LINE_DAILY = 10, BIG = 11, CLASSIC = 12, RAIN_SOON = 13,
            CLOCK_BIG = 14, CLOCK_DAY = 15, CLOCK_SKY = 16, /* 17 was the Flip clock */ CLOCK_SCHEDULE = 18,
            MOON = 19, UV_SAFE = 20, OUTFIT = 21, RECAP = 22;
    public static final int COUNT = 23;

    public static final class Data {
        public Weather weather;
        public Place place;
        /** Last week's days for the recap card; null until it has been fetched. */
        public Recap recap;
        public Units units = new Units(false, false, false);
        public long nowSec;
        /** Dark theme only: draw widgets with no fill (see-through) instead of AMOLED black. */
        public boolean transparentDark;
        /** Opacity of the card background: 1 = solid, lower = frosted glass (applies in light and dark). */
        public float bgAlpha = 1f;
        /** Material You colours (0 = off): card gradient top/bottom and the big-number gradient. */
        public int youTop, youBottom, youP0, youP1;
        /** Seconds east of UTC for the phone's own clock (clock widgets show phone time, not the forecast place's time). */
        public int tzOffset;
        /** The festive phase on this phone right now (switches already applied), or null for the normal app. */
        public Festive.Info festive;
        /** The holiday or season to dress the widgets for ({@link Season}), or "" for everyday. */
        public String event = "";
        /** True only on the Today screen: adds the countdown caption under the temperature. */
        public boolean festiveCaption;
        /** Seconds into the 5 s unlock animation, or a negative value for the static card. */
        public float anim = -1;

        public boolean ready() {
            return weather != null && weather.valid() && place != null;
        }
    }

    /** Default (min) widget size in dp for each kind. */
    public static int[] size(int kind) {
        switch (kind) {
            case NOW: return new int[]{110, 110};
            case NOW_WIDE: return new int[]{250, 110};
            case HOURLY: return new int[]{250, 110};
            case FORECAST: return new int[]{250, 180};
            case DETAILS: return new int[]{250, 110};
            case LOCATION: return new int[]{110, 110};
            case ICON: return new int[]{40, 40};
            case SUN: return new int[]{250, 110};
            case LINE_HOURLY: case LINE_DAILY: case BIG: case RAIN_SOON: case CLOCK_BIG: return new int[]{110, 110};
            case CLOCK_DAY: case CLOCK_SKY: case CLOCK_SCHEDULE: return new int[]{250, 110};
            case MOON: case UV_SAFE: case OUTFIT: case RECAP: return new int[]{250, 110};
            case CLASSIC: return new int[]{110, 110};
            default: return new int[]{250, 56};
        }
    }

    public static String title(int kind) {
        switch (kind) {
            case NOW: return "Now";
            case NOW_WIDE: return "Now wide";
            case HOURLY: return "Hourly";
            case FORECAST: return "Forecast";
            case DETAILS: return "Details";
            case LOCATION: return "Location";
            case SUN: return "Sun";
            case ICON: return "Icon";
            case LINE_HOURLY: return "Line hourly";
            case LINE_DAILY: return "Line daily";
            case BIG: return "Big number";
            case CLASSIC: return "Classic";
            case RAIN_SOON: return "Rain soon";
            case MOON: return "Moon";
            case UV_SAFE: return "UV today";
            case OUTFIT: return "What to wear";
            case RECAP: return "Weekly recap";
            case CLOCK_BIG: return "Clock";
            case CLOCK_DAY: return "Day clock";
            case CLOCK_SKY: return "Sky clock";
            case CLOCK_SCHEDULE: return "Cat schedule";
            default: return "Heads-up";
        }
    }

    // ---- palette -------------------------------------------------------------------------------------------------

    private static final int WHITE = 0xFFFFFFFF, T2 = 0xE0FFFFFF, T3 = 0xB0FFFFFF, TILE = 0x1CFFFFFF;
    private static final int HI = 0xFFFFB86B, LO = 0xFF7CC4FF, POP = 0xFF6FC1FF, SUNY = 0xFFFFD23F;

    private static final class Mood {
        final int top, bottom, glow;
        Mood(int top, int bottom, int glow) { this.top = top; this.bottom = bottom; this.glow = glow; }
    }

    private static final Mood CLEAR_DAY = new Mood(0xFF1A73E8, 0xFF1765CC, 0xFFFFC62E);
    private static final Mood CLEAR_NIGHT = new Mood(0xFF1F2A4D, 0xFF182140, 0xFFB8C4FF);
    private static final Mood CLOUDY = new Mood(0xFF4B5D78, 0xFF42536C, 0xFFD3DCEB);
    private static final Mood RAINY = new Mood(0xFF30506F, 0xFF29455F, 0xFF7DB8FF);
    private static final Mood STORMY = new Mood(0xFF3B3A66, 0xFF323158, 0xFFFFD43B);
    private static final Mood SNOWY = new Mood(0xFF607C99, 0xFF566F8B, 0xFFFFFFFF);
    private static final Mood FOGGY = new Mood(0xFF5B6675, 0xFF525C6A, 0xFFE0E6F0);

    private static Mood mood(Data d) {
        if (d == null || !d.ready()) return CLEAR_NIGHT;
        Weather.Now n = d.weather.now(d.nowSec);
        if (Wmo.isStorm(n.code)) return STORMY;
        if (Wmo.isSnow(n.code)) return SNOWY;
        if (Wmo.isWet(n.code)) return RAINY;
        if (n.code == 45 || n.code == 48) return FOGGY;
        if (n.code == 3) return CLOUDY;
        return n.isDay ? CLEAR_DAY : CLEAR_NIGHT;
    }

    /** The sky colour for the current weather (used for the soft tint behind the app header). */
    public static int skyTop(Data d) {
        return mood(d).top;
    }

    private static int alpha(int argb, int a) {
        return (a << 24) | (argb & 0xFFFFFF);
    }

    // ---- drawing context -----------------------------------------------------------------------------------------

    private static final class R {
        final Gfx g;
        final float u, w, h;
        final boolean dark;
        final boolean clear;
        float fill = 1f;
        Mood skin;
        int pastelTop, pastelBottom;
        float t = -1;

        R(Gfx g, float u, float w, float h, boolean dark, boolean clear) {
            this.g = g; this.u = u; this.w = w; this.h = h; this.dark = dark; this.clear = dark && clear;
        }

        /** True on see-through cards (clear or glass), where light text needs a soft shadow to stay readable. */
        boolean shade;

        private boolean lightInk(int color) {
            int a = color >>> 24;
            float lum = (0.299f * ((color >> 16) & 255) + 0.587f * ((color >> 8) & 255) + 0.114f * (color & 255)) / 255f;
            return a > 90 && lum > 0.62f;
        }

        void text(String s, float x, float base, float size, int font, int align, int color) {
            if (shade && lightInk(color)) {
                float o = 1.1f;
                // a soft dark halo all round, plus a drop shadow, so letters stand out from whatever is behind
                g.text(s, (x + o) * u, (base + o) * u, size * u, font, align, 0x50000000);
                g.text(s, (x - o) * u, (base + o) * u, size * u, font, align, 0x50000000);
                g.text(s, (x + o) * u, (base - o) * u, size * u, font, align, 0x50000000);
                g.text(s, (x - o) * u, (base - o) * u, size * u, font, align, 0x50000000);
                g.text(s, x * u, (base + o * 1.8f) * u, size * u, font, align, 0x80000000);
            }
            g.text(s, x * u, base * u, size * u, font, align, color);
        }

        float tw(String s, float size, int font) {
            return g.textWidth(s, size * u, font) / u;
        }

        String fit(String s, float size, int font, float maxW) {
            if (s == null) return "";
            if (tw(s, size, font) <= maxW) return s;
            String t = s;
            while (t.length() > 1 && tw(t + "…", size, font) > maxW) t = t.substring(0, t.length() - 1);
            return t.trim() + "…";
        }

        /** Breaks [s] into at most [maxLines] lines that each fit [maxW]; words stay whole where they can. Only the last line gets "..." if it still does not fit. */
        java.util.List<String> wrap(String s, float size, int font, float maxW, int maxLines) {
            java.util.List<String> out = new java.util.ArrayList<String>();
            if (s == null || s.length() == 0) return out;
            String[] words = s.trim().split("\\s+");
            String line = "";
            for (int i = 0; i < words.length; i++) {
                String w = words[i];
                String tryLine = line.length() == 0 ? w : line + " " + w;
                if (tw(tryLine, size, font) <= maxW) { line = tryLine; continue; }
                if (line.length() > 0) { out.add(line); line = ""; }
                // a single word wider than the line is cut by characters
                while (tw(w, size, font) > maxW && w.length() > 1) {
                    int k = w.length() - 1;
                    while (k > 1 && tw(w.substring(0, k), size, font) > maxW) k--;
                    out.add(w.substring(0, k));
                    w = w.substring(k);
                }
                line = w;
            }
            if (line.length() > 0) out.add(line);
            while (out.size() > maxLines) {
                String last = out.remove(out.size() - 1);
                out.set(out.size() - 1, out.get(out.size() - 1) + " " + last);
            }
            int li = out.size() - 1;
            if (li >= 0) out.set(li, fit(out.get(li), size, font, maxW));
            return out;
        }

        /** A place name that gets smaller (down to 8.5) before it is cut, so the whole name stays readable. */
        void placeText(String name, float size, int font, float maxW, float x, float y, int align, int color) {
            float sz = size;
            while (sz > 8.5f && tw(name, sz, font) > maxW) sz -= 0.5f;
            text(fit(name, sz, font, maxW), x, y, sz, font, align, color);
        }

        /** Small caps label (hours, percentages, day names). Smooth vector type, sized from the old pixel cell. */
        private float pixSize(float cell) {
            return Math.max(11.5f, PixelFont.H * cell * 1.42f);
        }

        void pix(String s, float x, float y, float cell, int align, int color) {
            float size = pixSize(cell);
            text(s, x, y + size * 0.74f, size, Gfx.FONT_MEDIUM, align, color);
        }

        float pixW(String s, float cell) {
            return tw(s, pixSize(cell), Gfx.FONT_MEDIUM);
        }

        /** Label cap height in dp. */
        float pixH(float cell) {
            return pixSize(cell) * 0.74f;
        }

        /** Draws a smooth vector weather glyph and returns its size in dp. */
        float icon(Icon ic, float x, float y, float size) {
            float bob = t < 0 ? 0 : (float) Math.sin(t * 4.2 + x * 0.07) * size * 0.03f;
            Glyphs.draw(g, ic, x * u, (y + bob) * u, size * u, t);
            return size;
        }

        /** Same glyph with a soft shadow, so pale icons stay readable on light wallpapers. */
        float iconOutlined(Icon ic, float x, float y, float size, int outline) {
            float bob = t < 0 ? 0 : (float) Math.sin(t * 4.2 + x * 0.07) * size * 0.03f;
            int shadow = (outline & 0x00FFFFFF) | 0x55000000;
            Glyphs.draw(g, ic, (x + size * 0.015f) * u, (y + bob + size * 0.04f) * u, size * u, t, shadow);
            Glyphs.draw(g, ic, x * u, (y + bob) * u, size * u, t);
            return size;
        }

        float iconSize(float size) {
            return size;
        }

        void rect(float l, float t, float r, float b, float rad, int color) {
            g.fillRoundRect(l * u, t * u, r * u, b * u, rad * u, color);
        }
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    // ---- entry points --------------------------------------------------------------------------------------------

    /** The unlock animation: this many pictures a tenth of a second apart. After the first part everything repeats or rests, so the end can wait for the still widget. */
    public static final int PICTURES = 46, PICTURE_MS = 100;

    /** How many of them play before the still widget comes back. */
    public static int playFor(int kind) { return kind == CLOCK_BIG ? 37 : 27; }

    /** Draws a widget: the clocks, or anything about the weather. */
    public static void render(Gfx g, int kind, float wDp, float hDp, float u, boolean dark, Data d) {
        if (d == null) d = new Data();
        if (kind >= CLOCK_BIG && kind <= CLOCK_SCHEDULE) ClockCards.draw(g, kind, wDp, hDp, u, dark, d);
        else WeatherCards.draw(g, kind, wDp, hDp, u, dark, d);
    }

    public static String describe(int kind, Data d) {
        if (kind >= MOON) return describeExtra(kind, d);
        if (kind >= CLOCK_BIG && d != null) {
            int[] t = hms(d, d.tzOffset);
            return "Clock: " + (d.units.h24 ? hourText(t[0], true) + ":" + minText(t[1]) : hourText(t[0], false) + ":" + minText(t[1]) + (t[0] < 12 ? " AM" : " PM")) + ", " + dateText(d, d.tzOffset);
        }
        if (d == null || !d.ready()) return "Purrcast. Tap to set up.";
        Weather.Now n = d.weather.now(d.nowSec);
        Units u = d.units;
        String base = d.place.title() + ": " + u.temp(n.temp) + " degrees " + (u.fahrenheit ? "Fahrenheit" : "Celsius")
                + ", " + Wmo.label(n.code);
        if (kind == ICON) return u.temp(n.temp) + " degrees, " + Wmo.label(n.code);
        if (kind == LOCATION) {
            return "Location: " + d.place.title() + ", accuracy " + Math.round(d.place.accuracyM) + " meters";
        }
        if (kind == HEADSUP) {
            Insights.Insight i = Insights.headline(d.weather, u, d.nowSec);
            return i.title + ". " + i.detail;
        }
        return base + ". High " + u.temp(d.weather.todayMax(d.nowSec)) + ", low " + u.temp(d.weather.todayMin(d.nowSec)) + ".";
    }


    // ---- unlock animation ----------------------------------------------------------------------------------------

    private static float hash(int i, int salt) {
        int x = i * 374761393 + salt * 668265263;
        x = (x ^ (x >>> 13)) * 1274126177;
        x ^= x >>> 16;
        return (x & 0xFFFFFF) / 16777216f;
    }

    private static int withAlpha(int rgb, float a) {
        int v = Math.max(0, Math.min(255, Math.round(a * 255)));
        return (v << 24) | (rgb & 0xFFFFFF);
    }

    /** Weather motion drawn behind the content for the 5 s after unlocking. */
    private static void fx(R r, Mood m, Data d) {
        if (d == null || !d.ready() || d.anim < 0) return;
        float t = d.anim;
        float env = Math.min(1f, Math.min(t / 0.5f, (5f - t) / 0.7f));
        if (env <= 0) return;
        float w = r.w, h = r.h;
        Weather.Now n = d.weather.now(d.nowSec);
        r.g.clipRoundRect(0, 0, w * r.u, h * r.u, RAD * r.u);
        int area = (int) (w * h);

        if (m == RAINY || m == STORMY) {
            int count = (int) clamp(area / 1300f, 16, 64);
            float boost = m == STORMY ? 1.35f : 1f;
            boolean light = n.code >= 51 && n.code <= 57;
            for (int i = 0; i < count; i++) {
                float x = hash(i, 1) * w;
                float speed = (190 + hash(i, 2) * 130) * boost * (light ? 0.7f : 1f);
                float len = (light ? 4 : 7) + hash(i, 3) * 5;
                float span = h + 30;
                float y = ((hash(i, 4) * span + t * speed) % span) - 15;
                float a = 0.55f * env * (0.45f + 0.55f * hash(i, 5));
                r.rect(x, y, x + 1.4f, y + len, 0.4f, withAlpha(0x9AD0FF, a));
            }
            if (m == STORMY) {
                float[] strikes = {1.1f, 2.9f, 3.25f};
                for (float s0 : strikes) {
                    float dt = t - s0;
                    if (dt > 0 && dt < 0.2f) {
                        r.rect(0, 0, w, h, 0, withAlpha(0xFFFFFF, 0.38f * (1 - dt / 0.2f)));
                    }
                }
            }
        } else if (m == SNOWY) {
            int count = (int) clamp(area / 1100f, 18, 56);
            for (int i = 0; i < count; i++) {
                float sz = 1.8f + hash(i, 3) * 2.2f;
                float speed = 24 + hash(i, 2) * 30;
                float span = h + 20;
                float y = ((hash(i, 4) * span + t * speed) % span) - 10;
                float x = hash(i, 1) * w + (float) Math.sin(t * 1.3 + hash(i, 6) * 6.28) * 7;
                r.rect(x, y, x + sz, y + sz, 0.5f, withAlpha(0xFFFFFF, 0.8f * env * (0.5f + 0.5f * hash(i, 5))));
            }
        } else if (m == FOGGY) {
            for (int i = 0; i < 5; i++) {
                float bw = w * (0.5f + hash(i, 1) * 0.4f);
                float span = w + bw;
                float x = ((hash(i, 2) * span + t * (6 + hash(i, 3) * 8)) % span) - bw;
                float y = h * (0.1f + 0.8f * (i / 4f));
                r.rect(x, y, x + bw, y + 13, 6.5f, withAlpha(0xFFFFFF, 0.1f * env));
            }
        } else if (m == CLEAR_NIGHT) {
            for (int i = 0; i < 16; i++) {
                float x = hash(i, 1) * w, y = hash(i, 2) * h * 0.85f;
                float tw = (float) Math.sin(t * (2 + hash(i, 3) * 2.5) + hash(i, 4) * 6.28);
                float a = Math.max(0, tw) * env * 0.9f;
                float sz = hash(i, 5) > 0.7f ? 2.4f : 1.6f;
                r.rect(x, y, x + sz, y + sz, 0.3f, withAlpha(0xFFF3B0, a));
            }
        } else if (m == CLEAR_DAY) {
            float pulse = 0.55f + 0.1f * (float) Math.sin(t * 2.4);
            r.g.glow(w * r.u * 0.86f, h * r.u * 0.12f, Math.max(w, h) * r.u * pulse, withAlpha(0xFFD23F, 0.28f * env));
            for (int i = 0; i < 9; i++) {
                float x = hash(i, 1) * w, y = hash(i, 2) * h;
                float tw = (float) Math.sin(t * (2.2 + hash(i, 3) * 2) + hash(i, 4) * 6.28);
                float a = Math.max(0, tw);
                a = a * a * a * env * 0.8f;
                int c = withAlpha(0xFFF0A0, a);
                r.rect(x, y - 1.6f, x + 1.4f, y + 2.2f, 0.2f, c);
                r.rect(x - 1.6f, y, x + 3f, y + 1.4f, 0.2f, c);
            }
        }

        if (n.code == 2 || n.code == 3 || m == CLOUDY) {
            for (int i = 0; i < 4; i++) {
                float cw = 60 + hash(i, 1) * 50, ch = 16 + hash(i, 2) * 10;
                float span = w + cw + 40;
                float x = ((hash(i, 3) * span + t * (9 + hash(i, 4) * 9)) % span) - cw;
                float y = h * (0.08f + 0.6f * hash(i, 5));
                r.rect(x, y, x + cw, y + ch, ch / 2, withAlpha(0xFFFFFF, 0.1f * env));
                r.rect(x + cw * 0.2f, y - ch * 0.4f, x + cw * 0.6f, y + ch * 0.4f, ch / 2, withAlpha(0xFFFFFF, 0.1f * env));
            }
        }
        // easter egg: now and then a cat dashes across the bottom of the card
        if (((d.nowSec / 60) % 3) == 0 && t > 0.5f && t < 4.3f && Glyphs.cats) {
            float f = (t - 0.5f) / 3.8f;
            float size = clamp(h * 0.2f, 18, 28);
            float x = w + size - (w + 2 * size) * f;
            float y = h - size - 3 - Math.abs((float) Math.sin(t * 10)) * 4;
            r.g.emoji("walk", x * r.u, y * r.u, size * r.u);
        }
        r.g.restoreClip();
    }

    // ---- shared chrome -------------------------------------------------------------------------------------------

    private static final float RAD = 28;

    /** Dynamic (Material You) colours replace the weather tint of the card background, never the weather effects. */
    private static void applySkin(R r, Data d) {
        if (d == null || d.youTop == 0) return;
        r.skin = new Mood(d.youTop, d.youBottom, d.youTop);
        r.pastelTop = d.youP0;
        r.pastelBottom = d.youP1;
    }

    /** See-through "clear" only exists in dark mode; in light mode it becomes a light frosted glass. */
    private static float fillFor(Data d, boolean dark) {
        if (d == null) return 1f;
        if (d.transparentDark && !dark) return 0.5f;
        return d.bgAlpha;
    }

    private static int fade(int argb, float f) {
        return ((Math.round(((argb >>> 24) & 255) * f)) << 24) | (argb & 0xFFFFFF);
    }

    private static void base(R r, Mood m) {
        if (r.skin != null) m = r.skin;
        float rad = RAD;
        if (r.clear) {
            // Transparent variant: no fill at all, just a faint edge so the wallpaper shows through.
            r.g.strokeRoundRect(0.5f * r.u, 0.5f * r.u, (r.w - 0.5f) * r.u, (r.h - 0.5f) * r.u, rad * r.u, 1f * r.u, 0x29FFFFFF);
            return;
        }
        int top, bottom;
        if (r.dark) {
            // AMOLED: a faint tint of the weather that falls to pure black.
            top = alpha(mix(m.top, 0xFF000000, 0.62f), 0xF2);
            bottom = 0xFF000000;
        } else {
            // Material tonal surface: almost flat, a hint of depth.
            top = alpha(m.top, 0xFF);
            bottom = alpha(m.bottom, 0xFF);
        }
        r.g.fillRoundRectGradient(0, 0, r.w * r.u, r.h * r.u, rad * r.u, fade(top, r.fill), fade(bottom, r.fill));
        if (r.dark) {
            r.g.strokeRoundRect(0.5f * r.u, 0.5f * r.u, (r.w - 0.5f) * r.u, (r.h - 0.5f) * r.u, rad * r.u, 1f * r.u, 0x1FFFFFFF);
        }
    }

    private static void hiLo(R r, float x, float y, float cell, double hi, double lo, Units u, int align) {
        String a = (Double.isNaN(hi) ? "--" : String.valueOf(u.temp(hi)));
        String b = (Double.isNaN(lo) ? "--" : String.valueOf(u.temp(lo)));
        String up = "↑", dn = "↓";
        float gap = 6 * Math.max(1, Math.round(cell * r.u)) / r.u * 0.9f;
        float wa = r.pixW(a, cell), wu = r.pixW(up, cell), wb = r.pixW(b, cell), wd = r.pixW(dn, cell);
        float total = wa + cell + wu + gap + wb + cell + wd;
        float cx = align == Gfx.RIGHT ? x - total : align == Gfx.CENTER ? x - total / 2 : x;
        r.pix(a, cx, y, cell, Gfx.LEFT, WHITE);
        cx += wa + cell;
        r.pix(up, cx, y, cell, Gfx.LEFT, HI);
        cx += wu + gap;
        r.pix(b, cx, y, cell, Gfx.LEFT, WHITE);
        cx += wb + cell;
        r.pix(dn, cx, y, cell, Gfx.LEFT, LO);
    }

    // ---- NOW (2x2) -----------------------------------------------------------------------------------------------

    /** A place name as a block: it wraps and shrinks (down to 8.5) until it fits [maxW] x [maxH]; returns the height used. */
    private static float placeBlock(R r, String name, float x, float top, float maxW, float maxH, float size, int font, int color) {
        float fs = size;
        java.util.List<String> lines = r.wrap(name, fs, font, maxW, 6);
        while (fs > 8.5f && lines.size() * (fs + 2.2f) > maxH) {
            fs -= 0.5f;
            lines = r.wrap(name, fs, font, maxW, 6);
        }
        int maxLines = Math.max(1, (int) (maxH / (fs + 2.2f)));
        if (lines.size() > maxLines) lines = r.wrap(name, fs, font, maxW, maxLines);
        for (int i = 0; i < lines.size(); i++) r.text(lines.get(i), x, top + fs - 1 + i * (fs + 2.2f), fs, font, Gfx.LEFT, color);
        return lines.size() * (fs + 2.2f);
    }

    private static void now(R r, Data d) {
        float w = r.w, h = r.h;
        float pad = clamp(w * 0.1f, 10, 16);
        Weather.Now n = d.weather.now(d.nowSec);
        Units u = d.units;
        float isz = clamp(w * 0.26f, 22, 40);
        float real = r.icon(Reaction.now(d.weather, n, d.nowSec), w - pad - isz, pad - 3, isz);
        float cell = 1.5f;
        float pixTop = h - pad - r.pixH(cell);
        hiLo(r, pad, pixTop, cell, d.weather.todayMax(d.nowSec), d.weather.todayMin(d.nowSec), u, Gfx.LEFT);
        float condBase = pixTop - 7;
        r.text(r.fit(Wmo.label(n.code), 12, Gfx.FONT_REGULAR, w - 2 * pad), pad, condBase, 12, Gfx.FONT_REGULAR, Gfx.LEFT, T2);
        float ts = clamp(h * 0.35f, 28, 48);
        r.text(u.t(n.temp), pad - 1, condBase - 17, ts, Gfx.FONT_BOLD, Gfx.LEFT, WHITE);

        // The whole place name: it wraps beside the icon and shrinks a little until it fits the room above the temperature.
        placeBlock(r, d.place.shortName(), pad, pad, w - 2 * pad - real - 4, (condBase - 17 - ts * 0.74f) - pad - 3, 12, Gfx.FONT_MEDIUM, T2);
    }

    // ---- MODERN CARDS: line charts, big number, classic (Pixel / Material look) --------------------------------


    // ---- CLOCKS ---------------------------------------------------------------------------------------------------

    private static final String[] MONTHS = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};

    /** {hour 0-23, minute, second} on the phone's clock. */
    private static int[] hms(Data d, int off) {
        long local = d.nowSec + off;
        int sod = (int) (((local % 86400L) + 86400L) % 86400L);
        return new int[]{sod / 3600, (sod % 3600) / 60, sod % 60};
    }

    static String dateText(Data d, int off) {
        long local = d.nowSec + off;
        int[] c = Fmt.civil(Math.floorDiv(local, 86400L));
        return DAY_NAMES[Fmt.dow(d.nowSec, off)] + ", " + c[2] + " " + MONTHS[c[1] - 1];
    }

    private static String hourText(int h24, boolean is24) {
        return is24 ? (h24 < 10 ? "0" + h24 : String.valueOf(h24)) : String.valueOf(h24 % 12 == 0 ? 12 : h24 % 12);
    }

    private static String minText(int m) {
        return m < 10 ? "0" + m : String.valueOf(m);
    }


    // ---- sky clock ----

    // ---- cat schedule clock ----


    // ---- NOW TALL (2x3, 2x4) -------------------------------------------------------------------------------------

    // ---- HOURLY TALL (2x3, 2x4) ----------------------------------------------------------------------------------

    /** The first wording that fits on one line; if none do, the last one, ellipsised. */
    private static String pick(R r, float size, int font, float maxW, String... options) {
        for (String o : options) {
            if (o != null && r.tw(o, size, font) <= maxW) return o;
        }
        return r.fit(options[options.length - 1], size, font, maxW);
    }

    /** First two words of a short wording, for the tightest strips. */
    private static String tiny(String s) {
        if (s == null) return null;
        String[] w = s.split(" ");
        return w.length <= 2 ? s : w[0] + " " + w[1];
    }

    /** Greedy word wrap; once maxLines is reached the remainder is squeezed into the last line and ellipsised. */
    private static java.util.List<String> wrap(R r, String s, float size, int font, float maxW, int maxLines) {
        java.util.ArrayList<String> out = new java.util.ArrayList<String>();
        String[] words = s.split(" ");
        String line = "";
        for (int i = 0; i < words.length; i++) {
            String tryLine = line.length() == 0 ? words[i] : line + " " + words[i];
            if (line.length() == 0 || r.tw(tryLine, size, font) <= maxW) {
                line = tryLine;
            } else if (out.size() == maxLines - 1) {
                StringBuilder rest = new StringBuilder(line);
                for (int k = i; k < words.length; k++) rest.append(' ').append(words[k]);
                line = rest.toString();
                break;
            } else {
                out.add(line);
                line = words[i];
            }
        }
        if (line.length() > 0) out.add(r.fit(line, size, font, maxW));
        return out;
    }

    // ---- FORECAST (4x3) ------------------------------------------------------------------------------------------

    private static final String[] DAY_NAMES = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};

    private static int mix(int a, int b, float f) {
        f = clamp(f, 0, 1);
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return 0xFF000000 | (Math.round(ar + (br - ar) * f) << 16) | (Math.round(ag + (bg - ag) * f) << 8) | Math.round(ab + (bb - ab) * f);
    }

    // ---- LOCATION (2x2 / 4x2) ------------------------------------------------------------------------------------

    // ---- MOON, UV_SAFE, OUTFIT, RECAP ----------------------------------------------------------------------------


    private static String describeExtra(int kind, Data d) {
        if (kind == MOON && d != null) {
            Moon.Phase p = Moon.at(d.nowSec);
            return "Moon: " + p.name + ", " + Moon.percent(p) + " percent lit. " + Moon.next(p) + ".";
        }
        if (d == null || !d.ready()) return "Purrcast. Tap to set up.";
        if (kind == UV_SAFE) {
            UvPlan.Plan p = UvPlan.today(d.weather, d.nowSec);
            return "UV today: " + UvPlan.headline(p, d.units, d.weather.utcOffset, d.nowSec) + ". " + UvPlan.detail(p);
        }
        if (kind == OUTFIT) {
            Outfit.Pick o = Outfit.today(d.weather, d.units, d.nowSec);
            return "What to wear: " + o.title + ". " + o.detail;
        }
        return d.recap != null && d.recap.usable() ? "Weekly recap: " + d.recap.headline() + ". " + d.recap.summary(d.units) : "Weekly recap is loading.";
    }

    // ---- HEADS-UP (4x1) ------------------------------------------------------------------------------------------

    /** Alert rows used on the in-app alerts list (same look as the heads-up widget, one per insight). */
    public static void renderInsight(Gfx g, Insights.Insight in, float wDp, float hDp, float u, boolean dark, Data d) {
        R r = new R(g, u, wDp, hDp, dark, d != null && d.transparentDark);
        r.fill = fillFor(d, dark);
        r.shade = r.clear || r.fill < 0.95f;
        applySkin(r, d);
        r.t = d == null ? -1 : d.anim;
        base(r, mood(d));
        fx(r, mood(d), d);
        float h = hDp, w = wDp;
        int stripe = in.sev == Insights.WARNING ? 0xFFFF5A5F : in.sev == Insights.NOTICE ? 0xFFFFB020 : 0xFF4DD0E1;
        if (in.sev == Insights.WARNING) r.rect(0, 0, w, h, RAD, 0x14FF5A5F);
        r.rect(7, h * 0.18f, 11, h * 0.82f, 2f, stripe);
        float isz = 30;
        float real = r.iconSize(isz);
        r.icon(in.icon, 18, (h - real) / 2, isz);
        float tx = 18 + real + 10;
        float maxW = w - tx - 14;
        r.text(pick(r, 14, Gfx.FONT_BOLD, maxW, in.title, in.shortTitle, tiny(in.shortTitle)), tx, h / 2 - 1, 14, Gfx.FONT_BOLD, Gfx.LEFT, WHITE);
        r.text(pick(r, 11, Gfx.FONT_REGULAR, maxW, in.detail, in.shortDetail), tx, h / 2 + 15, 11, Gfx.FONT_REGULAR, Gfx.LEFT, T2);
    }
}
