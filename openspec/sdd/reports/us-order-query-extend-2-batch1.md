# Report — us-order-query-extend-2 Batch 1 (backend tasks 1.1–1.3)

## RESULT

DONE — all brief items implemented TDD-first, full lumen-us suite green (113/0/0),
committed path-scoped.

## WHAT CHANGED

- `lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/dto/RegistrationOrderPageQuery.java`
  — `roomId` widened `Integer` → `List<Integer>` (IN-set), `patientSource` `String` →
  `List<String>` (IN over the snapshot key); six new fields: `createTimeStart/End`,
  `reportDoc`, `reportTimeStart/End` (truthful-empty placeholders), `hisApplyTimeStart/End`
  (Date, `@DateTimeFormat yyyy-MM-dd HH:mm:ss`), `hisApplyDoctor`, `hisApplyDept`;
  class javadoc updated.
- `lumen-sev/lumen-us/src/main/java/org/birdbro/lumen/us/service/impl/RegistrationOrderServiceImpl.java`
  — `appendWideConditions` (the ONE shared builder serving page + status meter) extended:
  the two widenings now bind as `.in(CollUtil.isNotEmpty(...), ...)`; 登记时间 bounds
  `create_time`; any report param renders an honest `1 = 0`; 申请时间 = regex-guarded
  date-level cast of `us_registration_ext.apply_time` via the `HIS_APPLY_DATE_REACH`
  constant (`EXISTS ... e.apply_time ~ '^\d{4}-\d{2}-\d{2}' AND SUBSTRING(... FROM 1 FOR
  10)::date` + BETWEEN/`>=`/`<=` per bound pair); 申请医生/申请科室 = LIKE EXISTS reaches
  over `apply_doctor`/`apply_dept`; builder javadoc updated.
- `lumen-sev/lumen-us/src/test/java/org/birdbro/lumen/us/UsRegistrationApiTests.java`
  — compose-family extensions + 4 new tests + the `createOrderWithArchivedNameAndExt`
  seeding helper (well-formed `2026-11-26 14:32:00` / malformed `not-a-date` / blank
  apply_time; all fixtures ride the existing sweep markers, hard-DELETE).

## TESTS

- RED: `./mvnw -pl lumen-us -am test -q > /tmp/us-batch1-red2.log 2>&1` (from `lumen-sev/`,
  JDK 11 export) — exit 1, `Tests run: 113, Failures: 6, Errors: 0`. All 6 failures are the
  new/extended tests, each for the right reason (comma `roomId`/`patientSource` binding
  refused/ignored; `createTime*`/`reportDoc`/`hisApply*` params ignored). DB connectivity
  proven (the whole suite ran against the shared test server).
- GREEN: same command → exit 0; surefire aggregate `tests=113 failures=0 errors=0` across
  14 classes; `UsRegistrationApiTests` alone `tests=41 failures=0 errors=0`. Log:
  `/tmp/us-batch1-green.log`.

## TDD EVIDENCE

