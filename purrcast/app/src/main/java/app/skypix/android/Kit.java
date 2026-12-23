package app.skypix.android;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.skypix.core.Glyphs;
import app.skypix.core.Icon;
import app.skypix.core.Reaction;
import app.skypix.weather.R;

/** The building blocks of the three pages: type, cards, rows, switches and buttons. */
final class Kit {
    private Kit() {}

    static final int WHITE = 0xFFFFFFFF;
    private static Typeface display, text, strong;

    // ---- type ----
    private static Typeface font(Context c, int id, Typeface spare) {
        try {
            return c.getResources().getFont(id);
        } catch (Throwable t) {
            return spare;
        }
    }

    /** Anybody: numbers and headings. */
    static Typeface display(Context c) {
        if (display == null) display = font(c, R.font.anybody, Typeface.create("sans-serif-condensed", Typeface.BOLD));
        return display;
    }

    /** Recursive: everything you read. */
    static Typeface face(Context c, boolean bold) {
        if (text == null) {
            text = font(c, R.font.recursive, Typeface.DEFAULT);
            strong = font(c, R.font.recursive_bold, Typeface.DEFAULT_BOLD);
        }
        return bold ? strong : text;
    }

    /** Headings and big numbers. */
    static TextView head(Context c, String s, float sp, int color) {
        TextView t = base(c, s, sp, color, display(c));
        t.setLineSpacing(0, 1.05f);
        return t;
    }

    /** Reading text; {@code strong} for a row's title. */
    static TextView body(Context c, String s, float sp, boolean strong, int color) {
        TextView t = base(c, s, sp, color, face(c, strong));
        t.setLineSpacing(0, 1.12f);
        return t;
    }

    /** Small facts: times, status lines. Same face as reading text, so that a screen has two fonts and not three. */
    static TextView mono(Context c, String s, float sp, int color) {
        return base(c, s, sp, color, face(c, false));
    }

