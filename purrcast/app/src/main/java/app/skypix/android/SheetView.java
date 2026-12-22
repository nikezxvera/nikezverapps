package app.skypix.android;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * The one sheet for questions, lists and text fields. It follows the finger on its handle, settles without a bounce and closes
 * on a flick down, a tap outside or Back.
 */
final class SheetView extends FrameLayout implements Choreographer.FrameCallback {
    private static final float OPEN_RATE = 26f, CLOSE_RATE = 30f;

    private final View scrim;
    private final LinearLayout panel;
    private final ScrollView scroll;
    private Runnable closed;
    /** 0 = away, 1 = open. */
    private float x, v, target, rate;
    private long last;
    private boolean moving, leaving;
    private VelocityTracker speed;
    private float downY, downX;

    /** Shows a sheet over the activity. {@code body} scrolls when it is taller than the screen. */
    static SheetView open(Activity a, String title, View body) {
        FrameLayout root = (FrameLayout) a.findViewById(android.R.id.content);
        SheetView s = new SheetView(a, title, body);
        root.addView(s, new FrameLayout.LayoutParams(-1, -1));
        return s;
    }

    /** The sheet on top, or null. */
    static SheetView top(Activity a) {
        ViewGroup root = (ViewGroup) a.findViewById(android.R.id.content);
        for (int i = root.getChildCount() - 1; i >= 0; i--) {
            View c = root.getChildAt(i);
            if (c instanceof SheetView && !((SheetView) c).leaving) return (SheetView) c;
        }
        return null;
    }

    private SheetView(Context c, String title, View body) {
        super(c);
        scrim = new View(c);
        scrim.setBackgroundColor(0xFF000000);
        scrim.setContentDescription("Close");
        scrim.setOnClickListener(new OnClickListener() { @Override public void onClick(View view) { close(); } });
        addView(scrim, new LayoutParams(-1, -1));

        panel = new Panel(c);
        panel.setClickable(true);
        panel.addView(new Handle(c, title), new LinearLayout.LayoutParams(-1, -2));
        scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        scroll.setPadding(Ui.dp(c, 20), 0, Ui.dp(c, 20), Ui.dp(c, 24));
        scroll.addView(body, new LayoutParams(-1, -2));
        panel.addView(scroll, new LinearLayout.LayoutParams(-1, -2, 0f));
        LayoutParams p = new LayoutParams(-1, -2, Gravity.BOTTOM);
        addView(panel, p);
        if (android.os.Build.VERSION.SDK_INT >= 28) panel.setAccessibilityPaneTitle(title);
        pose();
    }

    SheetView onClosed(Runnable r) { closed = r; return this; }

    @Override protected void onMeasure(int w, int h) {
        int full = MeasureSpec.getSize(h);
        // never taller than 88% of the screen, never wider than 640dp
        panel.getLayoutParams().width = Math.min(MeasureSpec.getSize(w), Ui.dp(getContext(), 640));
        ((LayoutParams) panel.getLayoutParams()).gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        ((Panel) panel).most = Math.round(full * .88f);
        super.onMeasure(w, h);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        pose();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        go(1f, OPEN_RATE);
    }

    @Override protected void onDetachedFromWindow() {
        Choreographer.getInstance().removeFrameCallback(this);
        moving = false;
        super.onDetachedFromWindow();
    }

    void close() { close(0f); }

    private void close(float velocity) {
        if (leaving) return;
        leaving = true;
        InputMethodManager im = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (im != null) im.hideSoftInputFromWindow(getWindowToken(), 0);
        v = velocity;
        go(0f, CLOSE_RATE);
    }

    private void go(float to, float r) {
        target = to;
        rate = r;
        if (Motion.off(getContext())) {
            x = to;
            v = 0;
            pose();
            if (to == 0f) post(new Runnable() { @Override public void run() { remove(); } });
            return;
        }
        if (!moving) {
            moving = true;
            last = 0;
            Choreographer.getInstance().postFrameCallback(this);
        }
    }

    /** A critically damped spring, stepped exactly, so a slow frame never makes it overshoot. */
    @Override public void doFrame(long now) {
        if (!moving) return;
        float dt = last == 0 ? 1f / 120 : Math.min(.05f, (now - last) / 1e9f);
        last = now;
        float d = x - target, e = (float) Math.exp(-rate * dt), k = v + rate * d;
        x = target + (d + k * dt) * e;
        v = (v - rate * k * dt) * e;
        if (Math.abs(x - target) < .001f && Math.abs(v) < .02f) {
            x = target;
            v = 0;
            moving = false;
        }
        pose();
        if (moving) Choreographer.getInstance().postFrameCallback(this);
        else if (target == 0f) remove();
    }

    private void pose() {
        float k = Math.max(0f, Math.min(1f, x));
        panel.setTranslationY((1f - k) * Math.max(1, panel.getHeight()));
        panel.setVisibility(panel.getHeight() == 0 || k > 0f ? VISIBLE : INVISIBLE);
        scrim.setAlpha(.6f * k);
    }

