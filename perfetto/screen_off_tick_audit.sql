-- screen_off_tick_audit.sql (verifies zero Compose/Choreographer ticks while screen is off)
WITH screen_events AS (
    SELECT
        c.ts,
        CAST(c.value AS INT) AS state,
        LEAD(c.ts, 1, (SELECT end_ts FROM trace_bounds)) OVER (ORDER BY c.ts) AS next_ts
    FROM counter c
    JOIN counter_track ct ON c.track_id = ct.id
    WHERE ct.name = 'ScreenState'
),
screen_off_windows AS (
    SELECT
        ts + 1000000000 AS off_start_ts,
        next_ts AS off_end_ts
    FROM screen_events
    WHERE state = 1 AND (next_ts - ts) > 2000000000
),
leaked_ui_slices AS (
    SELECT
        t.name AS thread_name,
        s.name AS slice_name,
        s.dur / 1e6 AS dur_ms
    FROM slice s
    JOIN thread_track tt ON s.track_id = tt.id
    JOIN thread t ON tt.utid = t.utid
    JOIN process p ON t.upid = p.upid
    JOIN screen_off_windows w ON s.ts >= w.off_start_ts AND s.ts < w.off_end_ts
    WHERE p.name = 'com.cadence.music.m3e'
      AND s.name IN ('Recomposer:recompose', 'Choreographer#doFrame', 'DrawFrame')
)
SELECT
    thread_name,
    slice_name,
    COUNT(*) AS leaked_count,
    ROUND(SUM(dur_ms), 2) AS total_leaked_ms,
    CASE
        WHEN COUNT(*) > 0 THEN 'FAIL_SCREEN_OFF_UI_TICK'
        ELSE 'PASS'
    END AS gate_status
FROM leaked_ui_slices
GROUP BY thread_name, slice_name;
