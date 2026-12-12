# Cadence: Lightweight Android Music Player

Cadence is a native Android music player built with Kotlin, Jetpack Compose,
Material 3 Expressive, Navigation 3 and Media3.

Apple Music uses a no-developer-key, no-Wrapper connection. Cadence signs in
through Apple's own music.apple.com page, captures the media-user-token
session cookie and encrypts it locally with Android Keystore. Apple's current
short-lived web Bearer token is discovered from Apple's own web bundle at
runtime, following the authentication pattern used by musicdl. No Team ID,
Media Services Key ID, .p8 file, Docker container or user-operated server is
required. See [APPLE_MUSIC_PLAYBACK.md](APPLE_MUSIC_PLAYBACK.md) for setup,
architecture and limitations.

Catalog search, personal-library search and playlist browsing use the
cookie-authenticated Apple Music API. Protected audio is played by Apple's
MusicKit JS in Android System WebView. Cadence does not extract or decrypt
Apple's protected media into a raw AAC file; the WebView player owns the DRM
session.

Local audio and YouTube Music continue to use Cadence's existing Media3
playback service. Apple Music's WebView audio has a separate MediaSession
bridge for background and lock-screen controls. The former Wrapper/FairPlay
native-decryption implementation has been removed from this branch.
