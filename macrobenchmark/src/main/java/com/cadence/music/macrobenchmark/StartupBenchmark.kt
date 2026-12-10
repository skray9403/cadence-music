package com.cadence.music.macrobenchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StartupBenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun startupColdNoCompilation() = startup(
        startupMode = StartupMode.COLD,
        compilationMode = CompilationMode.None(),
    )

    @Test
    fun startupColdBaselineProfile() = startup(
        startupMode = StartupMode.COLD,
        compilationMode = CompilationMode.Partial(
            baselineProfileMode = BaselineProfileMode.UseIfAvailable,
        ),
    )

    @Test
    fun startupWarmBaselineProfile() = startup(
        startupMode = StartupMode.WARM,
        compilationMode = CompilationMode.Partial(
            baselineProfileMode = BaselineProfileMode.UseIfAvailable,
        ),
    )

    private fun startup(
        startupMode: StartupMode,
        compilationMode: CompilationMode,
    ) = benchmarkRule.measureRepeated(
        packageName = BenchmarkTargets.PACKAGE_NAME,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = compilationMode,
        iterations = 10,
        startupMode = startupMode,
        setupBlock = {
            pressHome()
            if (startupMode == StartupMode.COLD) {
                killProcess()
            }
        },
    ) {
        startActivityAndWait()
        device.waitForTag(BenchmarkTargets.TAG_PLAYLIST_LIST)
    }
}
