package app.skypix.android;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Bundle;
import android.widget.RemoteViews;

import app.skypix.core.Cards;
import app.skypix.core.Variants;
import app.skypix.weather.R;

/** Renders widgets (a light and a dark bitmap each) and pushes them to the launcher. */
final class WidgetUpdater {
    private WidgetUpdater() {}

    /** Sharpest size we may draw one bitmap at: the launcher caps a widget's bitmaps near 1.5 screens, and we send two (light and dark). */
    private static int maxPixels(Context ctx) {
        android.util.DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        return (int) Math.min(2600000L, Math.max(900000L, (long) (dm.widthPixels * (long) dm.heightPixels * 0.55)));
    }

    /** Redraws every widget in the background, once, shortly after the last change. For anything the user taps. */
    static void updateSoon(Context ctx) {
        final Context app = ctx.getApplicationContext();
        Work.debounce("widgets", 300, new Runnable() {
            @Override public void run() { updateAll(app); }
        });
    }

    static void updateAll(Context ctx) {
        Context app = ctx.getApplicationContext();
        Store.applyHero(app);
        AppWidgetManager m = AppWidgetManager.getInstance(app);
        for (int v = 0; v < Widgets.ALL.length; v++) {
            int[] ids = m.getAppWidgetIds(new ComponentName(app, Widgets.ALL[v]));
            for (int id : ids) update(app, m, v, id, null);
        }
    }

    /** Redraws just one widget (e.g. right after its place was chosen). */
    static void updateOne(Context ctx, int widgetId) {
        Context app = ctx.getApplicationContext();
        AppWidgetManager m = AppWidgetManager.getInstance(app);
        for (int v = 0; v < Widgets.ALL.length; v++) {
            for (int id : m.getAppWidgetIds(new ComponentName(app, Widgets.ALL[v]))) {
                if (id == widgetId) update(app, m, v, id, null);
            }
        }
    }

    /** Distinct saved-place ids that at least one widget is showing. */
    static java.util.Set<String> placesInUse(Context ctx) {
        java.util.Set<String> out = new java.util.HashSet<String>();
        AppWidgetManager m = AppWidgetManager.getInstance(ctx);
        for (Class<?> c : Widgets.ALL) {
            for (int id : m.getAppWidgetIds(new ComponentName(ctx, c))) {
                String p = Places.widgetPlace(ctx, id);
                if (p.length() > 0) out.add(p);
            }
        }
        return out;
    }

    static boolean isClock(int variant) {
        return Variants.KIND[variant] >= Cards.CLOCK_BIG && Variants.KIND[variant] <= Cards.CLOCK_SCHEDULE;
    }

    static int clockCount(Context ctx) {
        AppWidgetManager m = AppWidgetManager.getInstance(ctx);
        int n = 0;
        for (int v = 0; v < Widgets.ALL.length; v++) {
            if (isClock(v)) n += m.getAppWidgetIds(new ComponentName(ctx, Widgets.ALL[v])).length;
        }
        return n;
    }

    /** Redraws only the clock widgets (called every minute while the phone is awake). */
    static void updateClocks(Context ctx) {
        Context app = ctx.getApplicationContext();
        AppWidgetManager m = AppWidgetManager.getInstance(app);
        for (int v = 0; v < Widgets.ALL.length; v++) {
            if (!isClock(v)) continue;
            for (int id : m.getAppWidgetIds(new ComponentName(app, Widgets.ALL[v]))) {
                try {
                    synchronized (FLIPS) {
                        if (playing) return;   // the unlock animation shows the clocks now; updateAll follows it with the right minute
                        update(app, m, v, id, null);
                    }
                } catch (Throwable t) {
                    Ui.report("clock widget", t);
                }
            }
        }
    }

    static int count(Context ctx) {
        AppWidgetManager m = AppWidgetManager.getInstance(ctx);
        int n = 0;
        for (Class<?> c : Widgets.ALL) n += m.getAppWidgetIds(new ComponentName(ctx, c)).length;
        return n;
    }

    static void update(Context ctx, AppWidgetManager m, int variant, int id, Cards.Data d) {
        // a different hero look (mask and cape colour) every time a widget is refreshed
        app.skypix.core.Glyphs.heroVariant = new java.util.Random().nextInt(app.skypix.core.Glyphs.HERO_RANDOM_LOOKS);
        app.skypix.core.Glyphs.festiveLook = app.skypix.core.Festive.heroLook(Store.festive(ctx));   // the date may have moved into or out of a festive phase since the process started
        push(ctx, m, variant, id, d, -1, 1f);
    }

