package app.mapsandcats;

import android.Manifest;
import android.app.Presentation;
import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Surface;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.car.app.CarContext;
import androidx.car.app.SurfaceContainer;
import androidx.webkit.WebViewAssetLoader;
import org.json.JSONObject;

/**
 * Draws the Maps and Cats web app (map, routing, guidance) onto the car screen.
 * Android Auto only hands an app a blank surface, so the bundled page runs in an off-screen WebView on a
 * virtual display whose output is that surface. The page runs in car mode (?car=1): no search bar or sheets,
 * and it reports its navigation state back through window.AndroidCar.
 */
final class CarWeb {
    interface Listener {
        void onReady();
        void onState(String json);
        void onPlaces(String json);
        void onMessage(String text);
    }

    private static final String HOST = "appassets.androidplatform.net";
    private final CarContext cc;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private VirtualDisplay display;
    private Presentation presentation;
    private WebView web;
    private boolean loaded = false;
    private final java.util.ArrayList<String> beforeLoad = new java.util.ArrayList<>();

    CarWeb(CarContext cc, Listener listener) { this.cc = cc; this.listener = listener; }

    boolean attached() { return web != null; }

    void attach(SurfaceContainer sc) {
        detach();
        Surface surface = sc.getSurface();
        if (surface == null || sc.getWidth() <= 0 || sc.getHeight() <= 0) return;
        DisplayManager dm = (DisplayManager) cc.getSystemService(Context.DISPLAY_SERVICE);
        display = dm.createVirtualDisplay("mapsandcats-car", sc.getWidth(), sc.getHeight(), sc.getDpi(), surface,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY);
        presentation = new Presentation(cc, display.getDisplay()) {
            @Override protected void onCreate(Bundle b) {
                super.onCreate(b);
                web = build(getContext());
                setContentView(web);
            }
        };
        presentation.show();
    }

    void detach() {
        loaded = false;
        try { if (presentation != null) presentation.dismiss(); } catch (Exception ignored) {}
        presentation = null;
        if (web != null) {
            try { web.stopLoading(); web.loadUrl("about:blank"); web.destroy(); } catch (Exception ignored) {}
            web = null;
        }
        try { if (display != null) display.release(); } catch (Exception ignored) {}
        display = null;
    }

    /** Runs a line of JavaScript in the page; held back until the page has loaded. */
    void js(String code) {
        main.post(() -> {
            if (web == null) return;
            if (!loaded) { beforeLoad.add(code); return; }
            web.evaluateJavascript(code, null);
        });
    }

    /** Reload after the phone grants location from the car screen: the page asked once and was told no. */
    void reload() {
        main.post(() -> { if (web != null) { loaded = false; web.reload(); } });
    }

    void go(double lat, double lon, String name) {
        js("window.__macCar && window.__macCar.go(" + lat + "," + lon + "," + JSONObject.quote(name == null ? "" : name) + ")");
    }

    private WebView build(Context c) {
        WebView w = new WebView(c);
        w.setBackgroundColor(0xFF000000);
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setGeolocationEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
            .setDomain(HOST)
            .addPathHandler("/", new WebViewAssetLoader.AssetsPathHandler(cc))
            .build();
        w.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return loader.shouldInterceptRequest(r.getUrl());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return !HOST.equals(r.getUrl().getHost()); // never leave the app on the car screen
            }
            @Override public void onPageFinished(WebView v, String url) {
                if ("about:blank".equals(url)) return;
                loaded = true;
                for (String code : beforeLoad) v.evaluateJavascript(code, null);
                beforeLoad.clear();
            }
        });
        w.setWebChromeClient(new WebChromeClient() {
            @Override public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback cb) {
                boolean ok = cc.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
                cb.invoke(origin, ok, false);
            }
        });
        w.addJavascriptInterface(new TtsBridge(), "AndroidTTS");
        w.addJavascriptInterface(new CarBridge(), "AndroidCar");
        w.loadUrl("https://" + HOST + "/index.html?car=1");
        return w;
    }

    /** Same page-side voice API as the phone screen, backed by the shared phone speaker. */
    private class TtsBridge {
        @JavascriptInterface public boolean ready() { return Speaker.get(cc).ready(); }
        @JavascriptInterface public void stop() { Speaker.get(cc).stop(); }
        @JavascriptInterface public void speak(String json) { Speaker.get(cc).speak(json); }
    }

    /** window.AndroidCar: how the page tells the car screen what it is doing. */
    private class CarBridge {
        @JavascriptInterface public void ready() { main.post(listener::onReady); }
        @JavascriptInterface public void state(String json) { main.post(() -> listener.onState(json)); }
        @JavascriptInterface public void places(String json) { main.post(() -> listener.onPlaces(json)); }
        @JavascriptInterface public void message(String text) { main.post(() -> listener.onMessage(text)); }
    }
}