- Red (exact lines from `/tmp/us-batch1-red2.log`):
  - `roomConditionFiltersByTheOrdersRoom:982 the IN-set keeps room A's order ==> expected: not <null>` (comma binding refused by the Integer DTO)
  - `snapshotConditionsHitTheJsonbDocument:871 the IN-set matches the snapshot source (any listed source)` (String exact can't match the comma value)
  - `createTimeRangeBoundsTheCreationMoment:1085 the order is OUTSIDE a future-only creation-time range` (param ignored)
  - `reportPlaceholdersMatchTruthfullyEmpty:1123 a report-doctor condition truthfully matches NOTHING ==> expected: <0> but was: <2>` (silent no-op)
  - `hisApplyTimeRangeCastsTheFreeTextAtDateLevel:1177 a malformed apply_time silently excludes` (param ignored)
  - `hisApplyOriginFieldsMatchFuzzilyOverTheExtColumns:1238 the other doctor's order stays outside the contains set`
- Green: the same 6 pass; every meter-parity assertion (room IN-set meter `== 2` on the
  test's exclusive rooms, createTime/hisApply meters `== 1`/`== 0` under a unique name
  marker) proves the chips narrow with the list through the shared builder.

## Edge cases pinned (brief §"Edge cases the tests must pin")

- scalar `roomId` one-element wire compat (pre-existing scalar assertions stayed green);
  `90307,90999` IN; `roomId=` empty = all; `room_id = NULL` row excluded under a non-empty set
- `patientSource` IN incl. snapshot-key match; one-element non-match; empty = all
- report filter over any row set ⇒ 0 rows (doc / time / AND-composed / meter all-zero)
- malformed `not-a-date` + blank `apply_time` excluded with no SQL error (200 envelope);
  well-formed in-range match; out-of-range no match; start-only range binds
- meter parity: room IN-set narrows the meter identically (plus createTime + hisApply parity)

## COMMIT

`866fd86` `feat(us-sev): widen the workbench query with six conditions and two multi-selects`
(3 files, +442/−23; path-scoped add; English subject+body; openspec/ untouched — the API
delta is the orchestrator's task 1.3.)

## NOTES / DEVIATIONS

- Single-ended `hisApplyTime*` ranges: the brief spelled only the both-ends BETWEEN shape;
  I added `>=`/`<=` variants so a lone end binds only itself (mirrors the 检查时间 anchor's
  independence semantics; the tests pin it). Flagging in case the frontend batch assumes
  both ends always arrive.
- The brief's "(+ UsRegistrationRoomTests for the room shape)" was taken as permission, not
  mandate: the query-side room shape extended the EXISTING room-condition test inside the
  compose family in `UsRegistrationApiTests` (meter parity + fixtures live there);
  `UsRegistrationRoomTests` (create-path proofs) needed no change and stayed green.
- Resume context: the first RED attempt was killed mid-run by an infra outage (PG
  `EOFException`); the coordinator re-baselined the shared DB. The re-run RED (red2) is the
  evidence above; nothing from the killed run influenced the implementation.
- Untracked `lumen-sev/lumen-us/src/main/resources/application-dev.yml.remote.bak` is not
  mine — left untouched.
- `reportDoc`'s honest-`1 = 0` predicate is a one-line swap point (marked in a comment) for
  the future report-workflow proposal.

## REVIEW-FIX (batch-1 review: PASS-WITH-NOTES → fixed)

### The major: zero-throw 申请时间 cast — FIXED, but the D3 literal shape was insufficient

The mandated calendar-invalid test exposed that design D3's hardened `to_date`/`to_char`
shape STILL THROWS on this server — for BOTH fixtures:

- `PSQLException: ERROR: date/time field value out of range: "2026-13-01"` (first shape,
  `/tmp/us-batch1-fix-red.log`)
- `PSQLException: ERROR: date/time field value out of range: "2026-02-31"` (the literal D3
  `to_date` shape, `/tmp/us-batch1-fix-green-class.log`)

PG `to_date` here is lenient for NOTHING: month 13 and day overflow both raise. The
"lenient to_date rolls" premise does not hold, so `to_date` can never touch unproven input.
The landed shape (design D3's own tool — regex — plus always-valid arithmetic):

```
e.apply_time ~ '^\d{4}-(0[1-9]|1[0-2])-(0[1-9]|[12]\d|3[01])'          -- month 01-12, day 01-31 bounded
AND (SUBSTRING(e.apply_time FROM 1 FOR 7) || '-01')::date
    + (SUBSTRING(e.apply_time FROM 9 FOR 2)::int - 1)                   -- throws on NOTHING (day-01 base, +<=30 days)
    BETWEEN {start}::date AND {end}::date
AND to_char(<same construction>, 'YYYY-MM-DD') = SUBSTRING(e.apply_time FROM 1 FOR 10)
                                                                      -- round-trip rejects every day-rolled date
```

(`2026-02-31` constructs `2026-03-03`, round-trip mismatches → silently excluded;
`2026-13-01` fails the guard before any date math; null/blank fail the guard; every
function is strict on nulls → no throw path.) Constants `HIS_APPLY_CONSTRUCTED` /
`HIS_APPLY_DATE_REACH` / `HIS_APPLY_ROUNDTRIP` in `RegistrationOrderServiceImpl`.
**Coordinator action needed: amend design.md D3 to this construction** (I did not touch
openspec/ per instructions).

### The three minor gaps — pinned

1. Calendar-invalid fixtures: NEW `hisApplyTimeCastNeverThrowsOnCalendarInvalidDates`
   seeds `2026-13-01 10:00:00` + `2026-02-31 09:30:00` beside a well-formed row; asserts
   the 200 envelope + well-formed match + both invalid excluded.
2. End-only range: `hisApplyTimeEnd` alone matches, an end before the row's day does not
   (the `<=` bind) — in `hisApplyTimeRangeCastsTheFreeTextAtDateLevel`.
3. patientSource IN meter parity: `patientName=<marker>&patientSource=体检` → REGISTERED == 1;
   `...&patientSource=门诊` → == 0 — in `snapshotConditionsHitTheJsonbDocument`.

### Extra fix: stale lumen-us issuer assertion (unrelated test caught mid-pass)

The uncommitted lumen-core worktree change (another session's EIS-alignment ruling
2026-11-30) renames the issuer family `登记号` → `检查号` and updated its own kernel tests,
but the lumen-us consumer assertion (`modalityReachesTheIssuerPortAndPersistsInTheExamItemsJsonb`)
still read the old literal → failed on every run against the worktree kernel. Aligned the
assertion + comment to `检查号` (path-scoped: lumen-us test file only; kernel change left
untouched for its owner). Flagging for the coordinator in case the kernel session plans its
own consumer sweep.

### REVIEW-FIX tests

- RED: `./mvnw -pl lumen-us -am test -q -Dtest=UsRegistrationApiTests ...` exit 1 —
  `hisApplyTimeCastNeverThrowsOnCalendarInvalidDates:1273 ... expected: <200> but was: <500>`
  (the mandated test reproducing the contract violation); 42 run / 2 fail (the second being
  the stale-assertion find).
- GREEN: same class command exit 0 — 42/0/0; full gate `./mvnw -pl lumen-us -am test -q`
  exit 0 — surefire aggregate `tests=114 failures=0 errors=0`. Logs:
  `/tmp/us-batch1-fix-red.log`, `/tmp/us-batch1-fix-green-class.log`,
  `/tmp/us-batch1-fix-green2.log`, `/tmp/us-batch1-fix-green3.log`,
  `/tmp/us-batch1-fix-full-green.log`.

### REVIEW-FIX commit

`b6a25d8` `fix(us-sev): harden the his-apply date bound to a zero-throw construction`
(2 files, +115/−21; path-scoped; 866fd86 NOT amended). `UsAdapterTests.java` sits dirty in
the worktree from ANOTHER session — excluded.

### REVIEW-FIX residual hole (year 0000) — FIXED

Empirically confirmed per the coordinator's probe: `'0000-01-01'::date` THROWS on this
server (`date/time field value out of range`), and the guard's `\d{4}` year segment still
admitted it — one throw path remained. Fixed by bounding the year segment to
`[1-9]\d{3}` (years 1000-9999, contemporary HIS dates); year-000x strings now exclude by
regex mismatch like any malformed value. The calendar-invalid fixture test gained a third
invalid row (`0000-01-01 00:00:00`) asserting the same 200-envelope + exclusion.

- RED: class run exit 1 — `hisApplyTimeCastNeverThrowsOnCalendarInvalidDates:1279 ... expected:
  <200> but was: <500>` with `ERROR: date/time field value out of range: "0000-01-01"`
  (`/tmp/us-batch1-yearzero-red.log`).
- GREEN: full gate `./mvnw -pl lumen-us -am test -q` exit 0 — `tests=114 failures=0
  errors=0`, zero cast errors in the log (`/tmp/us-batch1-yearzero-green.log`).
- Commit: `bbdaf64` `fix(us-sev): bound the his-apply guard year to [1-9]xxxx so 0000-01-01
  never reaches the date math` (2 files, +34/−22, path-scoped; the frontend commit 9360d00
  from another session interleaved in between — untouched).

