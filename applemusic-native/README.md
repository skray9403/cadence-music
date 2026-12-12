# Cadence Apple Music native bridge

This crate is a JNI boundary around the pinned Temari + fragmented-MP4 decryption
path. It is built only for Android arm64-v8a in the current Cadence integration.

The MP4 parser in `src/decrypt.rs` is derived from
[glomatico/gamdl](https://github.com/glomatico/gamdl), Copyright (c) 2024
Glomatico, under the MIT License. The full MIT notice is in `LICENSE-GAMDL`.
Temari is pinned to commit `1e887b0c21ee2cc79ff88c48c3d2e40dbee9899c`.

## Build

Install Rust, the Android NDK, and cargo-ndk. Then run:

```bash
cargo install cargo-ndk
./tools/build-applemusic-native.sh
```

The script emits
`app/src/main/jniLibs/arm64-v8a/libcadence_applemusic_native.so`.
Do not commit generated native binaries. The Android app can be built without
the .so, but Apple Music FairPlay HLS playback is unavailable until the native
library is built and packaged.

## Decoder contract

A decoder instance belongs to one Apple Music media-playback session. The JNI constructor receives whether the resolved master playlist advertises an AUDIO rendition group; this selects Gamdl's enhanced-HLS sample-description handling.

- For a track-specific `skd://` key URI, provide the JSON object returned by
  Wrapper v2 `GET /key`; Temari processes eligible non-pattern CBCS audio.
- For Apple's generic enhanced-HLS prefetch URI, use fixed-prefetch mode and
  an empty context string.
- Send the initialization section before media fragments. The underlying
  parser is stateful and expects an initialization `moov` before fragments.
- Unsupported encryption layouts fail closed. No ciphertext is returned as
  though it were clear audio.

This JNI bridge is not proof that every Wrapper profile, HLS layout, seek path,
or Android device works. The integrated HLS data source must serialize
initialization and fragment processing and reinitialize from the init section
when playback seeks or a segment is retried.
