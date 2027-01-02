package app.skypix.android;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.skypix.core.Cards;
import app.skypix.core.Festive;
import app.skypix.core.Glyphs;
import app.skypix.core.SkyScene;
import app.skypix.core.Weather;

/** The big sky at the top of Today: place, temperature, a clock on a shelf, and the cat that knocks old minutes off it. */
final class SkyCard extends ViewGroup {
    private final SkyStage stage;
    private final LinearLayout words;
    private final TextView place, label, line, caption, half;
    private final Degrees temp;
    private final View cat;
    private SkyScene.Kind kind;
    private String say = "", spoken = "";
    private boolean h24, away, festive;
    private int zone = Integer.MIN_VALUE;

    SkyCard(Context c) {
        super(c);
        setClipToOutline(true);
        final int r = Ui.dp(c, 28);
        setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), r); }
        });
        stage = new SkyStage(c, new SkyStage.Told() {
            @Override public void worthIt(boolean on) { Kit.text(caption, on ? "Worth it." : say); }
            @Override public void minute() { clockChanged(); }
        });
        stage.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(stage);
        words = Kit.column(c);
        words.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        place = Kit.body(c, "", 14, true, Kit.WHITE);
        temp = new Degrees(c);
        label = Kit.head(c, "", 17, Kit.WHITE);
        line = Kit.mono(c, "", 13, Kit.WHITE);
        words.addView(place);
        words.addView(temp, Kit.lp(c, -2, -2, 5));
        words.addView(label, Kit.lp(c, -2, -2, 0));
        words.addView(line, Kit.lp(c, -2, -2, 3));
        addView(words);
        caption = Kit.mono(c, "", 13, SkyStage.PAPER);
        half = Kit.body(c, "", 13, true, SkyStage.PAPER);
        caption.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        half.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(caption);
        addView(half);
        cat = new View(c);
        cat.setContentDescription("Pet the cat");
        cat.setClickable(true);
        cat.setFocusable(true);
        cat.setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View v, android.view.accessibility.AccessibilityNodeInfo i) {
                super.onInitializeAccessibilityNodeInfo(v, i);
                i.setClassName("android.widget.Button");
            }
        });
        cat.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { stage.pet(); } });
        addView(cat);
    }

    /** {@code saved} is a place you looked up: its clock shows the time there when that differs from yours. */
    void bind(Cards.Data d, boolean saved) {
        Weather w = d.weather;
        Weather.Now n = w.now(d.nowSec);
        kind = SkyScene.kind(w, d.nowSec);
        h24 = d.units.h24;
        away = saved && w.utcOffset != SkyStage.zone(Integer.MIN_VALUE, System.currentTimeMillis());
        zone = away ? w.utcOffset : Integer.MIN_VALUE;
        Festive.Phase f = d.festive == null ? Festive.Phase.NONE : d.festive.phase;
        say = SkyScene.caption(kind, w, d.nowSec);
        Kit.text(place, d.place == null ? "" : d.place.shortName());
        temp.set(Double.isNaN(n.temp) ? "--" : String.valueOf(d.units.temp(n.temp)).replace('-', '\u2212'));
        Kit.text(label, SkyScene.title(kind, n.code));
        Kit.text(line, SkyScene.detail(kind, w, d.units, d.nowSec));
        Kit.text(caption, say);
        spoken = place.getText() + ". " + d.units.t(n.temp) + ". " + label.getText() + ". " + line.getText() + ". " + say;
        boolean snowy = d.festive != null && d.festive.snowy();
        stage.set(kind, SkyScene.sun(w, d.nowSec), snowy, f == Festive.Phase.CHRISTMAS, Glyphs.cats, h24, zone, d.nowSec);
        cat.setVisibility(Glyphs.cats ? VISIBLE : GONE);
        clockChanged();
        if (snowy != festive) {
            festive = snowy;
            requestLayout();
        }
    }

    private void clockChanged() {
        long now = System.currentTimeMillis();
        int z = SkyStage.zone(zone, now);
        String ap = h24 ? "" : SkyScene.morning(now / 1000, z) ? "AM" : "PM";
        Kit.text(half, away ? (ap + " there").trim() : ap);
        setContentDescription(spoken + " " + (away ? "Time there: " : "Time: ") + app.skypix.core.Fmt.time(now / 1000, z, h24, true) + ".");
    }

    /** The colour of the other sky cards on the page. */
    int color() { return SkyScene.bands(kind)[1]; }

    /** Nothing moves while the card cannot be seen. */
    void run(boolean on) { stage.run(on); }

    @Override protected void onMeasure(int ws, int hs) {
        float u = getResources().getDisplayMetrics().density;
        int w = MeasureSpec.getSize(ws), any = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        float k = Math.max(.8f, Math.min(1.15f, w / (358 * u))) * u;
        stage.k = k;
        stage.wide = w / k - 358;
        temp.size(64 * k);
        words.measure(MeasureSpec.makeMeasureSpec(Math.round((226 + stage.wide) * k), MeasureSpec.AT_MOST), any);
        // larger text pushes the shelf down instead of running into the clock
        stage.drop = Math.max(0, (words.getMeasuredHeight() + 20.7f * k) / k - 145);
        stage.words = Math.max(142, 34 + Math.max(temp.getMeasuredWidth(), Math.max(label.getMeasuredWidth(), line.getMeasuredWidth())) / k);
        int room = Math.round((270 + stage.wide) * k);
        half.measure(MeasureSpec.makeMeasureSpec(room / 2, MeasureSpec.AT_MOST), any);
        caption.measure(MeasureSpec.makeMeasureSpec(room - half.getMeasuredWidth() - Ui.dp(getContext(), 8), MeasureSpec.AT_MOST), any);
        float wall = captionTop() + Math.max(caption.getMeasuredHeight(), half.getMeasuredHeight()) / k + 14;
        int h = Math.round((stage.drop + Math.max(320, wall)) * k);
        stage.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
        cat.measure(MeasureSpec.makeMeasureSpec(Math.round(Math.max(96 * k, 48 * u)), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(Math.round(Math.max(80 * k, 48 * u)), MeasureSpec.EXACTLY));
        setMeasuredDimension(w, h);
    }

    private float captionTop() { return festive ? 291.5f : 287; }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        float k = stage.k;
        stage.layout(0, 0, r - l, b - t);
        int x = Math.round(20 * k), y = Math.round(20.7f * k);
        words.layout(x, y, x + words.getMeasuredWidth(), y + words.getMeasuredHeight());
        y = Math.round((stage.drop + captionTop()) * k);
        caption.layout(x, y, x + caption.getMeasuredWidth(), y + caption.getMeasuredHeight());
        int e = Math.round((290 + stage.wide) * k);
        half.layout(e - half.getMeasuredWidth(), y, e, y + half.getMeasuredHeight());
        x = Math.round(6 * k);
        y = Math.round((stage.drop + 196) * k);
        cat.layout(x, y, x + cat.getMeasuredWidth(), y + cat.getMeasuredHeight());
    }

    /** The temperature with a drawn degree ring, so that the ring has the weight of the digits. */
    /** The big temperature. When it changes, the digits that changed roll: up when it warms, down when it cools (core.Roll). */
    private static final class Degrees extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private String s = "", was = "";
        private float k = 1f;
        private int dir = 1;
        private android.animation.ValueAnimator run;

        Degrees(Context c) {
            super(c);
            p.setTypeface(Kit.display(c));
            p.setColor(Kit.WHITE);
            p.setSubpixelText(true);
        }

        void size(float px) { p.setTextSize(px); }

        void set(String t) {
            if (t.equals(s)) return;
            String old = s;
            s = t;
            if (run != null) run.cancel();
            boolean roll = old.length() > 0 && !old.equals("--") && !t.equals("--") && isShown() && !Motion.off(getContext());
            if (roll) {
                was = old;
                dir = app.skypix.core.Roll.direction(old, t);
                k = 0f;
                run = android.animation.ValueAnimator.ofFloat(0f, 1f).setDuration(Motion.SKY);
                run.setInterpolator(Motion.EASE);
                run.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
                    @Override public void onAnimationUpdate(android.animation.ValueAnimator a) { k = (Float) a.getAnimatedValue(); invalidate(); }
                });
                run.start();
            } else {
                k = 1f;
            }
            requestLayout();
            invalidate();
        }

        @Override protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            if (run != null) run.cancel();
            k = 1f;
        }

        @Override protected void onMeasure(int w, int h) {
            float z = p.getTextSize();
            setMeasuredDimension((int) Math.ceil(p.measureText(s) + z * .24f), Math.round(z * 1.02f));
        }

        @Override protected void onDraw(Canvas c) {
            float z = p.getTextSize(), base = z * .8f, x0 = -z * .03f;
            p.setStyle(Paint.Style.FILL);
            if (k >= 1f) {
                c.drawText(s, x0, base, p);
            } else {
                // both numbers end where the new one ends; a place whose character stayed the same keeps still
                int n = Math.max(was.length(), s.length());
                float end = x0 + p.measureText(s), shift = z * .6f, x = end;
                int alpha = p.getAlpha();
                c.save();
                c.clipRect(-getWidth(), 0, 2 * getWidth(), getHeight());
                for (int i = n - 1; i >= 0; i--) {
                    String a = app.skypix.core.Roll.at(was, n, i), b = app.skypix.core.Roll.at(s, n, i);
                    float wb = p.measureText(b), wa = p.measureText(a), right = x;
                    if (a.equals(b)) {
                        p.setAlpha(alpha);
                        c.drawText(b, right - wb, base, p);
                    } else {
                        if (a.length() > 0) {
                            p.setAlpha(Math.round(alpha * (1f - k)));
                            c.drawText(a, right - Math.max(wa, wb) + (Math.max(wa, wb) - wa) / 2f, base - dir * shift * k, p);
                        }
                        if (b.length() > 0) {
                            p.setAlpha(Math.round(alpha * k));
                            c.drawText(b, right - wb, base + dir * shift * (1f - k), p);
                        }
                    }
                    x -= Math.max(wb, b.length() > 0 ? wb : wa);
                }
                c.restore();
                p.setAlpha(alpha);
            }
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(z / 16);
            c.drawCircle(p.measureText(s) + z * .1f, base - z * .578f, z * .078f, p);
        }
    }
}
