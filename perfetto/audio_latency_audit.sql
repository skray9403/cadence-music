-- audio_latency_audit.sql
WITH async_audio AS (
    SELECT
        s.name,
        s.dur / 1e6 AS dur_ms
    FROM slice s
    JOIN process_track pt ON s.track_id = pt.id
    JOIN process p ON pt.upid = p.upid
    WHERE p.name = 'com.cadence.music.m3e'
      AND s.name IN (
          'AudioLatency:TapToFirstFrame',
          'Media3:TapToIsPlaying',
          'Media3:StateBuffering'
      )
),
sync_underruns AS (
    SELECT
        s.name,
        s.dur / 1e6 AS dur_ms
    FROM slice s
    JOIN thread_track tt ON s.track_id = tt.id
    JOIN thread t ON tt.utid = t.utid
    JOIN process p ON t.upid = p.upid
    WHERE p.name = 'com.cadence.music.m3e'
      AND s.name = 'Media3:AudioUnderrun'
),
combined AS (
    SELECT * FROM async_audio
    UNION ALL
    SELECT * FROM sync_underruns
)
SELECT
    name,
    COUNT(*) AS events,
    ROUND(AVG(dur_ms), 2) AS avg_ms,
    ROUND(MAX(dur_ms), 2) AS max_ms,
    CASE
        WHEN name = 'AudioLatency:TapToFirstFrame' AND MAX(dur_ms) > 100.0 THEN 'FAIL_AUDIO_LATENCY'
        WHEN name = 'Media3:TapToIsPlaying' AND MAX(dur_ms) > 40.0 THEN 'FAIL_PLAYER_IPC'
        WHEN name = 'Media3:AudioUnderrun' AND COUNT(*) > 0 THEN 'FAIL_UNDERRUN'
        ELSE 'PASS'
    END AS gate_status
FROM combined
GROUP BY name;
