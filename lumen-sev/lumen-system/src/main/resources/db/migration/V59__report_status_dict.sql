-- V59__report_status_dict.sql - the per-modality report-status dict catalogs
-- (us-report-status-dict-sev task 1.1; user ruling 2026-12-02 with the ids assigned):
-- the diagnostic surfaces' 报告状态 vocabularies become operator-maintainable dict
-- data — 1032 超声报告状态 (the live /us/worklist vocabulary), 1033 内镜报告状态 and
-- 1034 放射报告状态 (the two-level audit chain in the RCP RayReportStatusEnum shape,
-- 含已拒绝; rows without a producing kernel machine state are the DORMANT vocabulary
-- authority for the report-audit workflow — no live page consumes these two catalogs
-- yet). The stored exam-order status token STAYS the kernel enum name (the label
-- authority only — the V55/1031 stance). The bridge tables are the recorded
-- cross-stack contract in openspec/coordination/us-report-status-dict.md.
--
-- Ledger bookkeeping: THIS file is the lumen-SYSTEM ledger's V59 (dict_catal/
-- dict_detail live in the system schema — the V52/V55 seed home). The branch's
-- uncommitted lumen-us V59/V60 files are the OTHER module's ledger; the numbering
-- does not interact. Id bookkeeping: 1032-1034 are free (verified 2026-12-02 — the
-- live catalog set tops out at 1031), so the rows are plain additive inserts;
-- ON CONFLICT (id) DO NOTHING keeps a re-run a no-op and the setval tails keep the
-- application-side sequences clear of the seeded ids (the V44 discipline). Detail
-- ids follow the V44 precedent (catalId*1000 + seq); codes follow the V55 family
-- (catalId*100 + seq, the 103101 anchor shape); tag = the color token (the 1031
-- carrier), sort = the chip order. EIS's never-assigned 待二审 is NOT carried
-- (historical baggage — the user's 2026-12-02 ruling picks the RCP shape).

INSERT INTO public.dict_catal (id, name, enable, sort, remark) VALUES
    (1032, '超声报告状态', 1, 99, '超声诊断工作单报告状态词表(us 诊断列表;2026-12-02 用户拍板,EIS 四态+已取消;待诊断=合并chip覆盖 REGISTERED+IN_EXAM)'),
    (1033, '内镜报告状态', 1, 99, '内镜诊断工作单报告状态词表(endo 工作单;2026-12-02 用户拍板,RCP 两级审核链形态含已拒绝;待初审/待终审/审核中/已审核/已拒绝休眠至报告审核工作流)'),
    (1034, '放射报告状态', 1, 99, '放射诊断工作单报告状态词表(放射工作单;2026-12-02 用户拍板,RCP RayReportStatusEnum 形态,两级共用审核中锁态;待初审/待终审/审核中/已审核/已拒绝休眠至报告审核工作流)')
    ON CONFLICT (id) DO NOTHING;

INSERT INTO public.dict_detail (id, ca_id, code, value, tag, sort, enable) VALUES
    (1032001, 1032, 103201, '待诊断', 'blue',  1, 1),
    (1032002, 1032, 103202, '诊断中', 'amber', 2, 1),
    (1032003, 1032, 103203, '已诊断', 'green', 3, 1),
    (1032004, 1032, 103204, '已打印', 'green', 4, 1),
    (1032005, 1032, 103205, '已取消', 'gray',  5, 1),
    (1033001, 1033, 103301, '待诊断', 'blue',  1, 1),
    (1033002, 1033, 103302, '诊断中', 'amber', 2, 1),
    (1033003, 1033, 103303, '待初审', 'amber', 3, 1),
    (1033004, 1033, 103304, '待终审', 'amber', 4, 1),
    (1033005, 1033, 103305, '审核中', 'amber', 5, 1),
    (1033006, 1033, 103306, '已审核', 'green', 6, 1),
    (1033007, 1033, 103307, '已打印', 'green', 7, 1),
    (1033008, 1033, 103308, '已拒绝', 'red',   8, 1),
    (1034001, 1034, 103401, '待诊断', 'blue',  1, 1),
    (1034002, 1034, 103402, '诊断中', 'amber', 2, 1),
    (1034003, 1034, 103403, '待初审', 'amber', 3, 1),
    (1034004, 1034, 103404, '待终审', 'amber', 4, 1),
    (1034005, 1034, 103405, '审核中', 'amber', 5, 1),
    (1034006, 1034, 103406, '已审核', 'green', 6, 1),
    (1034007, 1034, 103407, '已打印', 'green', 7, 1),
    (1034008, 1034, 103408, '已拒绝', 'red',   8, 1)
    ON CONFLICT (id) DO NOTHING;

SELECT setval(pg_get_serial_sequence('public.dict_catal', 'id'),
              (SELECT MAX(id) FROM public.dict_catal));
SELECT setval(pg_get_serial_sequence('public.dict_detail', 'id'),
              (SELECT MAX(id) FROM public.dict_detail));
