-- V63 (rep-temp-content-v3 2026-12-03): one-shot rep_temp.content v2 -> v3
-- data migration (spec delta exam-setting "Content v3 One-Shot Migration").
-- Only rows whose content.version = 2 are rebuilt (idempotent guard - a replay
-- skips v3 rows, fresh installs with an empty column match zero rows). The v3
-- measurement skeleton carries NO prose:
--   the global content.impression restores into the impression COLUMN (a NULL or
--     missing source never wipes a filled column - the hand-aligned demo rows
--     already carry the pair in the columns, so the rebuild converges idempotently),
--   the finding COLUMN is untouched (v2 rows carry it NULL and the per-section
--     findings die with the v2 shape - there is nothing to restore),
--   every section finding key and the top-level impression key are stripped,
--   sections keep their order (WITH ORDINALITY) and every measure object rides
--     verbatim (code/label/unit/normal).
-- Simple rows (content NULL) and directory rows never match the guard. The jsonb
-- column and its V39 GIN index are untouched.
UPDATE system.rep_temp AS t
SET impression = COALESCE(rebuilt.impression, t.impression),
    content = rebuilt.new_content
FROM (
    SELECT r.id AS row_id,
           r.content->>'impression' AS impression,
           jsonb_build_object(
               'version', 3,
               'sections', sagg.sections
           ) AS new_content
    FROM system.rep_temp AS r
    CROSS JOIN LATERAL (
        SELECT jsonb_agg(
                   jsonb_build_object(
                       'name', s.el->'name',
                       'measures', s.el->'measures'
                   ) ORDER BY s.ord) AS sections
        FROM jsonb_array_elements(
                 CASE WHEN jsonb_typeof(r.content->'sections') = 'array'
                      THEN r.content->'sections' ELSE NULL END
             ) WITH ORDINALITY AS s(el, ord)
    ) sagg
    WHERE r.content->>'version' = '2'
      AND jsonb_typeof(r.content->'sections') = 'array'
) rebuilt
WHERE t.id = rebuilt.row_id;
