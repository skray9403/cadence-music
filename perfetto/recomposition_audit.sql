-- recomposition_audit.sql
-- Flags recomposition passes exceeding 4ms or composables firing excessively (e.g. playback ticks)
WITH app_main_slices AS (
    SELECT
        s.name,
        s.dur / 1e6 AS dur_ms
    FROM slice s
    JOIN thread_track tt ON s.track_id = tt.id
    JOIN thread t ON tt.utid = t.utid
    JOIN process p ON t.upid = p.upid
    WHERE p.name = 'com.cadence.music.m3e'
      AND t.is_main_thread = 1
      AND (
          s.name = 'Recomposer:recompose'
          OR s.name LIKE 'com.cadence.music.%'
      )
)
SELECT
    name,
    COUNT(*) AS invocations,
    ROUND(SUM(dur_ms), 2) AS total_ms,
    ROUND(MAX(dur_ms), 2) AS max_ms,
    ROUND(PERCENTILE(dur_ms, 95), 2) AS p95_ms,
    CASE
        WHEN name = 'Recomposer:recompose' AND PERCENTILE(dur_ms, 95) > 4.0 THEN 'FAIL_SLOW_RECOMPOSE'
        WHEN name LIKE 'com.cadence.music.%' AND COUNT(*) > 120 THEN 'FAIL_EXCESSIVE_TICK_RECOMPOSE'
        ELSE 'PASS'
    END AS gate_status
FROM app_main_slices
GROUP BY name
HAVING gate_status != 'PASS' OR name = 'Recomposer:recompose'
ORDER BY total_ms DESC
LIMIT 25;
