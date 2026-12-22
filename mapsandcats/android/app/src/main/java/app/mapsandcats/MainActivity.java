package app.mapsandcats;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.widget.FrameLayout;
import android.window.OnBackInvokedDispatcher;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Locale;
import android.webkit.GeolocationPermissions;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.webkit.WebViewAssetLoader;

/** Thin shell: serves the bundled Maps and Cats web app and forwards the location permission. */
public class MainActivity extends Activity {
    private static final String HOST = "appassets.androidplatform.net";
    private static final int REQ_LOC = 7, REQ_NOTIF = 8;
    private WebView web;
    private FrameLayout root;
    private volatile String screen = "home";           // what the page shows: home, route, drive or quest
    private int insetTop, insetBottom, insetLeft, insetRight;
    private String pendingOrigin;
    private GeolocationPermissions.Callback pendingCb;

    // native text-to-speech lives in Speaker, shared with the car screen
    private Speaker speaker;

    /** Exposed to the page as window.AndroidUpdater: in-app APK updates from this app's GitHub release. */
    private class UpdateBridge {
        @JavascriptInterface public boolean canInstall() { return ApkUpdater.canInstall(MainActivity.this); }
        @JavascriptInterface public void openPermission() { runOnUiThread(() -> ApkUpdater.openInstallPermission(MainActivity.this)); }
        @JavascriptInterface public void install(String url, String sha256) {
            final Context app = getApplicationContext();
            new Thread(() -> {
                try {
                    ApkUpdater.downloadAndInstall(app, url, sha256, text -> report(text));
                } catch (Exception e) {
                    Diag.error(app, "update-install", e);
                    report("Update failed: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
                }
            }).start();
        }
        private void report(String text) {
            js("window.__updProgress && window.__updProgress(" + JSONObject.quote(text) + ")");
        }
    }
    /** Exposed to the page as window.AndroidWeb: fetches a public web page for the place search (the page itself cannot, CORS). */
    private class WebBridge {
        @JavascriptInterface public void get(final String url, final String id) {
            new Thread(() -> {
                int status = 0; String finalUrl = url, body = "";
                try {
                    Uri u = Uri.parse(url);
                    String h = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.ROOT);
                    if (!"https".equals(u.getScheme()) || h.isEmpty() || h.equals("localhost") || h.endsWith(".local") || h.matches("[\\d.]+") || h.contains(":"))
                        throw new Exception("blocked");
                    java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
                    c.setConnectTimeout(7000); c.setReadTimeout(8000); c.setInstanceFollowRedirects(true);
                    c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36");
                    c.setRequestProperty("Accept-Language", Locale.getDefault().toLanguageTag() + ",en;q=0.8");
                    c.setRequestProperty("Accept", "text/html,application/json;q=0.9,*/*;q=0.5");
                    status = c.getResponseCode(); finalUrl = c.getURL().toString();
                    java.io.InputStream in = status >= 400 ? c.getErrorStream() : c.getInputStream();
                    if (in != null) {
                        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                        byte[] buf = new byte[16384]; int n, total = 0;
                        while ((n = in.read(buf)) > 0 && total < 700000) { out.write(buf, 0, n); total += n; }
                        in.close(); body = out.toString("UTF-8");
                    }
                } catch (Exception e) { status = 0; }
                final int st = status; final String fu = finalUrl, bd = body;
                js("window.__webGot && window.__webGot(" + JSONObject.quote(id) + "," + st + "," + JSONObject.quote(fu) + "," + JSONObject.quote(bd) + ")");
            }).start();
        }
    }
    /** Exposed to the page as window.AndroidApps: opens a sibling app (Purrcast, Zamoled), or its page when it isn't installed. */
    private class AppsBridge {
        @JavascriptInterface public boolean installed(String pkg) {
            return getPackageManager().getLaunchIntentForPackage(pkg) != null;
        }
        @JavascriptInterface public void open(String pkg, String url) {
            runOnUiThread(() -> {
                try {
                    Intent li = getPackageManager().getLaunchIntentForPackage(pkg);
                    if (li != null) { startActivity(li); return; }
                    if (url != null && (url.startsWith("https://github.com/VK-VfX/") || url.startsWith("https://github.com/nikezxvera/") || url.startsWith("https://t.me/"))) startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Exception ignored) {}
            });
        }
    }
    private static final String[][] SIBLINGS = {
        {"purrcast", "app.skypix.weather", "app.skypix.weather.catclub"},
        {"zamoled", "com.nikopick.zamoled", "com.nikopick.zamoled.catclub"},
    };
    private String pendingPlace = "";
    private String pendingBody;
    /** Runs a line in the page, from any thread, if there is a page. */
    private void js(String code) { runOnUiThread(() -> { if (web != null) web.evaluateJavascript(code, null); }); }
    private void toast(String s) { runOnUiThread(() -> android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_LONG).show()); }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        if (request == 51 && pendingBody != null) {
            try (java.io.OutputStream os = getContentResolver().openOutputStream(data.getData())) { os.write(pendingBody.getBytes("UTF-8")); toast("Saved."); } catch (Exception e) { toast("Couldn't save that file."); }
            pendingBody = null;
        } else if (request == 52) {
            try (java.io.InputStream in = getContentResolver().openInputStream(data.getData())) {
                java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(); byte[] buf = new byte[8192]; int n, total = 0;
                while ((n = in.read(buf)) > 0 && total < 1000000) { o.write(buf, 0, n); total += n; }
                final String text = o.toString("UTF-8");
                js("window.__macFilePicked && window.__macFilePicked(" + JSONObject.quote(text) + ")");
            } catch (Exception e) { toast("Couldn't open that file."); }
        }
    }

    /** mapsandcats://place?lat=..&lon=..&name=..  (sent by Purrcast): remembered until the page asks for it. */
    private void captureLink(Intent i) {
        Uri d = i == null ? null : i.getData();
        if (d == null || !"mapsandcats".equals(d.getScheme()) || !"place".equals(d.getHost())) return;
        try {
            double lat = Double.parseDouble(d.getQueryParameter("lat")), lon = Double.parseDouble(d.getQueryParameter("lon"));
            if (Math.abs(lat) > 90 || Math.abs(lon) > 180) return;
            String name = d.getQueryParameter("name");
            pendingPlace = new JSONObject().put("lat", lat).put("lon", lon).put("name", name == null ? "" : name).toString();
        } catch (Exception ignored) {}
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        captureLink(intent);
        if (web != null) web.evaluateJavascript("window.__macCheckPending && window.__macCheckPending()", null);
    }

    /** Exposed to the page as window.AndroidTrio: the shared Cat Club numbers and links to Purrcast and Zamoled. */
    private class TrioBridge {
        /** The day streak and its shield text, shown by the other two apps in their Cat Club line. */
        @JavascriptInterface public void setStreak(int days, int best, double last, String label) {
            getSharedPreferences(CatClubProvider.PREFS, MODE_PRIVATE).edit().putInt("streak_days", days).putInt("streak_best", best).putLong("streak_last", (long) last).putString("streak_label", label == null ? "day streak" : label).apply();
        }
        /** Places and settings the native car screen needs (see Env). */
        @JavascriptInterface public void setEnv(String json) { Env.INSTANCE.set(MainActivity.this, json); }
        @JavascriptInterface public void shareText(String t) {
            runOnUiThread(() -> { try { startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), "Keep your progress code")); } catch (Exception e) { toast("No app found for that. Try Copy."); } });
        }
        @JavascriptInterface public void saveFile(String name, String mime, String body) {
            pendingBody = body;
            runOnUiThread(() -> { try { startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(mime).putExtra(Intent.EXTRA_TITLE, name), 51); } catch (Exception e) { toast("No app found for that. Try Copy."); } });
        }
        @JavascriptInterface public void saveImage(String name, String dataUrl) {
            if (Build.VERSION.SDK_INT < 29) { toast("Saving a picture needs Android 10. Try Copy."); return; }
            try {
                byte[] png = android.util.Base64.decode(dataUrl.substring(dataUrl.indexOf(',') + 1), android.util.Base64.DEFAULT);
                android.content.ContentValues v = new android.content.ContentValues();
                v.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, name); v.put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png"); v.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Trio");
                Uri u = getContentResolver().insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                try (java.io.OutputStream os = getContentResolver().openOutputStream(u)) { os.write(png); }
                toast("Saved to Pictures/Trio.");
            } catch (Exception e) { toast("Couldn't save the picture. Try Copy."); }
        }
        @JavascriptInterface public void addCalendar(String title, String desc) {
            runOnUiThread(() -> { try { long now = System.currentTimeMillis(); startActivity(new Intent(Intent.ACTION_INSERT).setData(android.provider.CalendarContract.Events.CONTENT_URI).putExtra(android.provider.CalendarContract.Events.TITLE, title).putExtra(android.provider.CalendarContract.Events.DESCRIPTION, desc).putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, now).putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME, now).putExtra(android.provider.CalendarContract.EXTRA_EVENT_ALL_DAY, true)); } catch (Exception e) { toast("No calendar app found. Try Copy."); } });
        }
        @JavascriptInterface public void pickFile() {
            runOnUiThread(() -> { try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 52); } catch (Exception e) { toast("No app found for that."); } });
        }
        @JavascriptInterface public String clipboardText() {
            try { android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE); CharSequence t = cm.hasPrimaryClip() ? cm.getPrimaryClip().getItemAt(0).coerceToText(MainActivity.this) : null; return t == null ? "" : t.toString(); } catch (Exception e) { return ""; }
        }
        /** The page's own log lines (tag + message) go into the same diagnostic log as the shell's. */
        @JavascriptInterface public void diagLog(String tag, String msg) { Diag.log(MainActivity.this, tag == null ? "page" : tag, msg); }
        @JavascriptInterface public void shareLog(String appVersion) { runOnUiThread(() -> Diag.share(MainActivity.this, appVersion)); }
        @JavascriptInterface public void clearLog() { Diag.clear(MainActivity.this); }
        @JavascriptInterface public void setCats(int n) {
            getSharedPreferences(CatClubProvider.PREFS, MODE_PRIVATE).edit().putInt("cats", n).apply();
        }
        /** Keeps the screen on while navigating or on a Quest walk. */
        @JavascriptInterface public void keepAwake(boolean on) {
            runOnUiThread(() -> {
                if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }
        /** What the page shows now. While driving or on a Quest walk the page keeps running with the screen off. */
        @JavascriptInterface public void setScreen(String name) { screen = name == null ? "home" : name; Diag.screen(screen); }
        /** Dark bar icons on the light theme, light ones on black. */
        @JavascriptInterface public void setLightBars(boolean light) { runOnUiThread(() -> lightBars(light)); }
        /** Bar sizes in CSS pixels: top,right,bottom,left. The page asks once; later changes are pushed. */
        @JavascriptInterface public String insets() { return insetText(); }
        @JavascriptInterface public String takePlace() { String p = pendingPlace; pendingPlace = ""; return p; }
        /** {"purrcast":{"installed":true,"version":"1.0.15","stat":"5 day streak"}, ...} */
        @JavascriptInterface public String siblings() {
            JSONObject out = new JSONObject();
            for (String[] s : SIBLINGS) {
                try {
                    JSONObject o = new JSONObject();
                    boolean has = getPackageManager().getLaunchIntentForPackage(s[1]) != null;
                    o.put("installed", has);
                    if (has) {
                        try { o.put("version", getPackageManager().getPackageInfo(s[1], 0).versionName); } catch (Exception ignored) {}
                        android.database.Cursor c = null;
                        try {
                            c = getContentResolver().query(Uri.parse("content://" + s[2] + "/stats"), null, null, null, null);
                            if (c != null && c.moveToFirst()) {
                                o.put("stat", c.getInt(c.getColumnIndexOrThrow("value")) + " " + c.getString(c.getColumnIndexOrThrow("label")));
                                int bi = c.getColumnIndex("best"), li = c.getColumnIndex("last"), mi = c.getColumnIndex("mood"), ri = c.getColumnIndex("react");
                                if (mi >= 0) o.put("mood", c.getString(mi));
                                if (ri >= 0) o.put("react", c.getString(ri));
                                if (bi >= 0 && li >= 0) o.put("streak", new JSONObject().put("count", c.getInt(c.getColumnIndexOrThrow("value"))).put("best", c.getInt(bi)).put("last", c.getLong(li)));
                            }
                        } catch (Exception ignored) {} finally { if (c != null) c.close(); }
                    }
                    out.put(s[0], o);
                } catch (Exception ignored) {}
            }
            return out.toString();
        }
        /** Opens purrcast://... or zamoled://... when installed, otherwise the project page. */
        @JavascriptInterface public void openUri(String uri, String fallback) {
            runOnUiThread(() -> {
                try {
                    if (uri != null && (uri.startsWith("purrcast://") || uri.startsWith("zamoled://"))) {
                        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
                        if (i.resolveActivity(getPackageManager()) != null) { startActivity(i); return; }
                    }
                    if (fallback != null && (fallback.startsWith("https://github.com/VK-VfX/") || fallback.startsWith("https://github.com/nikezxvera/"))) startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(fallback)));
                } catch (Exception ignored) {}
            });
        }
    }
    /** Exposed to the page as window.AndroidTTS */
    /** Exposed to the page as window.AndroidCommute: the commute rain check keeps working while the app is closed. */
    private class CommuteBridge {
        @JavascriptInterface public void configure(String json) { CommuteAlerts.configure(getApplicationContext(), json); }
        @JavascriptInterface public void requestNotifications() {
            runOnUiThread(() -> {
                if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
            });
        }
    }

    private class TtsBridge {
        @JavascriptInterface public boolean ready() { return speaker.ready(); }
        @JavascriptInterface public void stop() { speaker.stop(); }
        @JavascriptInterface public void speak(String json) { speaker.speak(json); }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Diag.init(this);
        Diag.log(this, "start", "shell " + Build.VERSION.RELEASE + " " + Build.MODEL);
        Diag.watchFrames(this);
        edgeToEdge();
        root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        setContentView(root);
        root.setOnApplyWindowInsetsListener((v, in) -> onInsets(in));
        speaker = Speaker.get(this);
        if (Build.VERSION.SDK_INT >= 33) getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::goBack);
        captureLink(getIntent());
        openPage();
    }

    /** The page draws behind the bars; it keeps its own distance with the sizes from {@link #insetText}. */
    @SuppressWarnings("deprecation")
    private void edgeToEdge() {
        getWindow().setStatusBarColor(0);
        getWindow().setNavigationBarColor(0);
        if (Build.VERSION.SDK_INT >= 29) { getWindow().setNavigationBarContrastEnforced(false); getWindow().setStatusBarContrastEnforced(false); }
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        else getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }
    }

    @SuppressWarnings("deprecation")
    private void lightBars(boolean light) {
        if (Build.VERSION.SDK_INT >= 30) {
            int f = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            android.view.WindowInsetsController c = getWindow().getInsetsController();
            if (c != null) c.setSystemBarsAppearance(light ? f : 0, f);
        } else {
            View d = getWindow().getDecorView(); int f = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | (Build.VERSION.SDK_INT >= 26 ? View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
            d.setSystemUiVisibility(light ? d.getSystemUiVisibility() | f : d.getSystemUiVisibility() & ~f);
        }
    }

    @SuppressWarnings("deprecation")
    private WindowInsets onInsets(WindowInsets in) {
        int ime = 0;
        if (Build.VERSION.SDK_INT >= 30) {
            android.graphics.Insets b = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            insetTop = b.top; insetRight = b.right; insetBottom = b.bottom; insetLeft = b.left;
            ime = in.getInsets(WindowInsets.Type.ime()).bottom;
        } else {
            insetTop = in.getSystemWindowInsetTop(); insetRight = in.getSystemWindowInsetRight(); insetLeft = in.getSystemWindowInsetLeft(); insetBottom = in.getStableInsetBottom();
            if (in.getSystemWindowInsetBottom() > insetBottom) ime = in.getSystemWindowInsetBottom();
        }
        // the keyboard makes the page shorter, as before
        if (ime > 0) insetBottom = 0;
        root.setPadding(0, 0, 0, ime);
        if (web != null) web.evaluateJavascript("window.__macInsets && window.__macInsets('" + insetText() + "')", null);
        return in;
    }

    private String insetText() {
        float d = getResources().getDisplayMetrics().density;
        return String.format(Locale.US, "%.1f,%.1f,%.1f,%.1f", insetTop / d, insetRight / d, insetBottom / d, insetLeft / d);
    }

    /** Builds the page. Runs again when Android closes the page's own process (low memory or a crash). */
    private void openPage() {
        web = new WebView(this);
        web.setBackgroundColor(0xFF000000);
        root.addView(web, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setGeolocationEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);

        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
            .setDomain(HOST)
            .addPathHandler("/", new WebViewAssetLoader.AssetsPathHandler(this))
            .build();

        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return loader.shouldInterceptRequest(r.getUrl());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                if (HOST.equals(r.getUrl().getHost())) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, r.getUrl())); } catch (Exception e) { toast("No app found to open that link."); } // external links leave the app
                return true;
            }
            @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail detail) {
                Diag.log(MainActivity.this, "page-gone", Build.VERSION.SDK_INT >= 26 && detail.didCrash() ? "crashed" : "closed by Android");
                root.removeView(v);
                v.destroy();
                if (v == web) { web = null; screen = "home"; if (!isFinishing() && !isDestroyed()) openPage(); }
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback cb) {
                if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                    cb.invoke(origin, true, false);
                } else {
                    pendingOrigin = origin; pendingCb = cb;
                    requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOC);
                }
            }
        });
        web.addJavascriptInterface(new TtsBridge(), "AndroidTTS");
        web.addJavascriptInterface(new AppsBridge(), "AndroidApps");
        web.addJavascriptInterface(new UpdateBridge(), "AndroidUpdater");
        web.addJavascriptInterface(new TrioBridge(), "AndroidTrio");
        web.addJavascriptInterface(new WebBridge(), "AndroidWeb");
        web.addJavascriptInterface(new CommuteBridge(), "AndroidCommute");
        web.loadUrl("https://" + HOST + "/index.html");
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        if (code == REQ_LOC && pendingCb != null) {
            boolean ok = false;
            for (int r : res) if (r == PackageManager.PERMISSION_GRANTED) ok = true;
            pendingCb.invoke(pendingOrigin, ok, false);
            pendingCb = null;
        }
    }

    private boolean running() { return "drive".equals(screen) || "quest".equals(screen); }

    @Override protected void onPause() {
        super.onPause();
        if (web != null && !running()) web.onPause();     // the voice and the walk go on with the screen off; anything else rests
    }

    @Override protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
    }

    @Override protected void onDestroy() {
        if (speaker != null) speaker.stop();
        if (web != null) { root.removeView(web); web.destroy(); web = null; }
        super.onDestroy();
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() { goBack(); }

    /** The page closes its own drawer, panel or route first; with nothing left to close the app closes. */
    private void goBack() {
        if (web == null) { finish(); return; }
        web.evaluateJavascript("window.__macBack ? window.__macBack() : false", v -> {
            if (!"true".equals(v)) finish();
        });
    }
}
