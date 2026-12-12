package com.cadence.music.macrobenchmark

import android.content.Intent
import android.os.SystemClock
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MemoryUsageMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalMetricApi::class)
@RunWith(AndroidJUnit4::class)
class MusicJourneysBenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    private val defaultCompilation = CompilationMode.Partial(
        baselineProfileMode = BaselineProfileMode.UseIfAvailable,
    )

    private val memoryAndFrameMetrics = listOf(
        FrameTimingMetric(),
        MemoryUsageMetric(
            mode = MemoryUsageMetric.Mode.Max,
            subMetrics = listOf(
                MemoryUsageMetric.SubMetric.HeapSize,
                MemoryUsageMetric.SubMetric.RssAnon,
                MemoryUsageMetric.SubMetric.Gpu,
            ),
        ),
        MemoryUsageMetric(
            mode = MemoryUsageMetric.Mode.Last,
            subMetrics = listOf(
                MemoryUsageMetric.SubMetric.HeapSize,
                MemoryUsageMetric.SubMetric.RssAnon,
                MemoryUsageMetric.SubMetric.Gpu,
            ),
        ),
    )

    private fun seededIntent(): Intent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
        setClassName(BenchmarkTargets.PACKAGE_NAME, BenchmarkTargets.MAIN_ACTIVITY)
        putExtra("cadence.benchmark.seed_500", true)
    }

    @Test
    fun playlistFling() = benchmarkRule.measureRepeated(
        packageName = BenchmarkTargets.PACKAGE_NAME,
        metrics = memoryAndFrameMetrics,
        compilationMode = defaultCompilation,
        iterations = 10,
        startupMode = StartupMode.WARM,
        setupBlock = {
            pressHome()
            startActivityAndWait(seededIntent())
            device.waitForTag(BenchmarkTargets.TAG_PLAYLIST_LIST)
        },
    ) {
        device.waitForTag(BenchmarkTargets.TAG_PLAYLIST_LIST)
        val cx = device.displayWidth / 2
        val yTop = (device.displayHeight * 0.22f).toInt()
        val yBot = (device.displayHeight * 0.78f).toInt()

        repeat(3) {
            device.swipe(cx, yBot, cx, yTop, 8)
            SystemClock.sleep(350L)
        }
        repeat(2) {
            device.swipe(cx, yTop, cx, yBot, 8)
            SystemClock.sleep(350L)
        }
    }

    @Test
    fun nowPlayingMorph() = benchmarkRule.measureRepeated(
        packageName = BenchmarkTargets.PACKAGE_NAME,
        metrics = memoryAndFrameMetrics,
        compilationMode = defaultCompilation,
        iterations = 10,
        startupMode = StartupMode.WARM,
        setupBlock = {
            pressHome()
            startActivityAndWait(seededIntent())
            device.waitForTag(BenchmarkTargets.TAG_MINI_PLAYER)
        },
    ) {
        val width = device.displayWidth
        val height = device.displayHeight

        repeat(3) { idx ->
            val miniPlayer = device.waitForTag(BenchmarkTargets.TAG_MINI_PLAYER)
            miniPlayer.click()
            device.waitForTag(BenchmarkTargets.TAG_NOW_PLAYING_SHEET)
            SystemClock.sleep(450L)

            if (idx < 2) {
                device.swipe(
                    width / 2,
                    (height * 0.25f).toInt(),
                    width / 2,
                    (height * 0.90f).toInt(),
                    20,
                )
            } else {
                device.pressBack()
            }
            device.waitForTag(BenchmarkTargets.TAG_MINI_PLAYER)
            SystemClock.sleep(450L)
        }
    }

    @Test
    fun lyricsScrollDuringPlayback() = benchmarkRule.measureRepeated(
        packageName = BenchmarkTargets.PACKAGE_NAME,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = defaultCompilation,
        iterations = 10,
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
            device.waitForTag(BenchmarkTargets.TAG_LYRICS_LIST)
            SystemClock.sleep(450L)
        },
    ) {
        device.waitForTag(BenchmarkTargets.TAG_LYRICS_LIST)
        val cx = device.displayWidth / 2
        val yTop = (device.displayHeight * 0.25f).toInt()
        val yBot = (device.displayHeight * 0.75f).toInt()

        repeat(3) {
            device.swipe(cx, yBot, cx, yTop, 8)
            SystemClock.sleep(350L)
        }
        repeat(2) {
            device.swipe(cx, yTop, cx, yBot, 8)
            SystemClock.sleep(350L)
        }
    }
}
