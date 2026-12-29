# Tasks — endo-special-content-sev

## 1. Kernel additive anchors

- [ ] 1.1 Canonical kernel migration (next number after V7): additive ALTERs — `exam_report_document` + `sketch_url`, `scope_device_id`, `scope_device_text`; `exam_report_image` + `lesion_tag_name`, `lesion_tag_color`, `lesion_coord_x`, `lesion_coord_y` (all nullable; design D1/D4/D5); entity field additions per the builder convention; confirm each ledger's max version before numbering (撞号 hazard)
- [ ] 1.2 `lumen-us` ledger copy at its next number (content-identical); `lumen-endo` ledger copy at its next number; schema test pinning the new columns on both department schemas + canonical shapes
- [ ] 1.3 `ReportImage` paste/unpin additive overloads carrying the tag snapshot (name/color/coord x-y; 不标记 → nulls); tag re-select additive update seam under the draft-save envelope (IN_DIAGNOSIS + lock owner); existing signatures untouched; report detail read carries the additive fields (sketch URL, scope device, per-image tag snapshots)
- [ ] 1.4 Kernel test additions: paste with/without snapshot, re-select overwrite + refusal on signed/non-owner, US-signature regression (paste without tag leaves snapshot null)

## 2. Print-view sketch seam

- [ ] 2.1 Fill `ReportPrintReport.sketch` from `sketch_url` when present (null otherwise); no renderer/layout change (print 版式 = separate proposal)
- [ ] 2.2 Test: print view carries the sketch for a snapshot-bearing report; rides null without one (US parity anchor stays green)

## 3. Settings-side body-map config

- [ ] 3.1 `lumen-system` ledger migrations (next numbers after V74): `exam_body_map` (one live row per body, image URL via the existing file-storage seam) + `exam_body_lesion_tag` (name unique per body among live rows, color token BLUE/GREEN/AMBER, coord x-y percent 0–100, sort; zero physical FKs; house soft-delete + audit columns); schema tests pinning shapes
- [ ] 3.2 Setting-domain CRUD: `/api/v1/setting/body-maps` (list by modality with body context, upsert base map) + `/api/v1/setting/lesion-tags` (list by body, create/update/delete) under `setting:bodymap:{list,create,update,delete}`; palette + uniqueness validation; body delete soft-deletes its config rows in the same transaction; reuse the exam-body service pattern (`system/setting/` package)
- [ ] 3.3 System-ledger menu seed (next number): 部位示意图配置 C page under 检查设置 with the `setting:bodymap:*` F buttons — content-only anchors, grant carry-over, admin auto-grant, setval tails, re-run no-op
- [ ] 3.4 Tests: CRUD + palette/unique refusals + cascade soft-delete + perms denial + seed tests (fresh apply / re-run no-op / role-1 chain)

## 4. ENDO special-content surface

- [ ] 4.1 Sketch snapshot save endpoint (thin delegate to the kernel additive seam; IN_DIAGNOSIS + lock-owner envelope; overwrite per save; signed/non-owner refusal)
- [ ] 4.2 Scope-device set/clear endpoint (org_device ENDO-type source; stores id + display-text snapshot 「设备名（型号）」; clear nulls both; order untouched; same envelope)
- [ ] 4.3 Image paste/re-select/unpin endpoints accept the tag snapshot (thin delegates to 1.3)
- [ ] 4.4 HTTP tests: snapshot save envelope, scope-device set/clear + ENDO-type validation, tag-carrying paste/re-select, detail read carries special-content fields, permission denial on each

## 5. Pathology record & backfill

- [ ] 5.1 Endo ledger migration (next number after the 1.2 copy): `exam_report_pathology` (1:1 unique report_id; 病理号/活检部位/病理所见/病理诊断; hp NEGATIVE/POSITIVE/NOT_TESTED; four screens hbsag/hcv/hiv/tp NEGATIVE/POSITIVE/NOT_CHECKED; backfill operator/time attribution; zero physical FKs) + schema test
- [ ] 5.2 Endo pathology service (lazy 1:1 upsert) + endpoints under `/api/v1/endo/reports/{orderId}/pathology`: GET (empty face when absent), save during IN_DIAGNOSIS (`endo:report:pathology`, draft-save envelope), post-sign result-section backfill (`endo:report:backfill`, COMPLETED/PRINTED; wrong-section write refused)
- [ ] 5.3 Backfill side effects in one transaction: PATHOLOGY_BACKFILL oplog row (structured before/after of result fields; refused attempt writes nothing) + PDF version append (trigger PATHOLOGY_BACKFILL) via the additive `ReportPdfArchiveService` post-sign entry (degrade never fails the transaction); attribution stamped
- [ ] 5.4 Tests: record shape/lazy creation, envelope refusals, section restriction, oplog row + structured changes, version N+1 append + degrade isolation, attribution, permission denial

## 6. Menu seed & oplog verb

- [ ] 6.1 Endo ledger button-seed migration (next number): 病理信息 `endo:report:pathology` + 病理回填 `endo:report:backfill` F buttons under the report family (V9 discipline, content-only anchors, re-run no-op) + seed tests
- [ ] 6.2 Oplog registry: PATHOLOGY_BACKFILL joins the verb token list (entity javadoc registry); timeline read renders the entry; test mirrors the capture-oplog-trim suite style

## 7. Gate

- [ ] 7.1 House scan: no cross-schema reads in `lumen-endo` (no system-schema config access), no US-signature modifications (overloads only), entity annotations remain the single SQL source
- [ ] 7.2 `export JAVA_HOME=$(/usr/libexec/java_home -v 11) && cd lumen-sev && ./mvnw test -q` exits 0 across the reactor (us suites green = US regression proof)
- [ ] 7.3 `openspec validate endo-special-content-sev` passes; spec WHEN/THEN covered by the tests above
