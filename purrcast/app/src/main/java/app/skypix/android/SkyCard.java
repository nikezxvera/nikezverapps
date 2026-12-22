package app.skypix.android;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.skypix.core.Cards;
import app.skypix.core.Festive;
import app.skypix.core.Glyphs;
import app.skypix.core.Icon;
import app.skypix.core.Reaction;
import app.skypix.core.Sky;
import app.skypix.core.Tip;
import app.skypix.core.Weather;
import app.skypix.core.Wmo;

/** The big sky at the top of Today: place, temperature, and the cat that shows the weather. Tap the cat and it hops. */
final class SkyCard extends FrameLayout {
    private final Face[] faces = new Face[2];
    private int front;
    private boolean moving;

    SkyCard(Context c) {
        super(c);
        setMinimumHeight(Ui.dp(c, 226));
        setClipToOutline(true);
        final int r = Ui.dp(c, 28);
        setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), r); }
        });
        for (int i = 1; i >= 0; i--) {
            faces[i] = new Face(c);
            addView(faces[i], new LayoutParams(-1, -1));
        }
        faces[1].setAlpha(0f);
        faces[1].setVisibility(INVISIBLE);
    }

    void bind(Cards.Data d) {
        Weather.Now n = d.weather.now(d.nowSec);
        String place = d.place == null ? "" : d.place.shortName(), temp = d.units.temp(n.temp) + "\u00b0";
        String label = Tip.sentence(Wmo.label(n.code)), line = Tip.skyLine(d.weather, d.units, d.nowSec);
        Icon cat = Reaction.now(d.weather, n, d.nowSec);
        // Christmas Week: the weather cat with Santa cat, as on the widgets
        String art = d.festive != null && d.festive.phase == Festive.Phase.CHRISTMAS && Glyphs.cats
                ? "pair_" + Festive.trioMood(Glyphs.catFor(cat), d.festive.peak()) : null;
        int color = Sky.color(n.code, n.isDay), scene = Sky.scene(n.code, n.isDay);
        setContentDescription(place + ". " + temp + ". " + label + ". " + line);

        Face now = faces[front];
        boolean same = now.color == color && now.scene == scene && place.contentEquals(now.place.getText());
        if (same || now.color == 0 || Motion.off(getContext())) {
            now.fill(color, scene, place, temp, label, line, cat, art);
            return;
        }
        // another sky: the new face fades in while its words settle 8dp and its cat grows from 90%
        final Face old = now, next = faces[1 - front];
        front = 1 - front;
        next.fill(color, scene, place, temp, label, line, cat, art);
        next.animate().cancel();
        old.animate().cancel();
        next.bringToFront();
        next.setVisibility(VISIBLE);
        next.setAlpha(0f);
        next.words.setTranslationY(Ui.dp(getContext(), 8));
        next.cat.setScaleX(.9f);
        next.cat.setScaleY(.9f);
        next.run(moving);
        next.animate().alpha(1f).setDuration(Motion.SKY).setInterpolator(Motion.EASE).withEndAction(new Runnable() {
            @Override public void run() {
                old.setVisibility(INVISIBLE);
                old.run(false);
            }
        }).start();
        next.words.animate().translationY(0f).setDuration(Motion.SKY).setInterpolator(Motion.EASE).start();
        next.cat.animate().scaleX(1f).scaleY(1f).setDuration(Motion.SKY).setInterpolator(Motion.EASE).start();
    }

    /** Clouds and rain only move while the card can be seen. */
    void run(boolean on) {
        if (moving == on) return;
        moving = on;
        faces[front].run(on);
    }

    /** One sky with its words and cat. */
    private static final class Face extends FrameLayout {
        final TextView place, temp, label, line;
        final LinearLayout words;
        final Kit.GlyphView cat;
        final FrameLayout sky;
        final java.util.List<ObjectAnimator> motion = new java.util.ArrayList<ObjectAnimator>();
        int color, scene = -1;

        Face(Context c) {
            super(c);
            sky = new FrameLayout(c);
            sky.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            addView(sky, new LayoutParams(-1, -1));
            words = Kit.column(c);
            words.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            words.setPadding(Ui.dp(c, 22), Ui.dp(c, 20), Ui.dp(c, 158), Ui.dp(c, 16));
            place = Kit.body(c, "", 16, true, Kit.WHITE);
            temp = Kit.head(c, "", 92, Kit.WHITE);
            Kit.dipSize(temp, 92);
            temp.setLineSpacing(0, 1f);
            label = Kit.body(c, "", 20, true, Kit.WHITE);
            line = Kit.mono(c, "", 14, Kit.WHITE);
            words.addView(place);
            LinearLayout.LayoutParams t = Kit.lp(c, -2, -2, 2);
            t.leftMargin = -Ui.dp(c, 3);
            words.addView(temp, t);
            words.addView(label, Kit.lp(c, -1, -2, 6));
            words.addView(line, Kit.lp(c, -1, -2, 4));
            addView(words, new LayoutParams(-1, -2));
            cat = new Kit.GlyphView(c);
            cat.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
            cat.setContentDescription("Pet the cat");
            cat.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { hop(v); } });
            LayoutParams k = new LayoutParams(Ui.dp(c, 148), Ui.dp(c, 148), Gravity.END);
            k.topMargin = Ui.dp(c, 22);
            k.rightMargin = Ui.dp(c, 10);
            addView(cat, k);
        }

        void fill(int color, int scene, String place, String temp, String label, String line, Icon icon, String art) {
            Kit.text(this.place, place);
            Kit.text(this.temp, temp);
            Kit.text(this.label, label);
            Kit.text(this.line, line);
            cat.set(icon);
            if (art != null) cat.setArt(art);
            if (this.color != color) setBackgroundColor(color);
            this.color = color;
            if (this.scene != scene) {
                boolean was = !motion.isEmpty() && motion.get(0).isStarted();
                this.scene = scene;
                paint(scene);
                run(was);
            }
        }

        private static void hop(View v) {
            Context c = v.getContext();
            if (Motion.off(c)) return;
            final View cat = v;
            cat.animate().cancel();
            cat.animate().translationY(-Ui.dp(c, 14)).rotation(-4f).setDuration(105).setInterpolator(Motion.EASE).withEndAction(new Runnable() {
                @Override public void run() {
                    cat.animate().translationY(0f).rotation(0f).setDuration(195).setInterpolator(new android.view.animation.AccelerateInterpolator(1.4f)).start();
                }
            }).start();
        }

        private void paint(int scene) {
            Context c = getContext();
            for (ObjectAnimator a : motion) a.cancel();
            motion.clear();
            sky.removeAllViews();
            if (scene == Sky.SUN || scene == Sky.CLOUD) {
                if (scene == Sky.SUN) sky.addView(new Shape(c, Shape.SUN, .0f), new LayoutParams(-1, -1));
                View a = new Shape(c, Shape.CLOUD_LEFT, .16f), b = new Shape(c, Shape.CLOUD_RIGHT, .12f);
                sky.addView(a, at(c, 122, 78, Gravity.START | Gravity.BOTTOM, -6, -6));
                sky.addView(b, at(c, 106, 54, Gravity.END | Gravity.BOTTOM, 72, -16));
                drift(a, 9000, 22);
                drift(b, 13000, -22);
                if (scene == Sky.CLOUD) sky.addView(new Shape(c, Shape.CLOUD_TOP, .12f), at(c, 148, 56, Gravity.END | Gravity.TOP, 20, -4));
            } else if (scene == Sky.RAIN || scene == Sky.SNOW) {
                sky.addView(new Shape(c, Shape.CLOUD_TOP, .12f), at(c, 148, 56, Gravity.END | Gravity.TOP, 20, -4));
                View drops = new Shape(c, scene == Sky.RAIN ? Shape.DROPS : Shape.FLAKES, scene == Sky.RAIN ? .55f : .7f);
                LayoutParams p = at(c, 190, 480, Gravity.END | Gravity.TOP, -16, -60);
                sky.addView(drops, p);
                ObjectAnimator f = ObjectAnimator.ofPropertyValuesHolder(drops,
                        android.animation.PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, -Ui.dp(c, 60), 0f),
                        android.animation.PropertyValuesHolder.ofFloat(View.TRANSLATION_X, Ui.dp(c, 12), 0f));
                f.setDuration(scene == Sky.RAIN ? 700 : 3600);
                f.setInterpolator(new LinearInterpolator());
                f.setRepeatCount(ValueAnimator.INFINITE);
                motion.add(f);
            } else {
                sky.addView(new Shape(c, Shape.STARS, 1f), new LayoutParams(-1, -1));
            }
        }

        private void drift(View v, long ms, float dp) {
            ObjectAnimator a = ObjectAnimator.ofFloat(v, View.TRANSLATION_X, 0f, Ui.dp(getContext(), dp));
            a.setDuration(ms);
            a.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
            a.setRepeatMode(ValueAnimator.REVERSE);
            a.setRepeatCount(ValueAnimator.INFINITE);
            motion.add(a);
        }

        void run(boolean on) {
            boolean go = on && !Motion.off(getContext());
            for (ObjectAnimator a : motion) {
                if (go) { if (!a.isStarted()) a.start(); }
                else a.cancel();
            }
        }

        private static LayoutParams at(Context c, int w, int h, int gravity, int side, int edge) {
            LayoutParams p = new LayoutParams(Ui.dp(c, w), Ui.dp(c, h), gravity);
            boolean end = (gravity & Gravity.END) == Gravity.END;
            if (end) p.rightMargin = Ui.dp(c, side); else p.leftMargin = Ui.dp(c, side);
            if ((gravity & Gravity.BOTTOM) == Gravity.BOTTOM) p.bottomMargin = Ui.dp(c, edge); else p.topMargin = Ui.dp(c, edge);
            return p;
        }
    }

    /** One flat white shape. Drawn once; moving it only moves the finished picture. */
    private static final class Shape extends View {
        static final int SUN = 0, CLOUD_LEFT = 1, CLOUD_RIGHT = 2, CLOUD_TOP = 3, DROPS = 4, FLAKES = 5, STARS = 6;
        private static final float[] STAR = {40, 34, 1.6f, 118, 22, 1.2f, 176, 58, 1.8f, 214, 26, 1.2f, 156, 112, 1.3f, 330, 30, 1.6f, 246, 176, 1.2f, 198, 196, 1.6f};
        private final int kind;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        Shape(Context c, int kind, float alpha) {
            super(c);
            this.kind = kind;
            p.setColor(kind == DROPS ? 0xFF8FC4FF : 0xFFFFFFFF);
            p.setAlpha(Math.round(alpha * 255));
        }

        @Override public boolean hasOverlappingRendering() { return false; }

        @Override protected void onDraw(Canvas canvas) {
            float u = getResources().getDisplayMetrics().density, w = getWidth() / u, h = getHeight() / u;
            canvas.scale(u, u);
            path.reset();
            switch (kind) {
                case SUN:
                    p.setAlpha(18);
                    canvas.drawCircle(w - 72, 64, 96, p);
                    p.setAlpha(23);
                    canvas.drawCircle(w - 72, 64, 64, p);
                    break;
                case CLOUD_LEFT:
                    path.moveTo(0, 48);
                    path.rCubicTo(0, -16, 13, -26, 28, -24);
                    path.rCubicTo(5, -18, 24, -28, 42, -22);
                    path.rCubicTo(13, 4, 21, 14, 23, 26);
                    path.rCubicTo(15, -3, 29, 7, 29, 22);
                    path.lineTo(122, h);
                    path.lineTo(0, h);
                    canvas.drawPath(path, p);
                    break;
                case CLOUD_RIGHT:
                    path.moveTo(0, 42);
                    path.rCubicTo(0, -14, 11, -23, 24, -22);
                    path.rCubicTo(5, -15, 21, -24, 37, -18);
                    path.rCubicTo(11, 3, 18, 12, 20, 22);
                    path.rCubicTo(13, -2, 25, 6, 25, 20);
                    path.lineTo(106, h);
                    path.lineTo(0, h);
                    canvas.drawPath(path, p);
                    break;
                case CLOUD_TOP:
                    path.moveTo(0, 53);
                    path.rCubicTo(-3, -24, 20, -42, 43, -36);
                    path.rCubicTo(12, -22, 47, -24, 60, -1);
                    path.rCubicTo(25, -3, 45, 14, 43, 39);
                    canvas.drawPath(path, p);
                    break;
                case DROPS:
                    p.setStrokeWidth(2);
                    p.setStrokeCap(Paint.Cap.ROUND);
                    for (int row = 0; row * 30 < h; row++)
                        for (float x = 6 + row % 2 * 14; x < w; x += 34) canvas.drawLine(x, row * 30, x - 3, row * 30 + 14, p);
                    break;
                case FLAKES:
                    for (int row = 0; row * 30 < h; row++)
                        for (float x = 8 + row % 2 * 17; x < w; x += 34) canvas.drawCircle(x, row * 30 + 4, row % 2 == 0 ? 2.2f : 1.6f, p);
                    break;
                default:
                    float k = w / 358f;
                    for (int i = 0; i < STAR.length; i += 3) canvas.drawCircle(STAR[i] * k, STAR[i + 1], STAR[i + 2], p);
                    p.setAlpha(15);
                    path.moveTo(0, h);
                    path.rLineTo(0, -22);
                    path.rCubicTo(50 * k, -22, 92 * k, -18, 140 * k, -4);
                    path.rCubicTo(48 * k, 14, 120 * k, 12, 218 * k, -16);
                    path.lineTo(w, h);
                    canvas.drawPath(path, p);
                    p.setAlpha(255);
            }
        }
    }
}
