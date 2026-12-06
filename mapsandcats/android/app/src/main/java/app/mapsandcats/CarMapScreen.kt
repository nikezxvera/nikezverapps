package app.mapsandcats

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarIcon
import androidx.car.app.model.DateTimeWithZone
import androidx.car.app.model.Distance
import androidx.car.app.model.Template
import androidx.car.app.navigation.NavigationManager
import androidx.car.app.navigation.NavigationManagerCallback
import androidx.car.app.navigation.model.Destination
import androidx.car.app.navigation.model.Maneuver
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.navigation.model.RoutingInfo
import androidx.car.app.navigation.model.Step
import androidx.car.app.navigation.model.TravelEstimate
import androidx.car.app.navigation.model.Trip
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import app.mapsandcats.nav.Phrases
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt
import app.mapsandcats.nav.Step as NavStep

/**
 * The car's main screen: the native map on the car's surface, with Android Auto's own turn banner, ETA,
 * zoom/recenter buttons and a "Where to?" list on top. NavSession does the GPS, routing and voice; this class
 * carries its state to the car and the driver's taps back.
 */
class CarMapScreen(carContext: CarContext) : Screen(carContext), DefaultLifecycleObserver, NavSession.Listener {
    private val map = NativeCarMap(carContext)
    private val session = NavSession(carContext, this)
    private val navManager: NavigationManager = carContext.getCarService(NavigationManager::class.java)
    private var navStarted = false
    private var shown = ""                       // what the banner showed last, so it is only redrawn when it changes
    private var placesScreen: CarPlacesScreen? = null

    init {
        navManager.setNavigationManagerCallback(object : NavigationManagerCallback {
            override fun onStopNavigation() { session.endTrip() }
            override fun onAutoDriveEnabled() {}
        })
        lifecycle.addObserver(this)
    }

    // ---- lifecycle ----
    override fun onCreate(owner: LifecycleOwner) {
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(surface)
        CarKeepAlive.start(carContext)
        if (carContext.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            carContext.requestPermissions(listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) { granted, _ ->
                if (granted.isEmpty()) CarToast.makeText(carContext, "Allow location in Maps and Cats on your phone", CarToast.LENGTH_LONG).show()
                else session.start()
            }
        } else session.start()
    }

    override fun onDestroy(owner: LifecycleOwner) {
        endNavManager()
        session.stop()
        map.detach()
        CarKeepAlive.stop(carContext)
    }

    // ---- the car's drawing surface ----
    private val surface = object : SurfaceCallback {
        override fun onSurfaceAvailable(c: SurfaceContainer) { map.attach(c); pushMap() }
        override fun onSurfaceDestroyed(c: SurfaceContainer) { map.detach() }
        override fun onScroll(dx: Float, dy: Float) { map.pan(dx, dy) }
        override fun onScale(x: Float, y: Float, f: Float) { map.zoomBy(f) }
    }

    // ---- NavSession → car ----
    override fun onMessage(text: String) { CarToast.makeText(carContext, text, CarToast.LENGTH_LONG).show() }

    override fun onChange() {
        pushMap()
        val u = session.update
        if (session.active && u != null) {
            if (!navStarted) { navStarted = true; try { navManager.navigationStarted() } catch (e: Exception) {} }
            pushTrip()
        } else if (navStarted) endNavManager()
        val sig = if (session.active && u != null) "${bucket(u.toNext)}|${u.next.type}|${u.next.modifier}|${u.next.name}|${(u.restM / 100).roundToInt()}|${(u.etaSecs / 30).roundToInt()}" else "idle${session.searching}"
        if (sig != shown) { shown = sig; invalidate() }
    }

    private fun pushMap() { map.show(session.fix, session.heading, session.update, session.dest, session.active) }

    private fun endNavManager() {
        if (!navStarted) return
        navStarted = false
        try { navManager.navigationEnded() } catch (e: Exception) {}
    }

    private fun bucket(m: Double) = if (m < 100) (m / 10).roundToInt() * 10 else if (m < 1000) (m / 50).roundToInt() * 50 else (m / 100).roundToInt() * 100

    // ---- car → NavSession ----
    fun go(lat: Double, lon: Double, name: String) = session.go(lat, lon, name)

    /** A navigation request from the car (for example "navigate to ..." from the assistant): a geo: link with coordinates. */
    fun handleIntent(i: Intent?) {
        val d = i?.data ?: return
        if (d.scheme != "geo") return
        try {
            val parts = d.schemeSpecificPart.split("?", limit = 2)
            val ll = parts[0].split(",")
            val lat = ll[0].trim().toDouble(); val lon = ll[1].trim().toDouble()
            var name = ""
            if (parts.size > 1) for (kv in parts[1].split("&")) if (kv.startsWith("q=")) name = Uri.decode(kv.substring(2)).replace(Regex("^[-\\d.,\\s]+\\(?|\\)$"), "")
            if (Math.abs(lat) < 0.0001 && Math.abs(lon) < 0.0001) { CarToast.makeText(carContext, "Pick the place from Where to? for now", CarToast.LENGTH_LONG).show(); return }
            go(lat, lon, name.ifEmpty { "Destination" })
        } catch (e: Exception) { CarToast.makeText(carContext, "Couldn't read that place", CarToast.LENGTH_SHORT).show() }
    }

