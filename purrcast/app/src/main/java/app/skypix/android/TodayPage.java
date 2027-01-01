package app.skypix.android;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import app.skypix.core.Cards;
import app.skypix.core.Fmt;
import app.skypix.core.Icon;
import app.skypix.core.Insights;
import app.skypix.core.Outfit;
import app.skypix.core.Tip;
import app.skypix.core.Weather;
import app.skypix.core.Wmo;
import app.skypix.weather.R;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/** The weather, most useful first: the sky, one tip, your streak, the next hours, what to wear, the next days, then everything else. */
final class TodayPage implements Page {
    private static final String[] DAYS = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
    private static final int HOURS = 24;
    /** The detailed cards, in order, with their heights in dp. */
    private static final int[][] MORE = {{Cards.HOURLY, 150}, {Cards.UV_SAFE, 190}, {Cards.RECAP, 190}, {Cards.DETAILS, 196}, {Cards.SUN, 150}, {Cards.MOON, 150}, {Cards.LOCATION, 150}};

    private final MainActivity a;
    private final ScrollView scroll;
    private final LinearLayout col, banners, festiveBox, hours, days, moreTips, daysCard, hoursCard;
    private final TextView status, reward, moreTitle;
    private final RefreshButton refresh;
    private final SkyCard sky;
    private final View other;
    private final TextView otherMaps;
    private final TipRow tip;
    private final StreakCard streak;
    private final Kit.Tap wear;
    private final Kit.GlyphView wearCat;
    private final TextView wearTitle, wearText;
    private final LinearLayout moreCards;
    private final TextView share;
    private final HashMap<Integer, View> byKind = new HashMap<Integer, View>();
    private final List<Ui.CardView> cards = new ArrayList<Ui.CardView>();
    private String festiveKey = "", bannerKey = "";
    private Cards.Data data;
    private boolean visible;
    private int titleTaps;
    private long lastTap;

