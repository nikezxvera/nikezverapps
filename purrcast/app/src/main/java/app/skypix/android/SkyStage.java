package app.skypix.android;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

import app.skypix.core.Moon;
import app.skypix.core.Shove;
import app.skypix.core.SkyScene;
import app.skypix.core.SkyScene.Kind;

/**
 * The picture on the sky card: three flat bands of sky, the weather, a clock standing on a shelf, and the cat that pushes old
 * digits off it. Drawn on a grid where the card is 358 wide; {@link #wide} and {@link #drop} are the extra room on wider phones
 * and under larger text. The words are real text views on top of it.
 */
final class SkyStage extends View {
    static final int WHITE = 0xFFFFFFFF, WALL = 0xFF0D0D0F, PAPER = 0xFFF4F4F6;
    private static final int INK = 0xFF000200, TEAL = 0xFF3DF5D0, TEAL_DIM = 0xFF1FBFA0;
    private static final int OPEN = 0, SHUT = 1, WIDE = 2, WINK = 3, BORED = 4, PLAIN = 0, PANT = 1, YAWN = 2;
    private static final float[] STARS = {214, 24, 1.3f, 238, 78, 1.7f, 206, 112, 1.1f, 342, 128, 1.5f, 226, 160, 1.6f, 318, 156, 1.2f, 284, 176, 1.8f, 150, 26, 1.2f, 186, 150, 1.3f, 348, 34, 1.2f, 336, 206, 1.4f, 262, 142, 1.2f, 346, 268, 1.3f, 316, 292, 1.1f};
    private static final String[] CAPS = {
            "M-18 217Q-20 208-11 208Q-7 201 1 204Q9 200 12 207Q21 207 18 217Q13 221 8 217Q3 223-3 217Q-9 221-18 217Z", "M-18 217Q-9 221-3 217Q3 223 8 217Q13 221 18 217",
            "M-18 217Q-21 209-12 207Q-4 202 3 206Q10 203 14 208Q20 210 18 217Q11 222 4 217Q-3 220-9 217Q-14 220-18 217Z", "M-18 217Q-14 220-9 217Q-3 220 4 217Q11 222 18 217",
            "M-17 217Q-20 208-10 207Q-2 201 5 205Q14 203 16 210Q20 213 17 217Q12 220 6 217Q0 223-6 217Q-12 221-17 217Z", "M-17 217Q-12 221-6 217Q0 223 6 217Q12 220 17 217"};

    interface Told { void worthIt(boolean on); void minute(); }

