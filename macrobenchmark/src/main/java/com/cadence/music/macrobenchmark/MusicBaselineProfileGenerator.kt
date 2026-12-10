package com.cadence.music.macrobenchmark

import android.content.Intent
import android.graphics.Point
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.Direction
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
            setClassName(BenchmarkTargets.PACKAGE_NAME, "${BenchmarkTargets.PACKAGE_NAME}.MainActivity")
            putExtra("cadence.benchmark.seed_500", true)
        }
        startActivityAndWait(intent)

        val playlist = device.waitForTag(BenchmarkTargets.TAG_PLAYLIST_LIST)
        playlist.setGestureMargin(device.displayWidth / 5)
        repeat(2) {
            playlist.fling(Direction.DOWN)
            device.waitForIdle()
        }

        device.waitForTag(BenchmarkTargets.TAG_MINI_PLAYER).click()
        val sheet = device.waitForTag(BenchmarkTargets.TAG_NOW_PLAYING_SHEET)
        device.waitForIdle()

        device.waitForTag(BenchmarkTargets.TAG_LYRICS_TAB).click()
        val lyrics = device.waitForTag(BenchmarkTargets.TAG_LYRICS_LIST)
        lyrics.setGestureMargin(device.displayWidth / 5)
        lyrics.fling(Direction.DOWN)
        device.waitForIdle()

        sheet.drag(
            Point(device.displayWidth / 2, (device.displayHeight * 0.85f).toInt()),
            2_400,
        )
        device.waitForTag(BenchmarkTargets.TAG_MINI_PLAYER)
    }
}
