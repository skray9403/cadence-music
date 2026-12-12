#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
NATIVE_DIR="$ROOT/applemusic-native"
OUTPUT_DIR="$ROOT/app/src/main/jniLibs"

command -v cargo >/dev/null || { echo "Rust toolchain is required" >&2; exit 1; }
command -v cargo-ndk >/dev/null || { echo "Install cargo-ndk: cargo install cargo-ndk" >&2; exit 1; }

cargo ndk --manifest-path "$NATIVE_DIR/Cargo.toml" \
  -t arm64-v8a -o "$OUTPUT_DIR" build --release

test -s "$OUTPUT_DIR/arm64-v8a/libcadence_applemusic_native.so"
echo "Built arm64-v8a/libcadence_applemusic_native.so"
