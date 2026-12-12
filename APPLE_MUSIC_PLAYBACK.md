# Apple Music in Cadence: direct MusicKit integration

Cadence has a direct Apple Music path that does not require Wrapper, Docker, a
Linux host, or a playback server.

## Requirements and first-time setup

Apple MusicKit requires a developer token signed with an Apple Media Services
private key. You need:

1. An active Apple Developer Program membership.
2. A Media Services private key with MusicKit enabled.
3. Your 10-character Team ID, 10-character Key ID, and downloaded `.p8` file.
4. An active Apple Music subscription for protected music playback.

In Cadence:

1. Open **Settings → Apple Music · Direct**.
2. Enter the Team ID and Media Services Key ID.
3. Paste the contents of the `.p8` file and select **Save key and continue**.
4. Select **Authorize with Apple** and complete Apple's authorization window.
5. Open the Library screen to load your Apple Music playlists, or search for a
   song. Search separates catalog matches from matches already in your personal
   library; tapping either result starts MusicKit playback.

The developer key is encrypted with AES-GCM using a key stored in Android
Keystore. Cadence signs short-lived ES256 developer tokens locally. The
Apple Account password is entered only in Apple's authorization UI. The Music
User Token stays inside MusicKit's WebView origin and is not returned to
Cadence's Kotlin code.

Do not share your `.p8` private key, Team ID/Key ID combination, or Apple
Account credentials with anyone. Android Keystore encryption protects the
stored key at rest, but a rooted or compromised device can still expose
credentials while the app is using them. For a multi-user public app, use a
properly controlled developer-token service rather than asking every user to
install your private key.

Apple documentation:
- [Generating Developer Tokens](https://developer.apple.com/documentation/applemusicapi/generating-developer-tokens)
- [User Authentication for MusicKit](https://developer.apple.com/documentation/applemusicapi/user-authentication-for-musickit)

## Playback architecture

- Cadence signs a short-lived Apple developer JWT on-device.
- Druware MusicKit for Android hosts Apple's MusicKit JS inside an
  origin-scoped Android System WebView bridge.
- MusicKit performs Apple Account authorization and retains the Music User
  Token in its WebView origin storage.
- Cadence calls the Apple Music catalog API through MusicKit and maps returned
  catalog metadata into the Cadence search results.
- Selected Apple Music tracks are queued and played by MusicKit's own protected
  playback pipeline inside WebView.
- Local audio and YouTube Music remain on Cadence's existing Media3 service.
  The Media3 service no longer creates or connects to an Apple Wrapper client
  at startup.

The MusicKit Android source is vendored in `musickit/` and its upstream license
notices are preserved in `third_party/MusicKit.android/`. The upstream source
revision used is `5eb97299a5428cb5cacc5d4ee9eac0d7dd490a15`.

## Current coverage and limits

Implemented in the current branch:
- Local ES256 developer-token signing and automatic token refresh.
- Android Keystore encryption of developer credentials at rest.
- Apple authorization through MusicKit JS.
- Catalog search and authenticated personal-library song search integrated
  into Cadence Search.
- Direct MusicKit playback for catalog and library songs.
- Apple Music library playlist list and track browsing in Cadence Library.
- Playlist queue playback, including starting from a selected track.
- Play/Pause, Next, Previous and seek controls routed through MusicKit.
- Live playback position and duration updates for the in-app progress bar.

Not yet implemented or validated:
- Full Apple Music library parity, including dedicated album browsing and a
  first-class saved-songs/favorites collection.
- Android MediaSession integration, lock-screen/notification controls and
  reliable background playback for WebView-owned audio.
- Full library browsing for every saved song and album; currently the Library
  surfaces playlists and playlist contents, while Search can query library
  songs directly.
- Android MediaSession, lock-screen/notification controls and reliable
  background playback for WebView-owned audio.
- Cadence DSP processing for Apple Music. MusicKit renders the protected audio
  inside WebView, so it does not pass through Cadence's ExoPlayer DSP chain.
- Live playback validation against a real Apple Music subscription on a
  Widevine-capable Android System WebView device.

A successful Gradle build does not prove that protected playback works. The
MusicKit setup probes Widevine availability, but actual playback still needs
manual verification on a supported device.

## Build

The MusicKit Android module is included as a normal Gradle subproject, aligned
to Cadence's Android Gradle Plugin version. Build with:

```bash
gradle :app:assembleDebug
```

The MusicKit Android source is dual-licensed by its author under LGPL-2.1-or-
later or a commercial license. Its `LICENSE` and `LICENSE.LGPL-2.1` notices
are preserved in `third_party/MusicKit.android/`. Review the license and
distribution obligations before publishing Cadence binaries.

The old Wrapper/FairPlay bridge source is still present as legacy code, but it
is no longer used by the new direct Settings or Search playback path and is
not initialized by CadencePlaybackService.
