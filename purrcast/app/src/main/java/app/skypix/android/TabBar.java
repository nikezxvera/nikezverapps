package app.skypix.android;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.skypix.core.Tabs;
import app.skypix.weather.R;

/** Today, Places, Settings. The tinted pill slides behind the picked icon. */
final class TabBar extends FrameLayout {
    interface Picked { void pick(int tab); }

    private static final int[] ICONS = {R.drawable.ic_today, R.drawable.ic_places, R.drawable.ic_settings};
    private final Item[] items = new Item[3];
    private final View pill;
    private int at;

    TabBar(Context c, final Picked p) {
        super(c);
        setBackgroundColor(Ui.bg(c));
        pill = new View(c);
        pill.setBackground(Kit.round(c, Ui.tonal(c), 17));
        LayoutParams pp = new LayoutParams(Ui.dp(c, 68), Ui.dp(c, 34));
        pp.topMargin = Ui.dp(c, 10);
        addView(pill, pp);
        LinearLayout row = new LinearLayout(c);
        row.setPadding(Ui.dp(c, 12), Ui.dp(c, 8), Ui.dp(c, 12), Ui.dp(c, 6));
        for (int i = 0; i < 3; i++) {
            final int k = i;
            items[i] = new Item(c, ICONS[i], Tabs.NAMES[i]);
            items[i].setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { p.pick(k); } });
            row.addView(items[i], new LinearLayout.LayoutParams(0, -2, 1f));
        }
        addView(row, new LayoutParams(-1, -2));
        View line = new View(c);
        line.setBackgroundColor(Ui.divider(c));
        addView(line, new LayoutParams(-1, Math.max(1, Ui.dp(c, 1))));
        for (int i = 0; i < 3; i++) items[i].on(i == 0);
    }

    void set(int tab, boolean animate) {
        at = tab;
        for (int i = 0; i < 3; i++) items[i].on(i == tab);
        float x = spot();
        pill.animate().cancel();
        if (animate && getWidth() > 0) pill.animate().translationX(x).setDuration(200).setInterpolator(Motion.EASE).start();
        else pill.setTranslationX(x);
    }

    private float spot() {
        float side = Ui.dp(getContext(), 12), cell = (getWidth() - 2 * side) / 3f;
        return side + cell * at + (cell - Ui.dp(getContext(), 68)) / 2f;
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        pill.setTranslationX(spot());
    }

    private static final class Item extends LinearLayout {
        private final ImageView icon;
        private final TextView label;

        Item(Context c, int res, String name) {
            super(c);
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER_HORIZONTAL);
            setPadding(0, Ui.dp(c, 7), 0, Ui.dp(c, 4));
            setMinimumHeight(Ui.dp(c, 62));
            icon = Kit.icon(c, res, 0);
            addView(icon, new LayoutParams(Ui.dp(c, 24), Ui.dp(c, 24)));
            label = Kit.body(c, name, 13, true, 0);
            label.setGravity(Gravity.CENTER);
            LayoutParams p = new LayoutParams(-2, -2);
            p.topMargin = Ui.dp(c, 8);
            addView(label, p);
            setClickable(true);
            setFocusable(true);
        }

        void on(boolean v) {
            setSelected(v);
            int ink = v ? Ui.primary(getContext()) : Ui.onSurfaceVar(getContext());
            icon.setImageTintList(ColorStateList.valueOf(ink));
            label.setTextColor(ink);
        }

        @Override protected void dispatchSetPressed(boolean pressed) { }

        @Override public void setPressed(boolean pressed) {
            boolean was = isPressed();
            super.setPressed(pressed);
            if (was != pressed) Motion.press(this, pressed);
        }

        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo i) {
            super.onInitializeAccessibilityNodeInfo(i);
            i.getExtras().putCharSequence("AccessibilityNodeInfo.roleDescription", "Tab");
        }
    }
}
