package com.nikopick.zamoled.profile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.util.regex.Pattern
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val APP = "com.nikopick.zamoled"
private const val WAIT = 15_000L

private fun MacrobenchmarkScope.need(selector: BySelector): UiObject2 =
    checkNotNull(device.wait(Until.findObject(selector), WAIT)) { "Not on the screen: $selector" }

/** Taps it. The list may redraw between finding and tapping (pictures still arriving), so a stale find is looked up again. */
private fun MacrobenchmarkScope.tap(selector: BySelector) {
    repeat(4) {
        try {
            need(selector).click()
            return
        } catch (_: StaleObjectException) {
            Thread.sleep(400)
        }
    }
    // Pictures are still arriving after four finds: tap the place it was last seen at.
    repeat(10) {
        val at = try { need(selector).visibleCenter } catch (_: StaleObjectException) { null }
        if (at != null) {
            device.click(at.x, at.y)
            return
        }
    }
    error("It keeps redrawing: $selector")
}

/** Taps it until what it opens is there: a tap on a list that is still gliding only stops the list. */
private fun MacrobenchmarkScope.open(selector: BySelector, opens: BySelector) {
    repeat(3) {
        tap(selector)
        if (device.wait(Until.hasObject(opens), 5_000) == true) return
    }
    need(opens)
}

private val aWallpaper = By.desc(Pattern.compile(".* wallpaper"))

/** Leaves the welcome page behind, if this is the first start. */
private fun MacrobenchmarkScope.home() {
    if (device.wait(Until.hasObject(By.text("Skip")), 3_000) == true) tap(By.text("Skip"))
    need(By.text("Explore"))
}

/** What people do first: scroll, open a wallpaper, swipe twice, close it, look at Settings. */
@RunWith(AndroidJUnit4::class)
class ProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun journey() = rule.collect(packageName = APP, includeInStartupProfile = true) {
        pressHome()
        startActivityAndWait()
        home()
        val w = device.displayWidth
        val h = device.displayHeight
        repeat(3) { device.swipe(w / 2, h * 3 / 4, w / 2, h / 4, 20); device.waitForIdle() }
        tap(aWallpaper)
        need(By.text("Apply"))
        repeat(2) { device.swipe(w * 4 / 5, h / 3, w / 5, h / 3, 12); device.waitForIdle() }
        tap(By.desc("Back"))
        need(By.text("Explore"))
        repeat(4) { device.swipe(w / 2, h / 4, w / 2, h * 3 / 4, 10); device.waitForIdle() }
        open(By.desc(Pattern.compile("Settings.*")), By.text("Updates"))
    }
}

/** A cold start with the profile inside the app, and one with nothing prepared, to compare against. */
@RunWith(AndroidJUnit4::class)
class StartTime {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun withProfile() = coldStart(CompilationMode.Partial(BaselineProfileMode.Require))

    @Test
    fun withoutProfile() = coldStart(CompilationMode.None())

    private fun coldStart(mode: CompilationMode) = rule.measureRepeated(
        packageName = APP,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = mode,
        startupMode = StartupMode.COLD,
        iterations = 10,
        setupBlock = { pressHome() },
    ) { startActivityAndWait() }
}
