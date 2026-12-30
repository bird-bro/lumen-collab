-- V78__pathology_screen_dict.sql - the endo pathology dialog's screening
-- vocabularies (user ruling 2026-12-30: the tri-state options ride dict data
-- EIS-style). LABEL-ONLY authority per the V55/1031 stance: the stored
-- pathology token stays the backend enum name (NEGATIVE/POSITIVE/...), the
-- catalog is the option-label authority resolved through the frontend bridge
-- (dict-items.ts PATHOLOGY_SCREEN_BRIDGE / PATHOLOGY_HP_BRIDGE). 1036 serves
-- the four infection screens (HBsAg/抗-HCV/抗-HIV/抗-TP share one vocabulary),
-- 1037 serves HP whose 未做 is semantically distinct from the screens' 未查.
-- Id bookkeeping: 1036/1037 are free (the live catalog set tops out at 1034;
-- V69's 1035 危急值 was retracted by V70__critical_value_dict_cleanup); detail
-- ids follow the V44 precedent (catalId*1000 + seq), codes
-- the V55 family (catalId*100 + seq). ON CONFLICT keeps a re-run a no-op; the
-- setval tails keep the sequences clear of the seeded ids.

INSERT INTO public.dict_catal (id, name, enable, sort, remark) VALUES
    (1036, '感染筛查定性', 1, 99, '内镜病理弹框感染筛查词表(HBsAg/抗HCV/抗HIV/抗TP 共用;2026-12-30 用户拍板,EIS 同源走字典;label 权威,存储 token 保持枚举名)'),
    (1037, '幽门螺杆菌定性', 1, 99, '内镜病理弹框 HP 词表(2026-12-30 用户拍板;未做 与感染筛查的 未查 语义分离)')
    ON CONFLICT (id) DO NOTHING;

INSERT INTO public.dict_detail (id, ca_id, code, value, sort, enable) VALUES
    (1036001, 1036, 103601, '阴性', 1, 1),
    (1036002, 1036, 103602, '阳性', 2, 1),
    (1036003, 1036, 103603, '未查', 3, 1),
    (1037001, 1037, 103701, '阴性', 1, 1),
    (1037002, 1037, 103702, '阳性', 2, 1),
    (1037003, 1037, 103703, '未做', 3, 1)
    ON CONFLICT (id) DO NOTHING;

SELECT setval(pg_get_serial_sequence('public.dict_catal', 'id'),
              (SELECT MAX(id) FROM public.dict_catal));
SELECT setval(pg_get_serial_sequence('public.dict_detail', 'id'),
              (SELECT MAX(id) FROM public.dict_detail));
