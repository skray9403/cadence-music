package com.cadence.music.macrobenchmark

import android.content.Intent
import android.os.SystemClock
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.PowerCategory
import androidx.benchmark.macro.PowerCategoryDisplayLevel
import androidx.benchmark.macro.PowerMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalMetricApi::class)
@RunWith(AndroidJUnit4::class)
class PowerAndScreenOffBenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    private val powerMetrics = listOf(
        FrameTimingMetric(),
        PowerMetric(
            PowerMetric.Type.Power(
                mapOf(
                    PowerCategory.CPU to PowerCategoryDisplayLevel.TOTAL,
                    PowerCategory.GPU to PowerCategoryDisplayLevel.TOTAL,
                    PowerCategory.DISPLAY to PowerCategoryDisplayLevel.TOTAL,
                ),
            ),
        ),
    )

    private fun seededIntent(): Intent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
        setClassName(BenchmarkTargets.PACKAGE_NAME, BenchmarkTargets.MAIN_ACTIVITY)
        putExtra("cadence.benchmark.seed_500", true)
    }

    @Test
    fun nowPlayingSustainedShaderPower() = benchmarkRule.measureRepeated(
        packageName = BenchmarkTargets.PACKAGE_NAME,
        metrics = powerMetrics,
        compilationMode = CompilationMode.Partial(BaselineProfileMode.UseIfAvailable),
        iterations = 3,
        startupMode = StartupMode.WARM,
        setupBlock = {
            pressHome()
            startActivityAndWait(seededIntent())
            device.waitForTag(BenchmarkTargets.TAG_MINI_PLAYER).click()
            device.waitForTag(BenchmarkTargets.TAG_NOW_PLAYING_SHEET)
            val playPause = device.waitForTag(BenchmarkTargets.TAG_PLAY_PAUSE)
            if (playPause.contentDescription?.contains("Play", ignoreCase = true) == true) {
                playPause.click()
            }
            device.waitForTag(BenchmarkTargets.TAG_LYRICS_TAB).click()
            device.waitForIdle()
        },
    ) {
        SystemClock.sleep(30_000L)
    }

    @Test
    fun screenOffBackgroundPlaybackZeroUiTicks() = benchmarkRule.measureRepeated(
        packageName = BenchmarkTargets.PACKAGE_NAME,
        metrics = listOf(
            PowerMetric(
                PowerMetric.Type.Power(
                    mapOf(
                        PowerCategory.CPU to PowerCategoryDisplayLevel.TOTAL,
                        PowerCategory.GPU to PowerCategoryDisplayLevel.TOTAL,
                    ),
                ),
            ),
        ),
        compilationMode = CompilationMode.Partial(BaselineProfileMode.UseIfAvailable),
        iterations = 3,
        startupMode = StartupMode.WARM,
        setupBlock = {
            device.wakeUp()
            pressHome()
            startActivityAndWait(seededIntent())
            device.waitForTag("track_item_0").click()
            device.waitForIdle()
        },
    ) {
        device.sleep()
        SystemClock.sleep(15_000L)
        device.wakeUp()
        SystemClock.sleep(500L)
    }
}
