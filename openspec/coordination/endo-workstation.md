# Coordination: endo-workstation

> Cross-stack parent. Shared design/decisions + per-stack change registry.
> Per-stack changes are soft-tagged via `openspec new change <name> --goal "endo-workstation"`.
> Prototype authority: `docs/prototypes/endo-report-workbench.html` at the v2 review commit
> (`a974eca`). Prototype references from later proposals MUST mean that v2 base.

## Why

The endoscopy department needs its own isolated workstation (`lumen-endo`, route `/endoscopy`),
but its booking/registration and report-workbench behavior must stay aligned with the US
workstation. Reusing by copying would fork rules that are already operationally settled. The
shared registration and report logic therefore moves into `lumen-core`, while department pages
are parameterized shared web components. The endoscopy department contributes only genuinely
ENDO-specific content.

## Shared Design

### Product shape

- Backend departments remain independently executable: `lumen-us` stays the US host; the later
  `lumen-endo` host follows the same module conventions and uses the next backend port row
  (tentative **8084** until its proposal confirms the port table).
- Each department keeps its own PostgreSQL schema, Flyway ledger, permission family, menu seed,
  deployment artifact, and nginx segment (`/api/v1/us/**`, `/api/v1/endo/**`).
- `lumen-core` remains a non-executable, controller-free shared library. It may contain shared
  application services, DTOs, ports/adapters, and scheduled workers; it must not own department
  HTTP surfaces, department schemas, or department migrations.
- The web app remains one SPA. Shared workstation components live under `lumen-web/src/components/station/`;
  department route modules are thin wrappers passing configuration. There is no frontend mock layer.

### Shared-surface guardrails

1. **system/patient services** — department hosts access them through the existing internal
   read/service seams and least-privilege internal endpoints. No station may mutate system
   administration data. Patient resolution/archiving remains the patient domain's controlled
   service boundary; station code only orchestrates through it.
2. **Shared PostgreSQL** — one database, separate schemas. No station reads/writes another
   department schema directly. Cross-schema seeds remain the narrow, tested menu-bootstrap
   exception; application queries stay schema-local through the host's datasource.
3. **Unified nginx entry** — all user traffic enters `/api/v1` and routes by department prefix.
   No direct service host/port is exposed to the frontend; no prefix rewrite may alias one
   department's API onto another.

### Phase plan

- **A — shared base**: registration domain sinks into `lumen-core`; US registration/worklist UI
  extracts into shared parameterized components. US behavior is preserved.
- **B — ENDO registration station**: add `lumen-endo` module/schema/deployment, registration API
  surface, `endo:order:*`, menu seed; mount `/endoscopy/registration` and `/endoscopy/worklist`
  on the shared web components.
- **C — ENDO report station**: sink the report domain, neutralize the report table prefix with an
  explicit migration plan, extract the report workbench, and land the ENDO report route.
- **D — ENDO-specific content**: body-image/tag configuration, image/tag rendering, pathology and
  infection extension/backfill, endoscope identity, print layout, and the 1033 bridge adjustments
  they require. Settings-side configuration may proceed in parallel with B/C.
  Scope note (2026-12-29, per prototype v2 range-card): the endo print paper layout
  (sketch slot / pathology section / signature area) belongs to the separate print proposal —
  stage D only fills the print-view data seams; the 1033 bridge adjustments landed with stage C
  (`V74__endo_report_status_one_level.sql`).
- Deferred: two-level review, drink-call/queue, anesthesia assessment, bowel preparation, and
  informed consent.

### Vocabulary

- First release uses the one-level report chain: 待诊断 → 诊断中 → 已审核 → 已打印 → 已取消.
- The signed state keeps the dict label 已审核; report-body headings are 内镜所见 / 内镜诊断.
- The 1033 dictionary plus `REPORT_STATUS_BRIDGES` must be adjusted together when the ENDO report
  stage lands; adding only dictionary rows would not make the UI chain complete.

## Decisions

- First release uses one-level review: submit is sign-off, the same as US; two-level review is a
  separate later step and may be reused by radiology — user ruling 2026-12-24.
- First-release ENDO-specific content is body image + lesion tags, pathology/infection fields with
  an independent backfill entry, and endoscope identity. Drink call follows the future queue
  project; anesthesia/bowel-prep/informed consent are out of scope — user ruling 2026-12-24.
- The three major station pages use shared modality-parameterized components; US pages are the
  extraction source; extraction is batched and queued with in-flight US changes — user ruling
  2026-12-24.
- Shared registration/report logic sinks into `lumen-core` and is packaged into each department
  deployment, never copied. Registration domain first; report domain follows after in-flight US
  report changes archive. Report tables become department-neutral names — user ruling 2026-12-24.
- The ENDO registration page is the shared component with ENDO configuration, `endo:order:*`, and
  `/endoscopy/registration`; no ENDO registration extension table; EIS's three registration pages
  collapse into one; local barcode printing is not carried; first release has no late-completion
  registration — user ruling 2026-12-24.
- Department isolation is a hard constraint: separate process/schema/deployment, guarded shared
  surfaces, batched phased release — user ruling 2026-12-24.
- Report vocabulary and wording follow the one-level 1033 chain and 内镜所见/内镜诊断 — user
  ruling 2026-12-24.
- Execution order is A shared base → B ENDO registration/worklist → C ENDO report workbench →
  D ENDO-specific content; settings-side configuration can run in parallel with B/C — user ruling
  2026-12-24.
- The v2 report-workbench prototype is confirmed: body-map/tag interaction, pathology backfill
  semantics, one-level vocabulary, and endoscope identity display are settled — user visual ruling
  2026-12-25.

## Change Registry

| Stage | Stack | Change | Status | Verify |
|:--|:--|:--|:--|:--|
| A | backend | `workstation-station-kernel-sev` | archived (2026-12-25) | PASS |
| A | frontend | `workstation-shell-shared-web` | archived (2026-12-25) | PASS |
| B | backend | `endo-station-sev` | archived (2026-12-29) | PASS (12/12) |
| B | frontend | `endo-station-web` | archived (2026-12-29) | PASS (7/7) |
| C | backend | `endo-report-station-sev` | archived (2026-12-29) | PASS (7/7) |
| C | frontend | `endo-report-station-web` | archived (2026-12-29) | PASS (8/8) |
| D | backend | `endo-special-content-sev` | archived (2026-12-29) | PASS (45/45) |
| D | frontend | `endo-special-content-web` | archived (2026-12-29) | PASS (14/14) |

Names for stages B-D may be finalized by their proposals, but every cross-stack stage must be
registered here before implementation.

## Gate

Verify each stack independently. The coordination feature archives only when every registered
change for the batched stage has `verify.md` overall = `PASS` (or user-confirmed
`PASS_WITH_ISSUES`), all credentials preflight cleanly, and the frontend gate has both department
test suites green. Archive the registered changes together; the normal archive auto-commit applies.

## Rollback

- Stage A adds no schema/API/permission changes. Roll back by reverting the stage-A commits and
  redeploying the prior backend/frontend artifacts.
- A backend deployment order is `lumen-core` + department host together; do not mix a new core
  library with an old host that still contains its own copy of the moved logic.
- Stage C report-table renames require their own migration and compatibility plan before deploy;
  they must not piggyback on stage A.
