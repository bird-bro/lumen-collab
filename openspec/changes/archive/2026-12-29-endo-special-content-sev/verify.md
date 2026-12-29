---
verify:
  change: endo-special-content-sev
  date: 2026-12-29
  overall: PASS
  stacks:
    backend:
      L1: PASS
      L2: "45/45"
      L3: PASS
---

# Verification: endo-special-content-sev

Overall: **PASS**

## Stack Summary

| Stack | L1 Build | L2 Spec | L3 Tests | Log |
|:--|:--|:--|:--|:--|
| backend | PASS | 45/45 | PASS | `logs/verify-reactor-final.log` (reactor = compile + test) |

L3: full reactor on the FINAL merged tree (b67368b, both rework rounds in) —
**1207 tests / 0 failures / 0 errors / 0 skipped, exit 0**
(common 4 / core 121 / endo 267 / patient 70 / system 435 / us 301; the us count carries
stale IDEA-era surefire XMLs — the clean-tree worker runs corroborate: 1180/0/0 pre-rework,
all closures green per-suite). L1 = the same reactor compile, exit 0.

Independent PM verification: surefire aggregates recomputed from `*/target/surefire-reports`
(never trusting worker summaries), ledger copies byte-diffed, V10 restoration diffed verbatim
against dev-endo `4b0d5ea`, zero-FK greps, Feign array reviewed.

## Scenario Alignment

### `specs/endo-pathology/spec.md` (ADDED, new `endo-pathology` capability) — 9/9

| Scenario | Status | Evidence |
|:--|:--|:--|
| A report without a pathology record reads empty | IMPLEMENTED | `PathologyServiceImpl.java:68-72` (null → empty face, no insert); `EndoPathologyApiTests#emptyReadAnswersAnEmptyFaceAndCreatesNoRow:61` |
| First save creates the single row | IMPLEMENTED | `PathologyServiceImpl.java:81-99`; live partial unique `V12__endo_pathology_record.sql` (`uk_exam_report_pathology_live`); `#firstSaveCreatesTheSingleRowAndLaterSavesUpdateIt:73` |
| Lock-owner save during diagnosis succeeds | IMPLEMENTED | lock-first `:78`, `requireOwnerInDiagnosis:195-204`; envelope test `:73` |
| Non-owner / non-diagnosis save is refused | IMPLEMENTED | guard `:200-202` → `ReportRefusals.conflict`; refusal assertions added in rework 2 (`EndoPathologyApiTests` foreign-owner/signed — record unchanged, no oplog row) |
| Backfill updates only the result section after sign-off | IMPLEMENTED | `:114-136` (3 result fields + backfillBy/At); `#backfillOnCompletedAppendsOneVersionAndStructuredOplog:108` |
| Backfill cannot touch diagnosis-window fields | IMPLEMENTED | pinned by request shape `PathologyBackfillRequest.java:19-23` (ignore-branch ruling); changes collect only result fields `:123-128` |
| Refused backfill leaves no trace | IMPLEMENTED | throw before writes `:117,206-216`; `#unsignedBackfillRefusesWithoutLogOrVersion:161` / `#missingPermissionRefusesWithoutRowOrVersion:173` (0 PATHOLOGY_BACKFILL rows) |
| Backfill appends version N+1 after commit | IMPLEMENTED | in-tx `appendVersion` `:145-154` + afterCommit `archiveAsync`; test asserts version 2 + trigger PATHOLOGY_BACKFILL `:108` |
| Archive degrade does not roll the backfill back | IMPLEMENTED | `ReportPdfArchiveServiceImpl.java:101-112` (catch → settleFailed, never rethrows); `EndoPathologyApiTests:139-141` (FAILED with backfill committed) |

### `specs/endo-report/spec.md` (ADDED Special-Content Surface + MODIFIED Menu Seed) — 6/6

| Scenario | Status | Evidence |
|:--|:--|:--|
| Sketch snapshot save obeys the draft envelope | IMPLEMENTED | `ReportSpecialContentServiceImpl.java:77-106` (owner+IN_DIAGNOSIS `:143-157`, overwrite `:102-104`); multipart POST `EndoReportController.java:317-323` (`endo:report:draft`); `EndoSpecialContentApiTests#sketchSnapshotUploadsOverwritesAndRidesTheDetailRead:65` + refusals `:222` |
| Scope device stores id plus formatted snapshot | IMPLEMENTED | `:108-132` (ENDO check `:117-120`, 「名（型号）」 `:121`, clear nulls both `:123-127`); `#scopeDeviceStoresEndoSnapshotAndClearNullsBothColumns:90`, non-ENDO refusal `:131` |
| Options feed serves ENDO devices without console grants | IMPLEMENTED | `GET /{orderId}/scope-device/options` `EndoReportController.java:357-368` (`endo:report:enter`) over `SystemDeviceApi.listInternalEndo` (fail-closed fallback); `InternalDeviceOptionsApiTests` + `EndoSpecialContentApiTests` |
| Report detail read carries the special-content fields | IMPLEMENTED | `ReportViews.assemble` `ReportViews.java:75-83`, fields `ReportInstanceView.java:71-78`; test `:83-86` |
| Seed applies to a fresh database and re-runs as a no-op (V9, carried anchor) | IMPLEMENTED | `EndoReportSeedTests:45/62/83` |
| Special-content buttons seed in their own migration (V13) | IMPLEMENTED | `V13__endo_pathology_menu_seed.sql:8-41` (EXISTS no-op guards, role-1 carry-over, setval); `EndoSpecialContentSchemaTests:66/73` |

### `specs/exam-report/spec.md` (MODIFIED: Paste/Ordering, Print Action, Versioned PDF) — 19/19