    TodayPage(final MainActivity a) {
        this.a = a;
        scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        col = Kit.column(a);
        col.setPadding(Ui.dp(a, 16), Ui.dp(a, 20), Ui.dp(a, 16), Ui.dp(a, 24));
        scroll.addView(col, new ViewGroup.LayoutParams(-1, -2));

        // header
        Kit.Tap head = plainRow();
        android.widget.ImageView logo = new android.widget.ImageView(a);
        logo.setImageResource(R.drawable.purrcast_mark);
        logo.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        logo.setClipToOutline(true);
        final int r = Ui.dp(a, 13);
        logo.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), r); }
        });
        head.addView(logo, new LinearLayout.LayoutParams(Ui.dp(a, 44), Ui.dp(a, 44)));
        LinearLayout titles = Kit.column(a);
        TextView title = Kit.head(a, "Purrcast", 23, Ui.onSurface(a));
        if (android.os.Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        title.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { tapTitle(); } });
        titles.addView(title);
        status = Kit.mono(a, "", 13, Ui.onSurfaceVar(a));
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        titles.addView(status, Kit.lp(a, -1, -2, 3));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1f);
        tp.leftMargin = tp.rightMargin = Ui.dp(a, 12);
        head.addView(titles, tp);
        refresh = new RefreshButton(a);
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                refresh.turn();
                a.refreshNow();
            }
        });
        head.addView(refresh, new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48)));
        col.addView(head, Kit.lp(a, -1, -2, 0));

        banners = Kit.column(a);
        col.addView(banners, Kit.lp(a, -1, -2, 6));

        sky = new SkyCard(a);
        col.addView(sky, Kit.lp(a, -1, -2, 12));

        // only while you look at a saved place
        LinearLayout o = new LinearLayout(a);
        otherMaps = Kit.button(a, "Open in Maps and Cats", false, new View.OnClickListener() { @Override public void onClick(View v) { a.openPlaceInMaps(); } });
        o.addView(otherMaps, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams rm = new LinearLayout.LayoutParams(-2, -2);
        rm.leftMargin = Ui.dp(a, 10);
        o.addView(Kit.button(a, "Remove", false, new View.OnClickListener() { @Override public void onClick(View v) { a.askRemovePlace(a.shownPlace()); } }), rm);
        other = o;
        col.addView(other, Kit.lp(a, -1, -2, 12));

        tip = new TipRow(a);
        col.addView(tip, Kit.lp(a, -1, -2, 12));
        streak = new StreakCard(a);
        streak.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { a.showCatClub(); } });
        col.addView(streak, Kit.lp(a, -1, -2, 12));

        reward = Kit.button(a, "", true, new View.OnClickListener() { @Override public void onClick(View v) { a.claimStreakReward(); } });
        col.addView(reward, Kit.lp(a, -1, -2, 12));
        festiveBox = Kit.column(a);
        col.addView(festiveBox, Kit.lp(a, -1, -2, 12));

        // next hours
        hoursCard = Kit.card(a, 0, 0, 18, 0, 14);
        TextView ht = Kit.head(a, "Next hours", 17, Kit.WHITE);
        heading(ht);
        ht.setPadding(Ui.dp(a, 20), 0, Ui.dp(a, 20), Ui.dp(a, 10));
        hoursCard.addView(ht);
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setClipToPadding(false);
        hs.setPadding(Ui.dp(a, 12), 0, Ui.dp(a, 12), 0);
        hours = new LinearLayout(a);
        hs.addView(hours);
        hoursCard.addView(hs, new LinearLayout.LayoutParams(-1, -2));
        hoursCard.setClipToOutline(true);
        col.addView(hoursCard, Kit.lp(a, -1, -2, 12));

        // what to wear
        wear = plainRow();
        wear.setPadding(Ui.dp(a, 16), Ui.dp(a, 18), Ui.dp(a, 20), Ui.dp(a, 18));
        wearCat = new Kit.GlyphView(a);
        wear.addView(wearCat, new LinearLayout.LayoutParams(Ui.dp(a, 88), Ui.dp(a, 88)));
        LinearLayout wt = Kit.column(a);
        wt.addView(Kit.body(a, "What to wear", 13, false, Kit.WHITE));
        wearTitle = Kit.head(a, "", 18, Kit.WHITE);
        heading(wearTitle);
        wt.addView(wearTitle, Kit.lp(a, -1, -2, 2));
        wearText = Kit.body(a, "", 14, false, Kit.WHITE);
        wt.addView(wearText, Kit.lp(a, -1, -2, 4));
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(0, -2, 1f);
        wp.leftMargin = Ui.dp(a, 16);
        wear.addView(wt, wp);
        col.addView(wear, Kit.lp(a, -1, -2, 12));

        // next days
        daysCard = Kit.card(a, 0, 20, 18, 20, 10);
        TextView dt = Kit.head(a, "Next days", 17, Kit.WHITE);
        heading(dt);
        daysCard.addView(dt, Kit.lp(a, -1, -2, 0));
        days = Kit.column(a);
        daysCard.addView(days, Kit.lp(a, -1, -2, 6));
        col.addView(daysCard, Kit.lp(a, -1, -2, 12));

        // everything else
        moreTitle = Kit.head(a, "More about today", 17, Ui.primary(a));
        heading(moreTitle);
        moreTitle.setPadding(Ui.dp(a, 4), 0, 0, 0);
        col.addView(moreTitle, Kit.lp(a, -1, -2, 24));
        moreTips = Kit.column(a);
        col.addView(moreTips, Kit.lp(a, -1, -2, 0));
        moreCards = Kit.column(a);
        col.addView(moreCards, Kit.lp(a, -1, -2, 0));
        share = Kit.button(a, "Share this weather", false, new View.OnClickListener() { @Override public void onClick(View v) { WeatherShare.share(a); } });
        col.addView(share, Kit.lp(a, -1, -2, 16));
        col.addView(Kit.body(a, "Weather and air: Open-Meteo.com. Place names: \u00a9 OpenStreetMap contributors.", 13, false, Ui.onSurfaceVar(a)), Kit.lp(a, -1, -2, 20));

        scroll.setOnScrollChangeListener(new View.OnScrollChangeListener() {
            @Override public void onScrollChange(View v, int x, int y, int ox, int oy) { sky.run(visible && y < sky.getBottom()); liven(); }
        });
    }

    private static void heading(TextView t) { if (android.os.Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true); }

    private Kit.Tap plainRow() {
        Kit.Tap t = new Kit.Tap(a);
        t.setClickable(false);
        t.setFocusable(false);
        return t;
    }

    @Override public View view() { return scroll; }

    @Override public ViewGroup column() { return col; }

    @Override public void visible(boolean on) {
        visible = on;
        sky.run(on && scroll.getScrollY() < Math.max(1, sky.getBottom()));
        liven();
    }

    /** The Captain's cape only moves while you can see it. */
    private void liven() {
        int y = scroll.getScrollY();
        streak.run(visible && streak.getBottom() > y && (scroll.getHeight() == 0 || streak.getTop() < y + scroll.getHeight()));
    }

    @Override public void tick(long now) {
        Kit.text(status, a.statusLine());
        if (data != null && data.ready()) { data.nowSec = now / 1000L; fillWeather(data); }
    }

    void setStatus(String s) { Kit.text(status, s); }

    void spinning(boolean on) { refresh.spin(on); }

    void top() { scroll.scrollTo(0, 0); }

    /** Brings a widget's card into view once the page is laid out. */
    void scrollTo(int kind) {
        final View t = kind == Cards.FORECAST ? daysCard : kind == Cards.OUTFIT ? wear : byKind.get(kind);
        if (t == null) return;
        scroll.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                scroll.getViewTreeObserver().removeOnPreDrawListener(this);
                int y = t.getTop();
                for (View p = (View) t.getParent(); p != null && p != col && p != scroll; p = (View) p.getParent()) y += p.getTop();
                scroll.scrollTo(0, Math.max(0, y - Ui.dp(a, 12)));
                return true;
            }
        });
    }

    @Override public void bind(Cards.Data d) {
        data = d;
        Kit.text(status, a.statusLine());
        fillBanners();
        fillFestive(d);
        streak.bind(d);
        int ready = Store.rewardReady(a);
        Kit.show(reward, ready > 0);
        if (ready > 0) Kit.text(reward, "Claim your day " + ready + " wallpaper");
        boolean saved = a.shownPlace().length() > 0;
        Kit.show(other, saved);
        boolean ok = d.ready();
        View[] needWeather = {sky, tip, hoursCard, wear, daysCard, moreTitle, moreTips, moreCards, share};
        for (View v : needWeather) Kit.show(v, ok);
        if (ok) fillWeather(d);
    }

    private void fillWeather(final Cards.Data d) {
        final Weather w = d.weather;
        Weather.Now n = w.now(d.nowSec);
        sky.bind(d, a.shownPlace().length() > 0);

        int color = sky.color();
        List<Insights.Insight> notes = Insights.compute(w, d.units, d.nowSec);
        tip.set(Tip.of(w, d.units, d.nowSec));

        // hours
        paint(hoursCard, color);
        int from = w.hourIndex(d.nowSec), count = Math.min(HOURS, w.hTime.length - from);
        while (hours.getChildCount() < count) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            if (hours.getChildCount() > 0) p.leftMargin = Ui.dp(a, 4);
            hours.addView(new HourCell(a), p);
        }
        for (int i = 0; i < hours.getChildCount(); i++) {
            HourCell c = (HourCell) hours.getChildAt(i);
            Kit.show(c, i < count);
            if (i < count) c.set(d, from + i, i == 0);
        }

        // wear
        paint(wear, color);
        Outfit.Pick o = Outfit.today(w, d.units, d.nowSec);
        wearCat.set(o.cat);
        Kit.text(wearTitle, o.title);
        StringBuilder items = new StringBuilder();
        for (int i = 0; i < o.items.size(); i++) items.append(i == 0 ? "" : ", ").append(i == 0 ? o.items.get(i) : o.items.get(i).toLowerCase(java.util.Locale.ENGLISH));
        Kit.text(wearText, items.toString());

        // days
        paint(daysCard, color);
        int day = w.dayIndex(d.nowSec), dn = Math.min(7, w.dTime.length - day);
        double lo = 1e9, hi = -1e9;
        for (int i = 0; i < dn; i++) {
            lo = Math.min(lo, w.dMin[day + i]);
            hi = Math.max(hi, w.dMax[day + i]);
        }
        while (days.getChildCount() < dn) days.addView(new DayRow(a), new LinearLayout.LayoutParams(-1, -2));
        for (int i = 0; i < days.getChildCount(); i++) {
            DayRow r = (DayRow) days.getChildAt(i);
            Kit.show(r, i < dn);
            if (i < dn) r.set(d, day + i, i == 0, lo, hi);
        }

        // the other notes, most serious first
        int extra = Math.max(0, Math.min(3, notes.size() - 1));
        while (moreTips.getChildCount() < extra) moreTips.addView(new TipRow(a), Kit.lp(a, -1, -2, 12));
        for (int i = 0; i < moreTips.getChildCount(); i++) {
            TipRow t = (TipRow) moreTips.getChildAt(i);
            Kit.show(t, i < extra);
            if (i < extra) t.set(Tip.of(notes.get(i + 1)));
        }

        if (cards.isEmpty()) {
            for (int[] m : MORE) {
                Ui.CardView c = new Ui.CardView(a, m[0], m[1], null, d);
                cards.add(c);
                byKind.put(m[0], c);
                moreCards.addView(c, Kit.lp(a, -1, -2, 12));
            }
        } else {
            for (Ui.CardView c : cards) c.set(d);
        }
    }

    private static void paint(View card, int color) {
        android.graphics.drawable.Drawable b = card.getBackground();
        if (b instanceof android.graphics.drawable.GradientDrawable) ((android.graphics.drawable.GradientDrawable) b).setColor(color);
        else card.setBackground(Kit.round(card.getContext(), color, 28));
    }

    private void fillFestive(Cards.Data d) {
        // 2 Jan 2027 (the owner): no Doom Claus, the next festival takes over by itself, and between festivals a positive line.
        app.skypix.core.Occasion.Card o = occasion(d);
        Kit.show(festiveBox, o != null);
        if (o == null) return;
        String key = o.label + o.headline + o.sub;
        if (key.equals(festiveKey)) return;
        festiveKey = key;
        festiveBox.removeAllViews();
        festiveBox.addView(new Ui.FestiveCard(a, o), new LinearLayout.LayoutParams(-1, -2));
    }

    /** The seasonal card for the place on Today, or null until there is a place. */
    private app.skypix.core.Occasion.Card occasion(Cards.Data d) {
        if (d.place == null) return null;
        int off = d.weather != null ? d.weather.utcOffset : d.tzOffset;
        java.util.Calendar cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"));
        cal.setTimeInMillis((d.nowSec + off) * 1000L);
        String mood = app.skypix.core.Occasion.CLOUDY;
        boolean cold = false;
        if (d.ready()) {
            Weather.Now n = d.weather.now(d.nowSec);
            mood = app.skypix.core.Occasion.mood(n.code, n.feels, n.isDay);
            double sum = 0;
            int many = 0;
            if (d.weather.dMax != null) for (double v : d.weather.dMax) if (!Double.isNaN(v)) { sum += v; many++; }
            cold = many > 0 && sum / many <= 10;
        }
        return app.skypix.core.Occasion.on(cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH) + 1, cal.get(java.util.Calendar.DAY_OF_MONTH),
                d.place.lat, app.skypix.core.Season.code(d.place), cold, mood, Store.festiveOn(a));
    }

    /** Things that stop the forecast from working, each with the one button that fixes it. */
    private void fillBanners() {
        final List<MainActivity.Banner> all = a.banners();
        StringBuilder key = new StringBuilder();
        for (MainActivity.Banner b : all) key.append(b.title).append('|');
        Kit.show(banners, !all.isEmpty());
        if (key.toString().equals(bannerKey)) return;
        bannerKey = key.toString();
        banners.removeAllViews();
        for (final MainActivity.Banner b : all) {
            LinearLayout box = Kit.card(a, Ui.primaryContainer(a), 20, 18, 20, 18);
            TextView t = Kit.head(a, b.title, 17, Ui.onPrimaryContainer(a));
            heading(t);
            box.addView(t);
            box.addView(Kit.body(a, b.body, 14, false, Ui.onPrimaryContainer(a)), Kit.lp(a, -1, -2, 6));
            box.addView(Kit.button(a, b.button, true, b.action), Kit.lp(a, -2, -2, 14));
            banners.addView(box, Kit.lp(a, -1, -2, 6));
        }
    }

    /** Seven quick taps on the name make it rain cats. */
    private void tapTitle() {
        long now = android.os.SystemClock.uptimeMillis();
        titleTaps = now - lastTap < 900 ? titleTaps + 1 : 1;
        lastTap = now;
        if (titleTaps < 7) return;
        titleTaps = 0;
        a.rainCats();
    }

    // ---- parts ----

    private final class TipRow extends Kit.Tap {
        private final Kit.GlyphView cat;
        private final TextView title, detail;
        private Tip shown;

        TipRow(Context c) {
            super(c);
            setBackground(Kit.round(c, Ui.container(c), 28));
            setPadding(Ui.dp(c, 18), Ui.dp(c, 14), Ui.dp(c, 18), Ui.dp(c, 14));
            cat = new Kit.GlyphView(c);
            addView(cat, new LayoutParams(Ui.dp(c, 44), Ui.dp(c, 44)));
            LinearLayout t = Kit.column(c);
            title = Kit.body(c, "", 15, true, Ui.onSurface(c));
            detail = Kit.mono(c, "", 13, Ui.onSurfaceVar(c));
            t.addView(title);
            t.addView(detail, Kit.lp(c, -1, -2, 3));
            LayoutParams p = new LayoutParams(0, -2, 1f);
            p.leftMargin = Ui.dp(c, 14);
            addView(t, p);
            setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) { if (shown != null && shown.from != null) SheetView.open(a, shown.from.title, SheetView.words(a, shown.from.detail)); }
            });
        }

        void set(Tip t) {
            shown = t;
            cat.set(t.icon);
            Kit.text(title, t.title);
            Kit.text(detail, t.detail);
            setClickable(t.from != null);
        }
    }

    private final class HourCell extends Kit.Tap {
        private final TextView hour, temp;
        private final Kit.GlyphView cat;
        private int at = -1;

        HourCell(Context c) {
            super(c);
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER_HORIZONTAL);
            setPadding(0, Ui.dp(c, 8), 0, Ui.dp(c, 8));
            setMinimumWidth(Math.round(Ui.dp(c, 62) * Kit.fontScale(c)));
            hour = Kit.mono(c, "", 13, Kit.WHITE);
            hour.setMaxLines(1);
            hour.setGravity(Gravity.CENTER_HORIZONTAL);
            addView(hour);
            cat = new Kit.GlyphView(c);
            LayoutParams p = new LayoutParams(Ui.dp(c, 40), Ui.dp(c, 40));
            p.topMargin = p.bottomMargin = Ui.dp(c, 5);
            addView(cat, p);
            temp = Kit.body(c, "", 15, true, Kit.WHITE);
            temp.setGravity(Gravity.CENTER_HORIZONTAL);
            addView(temp);
            setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { showHour(at); } });
        }

        void set(Cards.Data d, int i, boolean now) {
            Weather w = d.weather;
            at = i;
            Weather.Now n = now ? w.now(d.nowSec) : null;
            int code = now ? n.code : w.hCode[i];
            boolean day = now ? n.isDay : w.hDay[i];
            String h = now ? "Now" : Fmt.time(w.hTime[i], w.utcOffset, d.units.h24, false);
            Kit.text(hour, h);
            cat.set(Wmo.icon(code, day));
            Kit.text(temp, d.units.temp(now ? n.temp : w.hTemp[i]) + "\u00b0");
            if (now && getBackground() == null) setBackground(Kit.round(getContext(), 0x2EFFFFFF, 20));
            setContentDescription(h + ", " + temp.getText() + ", " + Wmo.label(code) + chance(w.hPop[i]));
        }
    }

    private static String chance(double pop) { return Double.isNaN(pop) ? "" : ", " + Math.round(pop) + "% chance of rain"; }

    private final class DayRow extends Kit.Tap {
        private final TextView day, lo, hi;
        private final Kit.GlyphView cat;
        private final Range bar;
        private int at = -1;

        DayRow(Context c) {
            super(c);
            float k = Kit.fontScale(c);
            setMinimumHeight(Ui.dp(c, 48));
            day = Kit.body(c, "", 15, true, Kit.WHITE);
            day.setSingleLine(true);
            addView(day, new LayoutParams(Math.round(Ui.dp(c, 52) * k), -2));
            cat = new Kit.GlyphView(c);
            LayoutParams p = new LayoutParams(Ui.dp(c, 34), Ui.dp(c, 34));
            p.leftMargin = Ui.dp(c, 10);
            addView(cat, p);
            lo = Kit.body(c, "", 15, false, Kit.WHITE);
            lo.setGravity(Gravity.END);
            LayoutParams q = new LayoutParams(Math.round(Ui.dp(c, 34) * k), -2);
            q.leftMargin = Ui.dp(c, 10);
            addView(lo, q);
            bar = new Range(c);
            LayoutParams b = new LayoutParams(0, Ui.dp(c, 6), 1f);
            b.leftMargin = b.rightMargin = Ui.dp(c, 10);
            addView(bar, b);
            hi = Kit.body(c, "", 15, true, Kit.WHITE);
            addView(hi, new LayoutParams(Math.round(Ui.dp(c, 34) * k), -2));
            setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { showDay(at); } });
        }

        void set(Cards.Data d, int i, boolean today, double low, double high) {
            Weather w = d.weather;
            at = i;
            String name = today ? "Today" : DAYS[Fmt.dow(w.dTime[i] + 43200, w.utcOffset)];
            Kit.text(day, name);
            cat.set(Wmo.icon(w.dCode[i], true));
            Kit.text(lo, d.units.temp(w.dMin[i]) + "\u00b0");
            Kit.text(hi, d.units.temp(w.dMax[i]) + "\u00b0");
            double span = Math.max(1, high - low);
            bar.set((float) ((w.dMin[i] - low) / span), (float) ((w.dMax[i] - low) / span));
            setContentDescription(name + ", " + Wmo.label(w.dCode[i]) + ", " + lo.getText() + " to " + hi.getText() + chance(w.dPop[i]));
        }
    }

    /** The day's low to high on the week's scale. */
    private static final class Range extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float from, to = 1;

        Range(Context c) { super(c); }

        void set(float f, float t) {
            if (f == from && t == to) return;
            from = f;
            to = t;
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), l = w * Math.max(0, from), r = Math.max(l + h, w * Math.min(1, to));
            p.setColor(0x33FFFFFF);
            c.drawRoundRect(0, 0, w, h, h / 2, h / 2, p);
            p.setColor(0xFFFFC15E);
            c.drawRoundRect(Math.min(l, w - h), 0, Math.min(r, w), h, h / 2, h / 2, p);
        }
    }

    /** 48dp round button whose arrow makes a full turn on a tap and keeps turning while the sky is being checked. */
    private static final class RefreshButton extends android.widget.FrameLayout {
        private final View arrow;
        private boolean busy, turning;

        RefreshButton(Context c) {
            super(c);
            setBackground(Kit.round(c, Ui.tonal(c), 26));
            arrow = Kit.icon(c, R.drawable.ic_refresh, Ui.primary(c));
            addView(arrow, new LayoutParams(Ui.dp(c, 24), Ui.dp(c, 24), Gravity.CENTER));
            setClickable(true);
            setFocusable(true);
            setContentDescription("Refresh the weather");
        }

        void spin(boolean on) {
            busy = on;
            if (on) turn();
        }

        void turn() {
            if (turning || Motion.off(getContext())) return;
            turning = true;
            arrow.setRotation(0f);
            arrow.animate().rotation(360f).setDuration(600).setInterpolator(Motion.EASE).withEndAction(new Runnable() {
                @Override public void run() {
                    turning = false;
                    if (busy && isShown()) turn();
                }
            }).start();
        }

        @Override protected void dispatchSetPressed(boolean pressed) { }

        @Override public void setPressed(boolean pressed) {
            boolean was = isPressed();
            super.setPressed(pressed);
            if (was != pressed) Motion.press(this, pressed);
        }

        @Override public CharSequence getAccessibilityClassName() { return "android.widget.Button"; }
    }

    // ---- one hour, one day: the numbers behind the picture ----

    private void fact(LinearLayout box, String name, String value) {
        if (value == null) return;
        LinearLayout row = new LinearLayout(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(a, 48));
        row.addView(Kit.body(a, name, 15, false, Ui.onSurfaceVar(a)), new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(Kit.body(a, value, 15, true, Ui.onSurface(a)));
        box.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private static String percent(double v) { return Double.isNaN(v) ? null : Math.round(v) + "%"; }

    private void showHour(int i) {
        if (data == null || !data.ready() || i < 0 || i >= data.weather.hTime.length) return;
        Weather w = data.weather;
        LinearLayout box = Kit.column(a);
        fact(box, "Weather", Tip.sentence(Wmo.label(w.hCode[i])));
        fact(box, "Temperature", data.units.t(w.hTemp[i]));
        if (!Double.isNaN(w.hFeels[i])) fact(box, "Feels like", data.units.t(w.hFeels[i]));
        fact(box, "Chance of rain", percent(w.hPop[i]));
        if (!Double.isNaN(w.hPrecip[i])) fact(box, "Rain", data.units.precip(w.hPrecip[i]));
        if (!Double.isNaN(w.hWind[i])) fact(box, "Wind", data.units.speedText(w.hWind[i]));
        if (!Double.isNaN(w.hUv[i])) fact(box, "UV index", String.valueOf(Math.round(w.hUv[i])));
        fact(box, "Humidity", percent(w.hHum[i]));
        SheetView.open(a, DAYS[Fmt.dow(w.hTime[i], w.utcOffset)] + ", " + Fmt.time(w.hTime[i], w.utcOffset, data.units.h24, false), box);
    }

    private void showDay(int i) {
        if (data == null || !data.ready() || i < 0 || i >= data.weather.dTime.length) return;
        Weather w = data.weather;
        LinearLayout box = Kit.column(a);
        fact(box, "Weather", Tip.sentence(Wmo.label(w.dCode[i])));
        fact(box, "Low and high", data.units.t(w.dMin[i]) + " to " + data.units.t(w.dMax[i]));
        fact(box, "Chance of rain", percent(w.dPop[i]));
        if (!Double.isNaN(w.dPrecip[i])) fact(box, "Rain", data.units.precip(w.dPrecip[i]));
        if (!Double.isNaN(w.dUv[i])) fact(box, "Highest UV index", String.valueOf(Math.round(w.dUv[i])));
        if (w.dSunrise[i] > 0) fact(box, "Sunrise", data.units.time(w.dSunrise[i], w.utcOffset, true));
        if (w.dSunset[i] > 0) fact(box, "Sunset", data.units.time(w.dSunset[i], w.utcOffset, true));
        String[] full = {"Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"};
        SheetView.open(a, full[Fmt.dow(w.dTime[i] + 43200, w.utcOffset)], box);
    }
}