    /**
     * @param onlyTheme -1 = send both light and dark bitmaps, 0 = light only, 1 = dark only
     * @param scale     render-resolution multiplier (animation frames use less to stay cheap)
     */
    private static void push(Context ctx, AppWidgetManager m, int variant, int id, Cards.Data d, int onlyTheme, float scale) {
        int kind = Variants.KIND[variant];
        if (d == null) d = Places.dataForWidget(ctx, id);
        int[] wh = sizeFor(m, variant, id);
        int w = wh[0], h = wh[1];

        float u = ctx.getResources().getDisplayMetrics().density * scale;
        int cap = maxPixels(ctx);
        while (w * u * h * u > cap && u > 1f) u *= 0.95f;
        int pw = Math.max(1, Math.round(w * u)), ph = Math.max(1, Math.round(h * u));

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_frame);
        if (onlyTheme != 1) rv.setImageViewBitmap(R.id.img_light, draw(ctx, kind, w, h, u, pw, ph, false, d));
        if (onlyTheme != 0) rv.setImageViewBitmap(R.id.img_dark, draw(ctx, kind, w, h, u, pw, ph, true, d));
        rv.setContentDescription(R.id.root, Cards.describe(kind, d));

        Intent i = new Intent(ctx, MainActivity.class).setAction(Intent.ACTION_MAIN)
                .putExtra("from_widget", kind)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(ctx, 100 + variant, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        rv.setOnClickPendingIntent(R.id.root, pi);
        m.updateAppWidget(id, rv);
    }

    static int[] sizeFor(AppWidgetManager m, int variant, int id) {
        return sizeFor(m, variant, id, false);
    }

