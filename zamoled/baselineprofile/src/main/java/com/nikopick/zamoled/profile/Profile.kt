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

private val aWallpaper = By.desc(Pattern.compile(".* wallpaper"))

/** Leaves the welcome page behind, if this is the first start. */
private fun MacrobenchmarkScope.home() {
    device.wait(Until.findObject(By.text("Skip")), 3_000)?.click()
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
        need(aWallpaper).click()
        need(By.text("Apply"))
        repeat(2) { device.swipe(w * 4 / 5, h / 3, w / 5, h / 3, 12); device.waitForIdle() }
        need(By.desc("Back")).click()
        need(By.text("Explore"))
        repeat(4) { device.swipe(w / 2, h / 4, w / 2, h * 3 / 4, 10); device.waitForIdle() }
        need(By.desc(Pattern.compile("Settings.*"))).click()
        need(By.text("Updates"))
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
