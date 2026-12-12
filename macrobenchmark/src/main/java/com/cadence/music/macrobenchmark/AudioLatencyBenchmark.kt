package com.cadence.music.macrobenchmark

import android.content.Intent
import android.os.SystemClock
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MemoryUsageMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalMetricApi::class)
@RunWith(AndroidJUnit4::class)
class AudioLatencyBenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    private val audioMetrics = listOf(
        FrameTimingMetric(),
        TraceSectionMetric("AudioLatency:TapToFirstFrame", TraceSectionMetric.Mode.Average),
        TraceSectionMetric("Media3:TapToIsPlaying", TraceSectionMetric.Mode.Average),
        TraceSectionMetric("Media3:StateBuffering", TraceSectionMetric.Mode.Sum),
        TraceSectionMetric("Media3:AudioUnderrun", TraceSectionMetric.Mode.Sum),
        MemoryUsageMetric(
            mode = MemoryUsageMetric.Mode.Max,
            subMetrics = listOf(
                MemoryUsageMetric.SubMetric.HeapSize,
                MemoryUsageMetric.SubMetric.RssAnon,
            ),
        ),
    )

    private fun seededIntent(): Intent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
        setClassName(BenchmarkTargets.PACKAGE_NAME, BenchmarkTargets.MAIN_ACTIVITY)
        putExtra("cadence.benchmark.seed_500", true)
    }

    @Test
    fun trackTapToFirstAudioAndScrollUnderPlayback() = benchmarkRule.measureRepeated(
        packageName = BenchmarkTargets.PACKAGE_NAME,
        metrics = audioMetrics,
        compilationMode = CompilationMode.Partial(BaselineProfileMode.UseIfAvailable),
        iterations = 10,
        startupMode = StartupMode.WARM,
        setupBlock = {
            pressHome()
            startActivityAndWait(seededIntent())
            device.waitForTag(BenchmarkTargets.TAG_PLAYLIST_LIST)
        },
    ) {
        device.waitForTag("track_item_0").click()
        SystemClock.sleep(300L)
        val cx = device.displayWidth / 2
        val yTop = (device.displayHeight * 0.22f).toInt()
        val yBot = (device.displayHeight * 0.78f).toInt()
        repeat(2) {
            device.swipe(cx, yBot, cx, yTop, 8)
            SystemClock.sleep(300L)
        }
        device.waitForTag("track_item_1").click()
        SystemClock.sleep(300L)
    }
}
