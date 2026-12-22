package com.nikopick.zamoled.data

import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.view.FrameMetrics
import android.view.Window
import kotlinx.coroutines.launch

/** Counts frames that came late, per screen, for the log. One line when you leave a screen; nothing is sent anywhere. */
object Frames {
    private var total = 0
    private var slow = 0
    private var on = "home"
    private var thread: HandlerThread? = null

    private val listener = Window.OnFrameMetricsAvailableListener { _, m, _ ->
        val took = m.getMetric(FrameMetrics.TOTAL_DURATION)
        val due = if (Build.VERSION.SDK_INT >= 31) m.getMetric(FrameMetrics.DEADLINE) else 16_700_000L
        if (m.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 0L) count(took > due)
    }

    @Synchronized
    private fun count(late: Boolean) {
        total++
        if (late) slow++
    }

    fun start(window: Window) {
        val t = thread ?: HandlerThread("frames").also { it.start(); thread = it }
        runCatching { window.addOnFrameMetricsAvailableListener(listener, Handler(t.looper)) }
    }

    fun stop(window: Window) {
        runCatching { window.removeOnFrameMetricsAvailableListener(listener) }
        flush()
    }

    fun screen(name: String) {
        if (name == on) return
        flush()
        on = name
    }

    @Synchronized
    private fun take(): String? {
        val line = line(on, total, slow)
        total = 0
        slow = 0
        return line
    }

    private fun flush() {
        val line = take() ?: return
        AppScope.io.launch { Diag.log("frames", line) }
    }

    /** Null when too few frames were drawn to say anything. */
    fun line(screen: String, total: Int, slow: Int): String? =
        if (total < 60) null else "$screen $total, slow $slow (${"%.1f".format(java.util.Locale.US, slow * 100f / total)}%)"
}
