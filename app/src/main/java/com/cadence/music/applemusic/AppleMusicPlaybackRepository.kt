package com.cadence.music.applemusic

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import com.cadence.music.catalog.AppleMusicMatch
import com.cadence.music.model.Track
import java.net.URI

data class AppleMusicPlayback(
    val adamId: String,
    val playlistUri: Uri,
)

/** One Cadence queue entry paired with its Apple catalog identifier. */
data class AppleMusicQueueEntry(
    val track: Track,
    val adamId: String,
)

/**
 * Resolves an Apple Music catalog ID into Wrapper's authenticated HLS playlist.
 * Signed CDN URLs are intentionally not persisted. Resolve again when a new
 * MediaItem is started rather than trusting an old URL after process death.
 */
class AppleMusicPlaybackRepository(
    private val wrapper: AppleMusicWrapperClient,
) {
    suspend fun resolve(adamId: String): AppleMusicPlayback {
        require(adamId.isNotBlank() && adamId.length <= 20 && adamId.all { it in '0'..'9' }) {
            "Apple Music catalog ID must be numeric"
        }
        val response = wrapper.getPlayback(adamId)
        val url = response.songList.firstNotNullOfOrNull { it.hlsPlaylistUrl }
            ?: throw IllegalStateException("Apple Music did not return a playable HLS playlist")
        val uri = Uri.parse(url)
        require(uri.scheme == "https" && !uri.host.isNullOrBlank()) {
            "Apple Music returned a non-HTTPS media URL"
        }
        return AppleMusicPlayback(adamId, uri)
    }

    suspend fun getFairPlayContext(adamId: String, skdUri: String): String {
        val context = wrapper.getContext(adamId, skdUri)
        return context.toString()
    }

    companion object {
        const val PLACEHOLDER_HOST = "apple-music.cadence.invalid"

        fun mediaItem(
            adamId: String,
            title: String,
            artist: String,
            album: String? = null,
            artworkUrl: String? = null,
        ): MediaItem {
            require(adamId.isNotBlank() && adamId.length <= 20 && adamId.all { it in '0'..'9' })
            val metadata = MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .apply { artworkUrl?.let { setArtworkUri(Uri.parse(it)) } }
                .build()
            return MediaItem.Builder()
                .setMediaId("apple:$adamId")
                .setUri(Uri.Builder()
                    .scheme("https")
                    .authority(PLACEHOLDER_HOST)
                    .appendPath("track")
                    .appendPath("$adamId.m3u8")
                    .build())
                .setMimeType(MimeTypes.APPLICATION_M3U8)
                .setMediaMetadata(metadata)
                .build()
        }

        fun adamIdFromPlaceholder(uri: Uri): String? {
            if (uri.host != PLACEHOLDER_HOST) return null
            return uri.lastPathSegment?.removeSuffix(".m3u8")
                ?.takeIf { it.isNotBlank() && it.all { character -> character in '0'..'9' } && it.length <= 20 }
        }

        fun isFairPlayUri(value: String): Boolean =
            runCatching { URI(value).scheme.equals("skd", ignoreCase = true) }.getOrDefault(false)
    }
}


/**
 * Convert Cadence's existing iTunes/Apple matcher result into a Media3 queue
 * item. A match without a catalog ID is metadata-only and cannot be played
 * through Wrapper playback.
 */
fun AppleMusicMatch.toAppleMusicMediaItem(): MediaItem {
    val id = adamId
        ?: throw IllegalStateException("Apple match has no playable catalog ID")
    return AppleMusicPlaybackRepository.mediaItem(
        adamId = id,
        title = title,
        artist = artist,
        album = album,
        artworkUrl = artworkUrl,
    )
}