    private void remove() {
        ViewGroup p = (ViewGroup) getParent();
        if (p != null) p.removeView(this);
        Runnable r = closed;
        closed = null;
        if (r != null) r.run();
    }

    private boolean drag(MotionEvent e) {
        if (leaving) return true;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                moving = false;
                Choreographer.getInstance().removeFrameCallback(this);
                downY = e.getRawY();
                downX = x;
                speed = VelocityTracker.obtain();
                track(e);
                return true;
            case MotionEvent.ACTION_MOVE:
                x = Math.max(0f, Math.min(1f, downX - (e.getRawY() - downY) / Math.max(1, panel.getHeight())));
                track(e);
                pose();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                float vy = 0;
                if (speed != null) {
                    track(e);
                    speed.computeCurrentVelocity(1000);
                    vy = speed.getYVelocity();
                    speed.recycle();
                    speed = null;
                }
                float limit = Ui.dp(getContext(), 350), h = Math.max(1, panel.getHeight());
                if (e.getActionMasked() == MotionEvent.ACTION_UP && (vy > limit || (vy > -limit && x < .6f))) close(-vy / h);
                else {
                    v = -vy / h;
                    go(1f, OPEN_RATE);
                }
                return true;
            default:
                return true;
        }
    }

    /** The handle moves with the panel, so speed is measured against the screen. */
    private void track(MotionEvent e) {
        if (speed == null) return;
        MotionEvent m = MotionEvent.obtain(e);
        m.setLocation(e.getRawX(), e.getRawY());
        speed.addMovement(m);
        m.recycle();
    }

    private final class Handle extends LinearLayout {
        Handle(Context c, String title) {
            super(c);
            setOrientation(VERTICAL);
            setPadding(Ui.dp(c, 20), Ui.dp(c, 12), Ui.dp(c, 20), Ui.dp(c, 14));
            setMinimumHeight(Ui.dp(c, 84));
            View bar = new View(c);
            bar.setBackground(Kit.round(c, Ui.primary(c), 2));
            LayoutParams b = new LayoutParams(Ui.dp(c, 40), Ui.dp(c, 4));
            b.gravity = Gravity.CENTER_HORIZONTAL;
            b.bottomMargin = Ui.dp(c, 14);
            addView(bar, b);
            TextView t = Kit.head(c, title, 26, Ui.onSurface(c));
            if (android.os.Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true);
            addView(t);
        }

        @Override public boolean onTouchEvent(MotionEvent e) { return drag(e); }
    }

    /** The sheet itself: 28dp top corners and the trio's teal line along the top edge. */
    private static final class Panel extends LinearLayout {
        int most = Integer.MAX_VALUE;
        private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int accent;

        Panel(Context c) {
            super(c);
            setOrientation(VERTICAL);
            accent = Ui.primary(c);
            float r = Ui.dp(c, 28);
            android.graphics.drawable.GradientDrawable d = Kit.round(c, Ui.container(c), 28);
            d.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
            setBackground(d);
        }

        @Override protected void onMeasure(int w, int h) {
            super.onMeasure(w, MeasureSpec.makeMeasureSpec(Math.min(most, MeasureSpec.getSize(h)), MeasureSpec.AT_MOST));
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            float in = Ui.dp(getContext(), 28);
            rim.setShader(new LinearGradient(in, 0, w - in, 0, new int[]{accent & 0xFFFFFF, accent, accent & 0xFFFFFF}, null, Shader.TileMode.CLAMP));
        }

        @Override protected void dispatchDraw(Canvas c) {
            super.dispatchDraw(c);
            float in = Ui.dp(getContext(), 28);
            c.drawRect(in, 0, getWidth() - in, Ui.dp(getContext(), 2), rim);
        }
    }

    // ---- ready-made contents ----

    /** A 56dp line in a sheet with a hairline under it. */
    static View line(Context c, String text, String end, OnClickListener l) {
        LinearLayout box = Kit.column(c);
        Kit.Tap t = new Kit.Tap(c);
        t.setMinimumHeight(Ui.dp(c, 57));
        TextView a = Kit.body(c, text, 16, true, Ui.onSurface(c));
        a.setPadding(0, Ui.dp(c, 8), Ui.dp(c, 12), Ui.dp(c, 8));
        t.addView(a, new LinearLayout.LayoutParams(0, -2, 1f));
        if (end != null && end.length() > 0) t.addView(Kit.mono(c, end, 14, Ui.onSurfaceVar(c)));
        t.setOnClickListener(l);
        box.addView(t, new LinearLayout.LayoutParams(-1, -2));
        View hair = new View(c);
        hair.setBackgroundColor(Ui.divider(c));
        box.addView(hair, new LinearLayout.LayoutParams(-1, Math.max(1, Ui.dp(c, 1))));
        return box;
    }

    /** Plain reading text. */
    static TextView words(Context c, String s) {
        TextView t = Kit.body(c, s, 16, false, Ui.onSurfaceVar(c));
        t.setLineSpacing(0, 1.25f);
        return t;
    }
}