| Scenario | Status | Evidence |
|:--|:--|:--|
| Paste persists the lesion-tag snapshot | IMPLEMENTED | additive overload `paste(orderId, request)` `ReportImageServiceImpl.java:89-94,128-137`; `EndoSpecialContentApiTests#pasteCarriesTagSnapshotAndReSelectOverwritesOrClears:150` |
| Tag re-select overwrites the snapshot under the lock envelope | IMPLEMENTED | `updateTag:166-184` (one update, owner guard); refusals `EndoSpecialContentApiTests:222` |
| Paste/reorder/cascade/video anchors (5 carried) | IMPLEMENTED | `EndoReportImageApiTests:108/145/225/520`, `EndoReportCaptureApiTests:367` |
| Print view fills the sketch slot only when a snapshot exists | IMPLEMENTED | `ReportPrintData.java:81-84` (null-safe); `EndoPrintSketchApiTests:56` + US null parity `UsPrintSketchApiTests:75` |
| Print action/archive anchors (7 carried) | IMPLEMENTED | `EndoReportPrintApiTests:105/298/353/423/456`, `UsReportPrintSchemaTests:70`, draft repTempId `EndoReportPrintApiTests:258` |
| Multi-item print resolution | IMPLEMENTED | anchor test added in rework 2: `EndoReportPrintApiTests#multiItemOrderResolvesOnePrintTemplateChain` (two-item fixture; impl `ReportPrintServiceImpl.resolveTemplate:229-240`) |
| Re-completion appends N+1, latest read, pending/failed/no-rows nulls, per-instance ordering (7 carried) | IMPLEMENTED | `EndoReportPrintArchiveTests:258/299`, `ReportPdfArchiveServiceImpl:130-173` |
| Backfill appends a PATHOLOGY_BACKFILL version | IMPLEMENTED | `PathologyServiceImpl:145-154`; `ReportPdfVersion.java:54` trigger token; `EndoPathologyApiTests:135-141`; US additive column `UsSpecialContentSchemaTests:43` |

### `specs/exam-setting/spec.md` (ADDED: config, endpoints, seed) — 8/8

| Scenario | Status | Evidence |
|:--|:--|:--|
| One live base map per body | IMPLEMENTED | `BodyMapConfigServiceImpl.upsertMap:111-145`; partial unique `V75__body_map_config.sql` (`uk_exam_body_map_live`); `BodyMapConfigApiTests:45` |
| Tag palette is restricted to three colors | IMPLEMENTED | `requirePalette:227-232`; `#paletteAndLiveNameRefusalsWriteNothing:88` |
| Tag names are unique per body | IMPLEMENTED | `requireNameAvailable:234-244` + `uk_exam_body_lesion_tag_live` `V76`; `:88` |
| List returns rows joined with body context | IMPLEMENTED | `list:69-107` (maps + tags + body id/name); `:45` |
| Base-map removal clears only the map row | IMPLEMENTED | `DELETE /{bodyId}` soft-delete, tags stay (rework 1); `BodyMapConfigApiTests` delete coverage |
| Perms gate every write | IMPLEMENTED | `BodyMapController.java:34,53,68,76,85`; `:112` |
| Body delete cascades config rows (same transaction) | IMPLEMENTED | cascade `deleteByBodyId:210-216` wired `ExamBodyServiceImpl:136`; rework 2 made `delete` `@Transactional` + `BodyDeleteTransactionTests` proves rollback of body AND map/tags on mid-failure |
| Seed applies to a fresh database and re-runs as a no-op | IMPLEMENTED | `V77` anchors the live settings domain root (spec wording amended — the audit's V28-only reading missed V30's soft-delete of the L2 检查设置 row, PM-verified); `BodyMapConfigSchemaTests:58/65` |

### `specs/us-operation-log/spec.md` (MODIFIED: verb registry + PATHOLOGY_BACKFILL) — 5/5

| Scenario | Status | Evidence |
|:--|:--|:--|
| Every verb leaves one row / refused leaves none (anchors) | IMPLEMENTED | `EndoReportLifecycleApiTests:169/495`; token registry `OrderOperationLog.java:30,68` |
| Staging captures leave no operation row | IMPLEMENTED | `EndoReportCaptureApiTests:258` |
| Backfill stamps one structured row | IMPLEMENTED | `PathologyServiceImpl:137-144` (detail + `OperationFieldChange` before/after, changed fields only); `EndoPathologyApiTests:108-133` |
| Timeline drawer renders the backfill entry | IMPLEMENTED | rework 2: timeline read after backfill asserts operator + human detail + structured changes, no internal row ids |

## Cross-cutting

- Zero physical FKs (V12/V75/V76) — greps + standing schema tests (`EndoSpecialContentSchemaTests:52`, `BodyMapConfigSchemaTests:45`).
- V11 byte-identical to kernel V8 (diff + standing guard `EndoKernelDdlIdentityTests`, rework 2); V81 identical.
- Sketch endpoint = single multipart transaction (file + url together); orphan-file-on-abort accepted (no row; harmless, GC out of scope).
- V12 header comment retains a stale `V11` filename line — left as-is deliberately (the shared test DB already holds V12's checksum; a comment edit would break Flyway validate). Recorded in debt.
- Seeds content-only anchored (no hard ids), re-run no-ops proven.

## Debt / notes carried to archive

- Ledger reconciliation: endo V10 restored verbatim from dev-endo `4b0d5ea` (shared-DB parity); a future dev-endo → workstation merge sees identical V10 content on both sides.
- Backfill-triggered PDF versions render the CURRENT print view — pathology/sketch paper sections land with the separate print-layout proposal.
