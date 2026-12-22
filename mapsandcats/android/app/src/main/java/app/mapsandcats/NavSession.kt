package app.mapsandcats

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import app.mapsandcats.nav.Fix
import app.mapsandcats.nav.Guidance
import app.mapsandcats.nav.Osrm
import app.mapsandcats.nav.Phrases
import app.mapsandcats.nav.Route
import app.mapsandcats.nav.Scripts
import app.mapsandcats.nav.Update
import java.util.concurrent.Executors

/**
 * One drive: GPS in, guidance out. Owns the route and the voice so they carry on when the car screen is rebuilt.
 * Everything here runs on the main thread except the routing requests.
 */
class NavSession(private val ctx: Context, private val listener: Listener) : LocationListener {
    interface Listener { fun onChange(); fun onMessage(text: String) }

    class Dest(val lat: Double, val lon: Double, val name: String)

    private val main = Handler(Looper.getMainLooper())
    private val net = Executors.newSingleThreadExecutor()
    private val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private var guidance: Guidance? = null
    private var lastReroute = 0L
    private var rerouting = false
    private var pendingGo: Dest? = null
    private val arrivalEnd = Runnable { endTrip() }   // "You have arrived" stays up for a moment; a new trip cancels it
    private var request = 0                            // only the newest search may change the trip
    private var started = false

    var fix: Fix? = null; private set
    var heading = 0.0; private set                  // from the GPS when there is no route to follow
    var update: Update? = null; private set
    var dest: Dest? = null; private set
    var route: Route? = null; private set
    val active get() = guidance != null && dest != null
    var searching = false; private set

    @SuppressLint("MissingPermission")
    fun start() {
        if (started) return
        try {
            for (p in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
                if (lm.isProviderEnabled(p)) lm.requestLocationUpdates(p, 1000L, 0f, this, Looper.getMainLooper())
            }
            started = true
            val last = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            if (last != null && System.currentTimeMillis() - last.time < 120_000) accept(last)
        } catch (e: SecurityException) { listener.onMessage("Allow location for Maps and Cats on your phone") }
    }

    fun stop() {
        try { lm.removeUpdates(this) } catch (e: Exception) {}
        started = false
        net.shutdownNow()
    }

    /** Looks for a route from where we are to the place, and starts guiding when it is found. */
    fun go(lat: Double, lon: Double, name: String) {
        val d = Dest(lat, lon, name.ifBlank { "Destination" })
        val f = fix
        if (f == null) { pendingGo = d; searching = true; listener.onMessage("Waiting for GPS…"); listener.onChange(); return }
        pendingGo = null; endTrip(silent = true); searching = true
        dest = d
        val mine = ++request
        listener.onChange()
        net.execute {
            try {
                val r = Osrm.route(Env.osrm(ctx), f.lat, f.lon, d.lat, d.lon, Env.avoidHighways(ctx))
                main.post { if (mine == request) begin(r, d) }
            } catch (e: Exception) {
                main.post { if (mine == request) { searching = false; dest = null; listener.onMessage("No route found to ${d.name}."); listener.onChange() } }
            }
        }
    }

    private fun begin(r: Route, d: Dest) {
        searching = false
        route = r; dest = d
        val g = Guidance(r); guidance = g
        val f = fix
        if (f != null) update = g.onFix(f)
        speak("Starting navigation. ${Phrases.instruction(r.steps.first())}.")
        listener.onChange()
    }

    fun endTrip(silent: Boolean = false) {
        main.removeCallbacks(arrivalEnd); request++; pendingGo = null
        guidance = null; update = null; route = null; dest = null; searching = false
        if (!silent) { Speaker.get(ctx).stop(); listener.onChange() }
    }

    override fun onLocationChanged(l: Location) = accept(l)
    @Deprecated("Deprecated in API 29") override fun onStatusChanged(p: String?, s: Int, e: Bundle?) {}
    override fun onProviderEnabled(p: String) {}
    override fun onProviderDisabled(p: String) {}

    private fun accept(l: Location) {
        if (l.hasAccuracy() && l.accuracy > 150) return          // too vague to steer by
        val f = Fix(l.latitude, l.longitude, if (l.hasAccuracy()) l.accuracy.toDouble() else 20.0, if (l.hasSpeed()) l.speed.toDouble() else 0.0, System.currentTimeMillis())
        fix = f
        if (l.hasBearing() && l.hasSpeed() && l.speed > 1.5f) heading = l.bearing.toDouble()
        pendingGo?.let { go(it.lat, it.lon, it.name); return }
        val g = guidance
        if (g != null) {
            val u = g.onFix(f); update = u
            if (u.say.isNotEmpty()) speak(u.say.joinToString(" "))
            if (u.arrived) { main.removeCallbacks(arrivalEnd); main.postDelayed(arrivalEnd, 4000); guidance = null }
            else if (u.offRoute) reroute(f)
        }
        listener.onChange()
    }

    private fun reroute(f: Fix) {
        val d = dest ?: return
        val now = System.currentTimeMillis()
        if (rerouting || now - lastReroute < 20_000) return
        rerouting = true; lastReroute = now
        net.execute {
            try {
                val r = Osrm.route(Env.osrm(ctx), f.lat, f.lon, d.lat, d.lon, Env.avoidHighways(ctx))
                main.post {
                    if (dest === d) { route = r; val g = Guidance(r); guidance = g; fix?.let { update = g.onFix(it) }; speak("Rerouting."); listener.onChange() }
                    rerouting = false
                }
            } catch (e: Exception) { main.post { rerouting = false } }
        }
    }

    private fun speak(text: String) {
        if (!Env.voiceOn(ctx)) return
        Speaker.get(ctx).speak(Scripts.segments(text))
    }
}
