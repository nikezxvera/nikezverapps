package app.mapsandcats;

import android.Manifest;
import android.content.Intent;
import android.net.Uri;
import androidx.annotation.NonNull;
import androidx.car.app.CarContext;
import androidx.car.app.CarToast;
import androidx.car.app.Screen;
import androidx.car.app.SurfaceCallback;
import androidx.car.app.SurfaceContainer;
import androidx.car.app.model.Action;
import androidx.car.app.model.ActionStrip;
import androidx.car.app.model.CarColor;
import androidx.car.app.model.CarIcon;
import androidx.car.app.model.DateTimeWithZone;
import androidx.car.app.model.Distance;
import androidx.car.app.model.Template;
import androidx.car.app.navigation.NavigationManager;
import androidx.car.app.navigation.NavigationManagerCallback;
import androidx.car.app.navigation.model.Destination;
import androidx.car.app.navigation.model.Maneuver;
import androidx.car.app.navigation.model.NavigationTemplate;
import androidx.car.app.navigation.model.RoutingInfo;
import androidx.car.app.navigation.model.Step;
import androidx.car.app.navigation.model.TravelEstimate;
import androidx.car.app.navigation.model.Trip;
import androidx.core.graphics.drawable.IconCompat;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import java.util.Arrays;
import java.util.TimeZone;
import org.json.JSONObject;

/**
 * The car's main screen: the web map on the car's surface, with Android Auto's own turn banner, ETA,
 * zoom/recenter buttons and a "Where to?" list on top. The page does the routing and the guidance;
 * this class carries its state to the car and the driver's taps back to the page.
 */
public class CarMapScreen extends Screen implements DefaultLifecycleObserver, CarWeb.Listener {
    private final CarWeb web;
    private final NavigationManager navManager;
    private boolean navStarted = false;
    private JSONObject st = null;               // latest state from the page (active, dist, text, mod, ...)
    private String lastDest = null;             // {lat,lon,name} of the trip in progress, to resume if the car screen is rebuilt
    private String resumeDest = null;
    private String placesJson = "[]";
    private CarPlacesScreen placesScreen = null;

    public CarMapScreen(CarContext cc) {
        super(cc);
        web = new CarWeb(cc, this);
        navManager = cc.getCarService(NavigationManager.class);
        navManager.setNavigationManagerCallback(new NavigationManagerCallback() {
            @Override public void onStopNavigation() { web.js("window.__macCar && window.__macCar.stop()"); }
            @Override public void onAutoDriveEnabled() {}
        });
        getLifecycle().addObserver(this);
    }

