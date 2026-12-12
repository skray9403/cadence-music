# Cadence: Lightweight Android Music Player

Cadence is a native Android music player built with Kotlin, Jetpack Compose,
Material 3 Expressive, Navigation 3 and Media3.

Apple Music is available through a direct MusicKit integration hosted in
Android System WebView. The direct route does not require Wrapper, Docker, or a
separate playback server. It does require an Apple Developer Program Media
Services key for the first-time setup. See
[APPLE_MUSIC_PLAYBACK.md](APPLE_MUSIC_PLAYBACK.md) for the exact workflow,
architecture, licensing and known limitations.

Local audio and YouTube Music continue to use Cadence's existing Media3
playback service. Apple Music audio is rendered by MusicKit's protected WebView
pipeline and is not decoded by ExoPlayer.
