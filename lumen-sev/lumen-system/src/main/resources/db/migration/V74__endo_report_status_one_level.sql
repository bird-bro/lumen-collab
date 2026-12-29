-- V74__endo_report_status_one_level.sql - aligns dict 1033 to the one-level report chain.
-- The signed state keeps 已审核; the two-level audit rows stay present and disabled.
-- Content guards make every statement idempotent and never repurpose a dormant code.
INSERT INTO public.dict_detail (id, ca_id, code, value, tag, sort, enable)
SELECT 1033009, 1033, 103309, '已取消', 'gray', 5, 1
 WHERE EXISTS (SELECT 1 FROM public.dict_catal WHERE id = 1033 AND deleted = 0)
   AND NOT EXISTS (SELECT 1 FROM public.dict_detail
                    WHERE ca_id = 1033 AND value = '已取消' AND deleted = 0)
 ON CONFLICT (id) DO NOTHING;

UPDATE public.dict_detail SET enable = 1, sort = 1
 WHERE ca_id = 1033 AND id = 1033001 AND code = 103301 AND value = '待诊断';
UPDATE public.dict_detail SET enable = 1, sort = 2
 WHERE ca_id = 1033 AND id = 1033002 AND code = 103302 AND value = '诊断中';
UPDATE public.dict_detail SET enable = 1, sort = 3
 WHERE ca_id = 1033 AND id = 1033006 AND code = 103306 AND value = '已审核';
UPDATE public.dict_detail SET enable = 1, sort = 4
 WHERE ca_id = 1033 AND id = 1033007 AND code = 103307 AND value = '已打印';
UPDATE public.dict_detail SET enable = 1, sort = 5
 WHERE ca_id = 1033 AND id = 1033009 AND code = 103309 AND value = '已取消';

SELECT setval(pg_get_serial_sequence('public.dict_detail', 'id'),
              (SELECT MAX(id) FROM public.dict_detail));
UPDATE public.dict_detail SET enable = 0
 WHERE ca_id = 1033 AND deleted = 0
   AND ((code = 103303 AND value = '待初审')
        OR (code = 103304 AND value = '待终审')
        OR (code = 103305 AND value = '审核中')
        OR (code = 103308 AND value = '已拒绝'));
