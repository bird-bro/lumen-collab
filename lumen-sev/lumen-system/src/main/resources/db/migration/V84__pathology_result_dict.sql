-- V84__pathology_result_dict.sql - convert the pathology result vocabularies.
--
-- V78 seeded 1036/1037 with Chinese values. This migration converts those
-- existing rows to the stored enum-style tokens and seeds their display labels
-- in the same migration. The aborted 1039/1040 seed rows are hard-deleted.
-- The IS DISTINCT FROM guards make the UPDATE replay a row-count no-op.

DELETE FROM public.dict_detail
WHERE ca_id IN (1039, 1040);

DELETE FROM public.dict_catal
WHERE id IN (1039, 1040);

UPDATE public.dict_detail
SET value = 'NEGATIVE', tag = '阴性'
WHERE id = 1036001 AND ca_id = 1036 AND deleted = 0
  AND (value IS DISTINCT FROM 'NEGATIVE' OR tag IS DISTINCT FROM '阴性');

UPDATE public.dict_detail
SET value = 'POSITIVE', tag = '阳性'
WHERE id = 1036002 AND ca_id = 1036 AND deleted = 0
  AND (value IS DISTINCT FROM 'POSITIVE' OR tag IS DISTINCT FROM '阳性');

UPDATE public.dict_detail
SET value = 'NOT_CHECKED', tag = '未查'
WHERE id = 1036003 AND ca_id = 1036 AND deleted = 0
  AND (value IS DISTINCT FROM 'NOT_CHECKED' OR tag IS DISTINCT FROM '未查');

UPDATE public.dict_detail
SET value = 'NEGATIVE', tag = '阴性'
WHERE id = 1037001 AND ca_id = 1037 AND deleted = 0
  AND (value IS DISTINCT FROM 'NEGATIVE' OR tag IS DISTINCT FROM '阴性');

UPDATE public.dict_detail
SET value = 'POSITIVE', tag = '阳性'
WHERE id = 1037002 AND ca_id = 1037 AND deleted = 0
  AND (value IS DISTINCT FROM 'POSITIVE' OR tag IS DISTINCT FROM '阳性');

UPDATE public.dict_detail
SET value = 'NOT_TESTED', tag = '未测'
WHERE id = 1037003 AND ca_id = 1037 AND deleted = 0
  AND (value IS DISTINCT FROM 'NOT_TESTED' OR tag IS DISTINCT FROM '未测');

SELECT setval(pg_get_serial_sequence('public.dict_catal', 'id'),
              (SELECT COALESCE(MAX(id), 1) FROM public.dict_catal));
SELECT setval(pg_get_serial_sequence('public.dict_detail', 'id'),
              (SELECT COALESCE(MAX(id), 1) FROM public.dict_detail));
