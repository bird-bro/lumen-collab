---
verify:
  change: print-template-unbound-fallback
  date: 2026-12-10
  overall: PASS
  stacks:
    backend:
      L1: PASS
      L2: "9/9"
      L3: PASS
    lumen-web:
      L1: PASS
      L2: "4/4"
      L3: PASS
---

# Verification: print-template-unbound-fallback

## Stacks

| Stack | Layer | Status | Detail |
|:---|:---|:---|:---|
| backend (lumen-sev) | L1 build | **PASS** | `./mvnw compile` rides the full reactor build; exit=0 (JDK 11); logs/test-backend.log |
| backend (lumen-sev) | L2 spec | **9/9** | all scenarios IMPLEMENTED (see below); the V68 storage-shape divergence in the delta prose was SYNCED during this verify (see Issues) |
| backend (lumen-sev) | L3 tests | **PASS** | `./mvnw test -q` full reactor; exit=0; logs/test-backend.log |
| lumen-web | L1 build | **PASS** | `pnpm build`; exit=0; logs/build-lumen-web.log |
| lumen-web | L2 spec | **4/4** | all scenarios IMPLEMENTED (see below) |
| lumen-web | L3 tests | **PASS** | `pnpm test` (Vitest); 44 files / 730 tests all green; exit=0; logs/test-lumen-web.log |

## Scenario alignment

### backend — exam-setting

| Scenario | Status | Evidence |
|:---|:---|:---|
| Template config stores the full knob set | IMPLEMENTED | PrintTemplateServiceImpl.java:84-97 (normalize + jsonb persist); PrintTemplateApiTests round-trip green |
| One exam type binds to exactly one template | IMPLEMENTED | PrintTemplateServiceImpl.java:137-149 (A0400 probe) + V68 partial unique index `rep_print_template_modality_live_uidx` |
| Patient-strip fields hide, reorder, and re-row freely | IMPLEMENTED | PrintConfigNormalizer.normalizeStrip flow; per-unit `show:false` rides verbatim (PrintTemplateApiTests) |
| Every template accepts bindings | IMPLEMENTED | PrintTemplateServiceImpl.update full-replace carries the single token; `putModality` on the fresh template green (PrintTemplateInternalApiTests) |
| Report with an applied template resolves through its type | IMPLEMENTED | PrintTemplateResolveServiceImpl.java:46 (modality → bound template); keyed-resolve suite green |
| Free-written report falls back to the default template | IMPLEMENTED | PrintTemplateResolveServiceImpl.java:31-42 (blank token → 通用 lowest id); fallback suite green |
| Unbound type falls back to the default template | IMPLEMENTED | same resolve chain, unbound-token case green |
| Default switch is atomic | IMPLEMENTED | `setDefault`/`isDefault` absent from both stacks (grep-clean); no `/default` endpoint |
| No fallback available degrades to null | IMPLEMENTED | PrintTemplateResolveServiceImpl.java:36-42 (null carrier, no fabricated config) |

### lumen-web — web-system-console

| Scenario | Status | Evidence |
|:---|:---|:---|
| Configurator edits mirror into the live preview | IMPLEMENTED | pages/setting/print-template/index.tsx:535,628 (renderer asset + postMessage seam) |
| Binding editor replaces with conflict feedback | IMPLEMENTED | index.tsx:610 (conflict surfaces verbatim, editor stays open); api/print-template.ts:160 (full-replace PUT) |
| Default switch updates the list state | IMPLEMENTED | index.tsx:50 (unbound row reads 通用); `isDefault` grep-clean across the page + client |
| Menu gate follows perms | IMPLEMENTED | standing role_menu perms gate (`setting:printTemp:list` seed) — unchanged mechanism this change rides |

## Issues

1. **RESOLVED during verify — V68 storage-shape divergence**: the delta requirement
   prose (and design.md D1-D3/D6) still described the interim two-table binding model
   (`rep_print_template_modality`), while the implementation landed the 2026-12-09
   single-select ruling (`rep_print_template.modality` column, join table dropped by
   V68). The delta prose and design decisions were synced to the single-select shape
   in this verify run, so the archive's spec sync records the real contract. All
   scenario semantics were already implemented and green.

## Carried debt fixed during this verify (same-batch discipline)

The parallel session's WIP left the reactor red; the fixes below are test-source /
migration level only (no production behavior change beyond V70):

- `UsIntegrationTestBase` print-seam stub still called the removed
  `PrintTemplateResolved.isDefault` — lumen-us test sources did not compile.
- **V70 migration** (`us_report_print_log.archive_status`): D4 dormancy — drop the
  `PENDING` default, make the vestigial face nullable + NULL (the archive state lives
  on the PDF-version chain).
- `UsReportFixtures.seedOrder` accession collision: two same-ms seeds inside one test
  collided on `uk_exam_order_accession_live` — per-call unique suffix; two assertion
  sites now read the stored accession (`accessionOf`).
- `UsReportPrintSchemaTests.archiveStatusDefaultsToPending` asserted the removed
  default — rewritten as the dormant-face contract (`printLogArchiveFaceIsDormant`).
- `PrintTemplateInternalApiTests.exchangeJson` had lost the `entityWithToken`
  wrapper (entity-less GETs dropped the Bearer token → 203); restored.
- `PrintTemplateApiTests` "starts unbound" asserted the plural `modalities` array
  shape — synced to the single-select `modality` column.
