package app.skypix.android;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import app.skypix.core.Cards;
import app.skypix.core.Fmt;
import app.skypix.core.Place;
import app.skypix.core.Tabs;
import app.skypix.core.Weather;
import app.skypix.core.Wmo;

import java.util.ArrayList;
import java.util.List;

/** Three pages over one tab bar. Each page is built the first time you open it and only filled in after that. */
public class MainActivity extends Activity {
    private static final int REQ_LOCATION = 1, REQ_BACKGROUND = 2, REQ_NOTIFY = 3;
    static final int REQ_SAVE_TXT = 41, REQ_SAVE_JSON = 42, REQ_OPEN_BACKUP = 43;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private FrameLayout root, host;
    private LinearLayout frame;
    private final Page[] pages = new Page[3];
    private TabBar bar;
    private Ui.Snow snow;
    private int tab = Tabs.TODAY;
    /** The saved place on Today, or "" for where you are. */
    private String placeId = "";
    private boolean refreshing, front, pendingRefresh, restoreWithSettings;
    private int pendingCard = -1;
    private String pendingBody;

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            Page p = pages[tab];
            if (p != null) p.tick(System.currentTimeMillis());
            ui.postDelayed(this, 60000);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        root = new FrameLayout(this);
        setContentView(root);
        Diag.watchFrames(this);
        Store.applyHero(this);
        app.skypix.core.Glyphs.cats = Store.cats(this);
        if (b != null) {
            tab = Math.max(0, Math.min(2, b.getInt("tab")));
            placeId = b.getString("place", "");
            pendingBody = b.getString("body");
            restoreWithSettings = b.getBoolean("with");
        } else handleIntent(getIntent());
        build();
    }

    @Override
    protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putInt("tab", tab);
        b.putString("place", placeId);
        b.putString("body", pendingBody);
        b.putBoolean("with", restoreWithSettings);
    }

    /** Lays out the empty frame. Only for a new window, another theme, or another shape of screen. */
    private void build() {
        for (Page p : pages) if (p != null) p.visible(false);
        java.util.Arrays.fill(pages, null);
        if (frame != null) root.removeView(frame);
        root.setBackgroundColor(Ui.bg(this));
        systemBars();
        frame = Kit.column(this);
        host = new FrameLayout(this);
        frame.addView(host, new LinearLayout.LayoutParams(-1, 0, 1f));
        bar = new TabBar(this, new TabBar.Picked() {
            @Override public void pick(int t) {
                if (t != tab) show(t, true);
                else if (t == Tabs.TODAY && placeId.length() > 0) showPlace("");
                else {
                    View v = pages[t] == null ? null : pages[t].view();
                    if (v instanceof android.widget.ScrollView) ((android.widget.ScrollView) v).smoothScrollTo(0, 0);
                }
            }
        });
        frame.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        root.addView(frame, 0, new FrameLayout.LayoutParams(-1, -1));
        show(tab, false);
    }

    private void systemBars() {
        int bg = Ui.bg(this);
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE;
        if (!Ui.isDark(this)) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        getWindow().getDecorView().setSystemUiVisibility(flags);
    }

    // ---- moving around ----

    /** Opens a page: built once, filled in, and its first blocks rise while the old page is already gone. */
    void show(int t, boolean animate) {
        try {
            Page old = pages[tab], next = pages[t];
            if (next == null) {
                next = t == Tabs.TODAY ? new TodayPage(this) : t == Tabs.PLACES ? new PlacesPage(this) : new SettingsPage(this);
                pages[t] = next;
                FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER_HORIZONTAL);
                int wide = Ui.dp(this, 640);
                if (getResources().getDisplayMetrics().widthPixels > wide) p.width = wide;   // comfortable lines on tablets and sideways
                host.addView(next.view(), p);
            }
            tab = t;
            next.bind(current());
            if (old != null && old != next) old.visible(false);
            if (animate) Motion.page(old == null ? null : old.view(), next.view(), next.column());
            else for (Page p : pages) if (p != null) p.view().setVisibility(p == next ? View.VISIBLE : View.INVISIBLE);
            next.visible(front);
            bar.set(t, animate);
            Diag.framesFor(this, Tabs.NAMES[t].toLowerCase(java.util.Locale.ENGLISH));
        } catch (Throwable e) {
            broken(e);
        }
    }

    /** Fills the open page in again. Pages you are not looking at are filled in when you open them. */
    void refill() {
        Page p = pages[tab];
        if (p == null || !alive()) return;
        try {
            p.bind(current());
        } catch (Throwable e) {
            broken(e);
        }
    }

    /** Something other pages show has changed; they read it again when opened. */
    void dirty() {
        if (tab != Tabs.SETTINGS) refill();
    }

    /** The whole palette changed. */
    void recolour() {
        build();
        syncSnow();
    }

    private void broken(Throwable e) {
        Ui.report("page", e);
        host.removeAllViews();
        java.util.Arrays.fill(pages, null);
        TextView t = Kit.body(this, "Purrcast couldn't draw this page. Please send this:\n\n" + Ui.lastError, 15, false, Ui.onSurface(this));
        t.setTextIsSelectable(true);
        int p = Ui.dp(this, 20);
        t.setPadding(p, p, p, p);
        host.addView(t);
    }

    @Override
    public void onBackPressed() {
        SheetView s = SheetView.top(this);
        if (s != null) s.close();
        else if (tab == Tabs.TODAY && placeId.length() > 0) showPlace("");
        else if (Tabs.back(tab) >= 0) show(Tabs.back(tab), true);
        else super.onBackPressed();
    }

    /** False once the window is gone, when a sheet or a view must not be touched any more. */
    boolean alive() { return !isFinishing() && !isDestroyed(); }

    // ---- what is shown ----

    /** The weather for the place on Today. */
    private Cards.Data current() {
        Cards.Data d = Store.data(this);
        Places.Saved s = Places.get(this, placeId);
        if (s == null) {
            placeId = "";
            return d;
        }
        d.place = s.place;
        d.weather = Places.loadWeather(this, s.id);
        Store.dress(this, d);
        d.recap = null;   // the weekly recap is about where you are
        return d;
    }

    String shownPlace() { return placeId; }

    /** Shows a place on Today; "" is where you are. */
    void showPlace(String id) {
        placeId = id == null ? "" : id;
        boolean moved = tab != Tabs.TODAY;
        if (moved) show(Tabs.TODAY, true); else refill();
        if (pages[Tabs.TODAY] instanceof TodayPage) ((TodayPage) pages[Tabs.TODAY]).top();
        if (placeId.length() > 0 && Places.loadWeather(this, placeId) == null) fetchPlaces();
    }

    void openAddPlace() { Sheets.addPlace(this); }

    void placeAdded(Places.Saved s) {
        if (tab != Tabs.PLACES) show(Tabs.PLACES, true); else refill();
        if (pages[Tabs.PLACES] instanceof PlacesPage) ((PlacesPage) pages[Tabs.PLACES]).showNewest();
        fetchPlaces();
    }

    private void fetchPlaces() {
        final Context app = getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    Updater.refreshSaved(app, true);
                    WidgetUpdater.updateSoon(app);
                } catch (Throwable t) {
                    Ui.report("places", t);
                }
                ui.post(new Runnable() { @Override public void run() { refill(); } });
            }
        }, "purrcast-places").start();
    }

    void openPlaceMenu(final String id) {
        final Places.Saved s = Places.get(this, id);
        if (s == null) return;
        Sheets.choose(this, s.name, new String[]{"Show on Today", "Open in Maps and Cats", "Remove this place"}, -1, new Sheets.Pick() {
            @Override public void pick(int i) {
                if (i == 0) showPlace(id); else if (i == 1) openInMaps(s); else askRemovePlace(id);
            }
        });
    }

    void openPlaceInMaps() {
        Places.Saved s = Places.get(this, placeId);
        if (s != null) openInMaps(s);
    }

    private void openInMaps(Places.Saved s) {
        Trio.open(this, "mapsandcats://place?lat=" + s.place.lat + "&lon=" + s.place.lon + "&name=" + Uri.encode(s.name), Links.RELEASES);
    }

    void askRemovePlace(final String id) {
        final Places.Saved s = Places.get(this, id);
        if (s == null) return;
        Sheets.confirm(this, "Remove " + s.name + "?", "Widgets that show it go back to where you are.", "Remove " + s.name, new Runnable() {
            @Override public void run() {
                Places.remove(getApplicationContext(), id);
                WidgetUpdater.updateSoon(MainActivity.this);
                if (id.equals(placeId)) showPlace(""); else refill();
            }
        });
    }

    String statusLine() {
        if (!Store.anyLocation(this) && placeId.length() == 0) return "Location needed";
        if (refreshing) return "Checking the sky\u2026";
        long at = placeId.length() > 0 ? Places.fetchedAt(this, placeId) : Store.fetchedAt(this);
        if (at > 0) return "Updated " + Fmt.ago((System.currentTimeMillis() - at) / 1000L);
        return placeId.length() == 0 && Store.loadPlace(this) == null ? "Finding you\u2026" : "Not updated yet";
    }

    void rainCats() {
        Toast.makeText(this, "Meow!", Toast.LENGTH_SHORT).show();
        root.addView(new Ui.CatRain(this), new FrameLayout.LayoutParams(-1, -1));
    }

    /** Adds or removes the falling-snow layer: festive phases but Doomsday Week, switch on, system animations not removed. */
    void syncSnow() {
        boolean want = Store.snowing(this);
        if (want && snow == null) {
            snow = new Ui.Snow(this);
            snow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            root.addView(snow, 1, new FrameLayout.LayoutParams(-1, -1));   // over the pages, under any sheet
        } else if (!want && snow != null) {
            root.removeView(snow);
            snow = null;
        }
        if (snow != null) snow.fall(front);
    }

    // ---- arriving ----

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        int was = tab;
        handleIntent(intent);
        int want = tab;
        tab = was;
        show(want, want != was);
    }

    /** Works out the page to open; {@link #show} does the opening. */
    private void handleIntent(Intent i) {
        if (i == null) return;
        if (i.hasExtra("from_widget")) {
            pendingCard = i.getIntExtra("from_widget", -1);
            tab = Tabs.forCard(pendingCard);
            placeId = "";
        }
        Uri d = i.getData();
        // purrcast://weather?lat=..&lon=..&name=..  (sent by Maps and Cats): save the place and fetch its forecast
        if (d == null || !"purrcast".equals(d.getScheme()) || !"weather".equals(d.getHost())) return;
        try {
            double lat = Double.parseDouble(d.getQueryParameter("lat")), lon = Double.parseDouble(d.getQueryParameter("lon"));
            String name = d.getQueryParameter("name");
            if (!(Math.abs(lat) <= 90 && Math.abs(lon) <= 180)) return;
            String have = null;
            for (Places.Saved s : Places.list(this)) {
                double dy = (s.place.lat - lat) * 111.0, dx = (s.place.lon - lon) * 111.0 * Math.cos(Math.toRadians(lat));
                if (dx * dx + dy * dy < 2.25) have = s.id;   // within 1.5 km
            }
            if (have == null) {
                Place p = new Place();
                p.lat = lat;
                p.lon = lon;
                p.precise = false;
                p.provider = "link";
                p.fixTimeMs = System.currentTimeMillis();
                have = Places.add(this, name == null ? "" : name.length() > 40 ? name.substring(0, 40) : name, p).id;
                Toast.makeText(this, "Saved " + (name == null || name.length() == 0 ? "the place" : name) + " from Maps and Cats", Toast.LENGTH_SHORT).show();
            }
            placeId = have;
            tab = Tabs.TODAY;
            if (Places.loadWeather(this, have) == null) fetchPlaces();
            pendingRefresh = true;
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration c) {
        super.onConfigurationChanged(c);
        build();
        syncSnow();
    }

    @Override
    protected void onStart() {
        super.onStart();
        Store.visible = true;
        Notifier.ensureChannels(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        front = true;
        Ui.animStartMs = android.os.SystemClock.uptimeMillis();
        Trio.forgetInstalled();
        if (!AppUpdate.downloading) AppUpdate.settle();
        Store.touchStreak(this);
        Store.applyHero(this);
        refill();
        if (pages[tab] != null) pages[tab].visible(true);
        syncSnow();
        if (pendingCard >= 0) {
            if (pages[tab] instanceof TodayPage) ((TodayPage) pages[tab]).scrollTo(pendingCard);
            pendingCard = -1;
        }
        // the slower part: the siblings' streaks, alarms and jobs
        final Context app = getApplicationContext();
        Work.run(new Runnable() {
            @Override public void run() {
                int before = Store.streak(app);
                Store.adoptStreaks(app);
                final boolean more = Store.streak(app) != before;
                Notifier.checkStreakMilestone(app, Store.streak(app));
                Jobs.sync(app);
                if (more) ui.post(new Runnable() {
                    @Override public void run() {
                        if (!alive()) return;
                        Store.applyHero(MainActivity.this);
                        refill();
                    }
                });
            }
        });
        startRefresh(pendingRefresh);
        pendingRefresh = false;
        ui.removeCallbacks(ticker);
        ui.postDelayed(ticker, 60000);
    }

    @Override
    protected void onPause() {
        front = false;
        ui.removeCallbacks(ticker);
        if (pages[tab] != null) pages[tab].visible(false);
        if (snow != null) snow.fall(false);
        Diag.framesFor(this, Tabs.NAMES[tab].toLowerCase(java.util.Locale.ENGLISH));
        super.onPause();
    }

    @Override
    protected void onStop() {
        Store.visible = false;
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    // ---- refresh ----

    void refreshNow() {
        if (Store.anyLocation(this)) startRefresh(true);
        else if (placeId.length() > 0) fetchPlaces();
        else requestLocation();
    }

    private void startRefresh(final boolean force) {
        if (refreshing || !Store.anyLocation(this)) return;
        busy(true);
        final Context app = getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    Updater.run(app, true, 12000, force ? 0 : 8 * 60 * 1000L);
                } catch (Throwable t) {
                    Ui.report("refresh", t);
                }
                ui.post(new Runnable() {
                    @Override public void run() {
                        busy(false);
                        refill();
                    }
                });
            }
        }, "skypix-refresh").start();
    }

    private void busy(boolean on) {
        refreshing = on;
        if (!(pages[Tabs.TODAY] instanceof TodayPage)) return;
        TodayPage t = (TodayPage) pages[Tabs.TODAY];
        t.spinning(on);
        t.setStatus(statusLine());
    }

    // ---- permissions ----

    static final class Banner {
        final String title, body, button;
        final View.OnClickListener action;

        Banner(String title, String body, String button, View.OnClickListener action) {
            this.title = title;
            this.body = body;
            this.button = button;
            this.action = action;
        }
    }

    /** What stands between you and a good forecast, most important first. */
    List<Banner> banners() {
        List<Banner> out = new ArrayList<Banner>();
        if (!Store.anyLocation(this)) {
            out.add(new Banner("Where are you?", "Purrcast uses your location to show the weather for the exact spot you are standing on. It only ever leaves your phone as coordinates sent to the weather service.",
                    "Allow location", new View.OnClickListener() { @Override public void onClick(View v) { requestLocation(); } }));
            return out;
        }
        View.OnClickListener app = new View.OnClickListener() { @Override public void onClick(View v) { openAppSettings(); } };
        if (!Store.fine(this)) out.add(new Banner("Approximate only", "Android is only sharing a rough area. Switch Location to \"Precise\" for the weather on your street.", "Open settings", app));
        if (!locationServicesOn()) {
            out.add(new Banner("Location is off", "Turn on location so Purrcast can find where you are.", "Open settings", new View.OnClickListener() {
                @Override public void onClick(View v) { go(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)); }
            }));
        }
        if (Build.VERSION.SDK_INT >= 33 && !Store.notificationsAllowed(this) && (Store.alerts(this) || Store.hourly(this))) {
            out.add(new Banner("Turn on alerts", "Allow notifications to get weather alerts and the cat news.", "Allow alerts", new View.OnClickListener() {
                @Override public void onClick(View v) { askNotifications(); }
            }));
        }
        return out;
    }

    private boolean locationServicesOn() {
        LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) return true;
        if (Build.VERSION.SDK_INT >= 28) return lm.isLocationEnabled();
        return lm.isProviderEnabled(LocationManager.GPS_PROVIDER) || lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER);
    }

    void requestLocation() {
        requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOCATION);
    }

    void requestBackground() {
        if (Build.VERSION.SDK_INT < 29) return;
        if (Build.VERSION.SDK_INT >= 30) Toast.makeText(this, "Choose \"Allow all the time\"", Toast.LENGTH_LONG).show();
        requestPermissions(new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION}, REQ_BACKGROUND);
    }

    void askNotifications() {
        if (Build.VERSION.SDK_INT >= 33 && !Store.notificationsAllowed(this)) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFY);
        }
    }

    void openAppSettings() {
        go(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null)));
    }

    private void go(Intent i) {
        try {
            startActivity(i);
        } catch (Throwable t) {
            Ui.report("open settings", t);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        try {
            Jobs.sync(this);
            if (code == REQ_LOCATION && Store.anyLocation(this)) {
                Jobs.kick(this);
                startRefresh(true);
            }
        } catch (Throwable t) {
            Ui.report("permission result", t);
        }
        refill();
    }

    // ---- progress files ----

    void saveFile(int request, String body, String name, String mime) {
        pendingBody = body;
        ProgressShare.pickSave(this, request, name, mime);
    }

    void openBackup(boolean withSettings) {
        restoreWithSettings = withSettings;
        ProgressShare.pickOpen(this, REQ_OPEN_BACKUP);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        if (request == REQ_SAVE_TXT || request == REQ_SAVE_JSON) {
            if (pendingBody != null) ProgressShare.writeTo(this, data.getData(), pendingBody);
            pendingBody = null;
        } else if (request == REQ_OPEN_BACKUP) {
            try {
                String text = ProgressShare.readFrom(this, data.getData());
                String msg = text.trim().startsWith("{") ? Store.restoreBackupJson(this, text, restoreWithSettings) : ProgressShare.restoreFromText(this, text);
                ProgressShare.toast(this, msg);
                app.skypix.core.Glyphs.cats = Store.cats(this);
                recolour();
            } catch (IllegalArgumentException e) {
                ProgressShare.toast(this, e.getMessage());
            } catch (Throwable t) {
                ProgressShare.toast(this, "Couldn't open that file.");
            }
        }
    }

    // ---- the trio ----

    void open(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Throwable t) {
            Ui.report("open link", t);
        }
    }

    void showCatClub() { Sheets.catClub(this); }

    /** Opens the special wallpaper in Zamoled and marks it claimed; without Zamoled it opens its download page and keeps it waiting. */
    void claimStreakReward() {
        int day = Store.rewardReady(this);
        if (day <= 0) return;
        if (!Trio.installed(this, Trio.ZAMOLED)) {
            Toast.makeText(this, "Install Zamoled to claim it. It will keep waiting.", Toast.LENGTH_LONG).show();
            open(Links.RELEASES);
            return;
        }
        Store.rewardClaimed(this);
        Trio.open(this, "zamoled://reward?day=" + day, Links.RELEASES);
        refill();
    }

    /** One word for the weather right now, which Zamoled turns into a matching wallpaper. */
    String currentMood() {
        Weather w = Store.loadWeather(this);
        if (w == null) return "clear";
        Weather.Now n = w.now(System.currentTimeMillis() / 1000L);
        if (Wmo.isStorm(n.code)) return "storm";
        if (Wmo.isSnow(n.code)) return "snow";
        if (Wmo.isWet(n.code)) return "rain";
        if (n.code == 45 || n.code == 48) return "fog";
        if (n.code == 3) return "cloudy";
        return n.isDay ? "clear" : "night";
    }

    // ---- app updates ----

    void updateTapped() {
        if (AppUpdate.busy) return;
        if (AppUpdate.available != null) installUpdate(); else checkUpdate();
    }

    private void updateStatus(final String s) {
        AppUpdate.status = s;
        ui.post(new Runnable() {
            @Override public void run() { if (alive() && pages[Tabs.SETTINGS] instanceof SettingsPage) ((SettingsPage) pages[Tabs.SETTINGS]).refresh(false); }
        });
    }

    private void checkUpdate() {
        final Context app = getApplicationContext();
        AppUpdate.busy = AppUpdate.downloading = true;
        updateStatus("Checking\u2026");
        new Thread(new Runnable() {
            @Override public void run() {
                String s;
                try {
                    s = AppUpdate.check(app) == null ? "You're on the latest version" : "";
                } catch (Throwable t) {
                    Diag.error(app, "update-check", t);
                    s = "Couldn't check. Look at your connection and try again";
                }
                AppUpdate.busy = AppUpdate.downloading = false;
                updateStatus(s);
            }
        }, "skypix-update-check").start();
    }

    private void installUpdate() {
        final Context app = getApplicationContext();
        final AppUpdate.Info info = AppUpdate.available;
        if (info == null) return;
        if (!AppUpdate.ensureInstallPermission(this)) {
            updateStatus("Allow Purrcast to install apps, come back, then tap Install again");
            return;
        }
        AppUpdate.busy = AppUpdate.downloading = true;
        updateStatus("Downloading 0%");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    java.io.File apk = AppUpdate.download(app, info, new AppUpdate.Progress() {
                        @Override public void onProgress(String text) { updateStatus(text); }
                    });
                    updateStatus("Verified. Handing over to Android\u2026");
                    AppUpdate.install(app, apk);
                } catch (Throwable t) {
                    Diag.error(app, "update-install", t);
                    AppUpdate.busy = false;
                    updateStatus("The update didn't finish: " + t.getMessage());
                }
                AppUpdate.downloading = false;
            }
        }, "skypix-update-install").start();
    }
}
