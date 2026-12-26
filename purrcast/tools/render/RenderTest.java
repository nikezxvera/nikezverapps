package app.skypix.android;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Path;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;

import app.skypix.core.Cards;
import app.skypix.core.Festive;
import app.skypix.core.Glyphs;
import app.skypix.tools.Samples;

import org.junit.Assert;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowSystemClock;

import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;
import java.util.TimeZone;

/** Draws the real views to pictures for a look; run it with scripts/render.sh. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "w390dp-h844dp-night-xhdpi", application = android.app.Application.class, instrumentedPackages = "app.skypix.android")
public class RenderTest {
    private static final String[] SKIES = {"clear", "partly", "rain", "stormnow", "snow", "cloudy", "fog", "night", "hot", "haze", "sunrise", "sunset", "wetnight", "cloudynight"};
    private MainActivity a;

    private static boolean part(String p) {
        String want = System.getProperty("render.part", "");
        return want.isEmpty() || want.equals(p);
    }

    @Before public void setUp() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"));
        // the app reads this clock too, never the computer's own
        SystemClock.setCurrentTimeMillis(1797000000000L - 1797000000000L % 60000 + 3600000 * 4 + 42 * 60000 + 5000);
        for (String p : new String[]{"com.nikopick.zamoled", "app.mapsandcats"}) {
            android.content.pm.PackageInfo i = new android.content.pm.PackageInfo();
            i.packageName = p;
            i.applicationInfo = new android.content.pm.ApplicationInfo();
            i.applicationInfo.packageName = p;
            org.robolectric.shadows.ShadowPackageManager m = Shadows.shadowOf(RuntimeEnvironment.getApplication().getPackageManager());
            m.installPackage(i);
            android.content.ComponentName n = new android.content.ComponentName(p, p + ".Main");
            m.addActivityIfNotPresent(n);
            android.content.IntentFilter f = new android.content.IntentFilter(android.content.Intent.ACTION_MAIN);
            f.addCategory(android.content.Intent.CATEGORY_LAUNCHER);
            f.addCategory(android.content.Intent.CATEGORY_DEFAULT);
            m.addIntentFilterForActivity(n, f);
        }
        AndroidGfx.init(RuntimeEnvironment.getApplication());
        a = Robolectric.buildActivity(MainActivity.class).get();
        a.setTheme(android.R.style.Theme_DeviceDefault_NoActionBar);
        Glyphs.cats = true;
        Trio.forgetInstalled();
    }

    static Cards.Data data(String s, boolean h24) {
        String base = s.equals("hot") || s.equals("haze") || s.equals("sunrise") || s.equals("sunset") ? "clear" : s.equals("wetnight") || s.equals("cloudynight") ? "night" : s;
        Cards.Data d = Samples.data(base, false, h24);
        if (s.equals("clear")) { d.weather.temp = 24; d.weather.feels = 26; }
        if (s.equals("hot")) { d.weather.temp = 35; d.weather.feels = 40; }
        if (s.equals("haze")) d.weather.aqi = 132;
        if (s.equals("sunrise")) { d.nowSec = d.weather.dSunrise[0] + 600; d.weather.curTime = d.nowSec; d.weather.isDay = true; d.weather.temp = 24; d.weather.feels = 25; }
        if (s.equals("sunset")) { d.nowSec = d.weather.dSunset[0] - 600; d.weather.curTime = d.nowSec; d.weather.temp = 28; d.weather.feels = 31; }
        if (s.equals("night")) java.util.Arrays.fill(d.weather.hCode, 0);
        if (s.equals("night")) d.weather.code = 0;
        if (s.equals("wetnight")) java.util.Arrays.fill(d.weather.hPop, 80);
        if (s.equals("cloudynight")) d.weather.code = 3;
        return d;
    }

    private static Bitmap shot(View v, int w, int h, float radius) {
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), h > 0 ? View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY) : View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        v.layout(0, 0, v.getMeasuredWidth(), v.getMeasuredHeight());
        Bitmap b = Bitmap.createBitmap(v.getMeasuredWidth(), v.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(Ui.bg(v.getContext()));
        if (radius > 0) {
            Path p = new Path();
            p.addRoundRect(0, 0, b.getWidth(), b.getHeight(), radius, radius, Path.Direction.CW);
            c.clipPath(p);
        }
        v.draw(c);
        return b;
    }

    private static void save(Bitmap b, String name) throws Exception {
        try (FileOutputStream o = new FileOutputStream(new File(System.getProperty("render.out"), name + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }

    private static Bitmap sheet(java.util.List<Bitmap> all, int cols) {
        int w = 0, h = 0, gap = 16, rows = (all.size() + cols - 1) / cols;
        for (Bitmap b : all) { w = Math.max(w, b.getWidth()); h = Math.max(h, b.getHeight()); }
        Bitmap s = Bitmap.createBitmap(cols * (w + gap), rows * (h + gap), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(s);
        c.drawColor(0xFF303030);
        for (int i = 0; i < all.size(); i++) c.drawBitmap(all.get(i), i % cols * (w + gap), i / cols * (h + gap), null);
        return s;
    }

    private static void pass(int ms) { ShadowSystemClock.advanceBy(Duration.ofMillis(ms)); }

    /** Lets a running card live for a while, frame by frame. */
    private static void live(View v, int w, int ms, int step) {
        for (int t = 0; t < ms; t += step) { shot(v, w, 0, 0); pass(step); }
    }

    private int dp(float v) { return Ui.dp(a, v); }

    @Test public void card() throws Exception {
        Assume.assumeTrue(part("card"));
        java.util.List<Bitmap> all = new java.util.ArrayList<Bitmap>(), festive = new java.util.ArrayList<Bitmap>(), sizes = new java.util.ArrayList<Bitmap>();
        for (String s : SKIES) for (int f = 0; f < 2; f++) {
            Cards.Data d = data(s, false);
            if (f == 1) d.festive = Festive.on(2026, 12, 24);
            SkyCard c = new SkyCard(a);
            c.bind(d, false);
            c.run(true);
            live(c, dp(358), 900, 40);
            (f == 0 ? all : festive).add(shot(c, dp(358), 0, dp(28)));
        }
        save(sheet(all, 5), "card");
        save(sheet(festive, 5), "card-festive");
        for (int w : new int[]{288, 328, 380, 600}) {
            SkyCard c = new SkyCard(a);
            c.bind(data(w == 328 ? "stormnow" : "rain", w != 380), w == 600);
            c.run(true);
            live(c, dp(w), 900, 40);
            sizes.add(shot(c, dp(w), 0, dp(28)));
        }
        save(sheet(sizes, 2), "card-sizes");
        // animations off, cats off (mid-push and still), and a saved place in another time zone
        sizes.clear();
        android.provider.Settings.Global.putFloat(a.getContentResolver(), android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 0);
        for (String s : new String[]{"rain", "snow", "stormnow"}) sizes.add(quick(s, false, 0));
        android.app.Activity win = Robolectric.buildActivity(android.app.Activity.class).setup().get();
        SkyCard still = new SkyCard(win);
        win.setContentView(still);   // timers only run in a real window
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        still.bind(data("clear", false), false);
        still.run(true);
        String was = String.valueOf(still.getContentDescription());
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(61000));
        Assert.assertNotEquals("a still card follows the minute", was, String.valueOf(still.getContentDescription()));
        android.provider.Settings.Global.putFloat(a.getContentResolver(), android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1);
        Glyphs.cats = false;
        sizes.add(quick("clear", false, 900));
        pass((int) (60000 - SystemClock.uptimeMillis() % 60000) - 3000);
        sizes.add(quick("snow", false, 2700));
        Glyphs.cats = true;
        sizes.add(quick("cloudy", true, 900));
        save(sheet(sizes, 3), "card-quiet");
    }

    private Bitmap quick(String s, boolean far, int ms) {
        SkyCard c = new SkyCard(a);
        Cards.Data d = data(s, false);
        if (far) d.weather.utcOffset = 9 * 3600;
        c.bind(d, far);
        c.run(true);
        live(c, dp(358), ms, 20);
        return shot(c, dp(358), 0, dp(28));
    }

    @Test public void moves() throws Exception {
        Assume.assumeTrue(part("moves"));
        SkyCard c = new SkyCard(a);
        Cards.Data d = data("clear", false);
        d.festive = Festive.on(2026, 12, 24);
        c.bind(d, false);
        c.run(true);
        live(c, dp(358), 300, 20);
        // two seconds before the minute the cat gets going by himself
        pass((int) (60000 - SystemClock.uptimeMillis() % 60000) - 2000);
        String before = String.valueOf(c.getContentDescription());
        java.util.List<Bitmap> all = new java.util.ArrayList<Bitmap>();
        for (int i = 0; i < 20; i++) { all.add(shot(c, dp(358), 0, dp(28))); live(c, dp(358), 180, 20); }
        save(sheet(all, 5), "moves");
        String after = String.valueOf(c.getContentDescription());
        System.out.println(before + "\n" + after);
        Assert.assertNotEquals("the clock moved on by itself", before, after);
        // hidden for an hour, then back: the clock is right at once
        c.run(false);
        pass(3600000);
        c.run(true);
        Assert.assertNotEquals("the clock is right after a break", after, String.valueOf(c.getContentDescription()));
        // five quick taps
        View cat = c.getChildAt(c.getChildCount() - 1);
        all.clear();
        for (int i = 0; i < 5; i++) { cat.performClick(); live(c, dp(358), 100, 20); }
        for (int i = 0; i < 40; i++) { if (i >= 12 && i < 37) all.add(shot(c, dp(358), 0, dp(28))); live(c, dp(358), 220, 20); }
        save(sheet(all, 5), "moves-all");
    }

    @Test public void captain() throws Exception {
        Assume.assumeTrue(part("captain"));
        java.util.List<Bitmap> all = new java.util.ArrayList<Bitmap>();
        for (int m = 0; m < 12; m++) { Captain c = new Captain(a); c.set(m % 8, m, 29); all.add(shot(c, 300, 300, 0)); }
        for (int n : new int[]{10, 11, 20, 30, 38, 50, 120}) { Captain c = new Captain(a); c.set(2, Captain.GRIN, n); all.add(shot(c, 300, 300, 0)); }
        for (int m = 0; m < 12; m++) { Captain c = new Captain(a); c.small(); c.set((m + 5) % 8, m, 29); all.add(shot(c, 300, 300, 0)); }
        save(sheet(all, 8), "captain");
        all.clear();
        all.add(WeatherShare.render(a, data("rain", false)));
        all.add(ProgressShare.card(a, "PRC1-ABCD-EFGH-JKLM-NPQR-STUV", "23 Dec 2026"));
        save(sheet(all, 2), "share");
    }

    /** The home-screen widgets drawn by Android itself, with the app's fonts, in the three looks; then a few moments of the unlock animation. */
    @Test public void widgets() throws Exception {
        Assume.assumeTrue(part("widgets"));
        java.util.List<Bitmap> all = new java.util.ArrayList<Bitmap>();
        String[] skies = {"partly", "rain", "night", "snow"};
        int n = 0;
        for (int kind = 0; kind < Cards.COUNT; kind++) {
            if (kind == Cards.NOW_WIDE || kind == 17) continue;
            Cards.Data d = data(skies[n++ % 4], false);
            d.transparentDark = n % 3 == 0;
            for (int w : new int[]{338, 158}) {
                if (w == 158 && (kind == Cards.CLOCK_DAY || kind == Cards.CLOCK_SCHEDULE)) continue;
                int h = kind == Cards.HEADSUP && w == 338 ? 64 : 158;
                all.add(WidgetUpdater.draw(a, kind, w, h, 1.2f, Math.round(w * 1.2f), Math.round(h * 1.2f), n % 3 != 1, d));
            }
        }
        save(sheet(all, 6), "widgets");
        all.clear();
        Cards.Data d = data("rain", false);
        for (int i = 0; i < Cards.PICTURES; i += 3) {
            d.anim = i * Cards.PICTURE_MS / 1000f;
            all.add(WidgetUpdater.draw(a, Cards.CLOCK_BIG, 338, 158, 1, 338, 158, false, d));
        }
        save(sheet(all, 5), "widgets-push");
    }

    /** The unlock animation on real widgets: it is sent, fits Android's limit, plays, and leaves the still widgets behind. */
    @Test @Config(qualifiers = "w384dp-h832dp-xxhdpi") public void unlock() throws Exception {
        Assume.assumeTrue(part("widgets"));
        android.appwidget.AppWidgetManager m = android.appwidget.AppWidgetManager.getInstance(a);
        android.util.DisplayMetrics dm = a.getResources().getDisplayMetrics();
        long limit = (long) (dm.widthPixels * (long) dm.heightPixels * 6L);
        int[] ids = new int[4];
        String[] keys = {"clock", "now", "hourly", "catclock"};
        for (int i = 0; i < 4; i++) {
            int v = java.util.Arrays.asList(app.skypix.core.Variants.KEY).indexOf(keys[i]);
            Assert.assertTrue(keys[i], v >= 0);
            @SuppressWarnings("unchecked") Class<? extends android.appwidget.AppWidgetProvider> c = (Class<? extends android.appwidget.AppWidgetProvider>) Widgets.ALL[v];
            ids[i] = Shadows.shadowOf(m).createWidget(c, app.skypix.weather.R.layout.widget_frame);
            android.os.Bundle o = new android.os.Bundle();
            o.putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 338);
            o.putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 158);
            m.updateAppWidgetOptions(ids[i], o);
        }
        long t0 = System.nanoTime(), ms = WidgetUpdater.animateAll(a, false), took = (System.nanoTime() - t0) / 1000000;
        Assert.assertEquals(3700, ms);
        Assert.assertTrue(WidgetUpdater.playing);
        for (int i = 0; i < 4; i++) {
            View w = Shadows.shadowOf(m).getViewFor(ids[i]);
            android.widget.ViewFlipper f = w.findViewById(app.skypix.weather.R.id.flipper);
            Assert.assertNotNull("plays " + keys[i], f);
            Assert.assertEquals(Cards.PICTURES, f.getChildCount());
            java.util.Set<Bitmap> all = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<Bitmap, Boolean>());
            for (int j = 0; j < f.getChildCount(); j++) all.add(((android.graphics.drawable.BitmapDrawable) ((android.widget.ImageView) f.getChildAt(j)).getDrawable()).getBitmap());
            long bytes = 0;
            for (Bitmap b : all) bytes += b.getAllocationByteCount();
            Bitmap one = all.iterator().next();
            System.out.println("UNLOCK " + keys[i] + ": " + all.size() + " pictures of " + one.getWidth() + "x" + one.getHeight() + ", " + bytes / 1024 + " KB of " + limit / 1024);
            Assert.assertTrue("fits the limit", bytes < limit * .6);
        }
        System.out.println("UNLOCK drawing took " + took + " ms");
        WidgetUpdater.updateClocks(a);
        Assert.assertNotNull("the minute tick waits", Shadows.shadowOf(m).getViewFor(ids[0]).findViewById(app.skypix.weather.R.id.flipper));
        WidgetUpdater.playing = false;
        WidgetUpdater.updateAll(a);
        Assert.assertNull("still again", Shadows.shadowOf(m).getViewFor(ids[0]).findViewById(app.skypix.weather.R.id.flipper));
    }

    private void streak(int days) {
        a.getSharedPreferences("skypix", 0).edit().putInt("streak_count", days).putInt("streak_best", days).putBoolean("shield_ready", true).putLong("streak_last", Store.dayNumber()).putInt("burst_step", days / 10).commit();
    }

    @Test public void today() throws Exception {
        Assume.assumeTrue(part("today"));
        streak(29);
        for (String s : new String[]{"night", "rain"}) {
            TodayPage p = new TodayPage(a);
            p.bind(data(s, false));
            p.visible(true);
            save(shot(p.column(), dp(390), 0, 0), "today-" + s);
        }
    }

    @Test @Config(fontScale = 2f) public void large() throws Exception {
        Assume.assumeTrue(part("today"));
        streak(29);
        TodayPage p = new TodayPage(a);
        p.bind(data("stormnow", false));
        p.visible(true);
        save(shot(p.column(), dp(360), 0, 0), "today-large");
    }

    @Test @Config(qualifiers = "w390dp-h844dp-notnight-xhdpi") public void pages() throws Exception {
        Assume.assumeTrue(part("pages"));
        streak(12);
        TodayPage p = new TodayPage(a);
        p.bind(data("clear", true));
        save(shot(p.column(), dp(390), 0, 0), "light-today");
        Page q = new PlacesPage(a), s = new SettingsPage(a);
        q.bind(data("clear", true));
        s.bind(data("clear", true));
        save(shot(q.column(), dp(390), 0, 0), "light-places");
        save(shot(s.column(), dp(390), 0, 0), "light-settings");
    }

    /** The widgets' Captain Whiskers: res/drawable-nodpi/cat_hero_(mood)_(look).png. See scripts/render.sh heroes. */
    @Test public void heroes() throws Exception {
        Assume.assumeTrue("heroes".equals(System.getProperty("render.part")));
        String[] names = {"smile", "grin", "smirk", "confident", "angry", "shocked", "sad", "scared", "loaf"};
        int[] moods = {Captain.SMILE, Captain.GRIN, Captain.SMIRK, Captain.PROUD, Captain.STORM, Captain.SHOCKED, Captain.RAIN, Captain.COLD, Captain.NIGHT};
        for (int m = 0; m < names.length; m++) for (int look = 0; look < 8; look++) {
            Captain c = new Captain(a);
            c.small();
            c.set(look, moods[m], 30);
            c.measure(View.MeasureSpec.makeMeasureSpec(512, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(512, View.MeasureSpec.EXACTLY));
            c.layout(0, 0, 512, 512);
            Bitmap b = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888);
            c.draw(new Canvas(b));
            save(b, "cat_hero_" + names[m] + "_" + look);
        }
    }

    /** The whole app from a cold start: every tab, a few minutes of clock, away and back. Any crash fails it. */
    @Test public void launch() throws Exception {
        Assume.assumeTrue(part("launch"));
        streak(29);
        android.content.Context c = RuntimeEnvironment.getApplication();
        Store.savePlace(c, Samples.place());
        org.robolectric.android.controller.ActivityController<MainActivity> on = Robolectric.buildActivity(MainActivity.class).setup();
        org.robolectric.shadows.ShadowLooper loop = Shadows.shadowOf(android.os.Looper.getMainLooper());
        View root = on.get().getWindow().getDecorView();
        for (String tab : new String[]{"Places", "Settings", "Today", "Settings", "Today"}) {
            java.util.ArrayList<View> found = new java.util.ArrayList<View>();
            root.findViewsWithText(found, tab, View.FIND_VIEWS_WITH_TEXT | View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
            Assert.assertFalse("tab " + tab, found.isEmpty());
            View v = found.get(found.size() - 1);
            while (v != null && !v.performClick()) v = v.getParent() instanceof View ? (View) v.getParent() : null;
            loop.idleFor(Duration.ofSeconds(3));
            shot(root, dp(390), dp(844), 0);
        }
        on.pause().stop();
        loop.idleFor(Duration.ofMinutes(5));
        on.restart().start().resume();
        loop.idleFor(Duration.ofSeconds(5));
        save(shot(root, dp(390), dp(844), 0), "launch");
        Assert.assertTrue("no page reported a crash: " + Ui.lastError, Ui.lastError == null || Ui.lastError.length() == 0);
        on.pause().stop().destroy();
    }
}
