package app.skypix.android;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import app.skypix.core.Cards;
import app.skypix.core.Festive;
import app.skypix.core.Glyphs;
import app.skypix.core.Icon;
import app.skypix.core.PlaceLine;
import app.skypix.core.Reaction;
import app.skypix.core.Sky;
import app.skypix.core.Weather;
import app.skypix.weather.R;

import java.util.List;

/** Where you are and every saved place, each in the colour of its own sky. Tap one to see it on Today. */
final class PlacesPage implements Page {
    private final MainActivity a;
    private final ScrollView scroll;
    private final LinearLayout col;
    private static final int FIRST = 1;

    PlacesPage(final MainActivity a) {
        this.a = a;
        scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        col = Kit.column(a);
        col.setPadding(Ui.dp(a, 16), Ui.dp(a, 24), Ui.dp(a, 16), Ui.dp(a, 24));
        scroll.addView(col, new ViewGroup.LayoutParams(-1, -2));
        LinearLayout head = new LinearLayout(a);
        head.setGravity(Gravity.BOTTOM);
        LinearLayout t = Kit.column(a);
        TextView h = Kit.head(a, "Places", 26, Ui.onSurface(a));
        if (android.os.Build.VERSION.SDK_INT >= 28) h.setAccessibilityHeading(true);
        t.addView(h);
        t.addView(Kit.mono(a, "Widgets can show any of these", 13, Ui.onSurfaceVar(a)), Kit.lp(a, -1, -2, 4));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1f);
        tp.rightMargin = Ui.dp(a, 12);
        head.addView(t, tp);
        Kit.RoundButton add = new Kit.RoundButton(a, R.drawable.ic_plus, "Add a place", Ui.primary(a), Ui.onPrimary(a));
        add.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { a.openAddPlace(); } });
        head.addView(add, new LinearLayout.LayoutParams(Ui.dp(a, 52), Ui.dp(a, 52)));
        col.addView(head, Kit.lp(a, -1, -2, 0));
    }

    @Override public View view() { return scroll; }

    @Override public ViewGroup column() { return col; }

    @Override public void visible(boolean on) { }

    @Override public void tick(long now) { bind(null); }

    @Override public void bind(Cards.Data unused) {
        List<Places.Saved> saved = Places.list(a);
        int want = saved.size() + 1;
        while (col.getChildCount() - FIRST < want) {
            col.addView(new PlaceCard(a), Kit.lp(a, -1, -2, col.getChildCount() == FIRST ? 18 : 12));
        }
        while (col.getChildCount() - FIRST > want) col.removeViewAt(col.getChildCount() - 1);
        ((PlaceCard) col.getChildAt(FIRST)).here(Store.data(a));
        for (int i = 0; i < saved.size(); i++) ((PlaceCard) col.getChildAt(FIRST + 1 + i)).set(saved.get(i));
    }

    /** Scrolls to the newest place and lets it rise. */
    void showNewest() {
        final View last = col.getChildAt(col.getChildCount() - 1);
        Motion.rise(last, 0);
        scroll.post(new Runnable() { @Override public void run() { scroll.smoothScrollTo(0, last.getBottom()); } });
    }

    private final class PlaceCard extends Kit.Tap {
        private final TextView name, line, temp;
        private final Kit.GlyphView cat;
        private String id = "";

        PlaceCard(Context c) {
            super(c);
            setMinimumHeight(Ui.dp(c, 116));
            setPadding(Ui.dp(c, 20), Ui.dp(c, 14), Ui.dp(c, 20), Ui.dp(c, 14));
            LinearLayout t = Kit.column(c);
            name = Kit.head(c, "", 18, Kit.WHITE);
            line = Kit.mono(c, "", 13, Kit.WHITE);
            t.addView(name);
            t.addView(line, Kit.lp(c, -1, -2, 4));
            LayoutParams p = new LayoutParams(0, -2, 1f);
            p.rightMargin = Ui.dp(c, 8);
            addView(t, p);
            cat = new Kit.GlyphView(c);
            boolean large = Kit.fontScale(c) > 1.3f; // big letters get the room, the cat gives it
            LayoutParams k = new LayoutParams(Ui.dp(c, large ? 48 : 72), Ui.dp(c, large ? 48 : 72));
            k.rightMargin = Ui.dp(c, large ? 6 : 12);
            addView(cat, k);
            temp = Kit.head(c, "", 36, Kit.WHITE);
            Kit.dipSize(temp, large ? 36 : 44);
            addView(temp);
            setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { a.showPlace(id); } });
            setOnLongClickListener(new OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    if (id.length() == 0) return false;
                    a.openPlaceMenu(id);
                    return true;
                }
            });
        }

        void here(Cards.Data d) {
            id = "";
            if (!Store.anyLocation(a)) fill("Where you are", "Tap to allow location", null);
            else fill(d.place == null ? "Finding you\u2026" : d.place.shortName(), "You are here", d.weather);
        }

        void set(Places.Saved s) {
            id = s.id;
            long now = System.currentTimeMillis(), added = Places.addedAt(s.id);
            Weather w = Places.loadWeather(a, s.id);
            fill(s.name, PlaceLine.of(w, now / 1000L, added > 0 ? now - added : -1, android.text.format.DateFormat.is24HourFormat(a)), w);
        }

        private void fill(String n, String l, Weather w) {
            long now = System.currentTimeMillis() / 1000L;
            Kit.text(name, n);
            Kit.text(line, l);
            int color;
            if (w == null) {
                color = Sky.color(0, false);
                cat.set(Icon.PIN);
                Kit.text(temp, "");
            } else {
                Weather.Now q = w.now(now);
                color = Sky.color(q.code, q.isDay);
                Icon ic = Reaction.now(w, q, now);
                Festive.Info f = Store.festive(a);
                if (f.phase == Festive.Phase.CHRISTMAS && Glyphs.cats) cat.setArt("pair_" + Festive.trioMood(Glyphs.catFor(ic), f.peak()));
                else cat.set(ic);
                Kit.text(temp, Store.units(a).temp(q.temp) + "\u00b0");
            }
            android.graphics.drawable.Drawable b = getBackground();
            if (b instanceof android.graphics.drawable.GradientDrawable) ((android.graphics.drawable.GradientDrawable) b).setColor(color);
            else setBackground(Kit.round(getContext(), color, 28));
            setContentDescription("Show " + n + ". " + l + (w == null ? "" : ". " + temp.getText()));
        }
    }
}
