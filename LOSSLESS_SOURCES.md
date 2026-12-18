# External lossless sources

Cadence keeps Media3 as its only playback engine. External providers plug into the existing audio-source resolver and return a direct stream URL; a source is selected only after Cadence checks the returned bytes for a valid FLAC marker and STREAMINFO block.

## Muzo Data

1. Create a Muzo Data API key from https://data.kouzu.in/docs.
2. Open Cadence **Settings → Sources & quality → External Lossless Sources**.
3. Enter the key in **Muzo Data API key**, then save.

Cadence passes the current YouTube/YouTube Music video ID to `/api/v1/stream/lossless`. It does not run a second title search. Muzo's current docs list one credit for a stream lookup; streaming the resulting audio bytes is free. Successful stream URLs are cached in memory for up to two hours.

The API key is encrypted using Cadence's Android Keystore-backed `LosslessStore`. Do not share the key or add it to source control. Muzo responses may require an Authorization header for CDN playback; Cadence keeps that header in memory and supplies it only to the resolved Media3 data source.

## BitChord-compatible addons

The adapter supports unprotected addons implementing the standard manifest, search and stream routes:

- `GET /manifest.json`
- `GET /search?q=<title artist>&quality=lossless`
- `GET /stream/<id>?quality=lossless`

Deploy the addon yourself and add its HTTPS manifest URL in **BitChord addon URLs**, one URL per line. A URL can end in `/manifest.json` or point to the server root. The server must be reachable from the phone.

Known compatible candidates:

- [divyanshxyz/bitchord-addon](https://github.com/divyanshxyz/bitchord-addon): local FLAC directory and optional Navidrome/Subsonic bridge. It also has a JioSaavn fallback, but Cadence rejects results that are not actually FLAC.
- [layzxz/bitchord-flac-addon](https://github.com/layzxz/bitchord-flac-addon): Internet Archive items that contain actual FLAC files. Catalogue availability depends on what is present and appropriately licensed on the Archive.

Cadence ignores addon quality labels as proof. It checks the first bytes and FLAC STREAMINFO values before accepting a stream. It rejects encrypted responses and non-FLAC fallbacks. Addon stream results are cached in memory for up to 30 minutes.

## Addons deliberately not supported

[juanjoblol/bitchord-hires-addon](https://github.com/juanjoblol/bitchord-hires-addon) and [confnameless/confih-addon](https://github.com/confnameless/confih-addon) declare BitChord-specific hardware-backed authentication. Cadence does not impersonate the official BitChord app or bypass that proof. The adapter skips manifests that declare `bitchordAuth: true`.

## Selection and limitations

The resolver order is local Hi-Res files, Muzo Data, configured BitChord addons, then OpenSubsonic/Navidrome. If no external source resolves, Cadence continues through its existing source fallback path. External resolvers are considered for automatic source selection when the current quality ceiling allows lossless playback.

A valid FLAC header establishes the codec and the file's declared sample rate/bit depth. It does not independently prove that the original master was lossless; source provenance still depends on the provider. A lossy file wrapped in a FLAC container is not accepted unless it has a valid FLAC stream, but the header alone cannot prove the upstream encoding history.

Use HTTPS for addon servers. Credentials and addon URLs can contain private tokens, so Cadence encrypts both fields at rest with its existing Android Keystore-backed store.
