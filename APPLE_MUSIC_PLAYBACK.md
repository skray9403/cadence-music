# Apple Music authentication and playback in Cadence

This branch adds an experimental Apple Music playback route to Cadence's existing Media3 player. It does not open the Apple Music app.

## Architecture

AppleMusicMatcher (iTunes Search metadata + artwork)
  -> AppleMusicMatch.adamId
  -> AppleMusicPlaybackRepository.mediaItem(...)
  -> existing Cadence MediaSession / ExoPlayer
  -> ResolvingDataSource swaps the placeholder URL for Wrapper /playback HLS
  -> AppleMusicDataSource inspects HLS manifests and FairPlay CMAF media
  -> Wrapper /key returns a Temari context
  -> JNI bridge invokes Temari + the fragmented-MP4 CBCS processor
  -> Media3 extractor, renderer and existing Cadence DSP

The existing YouTube resolver remains in the same player pipeline. Normal
non-Apple audio is streamed directly through the upstream DataSource. Only HLS
playlists and media after a FairPlay key is discovered are buffered.

## Included

- Ktor client for Wrapper info, session, restore, login, 2FA, logout, playback
  dispatch and FairPlay context requests.
- Wrapper protocol/capability/profile checks before authentication.
- Compose connection panel with server URL, Apple Account email/password,
  six-digit 2FA, reconnect and disconnect.
- Matcher now retains iTunes trackId as adamId.
- AppleMusicMatch.toAppleMusicMediaItem() maps a match into a Media3 item.
- Existing MediaSessionService resolves the item to Wrapper's authenticated HLS.
- FairPlay playlist parsing, generic enhanced-HLS prefetch-key selection,
  Wrapper context requests and CMAF fragment processing.
- JNI bridge to Temari and the MIT-licensed fragmented-MP4 parser derived from
  glomatico/gamdl.

## Wrapper deployment

Wrapper v2 is a separate Linux/Docker service, not an Android library. It
requires a locally supplied Apple Music 3.6.0-beta build 1109 package for the
target runtime ABI. Neither that package nor Apple's proprietary libraries
are included in this repository.

The Wrapper project's README reports successful fresh login, 2FA, session
restore, playback and context requests on x86_64. It explicitly marks the
complete live ARM64 login/playback/context path as unverified. Cadence's
Android client/native library can be ARM64 while Wrapper runs on a separate
Linux x86_64 host.

Keep Wrapper on loopback by default. Cadence defaults to
http://localhost:8080. For a remote Linux host, put Wrapper behind an
authenticated HTTPS gateway reachable only over your private network (for
example, a Tailscale-restricted reverse proxy). Do not expose Wrapper directly
to the Internet: its HTTP API has no built-in authentication or TLS and
includes a credentials-export endpoint.

Check the local server:

```bash
curl -fsS http://127.0.0.1:8080/health
curl -fsS http://127.0.0.1:8080/info
curl -fsS http://127.0.0.1:8080/session
```

Set the HTTPS gateway URL in Cadence Settings when Wrapper runs on another
machine. The Wrapper profile and context support must pass Cadence's /info
validation.

## Connect and play

The AppleMusicConnectPanel() connection panel is already inserted into Cadence's
Settings screen. It stores only the Wrapper base URL. It does not write the Apple Account password
or one-time code to preferences or saved instance state. The password is sent
to the configured Wrapper server for login, so use a trusted server and HTTPS
when it is remote.

The PlayerViewModel now exposes direct entry points for one Apple track,
an Apple queue, or an existing matcher result:

```kotlin
// A single library item. Your library integration supplies the catalog ID.
viewModel.playAppleMusicTrack(track, adamId)

// An Apple queue. Media3 owns next/previous and the MediaSession state.
viewModel.playAppleMusicQueue(
    entries = appleTracks.map { entry ->
        AppleMusicQueueEntry(track = entry.track, adamId = entry.catalogId)
    },
    startIndex = 0,
)

// Or explicitly switch a matched Cadence track from its YouTube source
// to the matched Apple catalog recording.
val match = AppleMusicMatcher.match(track) ?: return
viewModel.playAppleMusicMatch(track, match)
```

A match without a numeric catalog adamId is metadata-only and cannot be
played through Wrapper. The existing cross-match setting remains metadata-only;
it does not silently replace YouTube playback.

## Build the Android FairPlay bridge

Install Rust, Android NDK and cargo-ndk. Ensure the NDK is configured for the
Rust Android target, then build:

```bash
cargo install cargo-ndk
bash tools/build-applemusic-native.sh
./gradlew :app:assembleDebug
```

The native build emits
app/src/main/jniLibs/arm64-v8a/libcadence_applemusic_native.so. The binary is
intentionally not committed. Without it, authentication can work, but
FairPlay playback fails clearly instead of passing encrypted media to the
decoder.

The MP4 parser is derived from MIT-licensed glomatico/gamdl. Its notice is
preserved in applemusic-native/LICENSE-GAMDL. Temari is pinned to commit
1e887b0c21ee2cc79ff88c48c3d2e40dbee9899c.

## Current coverage and limits

This is a first integration, not a verified all-catalogue player.

- Targets audio delivered as fragmented MP4/CMAF with supported FairPlay CBCS
  sample metadata.
- Temari handles eligible non-pattern CBCS audio. Enhanced-HLS generic
  prefetch has a separate fixed-key path.
- Does not implement encrypted music videos, arbitrary transport-stream or
  SAMPLE-AES layouts, multiple distinct SKD keys in one media playlist,
  multiple protected tracks, sample-group encryption overrides, or every CBCS
  pattern.
- Buffers one transformed HLS resource up to 32 MiB. A production performance
  pass should move to incremental processing after live validation.
- Replays the init section into a fresh native decoder for each CMAF fragment
  so seeks/retries do not share mutable decryptor state. Validate byte-offset
  behavior against actual Apple manifests and media fragments.
- Artwork and motion artwork remain metadata assets, not playback sources.
- Personal-library enumeration and library-item resolution are not included.
  This player path currently takes a numeric catalog Adam ID.

## Validation checklist

1. Build Wrapper x86_64 with the locally supplied build-1109 Apple Music
   package. Verify health, info and session endpoints.
2. Log in with a test Apple Account, complete 2FA, restart Wrapper, verify
   session restoration.
3. Confirm playback dispatch returns an HTTPS HLS playlist for a catalog ID.
4. Confirm the media playlist exposes a supported SKD key URI and Wrapper
   /key returns a valid Temari context.
5. Build and package the Android arm64 JNI library.
6. Test AAC playback, enhanced HLS, pause/resume, next/previous, process
   recreation, seek, CDN redirect, network loss/retry and switching between
   Apple and YouTube tracks.
7. Test on Pixel 8a/ARM64 and inspect logcat for any unsupported encryption
   layout.

A Kotlin compile alone is not sufficient. Mark playback complete only after
audio output, seeking/retry and long-session behavior pass against live Wrapper
data.
