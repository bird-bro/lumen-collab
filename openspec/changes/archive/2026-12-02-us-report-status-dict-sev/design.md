# Design

## Context

The dict tables (`dict_catal` / `dict_detail`) live in the system schema; their seeds ride the
lumen-system ledger (V52 患者来源/妊娠状态, V55 登记单状态 1031 are the direct precedents).
The kernel six-state machine and the exam-order `status` varchar are untouched — this change is
data only. lumen-system's committed ledger tops out at V58 (`V58__register_menu_icon.sql`); the
uncommitted lumen-**us** V59/V60 files on this branch are the OTHER module's ledger — no number
collision, and the ledgers must not be confused.

## Goals / Non-Goals

**Goals:**
- Seed 1032/1033/1034 exactly per the coordination doc's bridge tables (one migration).
- Prove the catalogs through the existing lookup endpoint (seed test, the
  `AuthDictItemsLookupTests` 1031 shape — new additive test class, never modify the existing one).
- Full re-run safety: `ON CONFLICT (id) DO NOTHING` + the setval tails.

**Non-Goals:**
- No Java production change, no API change, no kernel state-machine change, no dict DTO change.
- No audit-chain machine states — rows 3–6/8 of 1033/1034 are dormant vocabulary by ruling;
  the report-audit workflow proposal owns their activation (and the §5.4 #1 审核链拍板点).
- No seed for the never-assigned EIS states (待二审) — historical baggage, not carried.

## Decisions

- **D1 — one migration, three catalogs** (`V59__report_status_dict.sql`, system ledger): the
  seeds are one atomic ruling; splitting per modality buys nothing and triples the ledger churn.
- **D2 — id/code/tag families per V44+V55**: detail id = catalId*1000 + seq; code =
  catalId*100 + seq (the 103101 anchor family); tag carries the color token (the DictItemDto
  tag carrier from the 1031 change serves the lookup as-is); catalog sort 99, enable 1.
- **D3 — dormant rows seeded upfront** (user ruling Q2/Q4 2026-12-02): 1033/1034 carry the full
  chain so the future endo/radiology worklists read the vocabulary authority directly; no live
  page consumes them, so nothing renders dormant rows. 1032 stays five rows (the live page's
  chip set is the machine-backed token set; the US audit chain question stays with the
  report-audit proposal).
- **D4 — seed test via the HTTP lookup** (the 1031 precedent): one new test class asserting
  all three catalogs through `ITEMS_BY_ID_URL` (code/value/tag/sort order) — this is the L2/L3
  evidence for the lookup scenario and survives ledger replays (it reads the applied DB, not
  the SQL text).
- **D5 — remark text records the ruling** in each catalog row (the V52/V55 remark style) so
  字典管理 operators see the provenance.

## Risks / Trade-offs

- **Id collision**: 1032–1034 must be free at apply time (verified 2026-12-02 — the live
  catalog set tops out at 1031). The migration is plain additive inserts; a collision would fail
  loudly on the insert, not corrupt.
- **Audit workflow may reshape rows**: the dormant rows are labels — the audit proposal can
  rename/split them through 字典管理 or a follow-up migration; no schema dependency is created
  here (deliberate: vocabulary first, machine later).
- **Parallel-ledger confusion**: the branch carries uncommitted lumen-us V59/V60; this seed
  lands in lumen-system V59 — the file header states its ledger explicitly (the Flyway-hazards
  memory's 撞号 trap).
