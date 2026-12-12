-- gpu_blur_audit.sql
-- 1. RenderThread DrawFrame & GPU stall breakdown
WITH rt_slices AS (
    SELECT
        s.name,
        s.dur / 1e6 AS dur_ms
    FROM slice s
    JOIN thread_track tt ON s.track_id = tt.id
    JOIN thread t ON tt.utid = t.utid
    JOIN process p ON t.upid = p.upid
    WHERE p.name = 'com.cadence.music.m3e'
      AND t.name = 'RenderThread'
      AND (
          s.name = 'DrawFrame'
          OR s.name LIKE '%GPU completion%'
          OR s.name LIKE '%Blur%'
          OR s.name LIKE '%RenderEffect%'
          OR s.name LIKE '%flush commands%'
      )
)
SELECT
    name,
    COUNT(*) AS calls,
    ROUND(AVG(dur_ms), 2) AS avg_ms,
    ROUND(PERCENTILE(dur_ms, 95), 2) AS p95_ms,
    ROUND(PERCENTILE(dur_ms, 99), 2) AS p99_ms,
    ROUND(MAX(dur_ms), 2) AS max_ms,
    CASE
        WHEN name = 'DrawFrame' AND PERCENTILE(dur_ms, 99) > 8.0 THEN 'FAIL_120HZ_BUDGET'
        WHEN name LIKE '%GPU completion%' AND PERCENTILE(dur_ms, 95) > 4.0 THEN 'FAIL_GPU_STALL'
        ELSE 'PASS'
    END AS gate_status
FROM rt_slices
GROUP BY name
ORDER BY p99_ms DESC;

-- 2. App-side jank classification from FrameTimeline
SELECT
    jank_type,
    COUNT(*) AS frame_count,
    ROUND(MAX(dur / 1e6), 2) AS worst_frame_ms
FROM actual_frame_timeline_slice a
JOIN process p ON a.upid = p.upid
WHERE p.name = 'com.cadence.music.m3e'
  AND a.on_time_finish = 0
GROUP BY jank_type
ORDER BY frame_count DESC;