    // ---- lifecycle ----
    @Override public void onCreate(@NonNull LifecycleOwner o) {
        getCarContext().getCarService(androidx.car.app.AppManager.class).setSurfaceCallback(surface);
        CarKeepAlive.start(getCarContext());
        if (getCarContext().checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            getCarContext().requestPermissions(Arrays.asList(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                (granted, rejected) -> {
                    if (granted.isEmpty()) CarToast.makeText(getCarContext(), "Allow location in Maps and Cats on your phone", CarToast.LENGTH_LONG).show();
                    else web.reload();
                });
        }
    }

    @Override public void onDestroy(@NonNull LifecycleOwner o) {
        endTrip();
        web.detach();
        CarKeepAlive.stop(getCarContext());
    }

    // ---- the car's drawing surface ----
    private final SurfaceCallback surface = new SurfaceCallback() {
        @Override public void onSurfaceAvailable(@NonNull SurfaceContainer c) { web.attach(c); }
        @Override public void onSurfaceDestroyed(@NonNull SurfaceContainer c) {
            // A rebuilt surface starts a fresh page: remember the trip so it carries on by itself.
            resumeDest = (st != null && st.optBoolean("active")) ? lastDest : resumeDest;
            web.detach();
            st = null; invalidate();
        }
        @Override public void onScroll(float dx, float dy) { web.js("window.__macCar && window.__macCar.pan(" + dx + "," + dy + ")"); }
        @Override public void onScale(float x, float y, float f) { web.js("window.__macCar && window.__macCar.zoomBy(" + f + ")"); }
    };

    // ---- page → car ----
    @Override public void onReady() {
        web.js("window.__macCar && window.__macCar.sendPlaces()");
        if (resumeDest != null) {
            try { JSONObject d = new JSONObject(resumeDest); web.go(d.getDouble("lat"), d.getDouble("lon"), d.optString("name", "")); } catch (Exception ignored) {}
            resumeDest = null;
        }
    }

    @Override public void onPlaces(String json) {
        placesJson = json;
        if (placesScreen != null) placesScreen.update(json);
    }

    @Override public void onMessage(String text) {
        CarToast.makeText(getCarContext(), text, CarToast.LENGTH_LONG).show();
    }

    @Override public void onState(String json) {
        try { st = new JSONObject(json); } catch (Exception e) { return; }
        boolean active = st.optBoolean("active");
        if (active && !navStarted) { navStarted = true; try { navManager.navigationStarted(); } catch (Exception ignored) {} }
        if (!active && navStarted) endTrip();
        if (active) pushTrip();
        invalidate();
    }

    private void endTrip() {
        if (!navStarted) return;
        navStarted = false;
        try { navManager.navigationEnded(); } catch (Exception ignored) {}
    }

    // ---- car → page ----
    void go(double lat, double lon, String name) {
        lastDest = "{\"lat\":" + lat + ",\"lon\":" + lon + ",\"name\":" + JSONObject.quote(name == null ? "" : name) + "}";
        web.go(lat, lon, name);
    }

    /** A navigation request from the car (for example "navigate to ..." from the assistant): a geo: link with coordinates. */
    void handleIntent(Intent i) {
        if (i == null || i.getData() == null || !"geo".equals(i.getData().getScheme())) return;
        try {
            String ssp = i.getData().getSchemeSpecificPart();
            String[] parts = ssp.split("\\?", 2);
            String[] ll = parts[0].split(",");
            double lat = Double.parseDouble(ll[0].trim()), lon = Double.parseDouble(ll[1].trim());
            String name = "";
            if (parts.length > 1) {
                for (String kv : parts[1].split("&")) if (kv.startsWith("q=")) name = Uri.decode(kv.substring(2)).replaceAll("^[-\\d.,\\s]+\\(?|\\)$", "");
            }
            if (Math.abs(lat) < 0.0001 && Math.abs(lon) < 0.0001) {
                CarToast.makeText(getCarContext(), "Pick the place from Where to? for now", CarToast.LENGTH_LONG).show(); return;
            }
            go(lat, lon, name.isEmpty() ? "Destination" : name);
        } catch (Exception e) {
            CarToast.makeText(getCarContext(), "Couldn't read that place", CarToast.LENGTH_SHORT).show();
        }
    }

    // ---- what the car draws on top of the map ----
    @NonNull @Override public Template onGetTemplate() {
        boolean active = st != null && st.optBoolean("active");
        ActionStrip.Builder strip = new ActionStrip.Builder();
        if (active) strip.addAction(new Action.Builder().setTitle("End").setOnClickListener(() -> web.js("window.__macCar && window.__macCar.stop()")).build());
        else strip.addAction(new Action.Builder().setTitle("Where to?").setOnClickListener(this::openPlaces).build());

        ActionStrip mapStrip = new ActionStrip.Builder()
            .addAction(iconAction(R.drawable.ic_car_recenter, "window.__macCar && window.__macCar.recenter()"))
            .addAction(iconAction(R.drawable.ic_car_plus, "window.__macCar && window.__macCar.zoomBy(1.6)"))
            .addAction(iconAction(R.drawable.ic_car_minus, "window.__macCar && window.__macCar.zoomBy(0.625)"))
            .addAction(Action.PAN)
            .build();

        NavigationTemplate.Builder b = new NavigationTemplate.Builder()
            .setBackgroundColor(CarColor.createCustom(0xFF000000, 0xFF000000))
            .setActionStrip(strip.build())
            .setMapActionStrip(mapStrip)
            .setPanModeListener(isPan -> { if (isPan) web.js("window.__macCar && window.__macCar.freeLook()"); });
        if (active) {
            try {
                b.setNavigationInfo(routingInfo());
                b.setDestinationTravelEstimate(estimate(st.optDouble("rest", 0), st.optLong("secs", 0)));
            } catch (Exception ignored) {}
        }
        return b.build();
    }

    private Action iconAction(int res, String js) {
        CarIcon icon = new CarIcon.Builder(IconCompat.createWithResource(getCarContext(), res)).build();
        return new Action.Builder().setIcon(icon).setOnClickListener(() -> web.js(js)).build();
    }

    private void openPlaces() {
        placesScreen = new CarPlacesScreen(getCarContext(), this, placesJson);
        getScreenManager().push(placesScreen);
        web.js("window.__macCar && window.__macCar.sendPlaces()");
    }

    private RoutingInfo routingInfo() {
        return new RoutingInfo.Builder().setCurrentStep(step(), distance(st.optDouble("dist", 0))).build();
    }

    private Step step() {
        String text = st.optString("text", "Continue"), road = st.optString("road", "");
        Step.Builder s = new Step.Builder(text).setManeuver(new Maneuver.Builder(maneuverType()).setRoundaboutExitNumber(Math.max(1, st.optInt("exit", 1))).build());
        if (!road.isEmpty()) s.setRoad(road);
        return s.build();
    }

    private static Distance distance(double meters) {
        if (meters >= 1000) return Distance.create(Math.round(meters / 100.0) / 10.0, Distance.UNIT_KILOMETERS);
        return Distance.create(Math.max(0, Math.round(meters / 10.0) * 10.0), Distance.UNIT_METERS);
    }

    private static TravelEstimate estimate(double restMeters, long secs) {
        long arrive = System.currentTimeMillis() + secs * 1000L;
        return new TravelEstimate.Builder(distance(restMeters), DateTimeWithZone.create(arrive, TimeZone.getDefault()))
            .setRemainingTimeSeconds(Math.max(0, secs)).build();
    }

    /** Gives the car's cluster and other displays the same step the banner shows. */
    private void pushTrip() {
        try {
            Trip trip = new Trip.Builder()
                .addDestination(new Destination.Builder().setName(st.optString("dest", "Destination")).build(), estimate(st.optDouble("rest", 0), st.optLong("secs", 0)))
                .addStep(step(), estimate(st.optDouble("dist", 0), 0))
                .setCurrentRoad(st.optString("road", ""))
                .setLoading(false).build();
            navManager.updateTrip(trip);
        } catch (Exception ignored) {}
    }

    private int maneuverType() {
        String type = st.optString("type", ""), mod = st.optString("mod", "");
        boolean left = st.optBoolean("left");   // drives on the left (Malaysia, Singapore, UK, Japan...)
        switch (type) {
            case "depart": return Maneuver.TYPE_DEPART;
            case "arrive": return Maneuver.TYPE_DESTINATION;
            case "roundabout": case "rotary":
                return left ? Maneuver.TYPE_ROUNDABOUT_ENTER_AND_EXIT_CW : Maneuver.TYPE_ROUNDABOUT_ENTER_AND_EXIT_CCW;
            case "merge": return Maneuver.TYPE_MERGE_SIDE_UNSPECIFIED;
            case "on ramp": return mod.contains("left") ? Maneuver.TYPE_ON_RAMP_NORMAL_LEFT : Maneuver.TYPE_ON_RAMP_NORMAL_RIGHT;
            case "off ramp": return mod.contains("left") ? Maneuver.TYPE_OFF_RAMP_NORMAL_LEFT : Maneuver.TYPE_OFF_RAMP_NORMAL_RIGHT;
            case "fork": return mod.contains("left") ? Maneuver.TYPE_FORK_LEFT : Maneuver.TYPE_FORK_RIGHT;
            default: break;
        }
        switch (mod) {
            case "left": return Maneuver.TYPE_TURN_NORMAL_LEFT;
            case "right": return Maneuver.TYPE_TURN_NORMAL_RIGHT;
            case "slight left": return Maneuver.TYPE_TURN_SLIGHT_LEFT;
            case "slight right": return Maneuver.TYPE_TURN_SLIGHT_RIGHT;
            case "sharp left": return Maneuver.TYPE_TURN_SHARP_LEFT;
            case "sharp right": return Maneuver.TYPE_TURN_SHARP_RIGHT;
            case "uturn": return left ? Maneuver.TYPE_U_TURN_RIGHT : Maneuver.TYPE_U_TURN_LEFT;
            default: return Maneuver.TYPE_STRAIGHT;
        }
    }
}
