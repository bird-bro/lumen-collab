-- V80__tag_color_dict.sql - the lesion-tag palette catalog (tag-color-dict-driven).
--
-- The V12 ruling removed dict_catal.code, so the catalogue has no physical code
-- column: 1038 is the stable id anchor, while tagColor is the logical name used
-- in change documentation. Detail ids follow the catalogue_id * 1000 + n rule;
-- values are stable enum-style tokens, not hex. The name guard coexists with the
-- live-name unique index; ON CONFLICT and setval keep a replay a row-count no-op.

INSERT INTO public.dict_catal (id, name, enable, sort, remark)
SELECT 1038, '标记颜色', 1, 99,
       'Lesion-tag palette vocabulary, with value as the stable color token and new colors added through dict management.'
WHERE NOT EXISTS (
    SELECT 1 FROM public.dict_catal
    WHERE id = 1038 OR (deleted = 0 AND name = '标记颜色')
)
ON CONFLICT (id) DO NOTHING;

INSERT INTO public.dict_detail (id, ca_id, code, value, sort, enable) VALUES
    (1038001, 1038, 103801, 'BLUE',  1, 1),
    (1038002, 1038, 103802, 'GREEN', 2, 1),
    (1038003, 1038, 103803, 'AMBER', 3, 1),
    (1038004, 1038, 103804, 'CYAN',  4, 1),
    (1038005, 1038, 103805, 'PURPLE',5, 1),
    (1038006, 1038, 103806, 'GOLD',  6, 1)
ON CONFLICT (id) DO NOTHING;

SELECT setval(pg_get_serial_sequence('public.dict_catal', 'id'),
              (SELECT COALESCE(MAX(id), 1) FROM public.dict_catal));
SELECT setval(pg_get_serial_sequence('public.dict_detail', 'id'),
              (SELECT COALESCE(MAX(id), 1) FROM public.dict_detail));
