# Apple Music in Cadence: no-key MusicDL-style session

Cadence's Apple Music connection is built around the Apple Music web session.
It does not ask the user to join the Apple Developer Program or provide a
developer private key.

## First-time setup

1. Open **Settings → Apple Music · Direct**.
2. Tap **Connect Apple Music**.
3. Sign in on the embedded music.apple.com page. Password and any Apple
   verification steps are entered on Apple's page, not into a Cadence form.
4. After sign-in, tap **Use this Apple Music session**.
5. Cadence reads the media-user-token cookie and validates it against
   Apple's account endpoint.
6. Tap **Enable protected playback** if Cadence asks for a MusicKit playback
   authorization. The existing web session may allow Apple to complete this
   without asking for the password again.

There is no Team ID, Media Services Key ID, .p8 file, Wrapper server, Docker
container or separate backend to configure.

## Authentication and API architecture

- Cadence captures only the media-user-token cookie from the Apple Music
  web session. The cookie value is encrypted at rest with AES-GCM using a key
  stored by Android Keystore.
- Cadence fetches Apple's music.apple.com homepage and its current
  /assets/index…js bundle. It discovers the short-lived Bearer JWT shipped
  with that Apple web app and refreshes it as needed. The user never sees or
  supplies this token.
- Catalog and personal-library requests go directly from Cadence to
  amp-api.music.apple.com using the Bearer JWT and the media-user-token cookie,
  following musicdl's no-Wrapper authentication model.
- Search covers catalog songs and the user's library songs. Library playlists
  and their tracks are loaded from Apple's library endpoints.
- MusicKit JS is retained for protected playback, queue control and browser
  DRM. It receives a runtime-discovered Apple web token; no private signing
  key is embedded in Cadence.

The web-bundle token discovery is based on an implementation detail of Apple's
website, not a stable, documented public endpoint. Apple can rename or change
its web assets or token packaging. When that happens, Cadence will need an
update to the discovery logic. A failed token refresh should be shown as an
authentication error, not silently treated as an empty library.

## Playback and DRM boundary

MusicDL's AAC Legacy flow also performs a Widevine license exchange and
decrypts protected media using a software CDM/device credential. Cadence does
not copy that device credential or extract content keys. The no-key branch
uses MusicKit JS in Android System WebView for protected playback instead.

This means Apple Music audio is rendered by the WebView DRM pipeline. It is
not a clear AAC URL for ExoPlayer, does not pass through the ExoPlayer audio
processor chain, and may require a separate MusicKit playback authorization.
The branch retains Cadence's MediaSession/background/lock-screen bridge and
WebView DSP bridge, but successful playback still depends on Apple's service,
an active subscription and a compatible Android System WebView/Widevine
implementation.

## Implemented in this branch

- Embedded Apple Music web sign-in and media-user-token capture.
- AES-GCM encryption of the saved session cookie using Android Keystore.
- Runtime discovery and refresh of Apple's web Bearer token, with no user
  supplied developer credentials.
- Cookie-authenticated Apple Music account validation.
- Catalog song search and personal-library song search.
- Library playlist listing and playlist-track loading.
- MusicKit JS protected playback, queue control, seeking and position tracking.
- Existing Cadence MediaSession, background playback and lock-screen bridge.

The former Wrapper client, Wrapper sign-in panel, FairPlay media transformer,
Temari native decoder and their native build workflow are removed from this
branch. Local audio and YouTube Music retain their existing Media3 playback.

## Build

```bash
gradle :app:assembleDebug
```

The implementation makes direct requests to Apple's web and API endpoints.
It does not run a local or remote Wrapper service.
