-- V69__critical_value_dict.sql - the 「危急值」 dict catalog (id 1035) for the US
-- report critical-value event. The catalog id is the stable anchor; the vocabulary
-- itself is operator-managed in 字典管理, so no detail rows are seeded here. No
-- detail seed avoids inventing clinical thresholds; an empty enabled list leaves the
-- report action non-submitting until an administrator adds local items.
INSERT INTO public.dict_catal (id, name, enable, sort, remark) VALUES
    (1035, '危急值', 1, 99, '报告危急值上报词表(us 诊断页;2026-12-17 用户拍板,RCP闭环模型;危急项由医院字典维护)')
    ON CONFLICT (id) DO NOTHING;

SELECT setval(pg_get_serial_sequence('public.dict_catal', 'id'),
              (SELECT MAX(id) FROM public.dict_catal));
