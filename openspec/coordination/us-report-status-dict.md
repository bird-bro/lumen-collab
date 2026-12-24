# Coordination: us-report-status-dict

> Cross-stack parent. Shared design/decisions + per-stack change registry.
> Per-stack changes are soft-tagged via `openspec new change <name> --goal "us-report-status-dict"`.

## Why

The US workstation's two surfaces currently share ONE status vocabulary: the registration desk
AND the 诊断列表 (`/us/worklist`) both render the six machine statuses through dict 1031
「登记单状态」. A diagnostic surface's vocabulary is the REPORT lifecycle (报告状态), not the order
lifecycle, and the industry vocabularies differ per modality (user ruling 2026-12-02; the EIS
and RCP references agree where it matters). The diagnostic vocabularies must become
operator-maintainable dict catalogs — the 1031 precedent — with the ids assigned by the user
(1032–1034).

## Shared Design

- **Surface split** (user ruling 2026-12-02): the registration desk keeps dict 1031 (the order
  lifecycle's label authority — untouched); the diagnostic surfaces get per-modality REPORT-status
  catalogs as their label authority. The stored status token STAYS the kernel enum name (the V55
  stance — the dict is the label authority only; no wire change, no kernel machine change).
- **The three catalogs** (ids assigned by the user 2026-12-02, seeded in the system ledger V59;
  the dict tables live in the system schema — the V52/V55 home):

  | id | catalog | details | consumer |
  |:--|:--|:--|:--|
  | 1032 | 超声报告状态 | 5 live | `/us/worklist` (this change rewires it) |
  | 1033 | 内镜报告状态 | 8 (rows 3–8 dormant) | endo worklist (future) |
  | 1034 | 放射报告状态 | 8 (rows 3–8 dormant) | radiology worklist (future) |

- **1032 bridge** — the merged chip is the only NEW bridge mechanics (two machine tokens share
  one chip):

  | code | machine token(s) | value | tag | sort |
  |:--|:--|:--|:--|:--|
  | 103201 | REGISTERED + IN_EXAM | 待诊断 | blue | 1 |
  | 103202 | IN_DIAGNOSIS | 诊断中 | amber | 2 |
  | 103203 | COMPLETED | 已诊断 | green | 3 |
  | 103204 | PRINTED | 已打印 | green | 4 |
  | 103205 | CANCELLED | 已取消 | gray | 5 |

  已诊断 rides the EIS one-level shape (提交即签 — user ruling 2026-12-02 keeps US one-level
  today; the 审核链拍板点 us-workstation NOTES §5.4 #1 stays open for the report-audit proposal,
  which would split 已诊断 into 待初审→已审核 — dict-label work, zero schema change).
- **1033 / 1034 vocabulary** — the RCP `RayReportStatusEnum` shape (user ruling 2026-12-02,
  含已拒绝; the two references converge here — EIS's never-assigned 待二审/待终审-level
  historical bagage is NOT carried; both levels share ONE 审核中 lock state, RCP 101305 style):

  | code | value | tag | sort | note |
  |:--|:--|:--|:--|:--|
  | x01 | 待诊断 | blue | 1 | machine-backed (REGISTERED) |
  | x02 | 诊断中 | amber | 2 | machine-backed (IN_DIAGNOSIS) |
  | x03 | 待初审 | amber | 3 | dormant — audit workflow |
  | x04 | 待终审 | amber | 4 | dormant — audit workflow |
  | x05 | 审核中 | amber | 5 | dormant — 初审/终审医生打开报告的共用锁态 |
  | x06 | 已审核 | green | 6 | dormant — 终审通过 |
  | x07 | 已打印 | green | 7 | machine-backed (PRINTED) |
  | x08 | 已拒绝 | red | 8 | dormant — 审核退回 → 诊断中重写 |

  (x = the catalog id prefix: 1033xx / 1034xx. EIS endo = the radiology chain 整套 — NOTES §143
  「放射/ES 两级 vs US 一级」; RCP has no endo, so endo mirrors radiology.)
- **Dormant-row semantics**: rows 3–6 and 8 of 1033/1034 have no producing machine state today —
  they are the vocabulary authority seeded upfront per the user ruling (Q2 2026-12-02) and
  activate with the report-audit workflow proposal. No live page consumes 1033/1034 yet, so
  dormant rows render nowhere. 1032 stays five rows BY RULING — the live worklist page consumes
  it and its chip set is the machine-backed token set.
- **Detail id / code families** (the V44/V55 disciplines): detail `id` = catalId*1000 + seq
  (1032001–1032005, 1033001–1033008, 1034001–1034008); detail `code` = catalId*100 + seq
  (103201…103408, the 103101 anchor-family shape); `sort` = the chip order; `tag` = the color
  token through the established frontend token map (blue/green/amber/red/gray — never ad-hoc
  hex); catalog `sort` 99, `enable` 1; `ON CONFLICT (id) DO NOTHING` + the setval tails (the
  V44/V52 discipline).
- **Merged-chip filter contract** (web): a chip owns a TOKEN SET; the status IN-filter expands
  the active chips to their token union (待诊断 chip ⇒ `status IN (REGISTERED, IN_EXAM)`); the
  per-chip meter count = the sum of member-token counts (frontend aggregation — the
  `/orders/status-counts` endpoint keeps its per-token zero-filled shape, unchanged).

## Change Registry

- [x] `us-report-status-dict-sev` (verify PASS 2026-12-02) — lumen-system V59 seed migration + the seed lookup test;
      delta: system-data. No Java surface change.
- [x] `us-report-status-dict-web` (verify PASS 2026-12-02) — the dict-items report-status bridge (three catalogs, the
      merged-chip shape) + the `/us/worklist` rewire (chips/filters/counts/hue/default);
      delta: web-us-station. Registration page untouched on 1031.
