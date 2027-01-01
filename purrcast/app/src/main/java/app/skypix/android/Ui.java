package app.skypix.android;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.skypix.core.Cards;
import app.skypix.core.Gfx;
import app.skypix.core.Insights;

/** Small custom views so the app screen shares the widgets' pixel look. */
final class Ui {
    private Ui() {}

    /** Last non-fatal error, shown in the app footer so it can be reported instead of crashing. */
    static volatile String lastError;

    static void report(String where, Throwable t) {
        lastError = where + ": " + t;
        Diag.log("error", where + ": " + t);
        StackTraceElement[] st = t.getStackTrace();
        for (int i = 0; i < Math.min(4, st.length); i++) lastError += "\n  at " + st[i];
    }

    /** Uptime (ms) when the in-app 5 s weather animation started; 0 = never. */
    static volatile long animStartMs;

    static float animT() {
        if (animStartMs == 0) return -1;
        float t = (android.os.SystemClock.uptimeMillis() - animStartMs) / 1000f;
        return t < 5f ? t : -1;
    }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static boolean isDark(Context c) {
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    /** One widget design drawn at full width. */
    static final class CardView extends View {
        private final int kind;
        private final float heightDp;
        private final Insights.Insight insight;
        private Cards.Data data;

        CardView(Context c, int kind, float heightDp, Insights.Insight insight, Cards.Data data) {
            super(c);
            this.kind = kind;
            this.heightDp = heightDp;
            this.insight = insight;
            this.data = data;
            setContentDescription(insight != null ? insight.title + ". " + insight.detail : Cards.describe(kind, data));
        }

        @Override
        protected void onMeasure(int wSpec, int hSpec) {
            setMeasuredDimension(MeasureSpec.getSize(wSpec), dp(getContext(), heightDp));
        }

        private AndroidGfx pen;
        private final android.graphics.Rect seen = new android.graphics.Rect();

        void set(Cards.Data d) {
            data = d;
            setContentDescription(insight != null ? insight.title + ". " + insight.detail : Cards.describe(kind, d));
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float u = getResources().getDisplayMetrics().density;
            if (pen == null) pen = new AndroidGfx(canvas).ownFonts(getContext());
            AndroidGfx g = pen.on(canvas);
            float w = getWidth() / u, h = getHeight() / u;
            float t = getGlobalVisibleRect(seen) ? animT() : -1;   // a card you cannot see does not move
            try {
                if (data == null) return;
                data.anim = t;
                if (insight != null) Cards.renderInsight(g, insight, w, h, u, isDark(getContext()), data);
                else {
                    // on the page every card keeps its sky, like the cards above it; see-through and black are for the home screen
                    boolean through = data.transparentDark;
                    float solid = data.bgAlpha;
                    data.transparentDark = false;
                    data.bgAlpha = 1;
                    try {
                        Cards.render(g, kind, w, h, u, false, data);
                    } finally {
                        data.transparentDark = through;
                        data.bgAlpha = solid;
                    }
                }
            } catch (Throwable e) {
                report("draw card " + kind, e);
                return;
            }
            if (t >= 0) postInvalidateDelayed(33);
        }
    }

    // ---- Material 3 palette (Pixel look; dark is AMOLED) ------------------------------------------------------------

    /** Material You: take the palette from the wallpaper (Android 12+, opt-in in Settings). */
    static boolean you(Context c) {
        return android.os.Build.VERSION.SDK_INT >= 31 && Store.materialYou(c);
    }

    private static int sys(Context c, int id, int fallback) {
        try {
            return c.getColor(id);
        } catch (Throwable t) {
            return fallback;
        }
    }

    static int bg(Context c) {
        if (you(c)) return isDark(c) ? 0xFF000000 : sys(c, android.R.color.system_neutral1_50, 0xFFF0F4F9);
        return isDark(c) ? 0xFF000000 : 0xFFF0F4F9;
    }
    static int container(Context c) {
        if (you(c)) return isDark(c) ? mixColor(sys(c, android.R.color.system_neutral1_900, 0xFF1B1B1F), 0xFF000000, 0.35f) : sys(c, android.R.color.system_neutral1_0, 0xFFFFFFFF);
        return isDark(c) ? 0xFF0D0D10 : 0xFFFFFFFF;
    }
    static int onSurface(Context c) {
        if (you(c)) return sys(c, isDark(c) ? android.R.color.system_neutral1_100 : android.R.color.system_neutral1_900, 0xFF1F1F1F);
        return isDark(c) ? 0xFFF4F4F6 : 0xFF1F1F1F;
    }
    static int onSurfaceVar(Context c) {
        if (you(c)) return sys(c, isDark(c) ? android.R.color.system_neutral2_200 : android.R.color.system_neutral2_700, 0xFF444746);
        return isDark(c) ? 0xFFAEAEB8 : 0xFF444746;
    }
    /** Card corner radius in dp (trio refresh: 28). */
    static final int CARD = 28;

    /** The trio's soft violet: streaks, the shield and the hero cat. Teal stays for actions. */
    static int violet(Context c) {
        return isDark(c) ? 0xFFB388FF : 0xFF5E35B1;
    }

    static int primary(Context c) {
        if (you(c)) return sys(c, isDark(c) ? android.R.color.system_accent1_200 : android.R.color.system_accent1_600, 0xFF0B57D0);
        return isDark(c) ? 0xFF3DF5D0 : 0xFF00574D;
    }
    static int onPrimary(Context c) {
        if (you(c)) return sys(c, isDark(c) ? android.R.color.system_accent1_800 : android.R.color.system_accent1_0, 0xFFFFFFFF);
        return isDark(c) ? 0xFF00110D : 0xFFFFFFFF;
    }
    static int primaryContainer(Context c) {
        if (you(c)) return sys(c, isDark(c) ? android.R.color.system_accent1_900 : android.R.color.system_accent1_100, 0xFFD3E3FD);
        return isDark(c) ? 0xFF0A4A3F : 0xFFB2F0E3;
    }
    static int onPrimaryContainer(Context c) {
        if (you(c)) return sys(c, isDark(c) ? android.R.color.system_accent1_100 : android.R.color.system_accent1_900, 0xFF041E49);
        return isDark(c) ? 0xFFBFFFF0 : 0xFF00201B;
    }
    static int tonal(Context c) {
        if (you(c)) return sys(c, isDark(c) ? android.R.color.system_accent2_800 : android.R.color.system_accent2_100, 0xFFD3E3FD);
        return isDark(c) ? 0xFF16312C : 0xFFB2F0E3;
    }
    static int onTonal(Context c) {
        if (you(c)) return sys(c, isDark(c) ? android.R.color.system_accent2_100 : android.R.color.system_accent2_900, 0xFF041E49);
        return isDark(c) ? 0xFFBFFFF0 : 0xFF00201B;
    }
    static int divider(Context c) {
        if (you(c)) return sys(c, isDark(c) ? android.R.color.system_neutral1_800 : android.R.color.system_neutral2_100, 0xFFE3E7EC);
        return isDark(c) ? 0xFF232329 : 0xFFDDE2E8;
    }
    static int outline(Context c) {
        if (you(c)) return sys(c, android.R.color.system_neutral2_500, 0xFF747775);
        return isDark(c) ? 0xFF8E918F : 0xFF747775;
    }

    static int mixColor(int a, int b, float f) {
        int r = Math.round(((a >> 16) & 255) * (1 - f) + ((b >> 16) & 255) * f);
        int g = Math.round(((a >> 8) & 255) * (1 - f) + ((b >> 8) & 255) * f);
        int bl = Math.round((a & 255) * (1 - f) + (b & 255) * f);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    // ---- Festive 2026 (docs/FESTIVE.md) -------------------------------------------------------------------------------

    /** Holly red, the decorative garnish: one 4dp card edge per screen. Never text, never in Doomsday Week. */
    static int holly(Context c) { return isDark(c) ? 0xFFFF6B6B : 0xFFB3261E; }
    /** Iron grey for Doomsday Week captions (7:1 or better on black and on white). */
    static int iron(Context c) { return isDark(c) ? 0xFFB7BDC8 : 0xFF4A5260; }

    /** A rounded card surface with a 4dp coloured edge down its left side (inside the corners). */
    static final class EdgeSurface extends android.graphics.drawable.GradientDrawable {
        private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float u, radius;
        private final android.graphics.Path clip = new android.graphics.Path();

        EdgeSurface(Context c, int fill, int edgeColor, float radiusDp) {
            u = c.getResources().getDisplayMetrics().density;
            radius = radiusDp * u;
            setCornerRadius(radius);
            setColor(fill);
            edge.setColor(edgeColor);
        }

        @Override
        public void draw(Canvas canvas) {
            super.draw(canvas);
            android.graphics.Rect b = getBounds();
            clip.reset();
            clip.addRoundRect(new android.graphics.RectF(b), radius, radius, android.graphics.Path.Direction.CW);
            canvas.save();
            canvas.clipPath(clip);
            canvas.drawRect(b.left, b.top, b.left + 4 * u, b.bottom, edge);
            canvas.restore();
        }
    }

    /** The festive card on Today: a small caps label, a headline and a second line. Text views, so it wraps at 200% font scale. */
    static final class FestiveCard extends LinearLayout {
        /** 2 Jan 2027: the seasonal card from {@link app.skypix.core.Occasion}: holly edge during a festival, the app's own accent between them. */
        FestiveCard(Context c, app.skypix.core.Occasion.Card o) {
            super(c);
            setOrientation(VERTICAL);
            int p = dp(c, 20);
            setPadding(p + dp(c, 4), dp(c, 16), p, dp(c, 18));
            setBackground(new EdgeSurface(c, container(c), o.festival ? holly(c) : primary(c), CARD));
            TextView l = Kit.mono(c, o.label, 13, primary(c));
            l.setTypeface(Kit.face(c, true));
            addView(l);
            TextView h = Kit.head(c, o.headline, 17, onSurface(c));
            h.setLineSpacing(0, 1.1f);
            LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
            hp.topMargin = dp(c, 6);
            addView(h, hp);
            if (o.sub.length() > 0) {
                TextView st = Kit.body(c, o.sub, 13, false, onSurfaceVar(c));
                st.setLineSpacing(0, 1.15f);
                LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
                sp.topMargin = dp(c, 4);
                addView(st, sp);
            }
        }

        FestiveCard(Context c, app.skypix.core.Festive.Info f, String nowLine, boolean showCaption) {
            super(c);
            setOrientation(VERTICAL);
            boolean doom = f.phase == app.skypix.core.Festive.Phase.DOOMSDAY;
            int p = dp(c, 20);
            setPadding(p + dp(c, 4), dp(c, 16), p, dp(c, 18));
            setBackground(new EdgeSurface(c, container(c), doom ? primary(c) : holly(c), CARD));
            String label = app.skypix.core.Festive.cardLabel(f);
            String cap = showCaption ? app.skypix.core.Festive.caption(f) : "";
            TextView l = Kit.mono(c, cap.length() > 0 ? label + "  \u00b7  " + cap : label, 13, doom ? iron(c) : primary(c));
            l.setTypeface(Kit.face(c, true));
            addView(l);
            TextView h = Kit.head(c, app.skypix.core.Festive.headline(f), 17, onSurface(c));
            h.setLineSpacing(0, 1.1f);
            LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
            hp.topMargin = dp(c, 6);
            addView(h, hp);
            String sub = app.skypix.core.Festive.sub(f, nowLine);
            if (sub.length() > 0) {
                TextView st = Kit.body(c, sub, 13, false, onSurfaceVar(c));
                st.setLineSpacing(0, 1.15f);
                LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
                sp.topMargin = dp(c, 4);
                addView(st, sp);
            }
        }
    }

    /** Falling snow: up to 24 flat dots drifting down, fading in and out at the ends. Draws nothing else, takes no touches, stops when off screen. */
    static final class Snow extends View {
        private static final int N = 24;
        private final float[] x0 = new float[N], size = new float[N], speed = new float[N], phase = new float[N], sway = new float[N];
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int rgb;
        /** False while the page scrolls or the app is not in front: the dots wait where they are. */
        private boolean falling = true;
        private float at;
        private long last;

        void fall(boolean on) {
            if (falling == on) return;
            falling = on;
            last = 0;
            if (on) invalidate();
        }

        Snow(Context c) {
            super(c);
            float u = c.getResources().getDisplayMetrics().density;
            java.util.Random r = new java.util.Random(2026);
            for (int i = 0; i < N; i++) {
                x0[i] = r.nextFloat();
                size[i] = (1.5f + r.nextFloat() * 2f) * u;
                speed[i] = 0.035f + r.nextFloat() * 0.05f;   // screens per second
                phase[i] = r.nextFloat();
                sway[i] = (6 + r.nextFloat() * 14) * u;
            }
            rgb = isDark(c) ? 0xFFFFFF : 0x8FA3C0;   // flat white on black; a cool grey-blue on the light theme so it stays visible
            setClickable(false);
            setFocusable(false);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            long now = android.os.SystemClock.uptimeMillis();
            if (last > 0) at += Math.min(100, now - last) / 1000f;
            last = now;
            float t = at;
            for (int i = 0; i < N; i++) {
                float f = (t * speed[i] + phase[i]) % 1f;
                float y = f * (h + 2 * size[i]) - size[i];
                float x = x0[i] * w + (float) Math.sin(t * 0.6f + phase[i] * 6.28f) * sway[i];
                float edge = Math.min(1f, Math.min(f, 1f - f) * 8f);   // opacity ramps in and out
                p.setColor(0xFF000000 | rgb);
                p.setAlpha((int) (200 * edge));
                canvas.drawCircle(x, y, size[i], p);
            }
            if (falling) postInvalidateDelayed(33);
        }
    }

    /** Easter egg: a few seconds of Noto cats raining down the screen. */
    static final class CatRain extends View {
        private static final String[] NAMES = {"plain", "grin", "smile", "joy", "love", "smirk", "kiss", "weary", "cry", "pout", "walk", "black"};
        private final long start = android.os.SystemClock.uptimeMillis();
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final android.graphics.RectF rf = new android.graphics.RectF();

        CatRain(Context c) {
            super(c);
            setClickable(false);
        }

        private static float rnd(int i, int salt) {
            double v = Math.sin(i * 12.9898 + salt * 78.233) * 43758.5453;
            return (float) (v - Math.floor(v));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float u = getResources().getDisplayMetrics().density;
            float t = (android.os.SystemClock.uptimeMillis() - start) / 1000f;
            if (t > 4.5f) {
                post(new Runnable() {
                    @Override public void run() {
                        if (getParent() instanceof android.view.ViewGroup) ((android.view.ViewGroup) getParent()).removeView(CatRain.this);
                    }
                });
                return;
            }
            float h = getHeight(), w = getWidth();
            for (int i = 0; i < 30; i++) {
                android.graphics.Bitmap b = AndroidGfx.emojiBitmap(NAMES[(int) (rnd(i, 1) * NAMES.length) % NAMES.length]);
                if (b == null) continue;
                float size = (26 + rnd(i, 2) * 30) * u;
                float x = rnd(i, 3) * (w - size);
                float speed = (230 + rnd(i, 4) * 260) * u;
                float y = -size + t * speed - rnd(i, 5) * h * 0.5f;
                if (y > h || y < -size) continue;
                canvas.save();
                canvas.rotate((rnd(i, 6) - 0.5f) * 50f + t * (rnd(i, 7) - 0.5f) * 90f, x + size / 2, y + size / 2);
                rf.set(x, y, x + size, y + size);
                canvas.drawBitmap(b, null, rf, p);
                canvas.restore();
            }
            postInvalidateOnAnimation();
        }
    }
}