    private final Told told;
    private final Art art = new Art();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), num = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF box = new RectF();

    // what to show
    private Kind kind;
    private boolean festive, hat, cats = true, h24, ready;
    private int offset;
    private float sun = .42f, moon;
    private int[] from = SkyScene.bands(Kind.NIGHT), to = from;
    private long turned;
    /** Card units: scale, extra width, extra height above the shelf, and how far the words reach. */
    float k = 1, wide, drop, words = 142;

    // the clock and the cat
    private final String[] digits = {"", "", ":", "", ""};
    private final boolean[] used = {false, true, true, true, true};
    private Shove shove;
    private long began;
    private boolean swapped, rage, moving, shown;
    private final boolean[] puffed = new boolean[5];
    private final long[] taps = new long[5];
    private long last;
    private float gx, gy, tx, ty;
    private long look, blink;

    // falling things
    private static final int DROPS = 72;
    private final float[] dropY = new float[DROPS], flakeY = new float[60];
    private final float[] sx = new float[24], sy = new float[24], sl = new float[24];
    private final float[] px = new float[30], py = new float[30], vx = new float[30], vy = new float[30], pl = new float[30];
    private int splash, puff;
    private float bolt, boltAt = 900, jolt;

    private final Runnable minute = new Runnable() {
        @Override public void run() {
            if (!shown) return;
            settle();
            invalidate();
            waitForMinute();
        }
    };
    private final Runnable hello = new Runnable() { @Override public void run() { if (moving && shove == null) push(4, false); } };
    private boolean greeted;

    SkyStage(Context c, Told t) {
        super(c);
        told = t;
        num.setTypeface(Kit.display(c));
        num.setTextSize(50);
        num.setTextAlign(Paint.Align.CENTER);
        num.setSubpixelText(true);
        java.util.Random r = new java.util.Random(7);   // no rows, and the same still picture every time
        for (int i = 0; i < DROPS; i++) dropY[i] = r.nextInt(330);
        for (int i = 0; i < flakeY.length; i++) flakeY[i] = r.nextInt(300);
        settle();
    }

    /** {@code zone} is the clock's seconds east of UTC, or {@link Integer#MIN_VALUE} for the phone's own time. */
    void set(Kind kind, float sun, boolean festive, boolean hat, boolean cats, boolean h24, int zone, long nowSec) {
        this.sun = sun;
        moon = (float) Moon.at(nowSec).fraction;
        this.festive = festive;
        this.hat = hat;
        this.cats = cats;
        if (this.kind != kind) {
            if (this.kind != null && !Motion.off(getContext())) {
                int[] at = new int[3];
                for (int i = 0; i < 3; i++) at[i] = band(i);
                from = at;
                turned = SystemClock.uptimeMillis();
            } else turned = 0;
            to = SkyScene.bands(kind);
            this.kind = kind;
            boltAt = 900;
            bolt = 0;
        }
        boolean clock = this.h24 != h24 || offset != zone || !ready;
        this.h24 = h24;
        offset = zone;
        ready = true;
        if (clock) { shove = null; settle(); }
        invalidate();
    }

    static int zone(int offset, long ms) { return offset == Integer.MIN_VALUE ? java.util.TimeZone.getDefault().getOffset(ms) / 1000 : offset; }

    private String[] time(long ms) { return SkyScene.clock(ms / 1000, zone(offset, ms), h24); }

    private void settle() { put(time(System.currentTimeMillis())); }

    private void put(String[] s) {
        boolean changed = false;
        for (int i = 0; i < 5; i++) {
            changed |= !digits[i].equals(s[i]);
            digits[i] = s[i];
            used[i] = s[i].length() > 0;
        }
        if (changed && ready) told.minute();
    }

    void run(boolean on) {
        shown = on;
        moving = on && !Motion.off(getContext());
        removeCallbacks(minute);
        removeCallbacks(hello);
        last = 0;
        if (shove != null) finish();
        if (!on) return;
        settle();
        if (!moving) waitForMinute();
        else if (!greeted) {
            greeted = true;
            postDelayed(hello, 1500);
        }
        invalidate();
    }

    private void waitForMinute() { postDelayed(minute, 60050 - System.currentTimeMillis() % 60000); }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(minute);
        removeCallbacks(hello);
    }

    /** One tap and the minute goes over the edge; five quick ones and the whole clock does. */
    void pet() {
        if (!moving) return;
        long now = SystemClock.uptimeMillis();
        System.arraycopy(taps, 1, taps, 0, 4);
        taps[4] = now;
        if (taps[0] > 0 && now - taps[0] < 2600) {
            java.util.Arrays.fill(taps, 0);
            rage = true;
        }
        if (shove == null) push(rage ? 0 : 4, rage);
    }

    private void push(int first, boolean mad) {
        if (first == 0 && !used[0]) first = 1;
        shove = new Shove(first, wide, rest(), cats, mad && cats);
        rage = false;
        began = SystemClock.uptimeMillis();
        swapped = false;
        java.util.Arrays.fill(puffed, false);
        invalidate();
    }

    private void finish() {
        if (shove != null && shove.rage) told.worthIt(false);
        shove = null;
        rage = false;
        settle();
    }

    private float rest() {
        if (kind == null) return 0;
        switch (kind) {
            case SUNRISE: return -9;
            case HOT: case STORM: return 3;
            case OVERCAST: case FOG: return 4;
            default: return 0;
        }
    }

    private int band(int i) {
        float t = turned == 0 ? 1 : Math.min(1, (SystemClock.uptimeMillis() - turned) / 420f);
        return t >= 1 ? to[i] : Ui.mixColor(from[i], to[i], Motion.EASE.getInterpolation(t));
    }

    private static float sin(double v) { return (float) Math.sin(v); }

    // ---- one frame ----

    @Override protected void onDraw(Canvas c) {
        if (kind == null) return;
        long now = SystemClock.uptimeMillis();
        float dt = moving && last > 0 ? Math.min(50, now - last) : 0;
        last = now;
        float t = moving ? now % 36000000 : 0;
        if (moving && shove == null) {
            // the cat starts early, so that the new digit stands there when the minute turns
            String[] next = time(System.currentTimeMillis() + Shove.LEAD);
            for (int i = 0; i < 5; i++) if (!next[i].equals(digits[i])) { push(i, false); break; }
        }
        Shove s = shove;
        if (s != null) {
            float at = now - began;
            s.at(at, used);
            if (s.landed && !swapped) {
                swapped = true;
                String[] real = time(System.currentTimeMillis());
                // the minute it was started for, unless the clock has moved on
                put(real);
                s.at(at, used);
            }
            if (s.rage && s.smug) told.worthIt(true);
            else if (s.rage && s.landed) told.worthIt(false);
            if (s.done) {
                shove = s = null;
                if (rage) push(0, true);
                s = shove;
                if (s != null) s.at(0, used);
            }
        }
        gaze(now, s == null || s.home);

        c.save();
        c.scale(k, k);
        float w = getWidth() / k, h = getHeight() / k;
        p.setStyle(Paint.Style.FILL);
        p.setColor(band(0));
        c.drawRect(0, 0, w, 116 + drop * .5f, p);
        p.setColor(band(1));
        c.drawRect(0, 116 + drop * .5f, w, 206 + drop, p);
        p.setColor(band(2));
        c.drawRect(0, 206 + drop, w, h, p);
        sky(c, t);
        weather(c, t, dt, w, s);
        c.translate(0, drop);
        shelf(c, t, s, h - drop, w);
        puffs(c, dt, s, now);
        c.restore();

        boolean fast = shove != null || now - turned < 420;
        if (moving) { if (fast) postInvalidateOnAnimation(); else postInvalidateDelayed(33); }
        else if (now - turned < 420) postInvalidateOnAnimation();
    }

    private void gaze(long now, boolean own) {
        gx += (tx - gx) * .18f;
        gy += (ty - gy) * .18f;
        if (!own) { tx = ty = 0; return; }
        if (!moving) { gx = gy = tx = ty = 0; return; }
        if (now < look) return;
        look = now + 1700 + now % 1300;
        int i = (int) (now / 1000 % 4);
        tx = i == 0 || i == 2 ? 5 : i == 3 ? -3 : 0;
        ty = i == 0 ? -4 : i == 2 ? 1 : 0;
        if (now % 2 == 1) blink = now;
    }

    // ---- behind the clock ----

    private void sky(Canvas c, float t) {
        float o = wide;
        if (kind == Kind.NIGHT) {
            for (int i = 0; i < STARS.length; i += 3) {
                p.setColor(Art.alpha(WHITE, i % 12 == 0 && t > 0 ? .45f + .55f * Math.abs(sin(t / 900 + i / 3)) : .85f));
                c.drawCircle(STARS[i] + (STARS[i] > 180 ? o : 0), STARS[i + 1] + (STARS[i + 1] > 140 ? drop : 0), STARS[i + 2], p);
            }
            float mx = 302 + o, my = 74, r = 30, e = (float) Math.cos(moon * 2 * Math.PI);
            boolean waxing = moon < .5f;
            p.setColor(0xFF2C3870);
            c.drawCircle(mx, my, r, p);
            path.rewind();
            path.addArc(mx - r, my - r, mx + r, my + r, -90, waxing ? 180 : -180);
            float er = Math.max(.1f, Math.abs(e) * r);
            path.arcTo(mx - er, my - r, mx + er, my + r, 90, e > 0 == waxing ? -180 : 180, false);
            path.close();
            p.setColor(0xFFF4F1DC);
            c.drawPath(path, p);
            if (Math.abs(moon - .5f) < .3f) {
                p.setColor(0xFFDCD7B8);
                // only on the lit part
                c.save();
                c.clipPath(path);
                c.drawCircle(mx - 10, my - 8, 6, p);
                c.drawCircle(mx + 9, my + 5, 8, p);
                c.drawCircle(mx - 6, my + 13, 4, p);
                c.restore();
            }
        } else if (kind == Kind.NIGHT_CLOUDY) {
            cloud(c, 262 + o + 10 * sin(t / 3000), 60, 1.25f, 0xFF24306A);
            cloud(c, 226 + o + 12 * sin(t / 4300 + 1), 116, 1.1f, 0xFF2C3870);
            cloud(c, 284 + o + 9 * sin(t / 6000 + 2), 164, 1, 0xFF283468);
        } else if (kind == Kind.CLEAR || kind == Kind.HOT || kind == Kind.HAZE || kind == Kind.SUNRISE || kind == Kind.SUNSET) {
            float a = sin(Math.PI * sun), x = 326 + o - 30 * a, y = 222 - 154 * a + drop * (1 - a) + 1.5f * sin(t / 1400);
            if (kind == Kind.HOT) {
                path.rewind();
                for (int i = 0; i < 24; i++) {
                    double q = i / 24.0 * 2 * Math.PI + t / 6000;
                    float rr = i % 2 == 1 ? 42 : 52 + 2 * sin(t / 500), ax = x + (float) Math.cos(q) * rr, ay = y + (float) Math.sin(q) * rr;
                    if (i == 0) path.moveTo(ax, ay);
                    else path.lineTo(ax, ay);
                }
                path.close();
                p.setColor(0xFFA8480A);
                c.drawPath(path, p);
            }
            p.setColor(kind == Kind.HAZE ? 0xFFC98A3C : kind == Kind.SUNSET || kind == Kind.SUNRISE ? 0xFFFF9B4A : 0xFFFFC022);
            c.drawCircle(x, y, kind == Kind.HOT ? 34 : 28, p);
        }
        if (kind == Kind.CLEAR) cloud(c, 262 + o + 12 * sin(t / 4500), 132, .8f, 0xFF2E66B4);
        if (kind == Kind.SUNSET) cloud(c, 238 + o + 8 * sin(t / 5000), 92, .85f, 0xFF8E3A66);
        if (kind == Kind.SUNRISE) cloud(c, 236 + o + 8 * sin(t / 5000), 84, .85f, 0xFF8E4676);
        if (kind == Kind.SNOW) cloud(c, 236 + o + 7 * sin(t / 3800), 52, 1.35f, 0xFF5E7C9E);
        if (kind == Kind.RAIN) cloud(c, 240 + o + 6 * sin(t / 3800), 50, 1.35f, 0xFF48688A);
        if (kind == Kind.STORM) cloud(c, 240 + o + 6 * sin(t / 3800), 50, 1.35f, 0xFF4B4878);
        if (kind == Kind.OVERCAST) {
            cloud(c, 262 + o + 10 * sin(t / 3000), 60, 1.25f, 0xFF5C7189);
            cloud(c, 226 + o + 12 * sin(t / 4300 + 1), 116, 1.1f, 0xFF6B8099);
            cloud(c, 284 + o + 9 * sin(t / 6000 + 2), 164, 1, 0xFF53687F);
        }
        if (kind == Kind.HAZE || kind == Kind.FOG) {
            p.setColor(kind == Kind.HAZE ? 0xFF7A6745 : 0xFF5C7189);
            float go = t / 60 % 420;
            for (int n = -1; n < 3; n++) {
                bar(c, go + n * 420, 214 + drop, 230, 12);
                bar(c, -go + n * 420 + 90, 240 + drop, 230, 9);
            }
            bar(c, 236 + o + 8 * sin(t / 1900), 104, 140, 9);
            bar(c, 256 + o - 8 * sin(t / 2300), 146, 120, 9);
            if (kind == Kind.FOG) bar(c, 246 + o + 7 * sin(t / 2700), 62, 130, 10);
        }
    }

    private void bar(Canvas c, float x, float y, float w, float h) { c.drawRoundRect(x, y, x + w, y + h, h / 2, h / 2, p); }

    private void cloud(Canvas c, float x, float y, float s, int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawCircle(x, y, 17 * s, p);
        c.drawCircle(x + 24 * s, y - 10 * s, 22 * s, p);
        c.drawCircle(x + 50 * s, y - 2 * s, 18 * s, p);
        c.drawRoundRect(x - 17 * s, y - 2 * s, x + 68 * s, y + 17 * s, 9 * s, 9 * s, p);
    }

    /** Rain bounces off the digits, the cat, his umbrella and the shelf; snow settles; lightning makes the clock jump. */
    private void weather(Canvas c, float t, float dt, float w, Shove s) {
        jolt = 0;
        if (kind == Kind.STORM) {
            boltAt -= dt;
            if (boltAt < 0) { boltAt = 5200 + t % 3000; bolt = 420; }
            if (bolt > 0) bolt -= dt;
            if (bolt > 340) jolt = 1;
            if (!moving || bolt > 300 || (bolt < 230 && bolt > 60)) {
                c.save();
                c.translate(wide, 0);
                art.on(c).fill("M286 66L262 128L280 126L264 190L308 110L288 112L310 66Z", 0xFFFFD34D);
                c.restore();
            }
        }
        float o = wide, catX = 54 + (s == null ? 0 : s.catX), catY = s == null ? rest() : s.catY;
        boolean own = s == null || s.home;
        if (kind == Kind.RAIN || kind == Kind.STORM) {
            int n = Math.min(DROPS, Math.round(44 * w / 358));
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(kind == Kind.RAIN ? 0xE69FD0FF : 0xE6A9B4F0);
            for (int i = 0; i < n; i++) {
                float x = i * 73.7f % w, floor = x < 300 + o ? 263 : 340;
                if (cats && Math.abs(x - catX) < 34) floor = 216 + catY;
                for (int q = 0; q < 5; q++) if (used[q] && Math.abs(Shove.X[q] + o + (s == null ? 0 : s.dx[q]) - x) < (q == 2 ? 5 : 13) && (s == null || (s.dy[q] == 0 && s.alpha[q] == 1))) floor = q == 2 ? 238 : 229;
                if (cats && kind == Kind.RAIN && own && x < 100) floor = 197 + Math.abs(x - 54) * .4f;
                floor += drop;
                float top = x < words ? 150 + drop : x > 226 + o ? 70 : 6;
                dropY[i] += dt * .46f * (.85f + i * 37 % 30 / 100f);
                if (dropY[i] > floor) {
                    if (floor < 320 + drop && dt > 0) {
                        sx[splash] = x;
                        sy[splash] = floor;
                        sl[splash] = 1;
                        splash = (splash + 1) % sl.length;
                    }
                    dropY[i] = top - x * 7 % 150;
                }
                if (dropY[i] > top + 12) c.drawLine(x, dropY[i], x + 2.5f, dropY[i] - 12, p);
            }
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFD6ECFF);
            for (int i = 0; i < sl.length; i++) {
                if (sl[i] <= 0) continue;
                sl[i] -= dt / 240;
                float q = 1 - Math.max(0, sl[i]), y = sy[i] - 7 * sin(q * Math.PI);
                c.drawCircle(sx[i] - 7 * q, y, 1.5f, p);
                c.drawCircle(sx[i] + 7 * q, y, 1.5f, p);
            }
        } else if (kind == Kind.SNOW || festive) {
            boolean deep = kind == Kind.SNOW;
            int n = deep ? Math.min(flakeY.length, Math.round(46 * w / 358)) : 14;
            p.setColor(0xD9FFFFFF);
            for (int i = 0; i < n; i++) {
                float x0 = deep ? i * 73.7f % (w - 2) : 214 + o + i * 53 % 140, x = x0 + 4 * sin(t / 1100 + x0);
                float lim = (x > 304 + o ? 324 : x > 172 + o || !deep ? 224 : 262) + drop, top = x < words ? 152 + drop : -4;
                flakeY[i] += (deep ? 20 + i % 5 * 6 : 13 + i % 4 * 4) * dt / 1000;
                if (flakeY[i] > lim) flakeY[i] = top;
                if (x > words - 4 || (deep && flakeY[i] > 152 + drop && Math.abs(x - catX) > 46)) c.drawCircle(x, flakeY[i], deep ? 1.6f + i % 4 * .6f : 1.4f + i % 3 * .6f, p);
            }
        }
    }

    // ---- the shelf ----

    private void shelf(Canvas c, float t, Shove s, float h, float w) {
        float o = wide;
        boolean snowy = festive || kind == Kind.SNOW, own = s == null || s.home, still = !moving;
        float sag = kind == Kind.HOT && s == null && !still ? 1 - .035f * (1 + sin(t / 900)) / 2 : 1;
        num.setColor(WHITE);
        for (int i = 0; i < 5; i++) {
            float alpha = s == null ? 1 : s.alpha[i];
            if (!used[i] || alpha <= 0) continue;
            // with animations off the cat has already moved the last digit to the very edge
            boolean teeter = still && i == 4 && cats;
            float dx = s == null ? teeter ? 8 : 0 : s.dx[i], rot = s == null ? teeter ? 6 : 0 : s.rot[i];
            c.save();
            c.rotate(rot, 300 + o, 264);
            c.translate(Shove.X[i] + o + dx, 264 + (s == null ? 0 : s.dy[i]) - jolt * (i % 2 == 1 ? 3 : 2));
            c.scale(1, (s == null ? 1 : s.squash[i]) * sag);
            num.setAlpha(Math.round(255 * alpha));
            c.drawText(digits[i], 0, 0, num);
            if (snowy && i != 2 && alpha >= 1) {
                c.translate(0, -176);
                c.scale(.66f, .66f);
                int q = i == 1 ? 2 : i == 3 ? 4 : 0;
                art.on(c).fill(CAPS[q], WHITE);
                art.line(CAPS[q + 1], 2.5f, 0xFF9DB4E8);
            }
            c.restore();
        }
        art.on(c);
        if (s != null && s.arm) {
            c.save();
            c.translate(s.armX, 0);
            art.line("M-26 244H2", 16, Art.FUR);
            art.line("M3 240h4M4 246h4", 2.5f, Art.TOES);
            c.restore();
        }
        if (cats) {
            if (kind == Kind.RAIN && own) {
                c.save();
                c.translate(0, 5);
                art.line("M54 188V262", 3, 0xFFB7BDC8);
                art.fill("M6 216C10 178 98 178 102 216Q94 209 86 216Q78 209 70 216Q62 209 54 216Q46 209 38 216Q30 209 22 216Q14 209 6 216Z", TEAL);
                art.fill("M38 216Q42 194 54 187.5Q66 194 70 216Q62 209 54 216Q46 209 38 216Z", TEAL_DIM);
                c.restore();
            }
            float breathe = s != null || still ? 0 : sin(t / (SkyScene.dark(kind) ? 900 : 700)) * (SkyScene.dark(kind) || kind == Kind.HOT ? 1.4f : .7f);
            if (kind == Kind.STORM && !still) breathe += .7f * sin(t / 28);
            c.save();
            c.translate(12 + (s == null ? 0 : s.catX), 203 + (s == null ? rest() : s.catY) + breathe);
            c.scale(.656f, .656f);
            face(c, s == null ? Shove.FACE_OWN : s.face, s != null && s.smug);
            c.restore();
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(WALL);
        c.drawRect(0, 270, 300 + o, h + 1, p);
        p.setColor(PAPER);
        c.drawRect(0, 264, 300 + o, 270, p);
        if (festive) lights(c, t, o);
        if (cats && own) {
            p.setColor(Art.FUR);
            c.drawRoundRect(26, 258, 43, 272, 7, 7, p);
            c.drawRoundRect(65, 258, 82, 272, 7, 7, p);
            art.line("M32 265v5M37 265v5M71 265v5M76 265v5", 2, Art.TOES);
            if (kind == Kind.HOT) {
                art.fill("M46 262H62V277a8 8 0 0 1-16 0z", 0xFFEF7F9D);
                art.line("M54 264V275", 2, 0xFFC95C7B);
            }
        }
    }

    private void lights(Canvas c, float t, float o) {
        int n = Math.round((300 + o) / 50);
        float step = (300 + o) / n;
        path.rewind();
        path.moveTo(0, 271);
        for (int i = 0; i < n; i++) path.quadTo(step * (i + .5f), 284, step * (i + 1), 271);
        art.line(path, 1.5f, 0xFF5B6472);
        int on = (int) (t / 900) % 2;
        for (int i = 0; i < n; i++) art.dot(step * (i + .5f), 281, 4.2f, Art.alpha(i % 2 == 0 ? 0xFFFF6B6B : WHITE, !moving || i % 2 == on ? 1 : .45f));
    }

    private void face(Canvas c, int act, boolean smug) {
        boolean dark = SkyScene.dark(kind);
        int eyes, mouth = PLAIN;
        if (act == Shove.FACE_AWAKE) { eyes = dark ? WINK : OPEN; if (kind == Kind.HOT) mouth = PANT; }
        else if (act == Shove.FACE_STARE) eyes = BORED;
        else if (act == Shove.FACE_SMUG) eyes = SHUT;
        else {
            eyes = dark || kind == Kind.HOT ? SHUT : kind == Kind.STORM ? WIDE : kind == Kind.OVERCAST || kind == Kind.FOG || kind == Kind.HAZE ? BORED : OPEN;
            mouth = kind == Kind.HOT ? PANT : kind == Kind.SUNRISE ? YAWN : PLAIN;
        }
        art.on(c).head();
        if (eyes == OPEN) {
            float b = Math.abs(SystemClock.uptimeMillis() - blink - 90) / 90f, lid = moving ? Math.max(.1f, Math.min(1, b)) : 1;
            art.oval(41 + gx, 66 + gy, 7.4f, 9 * lid, INK);
            art.oval(88.5f + gx, 66 + gy, 7.4f, 9 * lid, INK);
            if (lid > .5f) {
                art.dot(38.5f + gx, 62.5f + gy, 2.3f, WHITE);
                art.dot(86 + gx, 62.5f + gy, 2.3f, WHITE);
            }
        } else if (eyes == WIDE) {
            art.dot(41, 65, 13, WHITE);
            art.dot(88.5f, 65, 13, WHITE);
            art.dot(41, 65, 4, INK);
            art.dot(88.5f, 65, 4, INK);
        } else if (eyes == SHUT) art.line("M31 65Q41 74 51 65M78.5 65Q88.5 74 98.5 65", 4.5f, INK);
        else if (eyes == WINK) {
            art.line("M31 65Q41 74 51 65", 4.5f, INK);
            art.oval(88.5f, 65, 7.4f, 8, INK);
            art.dot(86, 62, 2.3f, WHITE);
        } else {
            art.fill("M33 64A8.5 8.5 0 0 0 49.5 64ZM80.5 64A8.5 8.5 0 0 0 97 64Z", INK);
            art.line("M30 63.5H52M77.5 63.5H99.5", 4, INK);
        }
        art.nose(INK);
        if (kind == Kind.HAZE) {
            art.line("M16 78L38 82M112 78L90 82", 3, 0xFFE8ECF2);
            art.fill("M36 78Q64 68 92 78L88 104Q64 116 40 104Z", 0xFFE8ECF2);
            art.line("M42 87H86M43 95H85", 2.5f, 0xFFAEB6C4);
        } else if (mouth == PLAIN) art.line("M45 87Q55 98 64.2 88Q73 98 83 87", 4.4f, INK);
        else if (mouth == PANT) {
            art.fill("M45 86Q64 94 83 86Q82 101 64 101Q46 101 45 86Z", 0xFF5A2222);
            art.fill("M55 95Q64 90 73 95V105Q64 113 55 105Z", 0xFFEF7F9D);
        } else {
            art.oval(64, 94, 11, 9, 0xFF5A2222);
            art.oval(64, 99, 7, 4, 0xFFEF7F9D);
        }
        if (kind == Kind.HOT) art.fill("M13 34q8 12 8 18a8 8 0 0 1-16 0q0-6 8-18z", 0xFF7FD3FF);
        if (kind == Kind.SNOW && !hat) {
            art.line("M15 66Q18 6 64 8Q110 6 113 66", 7, TEAL_DIM);
            art.dot(14, 70, 13, TEAL);
            art.dot(114, 70, 13, TEAL);
        }
        if (hat && kind != Kind.RAIN) {
            art.fill("M26 38C28 6 76-14 108 14C120 26 124 40 122 52L108 50C106 40 102 34 98 32L102 40Z", 0xFFE5484D);
            art.fill("M24 34Q64 14 104 32Q112 38 106 46Q64 28 26 48Q16 42 24 34Z", WHITE);
            art.dot(117, 55, 10, WHITE);
        }
    }

    /** A digit that wears snow loses it at the edge. */
    private void puffs(Canvas c, float dt, Shove s, long now) {
        if (s != null && (festive || kind == Kind.SNOW)) for (int i = s.first; i < 5; i++) {
            if (puffed[i] || i == 2 || !used[i] || now - began < s.fallsAt(i)) continue;
            puffed[i] = true;
            for (int n = 0; n < 6; n++) {
                px[puff] = 296 + wide + n * 4;
                py[puff] = 230;
                vx[puff] = (n - 1.5f) * .7f;
                vy[puff] = -1.2f - n % 3 * .5f;
                pl[puff] = 1;
                puff = (puff + 1) % pl.length;
            }
        }
        for (int i = 0; i < pl.length; i++) {
            if (pl[i] <= 0) continue;
            px[i] += vx[i] * dt / 16;
            py[i] += vy[i] * dt / 16;
            vy[i] += .09f * dt / 16;
            pl[i] -= dt / 800;
            p.setColor(Art.alpha(WHITE, pl[i]));
            c.drawCircle(px[i], py[i], 2.6f, p);
        }
    }
}
