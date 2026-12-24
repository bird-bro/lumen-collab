# Proposal

## Why

The diagnostic surfaces' status vocabularies (报告状态) must become per-modality dict catalogs
maintained by operators (user ruling 2026-12-02, ids 1032 超声 / 1033 内镜 / 1034 放射 assigned).
Today only 1031 「登记单状态」 exists — the ORDER lifecycle's labels — and the diagnostic
vocabulary has no dict home. The backend's only job is the seed: the dict tables live in the
system schema, the lookup API is generic, and the stored status token stays the kernel enum name
(no wire or machine change).

## What Changes

- Add lumen-system Flyway migration `V59__report_status_dict.sql` seeding three dict catalogs:
  - `1032 超声报告状态` — 5 details (待诊断/诊断中/已诊断/已打印/已取消; codes 103201–103205,
    tags blue/amber/green/green/gray) — the live `/us/worklist` vocabulary;
  - `1033 内镜报告状态` — 8 details (待诊断/诊断中/待初审/待终审/审核中/已审核/已打印/已拒绝;
    codes 103301–103308) — rows 3–6/8 dormant until the report-audit workflow;
  - `1034 放射报告状态` — 8 details, the same chain (codes 103401–103408).
  Detail ids follow the V44 family (catalId*1000 + seq), codes the V55 family (catalId*100 +
  seq), `ON CONFLICT (id) DO NOTHING` + the setval tails.
- Add an additive seed test (the `AuthDictItemsLookupTests` shape) asserting the three catalogs
  through the items-by-id lookup.
- No Java production change, no API change, no kernel state-machine change.

## Capabilities

### New Capabilities

<!-- none — the dict capability exists (system-data); the seed extends it -->

### Modified Capabilities

- `system-data`: the seeded per-modality report-status vocabulary catalogs (1032/1033/1034)
  become recorded behavior — the seed shape (ids, code families, tags, dormant rows, re-run
  safety) is a contract the frontend bridges and future worklist pages rely on.

## Impact

- `lumen-sev/lumen-system/src/main/resources/db/migration/V59__report_status_dict.sql` (new)
- `lumen-sev/lumen-system/src/test/java/.../manage/` seed test (new)
- No `openspec/specs/api|data|exam-workflow-kernel` change; the generic items-by-id lookup
  serves the new catalogs unchanged. The frontend bridge + `/us/worklist` rewire live in
  `us-report-status-dict-web` (coordination: `openspec/coordination/us-report-status-dict.md`).
