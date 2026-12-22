package app.skypix.android;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.skypix.core.Festive;
import app.skypix.core.Glyphs;
import app.skypix.core.HeroCat;
import app.skypix.core.Icon;

/** The streak: a violet ring toward the next reward, the days, and the cat that gets cooler as it grows. */
final class StreakCard extends FrameLayout {
    private final Ring ring;
    private final TextView days, cheer;
    private final Kit.GlyphView cat;
    private final Burst burst;
    private int look = -1, streak = -1;

    StreakCard(Context c) {
        super(c);
        setBackground(Kit.round(c, Ui.container(c), 28));
        setClipToOutline(true);
        burst = new Burst(c);
        addView(burst, new LayoutParams(-1, -1));
        Kit.Tap row = new Kit.Tap(c);
        row.setClickable(false);
        row.setFocusable(false);
        row.setPadding(Ui.dp(c, 18), Ui.dp(c, 14), Ui.dp(c, 18), Ui.dp(c, 14));
        ring = new Ring(c);
        row.addView(ring, new LinearLayout.LayoutParams(Ui.dp(c, 64), Ui.dp(c, 64)));
        LinearLayout text = Kit.column(c);
        days = Kit.head(c, "", 21, Ui.violet(c));
        cheer = Kit.body(c, "", 15, false, Ui.onSurfaceVar(c));
        text.addView(days);
        text.addView(cheer, Kit.lp(c, -1, -2, 3));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1f);
        p.leftMargin = p.rightMargin = Ui.dp(c, 16);
        row.addView(text, p);
        cat = new Kit.GlyphView(c);
        row.addView(cat, new LinearLayout.LayoutParams(Ui.dp(c, 60), Ui.dp(c, 60)));
        LayoutParams rp = new LayoutParams(-1, -2, Gravity.CENTER_VERTICAL);
        addView(row, rp);
        row.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        setClickable(true);
        setFocusable(true);
    }

    @Override protected void dispatchSetPressed(boolean pressed) { }

    @Override public void setPressed(boolean pressed) {
        boolean was = isPressed();
        super.setPressed(pressed);
        if (was != pressed) Motion.press(this, pressed);
    }

    @Override public CharSequence getAccessibilityClassName() { return "android.widget.Button"; }

    /** The festive weeks pick the look; otherwise one of the everyday looks, the same one until the app is opened again. */
    private int heroLook() {
        int f = Festive.heroLook(Store.festive(getContext()));
        if (f >= 0) return f;
        if (look < 0) look = new java.util.Random().nextInt(Glyphs.HERO_RANDOM_LOOKS);
        return look;
    }

    void bind() {
        Context c = getContext();
        int s = Store.streak(c);
        String shield = Store.shieldLine(c);
        Kit.text(days, s + " day streak");
        Kit.text(cheer, cheer(s));
        setContentDescription(s + " day streak. " + cheer(s) + " Best " + Store.bestStreak(c) + " days. " + (10 - s % 10) + " days to the next reward. " + shield);
        HeroCat.Phase ph = Store.heroPhase(c);
        boolean hero = Store.heroActive(c);
        if (!hero) cat.set(s >= 14 ? Icon.SHADES : s >= 7 ? Icon.SUN : s >= 3 ? Icon.PARTLY_DAY : Icon.CLOUD);
        else cat.setArt(ph == HeroCat.Phase.HERO ? "hero_" + HeroCat.emotion(Store.mood(c), s) + "_" + heroLook() : ph == HeroCat.Phase.SAD ? "cry" : "smirk");
        ring.set(s, s > 0 && s % 10 == 0 ? 1f : (s % 10) / 10f, streak < 0);
        // each 10-day step plays its power-up once
        if (hero && ph == HeroCat.Phase.HERO && Store.animate(c) && Store.burstStep(c) != s / 10) {
            Store.setBurstStep(c, s / 10);
            if (!Motion.off(c)) {
                burst.play();
                cat.setScaleX(.2f);
                cat.setScaleY(.2f);
                cat.animate().scaleX(1f).scaleY(1f).setDuration(600).setInterpolator(Motion.EASE).start();
            }
        }
        streak = s;
    }

    static String cheer(int s) {
        if (s >= 100) return "Legendary cat!";
        if (s >= 30) return "A whole month of purring!";
        if (s >= 14) return "Two weeks strong!";
        if (s >= 7) return "A whole week, pawsome!";
        if (s >= 3) return "Purr-fect, keep going!";
        return s <= 1 ? "Come back tomorrow to start a streak" : "Nice start!";
    }

    /** 64dp ring with the day count inside; it fills up once, when the page first opens. */
    private static final class Ring extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int track, ink, text;
        private String n = "";
        private float part, shown;
        private ValueAnimator run;

        Ring(Context c) {
            super(c);
            track = Ui.isDark(c) ? 0xFF2A2438 : 0xFFE6DEF5;
            ink = Ui.violet(c);
            text = Ui.onSurface(c);
            p.setTypeface(android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD));
            p.setTextAlign(Paint.Align.CENTER);
        }

        void set(int days, float to, boolean first) {
            n = String.valueOf(days);
            if (to == part && !first) { invalidate(); return; }
            float from = first ? 0f : shown;
            part = to;
            if (run != null) run.cancel();
            if (Motion.off(getContext())) {
                shown = to;
                invalidate();
                return;
            }
            run = ValueAnimator.ofFloat(from, to).setDuration(600);
            run.setInterpolator(Motion.EASE);
            run.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator a) { shown = (Float) a.getAnimatedValue(); invalidate(); }
            });
            run.start();
        }

        @Override protected void onDraw(Canvas c) {
            float u = getResources().getDisplayMetrics().density, m = getWidth() / 2f, r = 28 * u;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(5 * u);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(track);
            c.drawCircle(m, m, r, p);
            p.setColor(ink);
            if (shown > 0) c.drawArc(m - r, m - r, m + r, m + r, -90, 360 * shown, false, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(text);
            p.setTextSize((n.length() > 3 ? 17 : 22) * u);
            c.drawText(n, m, m + p.getTextSize() * .36f, p);
        }
    }

    /** Two rings of light behind the cat. */
    private static final class Burst extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float k = 1f;

        Burst(Context c) {
            super(c);
            p.setStyle(Paint.Style.STROKE);
        }

        void play() {
            ValueAnimator a = ValueAnimator.ofFloat(0f, 1f).setDuration(1300);
            a.setInterpolator(Motion.EASE);
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator v) { k = (Float) v.getAnimatedValue(); invalidate(); }
            });
            a.start();
        }

        @Override protected void onDraw(Canvas c) {
            if (k >= 1f) return;
            float u = getResources().getDisplayMetrics().density, x = getWidth() - 48 * u, y = getHeight() / 2f;
            p.setStrokeWidth(4 * u * (1f - k) + u);
            p.setColor(Ui.violet(getContext()));
            p.setAlpha((int) (255 * (1f - k)));
            c.drawCircle(x, y, 28 * u + k * 150 * u, p);
            p.setColor(Ui.primary(getContext()));
            p.setAlpha((int) (230 * (1f - k)));
            c.drawCircle(x, y, 28 * u + k * 80 * u, p);
        }
    }
}