    private static TextView base(Context c, String s, float sp, int color, Typeface f) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(f);
        t.setIncludeFontPadding(false);
        return t;
    }

    /** Sets text only when it changed, so an unchanged screen is never laid out again. */
    static void text(TextView t, String s) {
        if (s == null) s = "";
        if (!s.contentEquals(t.getText())) t.setText(s);
    }

    static void show(View v, boolean on) {
        int want = on ? View.VISIBLE : View.GONE;
        if (v.getVisibility() != want) v.setVisibility(want);
    }

    /** Text can be set to 200% in Android; fixed-width columns grow with it up to 1.6. */
    static float fontScale(Context c) { return Math.max(1f, Math.min(1.6f, c.getResources().getConfiguration().fontScale)); }

    // ---- layout ----
    static LinearLayout.LayoutParams lp(Context c, int w, int h, float topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.topMargin = Ui.dp(c, topDp);
        return p;
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static GradientDrawable round(Context c, int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(Ui.dp(c, radiusDp));
        return d;
    }

    static LinearLayout card(Context c, int color, float left, float top, float right, float bottom) {
        LinearLayout l = column(c);
        l.setBackground(round(c, color, 28));
        l.setPadding(Ui.dp(c, left), Ui.dp(c, top), Ui.dp(c, right), Ui.dp(c, bottom));
        return l;
    }

    /** A horizontal block that can be tapped: it shrinks a little under the finger and says "button" to TalkBack. */
    static class Tap extends LinearLayout {
        Tap(Context c) {
            super(c);
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setClickable(true);
            setFocusable(true);
        }

        @Override public void setPressed(boolean pressed) {
            boolean was = isPressed();
            super.setPressed(pressed);
            if (was != pressed) Motion.press(this, pressed);
        }

        @Override protected void dispatchSetPressed(boolean pressed) { }

        @Override public CharSequence getAccessibilityClassName() { return "android.widget.Button"; }
    }

    /** A round icon button, 52dp. */
    static final class RoundButton extends ImageView {
        RoundButton(Context c, int icon, String label, int fill, int ink) {
            super(c);
            setImageResource(icon);
            setImageTintList(ColorStateList.valueOf(ink));
            setScaleType(ScaleType.CENTER);
            setBackground(round(c, fill, 26));
            setContentDescription(label);
            setClickable(true);
            setFocusable(true);
        }

        @Override public void setPressed(boolean pressed) {
            boolean was = isPressed();
            super.setPressed(pressed);
            if (was != pressed) Motion.press(this, pressed);
        }

        @Override public CharSequence getAccessibilityClassName() { return "android.widget.Button"; }
    }

    static ImageView icon(Context c, int res, int ink) {
        ImageView v = new ImageView(c);
        v.setImageResource(res);
        v.setImageTintList(ColorStateList.valueOf(ink));
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return v;
    }

    // ---- the weather cat ----
    /** A cat (or the plain weather sign when cats are off) that fills its square. */
    static final class GlyphView extends View {
        private Icon icon;
        private String art;
        private int look = -2;
        private boolean cats;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF box = new RectF();
        private AndroidGfx g;

        GlyphView(Context c) {
            super(c);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void set(Icon ic) {
            if (ic == icon && art == null && look == Glyphs.festiveLook && cats == Glyphs.cats) return;
            icon = ic;
            art = null;
            look = Glyphs.festiveLook;
            cats = Glyphs.cats;
            invalidate();
        }

        /** A named picture instead, e.g. the hero cat or the Christmas pair. */
        void setArt(String name) {
            if (name.equals(art)) return;
            art = name;
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            if (icon == null && art == null) return;
            float w = getWidth(), h = getHeight(), s = Math.min(w, h);
            String name = art != null ? art : cats ? Reaction.name(icon, look) : null;
            Bitmap b = name == null ? null : AndroidGfx.emojiBitmap(name);
            if (b != null) {
                float k = Math.min(w / b.getWidth(), h / b.getHeight()), bw = b.getWidth() * k, bh = b.getHeight() * k;
                box.set((w - bw) / 2, (h - bh) / 2, (w + bw) / 2, (h + bh) / 2);
                canvas.drawBitmap(b, null, box, p);
            } else if (icon != null) {
                if (g == null) g = new AndroidGfx(canvas);
                Glyphs.draw(g.on(canvas), icon, (w - s) / 2, (h - s) / 2, s, -1);
            }
        }
    }

    // ---- switch ----
    /** 56 x 34; the knob slides 22dp in 160 ms while the teal fades in. */
    static final class Knob extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int track, accent, off, on;
        private float t;
        private boolean checked;
        private ValueAnimator run;

        Knob(Context c) {
            super(c);
            boolean dark = Ui.isDark(c);
            track = dark ? 0xFF2C2C33 : 0xFFD3D8DE;
            accent = Ui.primary(c);
            off = dark ? 0xFFC9C9D0 : 0xFF50555C;
            on = Ui.onPrimary(c);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void set(boolean v, boolean animate) {
            if (v == checked && (run == null || animate)) return;
            checked = v;
            if (run != null) run.cancel();
            run = null;
            if (!animate || !isAttachedToWindow() || Motion.off(getContext())) {
                t = v ? 1 : 0;
                invalidate();
                return;
            }
            run = ValueAnimator.ofFloat(t, v ? 1 : 0).setDuration(Motion.SWITCH);
            run.setInterpolator(Motion.EASE);
            run.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator a) {
                    t = (Float) a.getAnimatedValue();
                    invalidate();
                }
            });
            run.start();
        }

        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(Ui.dp(getContext(), 56), Ui.dp(getContext(), 34)); }

        @Override protected void onDraw(Canvas canvas) {
            float u = getResources().getDisplayMetrics().density, w = getWidth(), h = getHeight();
            p.setColor(track);
            canvas.drawRoundRect(0, 0, w, h, h / 2, h / 2, p);
            p.setColor(accent);
            p.setAlpha(Math.round(255 * t));
            canvas.drawRoundRect(0, 0, w, h, h / 2, h / 2, p);
            p.setColor(Ui.mixColor(off, on, t));
            canvas.drawCircle((17 + 22 * t) * u, h / 2, 13 * u, p);
        }
    }

    /** What a settings row reads and changes. */
    abstract static class Flag {
        abstract boolean on();
        abstract void set(boolean v);
        /** Texts and whether the row shows can depend on other settings; null keeps the text it was built with. */
        String title() { return null; }
        String sub() { return null; }
        boolean shown() { return true; }
    }

    abstract static class Act {
        abstract void run();
        String title() { return null; }
        String sub() { return null; }
        /** The small button at the end; null for a plain row. */
        String button() { return null; }
        boolean strong() { return false; }
        boolean shown() { return true; }
    }

    /** One row of a settings card. */
    abstract static class Row extends Tap {
        final TextView title, sub;

        Row(Context c, String t, String s) {
            super(c);
            setMinimumHeight(Ui.dp(c, 68));
            setPadding(0, Ui.dp(c, 10), 0, Ui.dp(c, 10));
            LinearLayout text = column(c);
            title = body(c, t, 15, true, Ui.onSurface(c));
            sub = body(c, s, 14, false, Ui.onSurfaceVar(c));
            text.addView(title);
            text.addView(sub, lp(c, -1, -2, 2));
            show(sub, s != null && s.length() > 0);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1f);
            p.rightMargin = Ui.dp(c, 16);
            addView(text, p);
        }

        void texts(String t, String s) {
            if (t != null) Kit.text(title, t);
            if (s != null) { Kit.text(sub, s); show(sub, s.length() > 0); }
        }

        /** Reads its setting again and shows it. */
        abstract void refresh();
    }

    static final class SwitchRow extends Row {
        private final Flag flag;
        private final Knob knob;

        SwitchRow(Context c, String t, String s, Flag f) {
            super(c, t, s);
            flag = f;
            knob = new Knob(c);
            addView(knob);
            setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) {
                    boolean now = !flag.on();
                    flag.set(now);
                    knob.set(now, true);
                    describe();
                }
            });
            refresh();
        }

        private void describe() {
            if (android.os.Build.VERSION.SDK_INT >= 30) setStateDescription(flag.on() ? "On" : "Off");
        }

        @Override void refresh() {
            texts(flag.title(), flag.sub());
            show(this, flag.shown());
            knob.set(flag.on(), false);
            describe();
        }

        @Override public CharSequence getAccessibilityClassName() { return "android.widget.Switch"; }

        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo i) {
            super.onInitializeAccessibilityNodeInfo(i);
            i.setCheckable(true);
            i.setChecked(flag.on());
        }
    }

    static final class ActRow extends Row {
        private final Act act;
        private final TextView pill;

        ActRow(Context c, String t, String s, Act a) {
            super(c, t, s);
            act = a;
            pill = body(c, "", 14, true, Ui.onTonal(c));
            pill.setGravity(Gravity.CENTER);
            pill.setPadding(Ui.dp(c, 16), 0, Ui.dp(c, 16), 0);
            pill.setMinWidth(Ui.dp(c, 64));
            pill.setMinHeight(Ui.dp(c, 40));
            pill.setMaxWidth(Ui.dp(c, 150));
            addView(pill);
            setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) { act.run(); }
            });
            refresh();
        }

        @Override void refresh() {
            texts(act.title(), act.sub());
            show(this, act.shown());
            String b = act.button();
            show(pill, b != null);
            if (b == null) return;
            Kit.text(pill, b);
            Context c = getContext();
            pill.setBackground(round(c, act.strong() ? Ui.primary(c) : Ui.tonal(c), 20));
            pill.setTextColor(act.strong() ? Ui.onPrimary(c) : Ui.onTonal(c));
        }
    }

    /** A settings card with a teal heading. */
    static final class Group extends LinearLayout {
        final java.util.List<Row> rows = new java.util.ArrayList<Row>();

        Group(Context c, String t) {
            super(c);
            setOrientation(VERTICAL);
            setBackground(round(c, Ui.container(c), 28));
            setPadding(Ui.dp(c, 20), Ui.dp(c, 18), Ui.dp(c, 20), Ui.dp(c, 8));
            TextView h = head(c, t, 17, Ui.primary(c));
            if (android.os.Build.VERSION.SDK_INT >= 28) h.setAccessibilityHeading(true);
            addView(h, lp(c, -1, -2, 0));
        }

        Group flag(String t, String s, Flag f) { return add(new SwitchRow(getContext(), t, s, f)); }

        Group act(String t, String s, Act a) { return add(new ActRow(getContext(), t, s, a)); }

        Group add(Row r) {
            rows.add(r);
            addView(r, new LayoutParams(-1, -2));
            return this;
        }

        void refresh() {
            boolean any = false;
            for (Row r : rows) { r.refresh(); any |= r.getVisibility() == VISIBLE; }
            show(this, any);
        }
    }

    /** Two or three choices in one track; the teal block slides to the picked one. */
    static final class Segments extends FrameLayout {
        interface Picked { void pick(int i); }

        private final View block;
        private final TextView[] cells;
        private int at = -1;

        Segments(Context c, String[] names, final Picked p) {
            super(c);
            setBackground(round(c, Ui.isDark(c) ? 0xFF1B1B20 : 0xFFE4E9EF, 24));
            int pad = Ui.dp(c, 4);
            setPadding(pad, pad, pad, pad);
            block = new View(c);
            block.setBackground(round(c, Ui.primary(c), 20));
            addView(block, new LayoutParams(0, -1));
            LinearLayout row = new LinearLayout(c);
            cells = new TextView[names.length];
            for (int i = 0; i < names.length; i++) {
                final int k = i;
                cells[i] = body(c, names[i], 15, true, Ui.onSurface(c));
                cells[i].setGravity(Gravity.CENTER);
                cells[i].setMinHeight(Ui.dp(c, 48));
                cells[i].setPadding(Ui.dp(c, 6), Ui.dp(c, 6), Ui.dp(c, 6), Ui.dp(c, 6));
                cells[i].setClickable(true);
                cells[i].setFocusable(true);
                cells[i].setOnClickListener(new OnClickListener() {
                    @Override public void onClick(View v) { set(k, true); p.pick(k); }
                });
                row.addView(cells[i], new LinearLayout.LayoutParams(0, -1, 1f));
            }
            addView(row, new LayoutParams(-1, -2));
        }

        void set(int i, boolean animate) {
            if (i == at) return;
            at = i;
            for (int k = 0; k < cells.length; k++) {
                cells[k].setTextColor(k == at ? Ui.onPrimary(getContext()) : Ui.onSurface(getContext()));
                cells[k].setSelected(k == at);
            }
            float x = block.getWidth() * at;
            block.animate().cancel();
            if (animate && block.getWidth() > 0) block.animate().translationX(x).setDuration(Motion.SWITCH).setInterpolator(Motion.EASE).start();
            else block.setTranslationX(x);
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            super.onSizeChanged(w, h, ow, oh);
            final int bw = (w - getPaddingLeft() - getPaddingRight()) / cells.length;
            block.getLayoutParams().width = bw;
            block.setTranslationX(bw * Math.max(0, at));
            post(new Runnable() { @Override public void run() { block.requestLayout(); } });
        }
    }

    /** A filled or tonal pill button with text. */
    static TextView button(Context c, String label, boolean filled, View.OnClickListener l) {
        PillButton b = new PillButton(c);
        b.setText(label);
        b.setTextSize(15);
        b.setTypeface(face(c, true));
        b.setTextColor(filled ? Ui.onPrimary(c) : Ui.onTonal(c));
        b.setBackground(round(c, filled ? Ui.primary(c) : Ui.tonal(c), 24));
        b.setOnClickListener(l);
        return b;
    }

    private static final class PillButton extends TextView {
        PillButton(Context c) {
            super(c);
            setGravity(Gravity.CENTER);
            setMinHeight(Ui.dp(c, 48));
            setPadding(Ui.dp(c, 22), Ui.dp(c, 8), Ui.dp(c, 22), Ui.dp(c, 8));
            setClickable(true);
            setFocusable(true);
        }

        @Override public void setPressed(boolean pressed) {
            boolean was = isPressed();
            super.setPressed(pressed);
            if (was != pressed) Motion.press(this, pressed);
        }

        @Override public CharSequence getAccessibilityClassName() { return "android.widget.Button"; }
    }

    static void dipSize(TextView t, float dp) { t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, dp); }
}
