-- gpu_power_audit.sql (Pixel 6+ ODPM power rails)
WITH rail_bounds AS (
    SELECT
        ct.name AS rail_name,
        MIN(c.ts) AS start_ts,
        MAX(c.ts) AS end_ts,
        MIN(c.value) AS start_uws,
        MAX(c.value) AS end_uws
    FROM counter c
    JOIN counter_track ct ON c.track_id = ct.id
    WHERE ct.name LIKE 'power.rails.gpu%' OR ct.name LIKE 'power.rails.cpu%'
    GROUP BY ct.name
)
SELECT
    rail_name,
    ROUND((end_ts - start_ts) / 1e9, 2) AS duration_s,
    ROUND(((end_uws - start_uws) / ((end_ts - start_ts) / 1e9)) / 1000.0, 2) AS avg_mw,
    CASE
        WHEN rail_name LIKE 'power.rails.gpu%'
         AND (((end_uws - start_uws) / ((end_ts - start_ts) / 1e9)) / 1000.0) > 450.0
        THEN 'FAIL_EXCESSIVE_GPU_SHADER_POWER'
        ELSE 'PASS'
    END AS gate_status
FROM rail_bounds
WHERE end_ts > start_ts
ORDER BY avg_mw DESC;
