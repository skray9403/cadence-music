package com.cadence.music.macrobenchmark

import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until

object BenchmarkTargets {
    const val PACKAGE_NAME = "com.cadence.music.m3e"
    const val MAIN_ACTIVITY = "com.cadence.music.MainActivity"

    const val TAG_PLAYLIST_LIST = "playlist_tracks"
    const val TAG_MINI_PLAYER = "mini_player"
    const val TAG_NOW_PLAYING_SHEET = "now_playing_sheet"
    const val TAG_PLAY_PAUSE = "play_pause_button"
    const val TAG_LYRICS_TAB = "lyrics_tab_button"
    const val TAG_LYRICS_LIST = "lyrics_list"
}

fun UiDevice.waitForTag(tag: String, timeoutMs: Long = 8_000L): UiObject2 {
    val selector = By.res(tag)
    check(wait(Until.hasObject(selector), timeoutMs)) {
        "Timed out after ${timeoutMs}ms waiting for testTag '$tag'"
    }
    return findObject(selector)
}
