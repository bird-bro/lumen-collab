# endo-special-content-sev — implementation report

## Status

| Task | Status | Note |
|---|---:|---|
| 1.1 Canonical kernel migration + entities | done | `lumen-core` V8 adds sketch/scope, tag snapshot and widens the PDF trigger token. |
| 1.2 US/endo ledger copies + schema proof | done | US V81 and endo V11 are byte-identical copies; both schema suites pass. |
| 1.3 Paste/tag additive seams + detail read | done | Existing paste signature retained; request/tag and re-select seams added. |
| 1.4 Kernel behavior tests | done | US no-tag null anchor, ENDO paste/re-select/clear and envelope refusals pass. |
| 2.1 Print-view sketch fill | done | `ReportPrintData` fills `sketch.url` only when `sketch_url` exists. |
| 2.2 Print sketch test | done | ENDO filled/null tests pass; US null parity test passes. |
| 3.1 Body-map/tag migrations + schema proof | done | System V75/V76 create soft-delete/audit tables and partial live indexes. |
| 3.2 Setting CRUD + cascade | done | Body-map upload/list and tag CRUD live; palette/name guards and body cascade implemented. |
| 3.3 System menu seed | done | System V77 seeds the C page and F buttons with role-1 carry-over and setval tails. |
| 3.4 Setting tests | done | CRUD, palette/duplicate/perm refusals, cascade, schema and seed re-run no-op pass. |
| 4.1 Sketch snapshot endpoint | done | Single multipart `POST /{orderId}/sketch-snapshot` stores through the capture seam. |
| 4.2 Scope-device endpoint | done | `PUT /{orderId}/scope-device` validates ENDO devices and clears both columns on null. |
| 4.3 Tag-carrying image endpoints | done | Paste accepts nested `lesionTag`; `PUT .../images/{id}/tag` re-selects/clears. |
| 4.4 ENDO surface HTTP tests | done | Snapshot, scope, tag, detail read, envelope and permission tests pass. |
| 5.1 Pathology migration + schema proof | done | Endo V12 creates the 1:1 live-row table with no physical FK. |
| 5.2 Pathology service/endpoints | done | Empty read, lazy 1:1, diagnosis envelope and signed result backfill implemented. |
| 5.3 Backfill transaction/side effects | done | Record + `PATHOLOGY_BACKFILL` log + PENDING PDF version commit together; archive runs after commit. |
| 5.4 Pathology tests | done | Shape, envelopes, attribution, oplog, version chain and degrade isolation pass. |
| 6.1 Endo button seed | done | Endo V13 seeds both buttons with role-1 grants and re-run no-op. |
| 6.2 Oplog registry | done | Token lists mention `PATHOLOGY_BACKFILL`; timeline rows already carry detail/changes. |
| 7.1 House scan | done | No system-schema reads in `lumen-endo`; canonical/US/endo kernel copies are identical; entities use the required Lombok combination. |
| 7.2 Full reactor | done | Exit 0, 1180 tests, 0 failures, 0 errors. |
| 7.3 OpenSpec validation | done | Exit 0; warnings are only pre-planned long-requirement-text warnings. |

## Test evidence

- Full reactor: `export JAVA_HOME=$(/usr/libexec/java_home -v 11) && cd lumen-sev && ./mvnw test -q`
- Exit code: `0`; 1180 tests, 0 failures, 0 errors, 0 skipped.
- Log: `/Users/birdbro/orca/workspaces/lumenCollab/endo-special-sev/openspec/changes/endo-special-content-sev/logs/full-reactor-test-3.log`
- Module counts: common 4, lumen-core 121, lumen-patient 70, lumen-us 283, lumen-system 435, lumen-endo 267.
- Focused logs: `schema-tests6.log`, `system-api-tests.log`, `endo-api-tests2.log`, `print-sketch-tests.log`, `envelope-tests4.log`, `seed-rerun-tests.log`, `openspec-validate-final.log`.

## Migrations

| File | Ledger | Version | Content |
|---|---|---:|---|
| `lumen-core/.../db/kernel/V8__report_special_content_anchors.sql` | kernel canonical | V8 | Adds sketch/scope columns, four image tag columns and widens `trigger_source` to 32. |
| `lumen-us/.../V81__report_special_content_anchors.sql` | us | V81 | Byte-identical copy of kernel V8. |
| `lumen-endo/.../V10__endo_menu_icon_title.sql` | endo | V10 | Verbatim restoration of already-applied user-menu polish from commit `4b0d5ea`; needed to validate against the shared ledger. |
| `lumen-endo/.../V11__report_special_content_anchors.sql` | endo | V11 | Byte-identical copy of kernel V8. |
| `lumen-endo/.../V12__endo_pathology_record.sql` | endo | V12 | Creates the department-specific 1:1 pathology/infection table. |
| `lumen-endo/.../V13__endo_pathology_menu_seed.sql` | endo | V13 | Seeds 病理信息 and 病理回填 F buttons and role-1 grants. |
| `lumen-system/.../V75__body_map_config.sql` | system | V75 | Creates `exam_body_map` with a live-row partial unique body index. |
| `lumen-system/.../V76__body_lesion_tag_config.sql` | system | V76 | Creates `exam_body_lesion_tag` with body/name palette/coordinates and live uniqueness. |
| `lumen-system/.../V77__body_map_menu_seed.sql` | system | V77 | Seeds the body-map C page, F buttons, role-1 grants and setval tails. |

