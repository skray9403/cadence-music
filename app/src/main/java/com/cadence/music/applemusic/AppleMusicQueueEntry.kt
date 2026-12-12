package com.cadence.music.applemusic

import com.cadence.music.model.Track

/** A Cadence track paired with the Apple catalog Adam ID used for MusicKit queueing. */
data class AppleMusicQueueEntry(
    val track: Track,
    val adamId: String,
)
