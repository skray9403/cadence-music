package com.cadence.music.macrobenchmark

import android.content.Intent
import android.os.SystemClock
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MusicBaselineProfileGenerator {

    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    @Test
    fun generateStartupAndJourneyProfiles() = baselineProfileRule.collect(
        packageName = BenchmarkTargets.PACKAGE_NAME,
        includeInStartupProfile = true,
    ) {
        pressHome()
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            setClassName(BenchmarkTargets.PACKAGE_NAME, BenchmarkTargets.MAIN_ACTIVITY)
            putExtra("cadence.benchmark.seed_500", true)
        }
        startActivityAndWait(intent)
        device.waitForTag(BenchmarkTargets.TAG_PLAYLIST_LIST)

        val cx = device.displayWidth / 2
        val yTop = (device.displayHeight * 0.25f).toInt()
        val yBot = (device.displayHeight * 0.72f).toInt()

        repeat(2) {
            device.swipe(cx, yBot, cx, yTop, 10)
            SystemClock.sleep(350L)
        }

        device.waitForTag(BenchmarkTargets.TAG_MINI_PLAYER).click()
        device.waitForTag(BenchmarkTargets.TAG_NOW_PLAYING_SHEET)
        SystemClock.sleep(450L)

        device.waitForTag(BenchmarkTargets.TAG_LYRICS_TAB).click()
        device.waitForTag(BenchmarkTargets.TAG_LYRICS_LIST)
        SystemClock.sleep(350L)
        device.swipe(cx, yBot, cx, yTop, 10)
        SystemClock.sleep(350L)

        device.pressBack()
        SystemClock.sleep(350L)
        device.pressBack()
        SystemClock.sleep(350L)
        device.waitForTag(BenchmarkTargets.TAG_MINI_PLAYER)
    }
}
