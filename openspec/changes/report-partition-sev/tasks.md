# Tasks: report-partition-sev

> Backend dispatch order per coordination doc gate: backend first, frontend
> (report-partition-web) starts only after this change's API is user-verified.

## 1. Schema (Flyway, dual-ledger)

- [x] 1.1 Kernel canonical V: add `item_ids jsonb NOT NULL` to `exam_report` + `exam_report_document`, backfill each existing row from its order's `exam_order.exam_items` (full set), drop `exam_report_document.order_id` UNIQUE
- [x] 1.2 Mirror V in each department ledger (us V82 / endo V14; radiology module does not exist yet - N/A, inherits on scaffolding): same structural change + backfill, own ledger version numbers
- [x] 1.3 Entities: `ExamReport.itemIds`, `ReportInstance.itemIds` (+ typed jsonb handler per house convention), tests' column pins updated in the same batch

## 2. Strategy config (lumen-system setting domain)

- [x] 2.1 `report_partition_strategy` table V in lumen-system ledger (`modality` UNIQUE, `strategy` CHECK IN ('MERGE_ALL','SPLIT_ALL'), zero FK) + entity/mapper/service
- [x] 2.2 Console CRUD endpoints under `/api/v1/setting/**` (`setting:*` perms seed rows in the same migration), upsert switch semantics (MERGE_ALL upserts row / SPLIT_ALL deletes row)
- [x] 2.3 Internal read endpoint returning the modality→strategy map (X-Internal-Key + `security.permit-all` single-path entry); InternalPermitAllConfigTests pinned for the new path
- [x] 2.4 menus V migration: 放号设置 leaf renamed 登记设置 (V83, by-perms locate + converge discipline; the live-replay proof test scoped to inserts so the historical converge cannot revert the rename)

## 3. Kernel partition

- [x] 3.1 Strategy port in `lumen-core` (department-neutral interface; Feign-backed impl in department hosts) — fail-closed 5xx, no fallback partition (TDD: unreachable endpoint fails registration)
- [x] 3.2 `createAggregate` partition: resolve strategy, create 1-or-N report rows with `item_ids`; exactly-once coverage validation shared by all partition writes (TDD: split-all N rows, merge-all 1 row, coverage violation refused)
- [x] 3.3 Snapshot refresh guard: any-ISSUED refusal (TDD: one signed row blocks refresh)

## 4. Lifecycle per repId

> Progress 2026-12-30: 4.1-4.3 core code DONE (bundle lifecycle + per-row overloads +
> aggregated completion + abandon guard; us/endo controllers ride the bundle shape;
> commit 89d42bb). DONE extras: exam_report_document.report_id link (kernel V10 +
> mirrors us V83/endo V15), mapper row variants (acquire/save/sign/release/applied-
> template/record-doctor), examReportMapper.markIssued (the kernel 已出 fact now
> WRITTEN per signed row - the cancel/snapshot guards were dead until this).
> Legacy orderId forms delegate via requireSingleRowId (A0400 on K>1).
> Progress 2 (batch 5 DONE, commit e34dca6): split/merge service + window guard +
> coverage validation + readBundle synthesis + us/endo POST /split/{repId} & /merge
> endpoints + ReportPartitionServiceTests 7/7 + us/endo lifecycle suites 21/21.
> Progress 3 (4.4 DONE + api delta DONE): all per-row surfaces live (image/critical/print/pdf/state machine + controllers repId paths). REMAINING: verify (6.2 L1/L2/L3). SUPERSEDED: 4.4 conversions (image :249 / critical :180,332 / pdf-archive :122,150 /
> state-machine reportIssued selectOne -> list semantics; runtime-reachable only via
> order-keyed endpoints, K>1 cannot occur until repId endpoints + web land);
> print compound per-row overload; 5.x split/merge kernel services + guards + dept
> endpoints; 6.1 api delta (enter bundle / repId paths / split-merge / abandon
> refusal) + controller repId endpoints; tests for 4/5.
> Original notes: exam_report_document.report_id added (kernel V10 +
> us V83 + endo V15, uk_exam_report_document_report = the per-row conflict target);
> ReportInstance.reportId entity field; mapper row variants added (acquireEnterLockRow
> carries item_ids, saveDraftRowLocked, signOnSubmitRowWithRecordDoctor,
> releaseOnSubmitRow) - the orderId-keyed statements stay untouched. NEXT: service
> bundle enter (ReportBundleView dto), repId overloads (legacy orderId forms delegate
> via requireSingleRowId -> A0400 on K>1), aggregated completion (submit counts
> unsigned rows; 0 -> COMPLETED transition, else stay IN_DIAGNOSIS), abandon
> any-ISSUED guard (refuse BEFORE release), reopen stays order-level (grabOnReopen
> grabs all signed rows). abandon/releaseOnAbandonClearingRecordDoctor stays
> ORDER-keyed (updates all held rows).

- [x] 4.1 Enter returns the instance bundle (per-row content or empty skeleton), order lock + IN_DIAGNOSIS semantics unchanged; re-enter on unlocked 诊断中 re-locks without re-stamping exam start (TDD per scenario)
- [x] 4.2 Draft/submit/print pathed by repId; submit signs one row and flips order COMPLETED only at the last unsigned row (TDD: multi-row order completes at last submit)
- [x] 4.3 Abandon: allowed only with NO 已出 row (refused with client error otherwise) (TDD both branches)
- [x] 4.4 Convert the 6 `selectOne(orderId)` sites to list/repId semantics (lifecycle read, snapshot guard, critical value, pdf archive ×2, report image); multi-item fixtures in each affected suite

## 5. Manual split/merge

- [x] 5.1 Kernel split/merge services: whole-partition, exactly-once coverage, strategy-independent (TDD merge-union + split-expand)
- [x] 5.2 Pre-writing window guard: refuse when any row is locked / has content beyond skeleton / is 已出 (TDD three refusal branches)
- [x] 5.3 Department surface endpoints under the report perms family (US first; radiology/endo inherit kernel)

## 6. API contract + verify

- [x] 6.1 api spec delta: enter bundle shape, repId-pathed draft/submit/print, abandon-refusal error, split/merge endpoints
- [ ] 6.2 `openspec instructions verify` flow: L1 build (reactor from lumen-sev/, JDK 11), L2 spec WHEN/THEN sweep, L3 configured suite
