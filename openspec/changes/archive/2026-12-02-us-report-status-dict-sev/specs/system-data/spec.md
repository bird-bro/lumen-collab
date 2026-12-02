# system-data Delta

## ADDED Requirements

### Requirement: Per-modality report-status vocabulary catalogs

The seed SHALL provide the three per-modality report-status dict catalogs (报告状态) as the
diagnostic surfaces' label authorities (user ruling 2026-12-02, ids assigned): `1032 超声报告状态`
with FIVE details, `1033 内镜报告状态` and `1034 放射报告状态` with EIGHT details each (the
two-level audit chain — RCP `RayReportStatusEnum` shape, 含已拒绝; rows without a producing
kernel machine state today are the DORMANT vocabulary authority for the report-audit workflow).
Detail ids follow the catalId*1000 + seq family (1032001–1032005, 1033001–1033008,
1034001–1034008); detail codes follow the catalId*100 + seq family (103201–103205,
103301–103308, 103401–103408 — the 103101 anchor-family shape); `value` = the 中文 label, `tag`
= the color token, `sort` = the chip order. The stored exam-order status token is UNAFFECTED —
the catalogs are the label authority only (the 1031 stance). The generic items-by-id lookup
serves the catalogs unchanged. A re-run MUST be a no-op that never overwrites operator edits
(`ON CONFLICT (id) DO NOTHING`), and the application-side sequences MUST stay clear of the
seeded ids (the setval tails, the V44 discipline).

#### Scenario: The US catalog seeds five live rows

- **WHEN** the seed migration applies on a fresh ledger
- **THEN** catalog `1032 超声报告状态` holds five enabled details — codes 103201–103205 with
  values 待诊断/诊断中/已诊断/已打印/已取消, tags blue/amber/green/green/gray, sort 1–5 —
  where 103201 待诊断 is the merged chip covering the machine tokens `REGISTERED` and `IN_EXAM`
  (the coordination doc's bridge table is the recorded contract)

#### Scenario: The endo and radiology catalogs seed the audit chain

- **WHEN** the seed migration applies on a fresh ledger
- **THEN** catalogs `1033 内镜报告状态` and `1034 放射报告状态` each hold eight enabled
  details — codes x01–x08 with values 待诊断/诊断中/待初审/待终审/审核中/已审核/已打印/已拒绝,
  tags blue/amber/amber/amber/amber/green/green/red, sort 1–8 (x = 1033 / 1034) — of which
  待初审/待终审/审核中/已审核/已拒绝 have no producing kernel machine state today (dormant by
  ruling) and EIS's never-assigned 待二审 is not carried

#### Scenario: The lookup serves the seeded catalogs by id

- **WHEN** the items-by-id lookup is queried with `caId` 1032 / 1033 / 1034
- **THEN** each response lists that catalog's details in `sort` order carrying `code`, `value`
  and the `tag` color token — the same projection the 1031 lookup returns

#### Scenario: Re-run and operator edits survive

- **WHEN** the seed migration re-applies (or the ledger replays) after an operator has retuned
  labels/tags through 字典管理
- **THEN** the `ON CONFLICT (id) DO NOTHING` inserts skip every existing row — operator edits
  are never overwritten — and the catalog/detail sequence tails remain clear of the seeded ids