    /**
     * The widget's size in dp as this launcher reports it. Launchers differ: most give portrait width in MIN_WIDTH and
     * height in MAX_HEIGHT (landscape swaps them); some report nothing or zeros, so fall back to the provider's own size.
     */
    static int[] sizeFor(AppWidgetManager m, int variant, int id, boolean landscape) {
        int[] def = {Variants.widthDp(variant), Variants.heightDp(variant)};
        Bundle o = m.getAppWidgetOptions(id);
        int w = 0, h = 0;
        if (o != null) {
            w = o.getInt(landscape ? AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH : AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
            h = o.getInt(landscape ? AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT : AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
            if (w < 40) w = Math.max(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0), o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0));
            if (h < 30) h = Math.max(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0), o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0));
        }
        if (w < 40) w = def[0];
        if (h < 30) h = def[1];
        return new int[]{Math.min(w, 700), Math.min(h, 700)};
    }

    /** The last frames sent to each widget; Android may take them back whenever it needs the memory. */
    private static final class Flip {
        final String key;
        final java.lang.ref.SoftReference<RemoteViews> views;
        Flip(String key, RemoteViews v) { this.key = key; views = new java.lang.ref.SoftReference<RemoteViews>(v); }
    }
    private static final java.util.Map<Integer, Flip> FLIPS = new java.util.concurrent.ConcurrentHashMap<Integer, Flip>();
    private static int[] frameIds;

    /** True while the unlock animation plays: the minute tick leaves the clocks alone then, and the still widgets follow right after. */
    static volatile boolean playing;

    /**
     * Sends every widget ONE update that carries the whole animation as a ViewFlipper of pre-drawn pictures;
     * the launcher then plays it by itself, so nothing depends on how fast it accepts updates.
     * All of them are drawn first and sent together, so the widgets move at the same time.
     * The caller restores the still widgets afterwards with {@link #updateAll}.
     *
     * @return how long to let them play, in milliseconds (0 = no widgets)
     */
    static long animateAll(Context ctx, boolean dark) {
        AppWidgetManager m = AppWidgetManager.getInstance(ctx);
        android.util.DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        long limit = (long) (dm.widthPixels * (long) dm.heightPixels * 4L * 1.5);
        java.util.Map<Integer, RemoteViews> all = new java.util.LinkedHashMap<Integer, RemoteViews>();
        int longest = 0;
        for (int v = 0; v < Widgets.ALL.length; v++) {
            for (int id : m.getAppWidgetIds(new ComponentName(ctx, Widgets.ALL[v]))) {
                try {
                    all.put(id, flipbook(ctx, m, v, id, dark, limit));
                    longest = Math.max(longest, Cards.playFor(Variants.KIND[v]));
                } catch (Throwable t) {
                    Ui.report("animate widget " + Variants.KEY[v], t);
                }
            }
        }
        synchronized (FLIPS) {
            playing = true;
            for (java.util.Map.Entry<Integer, RemoteViews> e : all.entrySet()) {
                try {
                    m.updateAppWidget(e.getKey(), e.getValue());
                } catch (Throwable t) {
                    Ui.report("play widget", t);
                }
            }
        }
        return longest * (long) Cards.PICTURE_MS;
    }

    private static RemoteViews flipbook(Context ctx, AppWidgetManager m, int variant, int id, boolean dark, long limit) {
        int kind = Variants.KIND[variant];
        Cards.Data d = Places.dataForWidget(ctx, id);
        int[] wh = sizeFor(m, variant, id);
        int w = wh[0], h = wh[1];
        float u0 = ctx.getResources().getDisplayMetrics().density;

        // same weather, time, place, size and theme as last time: send the same pictures again instead of drawing new ones
        String key = kind + "|" + w + "x" + h + "|" + dark + "|" + d.units.fahrenheit + d.units.mph + d.units.h24 + "|" + d.bgAlpha + d.transparentDark + d.youTop + "," + d.youP0
                + "|" + app.skypix.core.Glyphs.cats + app.skypix.core.Glyphs.festiveLook + (d.festive == null ? "" : d.festive.phase.id()) + d.event + (d.recap == null) + "|" + (d.weather == null ? 0 : d.weather.fetchedAtMs)
                + "|" + (d.place == null ? "" : d.place.title()) + "|" + (d.nowSec + d.tzOffset) / (isClock(variant) ? 60L : hourOnly(kind) ? 3600L : 300L);
        Flip old = FLIPS.get(id);
        RemoteViews kept = old != null && old.key.equals(key) ? old.views.get() : null;
        if (kept != null) return kept;
        FLIPS.remove(id);

        // rain, stars and resting cats repeat: draw thumbnails first to see which pictures are really different
        int n = Cards.PICTURES, tw = Math.max(1, Math.round(w * .5f)), th = Math.max(1, Math.round(h * .5f));
        int[] same = new int[n];
        Bitmap[] small = new Bitmap[n];
        int different = 0;
        for (int i = 0; i < n; i++) {
            d.anim = i * Cards.PICTURE_MS / 1000f;
            Bitmap b = draw(ctx, kind, w, h, .5f, tw, th, dark, d);
            same[i] = i;
            for (int j = i - 1; j >= 0 && same[i] == i; j--) if (small[j] != null && b.sameAs(small[j])) same[i] = j;
            if (same[i] == i) { small[i] = b; different++; } else b.recycle();
        }
        for (Bitmap b : small) if (b != null) b.recycle();

        // keep all pictures of this widget well inside the system's per-update bitmap budget; fewer pictures can be sharper
        double full = (double) different * 4.0 * (w * u0) * (h * u0);
        float u = u0 * (float) Math.max(0.25, Math.min(1, Math.sqrt(limit * 0.4 / full)));
        int pw = Math.max(1, Math.round(w * u)), ph = Math.max(1, Math.round(h * u));
        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_anim);
        if (frameIds == null) {
            int[] ids = new int[n];
            for (int i = 0; i < n; i++) ids[i] = ctx.getResources().getIdentifier("f" + i, "id", ctx.getPackageName());
            frameIds = ids;
        }
        Bitmap[] pic = new Bitmap[n];
        for (int i = 0; i < n; i++) {
            d.anim = i * Cards.PICTURE_MS / 1000f;
            pic[i] = same[i] == i ? draw(ctx, kind, w, h, u, pw, ph, dark, d) : pic[same[i]];   // RemoteViews carries a repeated bitmap once
            rv.setImageViewBitmap(frameIds[i], pic[i]);
        }
        d.anim = -1;
        rv.setContentDescription(R.id.root, Cards.describe(kind, d));
        Intent in = new Intent(ctx, MainActivity.class).setAction(Intent.ACTION_MAIN)
                .putExtra("from_widget", kind)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        rv.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(ctx, 100 + variant, in,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        FLIPS.put(id, new Flip(key, rv));
        return rv;
    }

    /** Cards that only change with the hour; the others count minutes ("rain in 20 min", daylight left). */
    private static boolean hourOnly(int kind) {
        return kind == Cards.NOW || kind == Cards.NOW_WIDE || kind == Cards.ICON || kind == Cards.BIG || kind == Cards.CLASSIC || kind == Cards.FORECAST || kind == Cards.LINE_DAILY;
    }

    static Bitmap draw(Context ctx, int kind, int wDp, int hDp, float u, int pw, int ph, boolean dark, Cards.Data d) {
        Bitmap b = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888);
        Cards.render(new AndroidGfx(new Canvas(b)).ownFonts(ctx), kind, pw / u, ph / u, u, dark, d);
        return b;
    }
}