## Files changed

- lumen-core: 16 modified, 8 new.
- lumen-endo: 5 modified, 15 new.
- lumen-feign: 3 new.
- lumen-system: 2 modified, 18 new.
- lumen-us: 2 modified, 3 new.
- Notable: `ReportImageService`/`Impl`, `ReportSpecialContentService`/`Impl`, `PathologyServiceImpl`, `EndoReportController`, `BodyMapController`, `ExamBodyServiceImpl`, `SystemDeviceApi`, and the migration files above.
- No `lumen-web/` file was edited.

## Divergences and debt

- The endo ledger collision was resolved by skipping applied V10 (`endo menu icon title`) and numbering stage-D files V11-V13; the missing V10 source was restored verbatim from commit `4b0d5ea`. PM reconciliation is recorded in `debt.md`.
- The system seed anchors to the current `设置` top-level domain rather than the retired literal 检查设置 L2 row.
- `ExamBodyService.delete` behavior was extended for the explicitly required config cascade; its signature was not changed.
- The sketch surface follows the coordinator/frontend pin as a single multipart call and returns `{url}`.
- Backfill creates the version chain now; rendered PDF content parity for the pathology section remains with the separate print-layout proposal.
- No `verify.md` was written; PM verification is still required.

## Integration-gap addendum

### Changes

- Added `DELETE /api/v1/setting/body-maps/{bodyId}` and `BodyMapConfigService.deleteMap(Integer bodyId)`, gated by `setting:bodymap:delete`. It soft-deletes only the live `exam_body_map` row; tags remain and a later upload recreates the map row.
- Added the internal system provider `GET /api/v1/system/internal/org-devices/list`, returning live ENDO devices as `{id,name,model,type}` through a new additive `OrgDeviceService.listInternalEndo()` method.
- Added `SystemDeviceApi.listInternalEndo()` and its fail-closed fallback, plus the ENDO report operator feed `GET /api/v1/endo/reports/{orderId}/scope-device/options`.
- The operator feed uses the same token as the report detail read: `endo:report:enter`. It requires no `system:device:*` grant.
- Synced the amended `exam-setting` and `endo-report` delta files into this worktree from the PM workstation worktree.

### Verification

- TDD red: `integration-red-testcompile.log`, exit `1` (`listInternalEndo()` missing).
- Affected suites: `integration-gap-tests.log`, exit `0` (`BodyMapConfigApiTests` + `EndoSpecialContentApiTests`).
- Internal provider suite: `internal-device-options-test2.log`, exit `0`.
- Reactor compile: `integration-gap-reactor-compile.log`, exit `0`.
- OpenSpec validation: `integration-gap-openspec-validate.log`, exit `0`; only existing long-requirement warnings.
- No commit was made and no existing method signature or behavior was changed.

## L2-audit closure addendum

### Changes

- `ExamBodyServiceImpl.delete` is now `@Transactional`, so the body delete and the stage-D config cascade commit or roll back together.
- Added `BodyDeleteTransactionTests`: a spy failure after the cascade proves the body stays live and both map/tag soft-deletes roll back. TDD red before annotation failed at the body-live assertion; green after annotation is 1/0/0.
- No existing multi-item print-resolution test was found in lumen-core/lumen-us/lumen-endo. Added `EndoReportPrintApiTests.multiItemOrderResolvesOnePrintTemplateChain`, extending the order's fixture JSONB in the test to two ENDO items without changing fixtures.
- Extended `EndoPathologyApiTests` with the backfill timeline render assertion (operator name, human detail, structured changes, no report/pathology row-id field) and foreign-owner/signed-report refusal assertions (record unchanged, no extra oplog row).
- Added a standing byte-identity guard for endo V11 == kernel V8 in `EndoKernelDdlIdentityTests`.

### Verification

- TX TDD red: `closure-tx-red-test.log`, exit `1`, 1 test / 1 failure.
- TX green: `closure-tx-green-test3.log`, exit `0`, 1/0/0.
- Endo affected suites: `closure-endo-tests.log`, exit `1` (one Mockito over-count because the sign-time PDF archive had already resolved once), then `closure-multi-item-test.log`, exit `0`: `EndoReportPrintApiTests` 14/0/0, `EndoPathologyApiTests` 9/0/0, `EndoKernelDdlIdentityTests` 7/0/0.
- System affected suites: `closure-system-tests.log`, exit `0`: `BodyDeleteTransactionTests` 1/0/0, `BodyMapConfigApiTests` 6/0/0, `BodyMapConfigSchemaTests` 5/0/0.
- Reactor compile: `closure-reactor-compile.log`, exit `0`.
- No commit was made.