    // ---- what the car draws on top of the map ----
    override fun onGetTemplate(): Template {
        val strip = ActionStrip.Builder()
        if (session.active || session.searching) strip.addAction(Action.Builder().setTitle("End").setOnClickListener { session.endTrip() }.build())
        else strip.addAction(Action.Builder().setTitle("Where to?").setOnClickListener { openPlaces() }.build())

        val mapStrip = ActionStrip.Builder()
            .addAction(iconAction(R.drawable.ic_car_recenter) { map.recenter() })
            .addAction(iconAction(R.drawable.ic_car_plus) { map.zoomBy(1.6f) })
            .addAction(iconAction(R.drawable.ic_car_minus) { map.zoomBy(0.625f) })
            .addAction(Action.PAN).build()

        val b = NavigationTemplate.Builder()
            .setBackgroundColor(CarColor.createCustom(0xFF000000.toInt(), 0xFF000000.toInt()))
            .setActionStrip(strip.build())
            .setMapActionStrip(mapStrip)
            .setPanModeListener { isPan -> if (isPan) map.freeLook() }
        val u = session.update
        if (session.active && u != null) {
            try {
                b.setNavigationInfo(RoutingInfo.Builder().setCurrentStep(step(u.next), distance(u.toNext)).build())
                b.setDestinationTravelEstimate(estimate(u.restM, u.etaSecs.toLong()))
            } catch (e: Exception) {}
        } else if (session.searching) {
            b.setNavigationInfo(RoutingInfo.Builder().setLoading(true).build())
        }
        return b.build()
    }

    private fun iconAction(res: Int, click: () -> Unit): Action =
        Action.Builder().setIcon(CarIcon.Builder(IconCompat.createWithResource(carContext, res)).build()).setOnClickListener { click() }.build()

    private fun openPlaces() {
        placesScreen = CarPlacesScreen(carContext, this, Env.placesJson(carContext))
        screenManager.push(placesScreen!!)
    }

    private fun step(s: NavStep): Step {
        val b = Step.Builder(Phrases.instruction(s))
            .setManeuver(Maneuver.Builder(maneuverType(s)).setRoundaboutExitNumber(maxOf(1, s.exit)).build())
        if (s.name.isNotEmpty()) b.setRoad(s.name)
        return b.build()
    }

    private fun distance(m: Double): Distance =
        if (m >= 1000) Distance.create((m / 100).roundToInt() / 10.0, Distance.UNIT_KILOMETERS)
        else Distance.create(maxOf(0, (m / 10).roundToInt() * 10).toDouble(), Distance.UNIT_METERS)

    private fun estimate(restMeters: Double, secs: Long): TravelEstimate =
        TravelEstimate.Builder(distance(restMeters), DateTimeWithZone.create(System.currentTimeMillis() + secs * 1000L, TimeZone.getDefault()))
            .setRemainingTimeSeconds(maxOf(0L, secs)).build()

    /** Gives the car's cluster and other displays the same step the banner shows. */
    private fun pushTrip() {
        val u = session.update ?: return
        try {
            val trip = Trip.Builder()
                .addDestination(Destination.Builder().setName(session.dest?.name ?: "Destination").build(), estimate(u.restM, u.etaSecs.toLong()))
                .addStep(step(u.next), estimate(u.toNext, 0))
                .setCurrentRoad(u.next.name).setLoading(false).build()
            navManager.updateTrip(trip)
        } catch (e: Exception) {}
    }

    /** Countries that drive on the left, by the phone's region. */
    private val left = setOf("MY", "SG", "TH", "ID", "JP", "GB", "AU", "NZ", "IN", "HK", "IE", "ZA", "BN", "MO", "LK", "PK", "BD")

    private fun maneuverType(s: NavStep): Int {
        val leftHand = Locale.getDefault().country in left
        when (s.type) {
            "depart" -> return Maneuver.TYPE_DEPART
            "arrive" -> return Maneuver.TYPE_DESTINATION
            "roundabout", "rotary" -> return if (leftHand) Maneuver.TYPE_ROUNDABOUT_ENTER_AND_EXIT_CW else Maneuver.TYPE_ROUNDABOUT_ENTER_AND_EXIT_CCW
            "merge" -> return Maneuver.TYPE_MERGE_SIDE_UNSPECIFIED
            "on ramp" -> return if ("left" in s.modifier) Maneuver.TYPE_ON_RAMP_NORMAL_LEFT else Maneuver.TYPE_ON_RAMP_NORMAL_RIGHT
            "off ramp" -> return if ("left" in s.modifier) Maneuver.TYPE_OFF_RAMP_NORMAL_LEFT else Maneuver.TYPE_OFF_RAMP_NORMAL_RIGHT
            "fork" -> return if ("left" in s.modifier) Maneuver.TYPE_FORK_LEFT else Maneuver.TYPE_FORK_RIGHT
        }
        return when (s.modifier) {
            "left" -> Maneuver.TYPE_TURN_NORMAL_LEFT
            "right" -> Maneuver.TYPE_TURN_NORMAL_RIGHT
            "slight left" -> Maneuver.TYPE_TURN_SLIGHT_LEFT
            "slight right" -> Maneuver.TYPE_TURN_SLIGHT_RIGHT
            "sharp left" -> Maneuver.TYPE_TURN_SHARP_LEFT
            "sharp right" -> Maneuver.TYPE_TURN_SHARP_RIGHT
            "uturn" -> if (leftHand) Maneuver.TYPE_U_TURN_RIGHT else Maneuver.TYPE_U_TURN_LEFT
            else -> Maneuver.TYPE_STRAIGHT
        }
    }
}
