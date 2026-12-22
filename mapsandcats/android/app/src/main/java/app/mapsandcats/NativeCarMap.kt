package app.mapsandcats

import android.app.Presentation
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.car.app.CarContext
import androidx.car.app.SurfaceContainer
import app.mapsandcats.nav.Fix
import app.mapsandcats.nav.Update
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.*
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min

/**
 * The map on the car screen: a native MapLibre map drawn on the surface Android Auto hands us (through a virtual
 * display, the way Google's own map samples do it). It shows the route ahead, the car arrow and the destination,
 * and follows the car with the same camera feel as the web app (tilted, zoom eases with speed and the next turn).
 */
class NativeCarMap(private val cc: CarContext) {
    private companion object { val NOTHING: FeatureCollection = FeatureCollection.fromFeatures(emptyList<Feature>()) }

    private val main = Handler(Looper.getMainLooper())
    private var display: VirtualDisplay? = null
    private var presentation: Presentation? = null
    private var mapView: MapView? = null
    private var map: MapLibreMap? = null
    private var style: Style? = null
    private var height = 0

    private var following = true
    private var lastFix: Fix? = null
    private var gapMs = 900                          // time between the last two fixes: the camera glides for exactly that long
    private var lastHeading = 0.0
    private var lastUpdate: Update? = null
    private var navigating = false
    private var dest: NavSession.Dest? = null
    private val refollow = Runnable { recenter() }

    fun attached() = mapView != null

    fun attach(sc: SurfaceContainer) {
        detach()
        val surface = sc.surface ?: return
        if (sc.width <= 0 || sc.height <= 0) return
        height = sc.height
        MapLibre.getInstance(cc.applicationContext)
        val dm = cc.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        display = dm.createVirtualDisplay("mapsandcats-car", sc.width, sc.height, sc.dpi, surface, DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY)
        presentation = object : Presentation(cc, display!!.display) {
            override fun onCreate(b: Bundle?) {
                super.onCreate(b)
                val opts = MapLibreMapOptions.createFromAttributes(context).textureMode(true).attributionEnabled(false).logoEnabled(false)
                    .camera(CameraPosition.Builder().target(LatLng(3.139, 101.687)).zoom(13.0).build())
                val v = MapView(context, opts)
                mapView = v
                setContentView(v)
                v.onCreate(null); v.onStart(); v.onResume()
                v.getMapAsync { m ->
                    map = m
                    m.uiSettings.isCompassEnabled = false; m.uiSettings.isAttributionEnabled = false; m.uiSettings.isLogoEnabled = false
                    // the style kept from last time opens at once; without one it comes from the network
                    val kept = CarStyle.kept(cc.applicationContext)
                    val from = if (kept != null) Style.Builder().fromJson(kept) else Style.Builder().fromUri(CarStyle.URL)
                    m.setStyle(from) { s -> style = s; setupLayers(s); render() }
                    CarStyle.refresh(cc.applicationContext)
                }
            }
        }
        presentation!!.show()
    }

    fun detach() {
        main.removeCallbacks(refollow)
        try { mapView?.onPause(); mapView?.onStop(); mapView?.onDestroy() } catch (e: Exception) {}
        try { presentation?.dismiss() } catch (e: Exception) {}
        try { display?.release() } catch (e: Exception) {}
        mapView = null; map = null; style = null; presentation = null; display = null
    }

    // ---- what to draw ----
    fun show(fix: Fix?, heading: Double, update: Update?, dest: NavSession.Dest?, navigating: Boolean) {
        if (fix != null && fix !== lastFix) { lastFix?.let { gapMs = (fix.timeMs - it.timeMs).coerceIn(300L, 1500L).toInt() } }
        lastFix = fix; lastHeading = heading; lastUpdate = update; this.dest = dest; this.navigating = navigating
        render()
    }

