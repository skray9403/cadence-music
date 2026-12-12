#!/usr/bin/env bash
set -euo pipefail

TRACE_DIR="${1:-macrobenchmark/build/outputs/connected_android_test_additional_output/benchmark/connected}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"

QUERIES=(
  "recomposition_audit.sql"
  "gpu_blur_audit.sql"
  "frame_jank_audit.sql"
  "audio_latency_audit.sql"
  "gpu_power_audit.sql"
  "screen_off_tick_audit.sql"
)

FAILED=0
shopt -s nullglob
TRACES=("$TRACE_DIR"/*.perfetto-trace)
if [ ${#TRACES[@]} -eq 0 ]; then
  echo "No .perfetto-trace files found in $TRACE_DIR"
  exit 1
fi

for trace in "${TRACES[@]}"; do
  echo "=== Auditing $(basename "$trace") ==="
  for q in "${QUERIES[@]}"; do
    echo "--- $q ---"
    out=$(trace_processor_shell -q "$ROOT_DIR/perfetto/$q" "$trace")
    echo "$out"
    if echo "$out" | grep -q "FAIL_"; then
      echo "::error::Regression gate failed in $q for $(basename "$trace")"
      FAILED=1
    fi
  done
done

exit "$FAILED"
