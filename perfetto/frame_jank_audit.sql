-- frame_jank_audit.sql
-- App-side jank classification from FrameTimeline
SELECT
    jank_type,
    COUNT(*) AS frame_count,
    ROUND(MAX(dur / 1e6), 2) AS worst_frame_ms,
    CASE
        WHEN jank_type LIKE '%App%' AND COUNT(*) > 5 THEN 'FAIL_APP_JANK'
        ELSE 'PASS'
    END AS gate_status
FROM actual_frame_timeline_slice a
JOIN process p ON a.upid = p.upid
WHERE p.name = 'com.cadence.music.m3e'
  AND a.on_time_finish = 0
GROUP BY jank_type
ORDER BY frame_count DESC;