    private fun setupLayers(s: Style) {
        val teal = Color.parseColor("#3DF5D0")
        s.addImage("car-arrow", arrowBitmap())
        s.addSource(GeoJsonSource("route"))
        s.addSource(GeoJsonSource("me"))
        s.addSource(GeoJsonSource("dest"))
        s.addLayer(LineLayer("route-casing", "route").withProperties(lineColor(Color.BLACK), lineWidth(10f), lineCap(Property.LINE_CAP_ROUND), lineJoin(Property.LINE_JOIN_ROUND)))
        s.addLayer(LineLayer("route-glow", "route").withProperties(lineColor(teal), lineWidth(16f), lineOpacity(0.25f), lineBlur(4f), lineCap(Property.LINE_CAP_ROUND), lineJoin(Property.LINE_JOIN_ROUND)))
        s.addLayer(LineLayer("route-main", "route").withProperties(lineColor(teal), lineWidth(7f), lineCap(Property.LINE_CAP_ROUND), lineJoin(Property.LINE_JOIN_ROUND)))
        s.addLayer(CircleLayer("dest-dot", "dest").withProperties(circleColor(teal), circleRadius(9f), circleStrokeColor(Color.WHITE), circleStrokeWidth(3f)))
        s.addLayer(SymbolLayer("me-arrow", "me").withProperties(
            iconImage("car-arrow"), iconRotate(Expression.get("b")), iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
            iconPitchAlignment(Property.ICON_PITCH_ALIGNMENT_MAP), iconAllowOverlap(true), iconIgnorePlacement(true), iconSize(0.9f)))
    }

    private fun render() {
        val m = map ?: return; val s = style ?: return
        val fix = lastFix
        val u = lastUpdate
        val lat = u?.lat ?: fix?.lat; val lon = u?.lon ?: fix?.lon
        val hdg = if (navigating && u != null) u.heading else lastHeading
        val routeSrc = s.getSourceAs<GeoJsonSource>("route"); val destSrc = s.getSourceAs<GeoJsonSource>("dest")
        if (navigating && u != null) routeSrc?.setGeoJson(Feature.fromGeometry(LineString.fromLngLats(u.line.map { Point.fromLngLat(it[0], it[1]) })))
        else routeSrc?.setGeoJson(NOTHING)
        val d = dest
        if (d != null) destSrc?.setGeoJson(Feature.fromGeometry(Point.fromLngLat(d.lon, d.lat))) else destSrc?.setGeoJson(NOTHING)
        if (lat != null && lon != null) {
            val f = Feature.fromGeometry(Point.fromLngLat(lon, lat)); f.addNumberProperty("b", hdg)
            s.getSourceAs<GeoJsonSource>("me")?.setGeoJson(f)
            if (following) {
                val cam = CameraPosition.Builder().target(LatLng(lat, lon))
                if (navigating) {
                    val dNext = u?.toNext ?: Double.MAX_VALUE
                    val v = fix?.speed ?: 0.0
                    // same feel as the web app: closer in when slow or near a turn, tilted, the car in the lower part of the screen
                    val zoom = min(18.2, 17.4 - min(1.6, v * 3.6 / 70) + if (dNext < 200) (1 - dNext / 200) * 0.8 else 0.0)
                    cam.zoom(zoom).bearing(hdg).tilt(if (dNext < 140) 50.0 else 60.0).padding(0.0, height * 0.38, 0.0, 0.0)
                } else {
                    cam.zoom(max(m.cameraPosition.zoom, 15.0)).bearing(0.0).tilt(0.0).padding(0.0, 0.0, 0.0, 0.0)
                }
                m.easeCamera(CameraUpdateFactory.newCameraPosition(cam.build()), gapMs, false)
            }
        }
    }

    // ---- the driver's map buttons ----
    fun pan(dx: Float, dy: Float) {
        map?.let { m ->
            val pr = m.projection; val c = pr.toScreenLocation(m.cameraPosition.target!!)
            m.moveCamera(CameraUpdateFactory.newLatLng(pr.fromScreenLocation(android.graphics.PointF(c.x + dx, c.y + dy))))
        }
        freeLook()
    }
    fun zoomBy(factor: Float) { map?.let { it.easeCamera(CameraUpdateFactory.zoomTo((it.cameraPosition.zoom + log2(factor.toDouble())).coerceIn(2.0, 19.0)), 180) }; freeLook() }
    fun freeLook() { following = false; main.removeCallbacks(refollow); if (navigating) main.postDelayed(refollow, 8000) }
    fun recenter() { main.removeCallbacks(refollow); following = true; render() }

    private fun arrowBitmap(): Bitmap {
        val n = 96; val b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        val p = Path().apply { moveTo(n / 2f, 6f); lineTo(n - 14f, n - 12f); lineTo(n / 2f, n - 30f); lineTo(14f, n - 12f); close() }
        c.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 12f; strokeJoin = Paint.Join.ROUND })
        c.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#3DF5D0"); style = Paint.Style.FILL })
        return b
    }
}
