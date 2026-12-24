# Brief: us-same-name-date-query — Backend batch (tasks 1.1 + 1.2)

You are implementing tasks 1.1 + 1.2 of OpenSpec change `us-same-name-date-query` (backend batch, single implementer for both — they land as one compile/test unit).

## Read first (compact set — nothing else)
- `openspec/changes/us-same-name-date-query/tasks.md` (tasks 1.1, 1.2 are your contract)
- `openspec/changes/us-same-name-date-query/specs/exam-report/spec.md` (behavior + scenarios)
- `openspec/changes/us-same-name-date-query/design.md` (decisions D2, D3, D5 bind you)
- Working dir: `lumen-sev/` (repo root is one level up). Scope: ONLY `lumen-sev/lumen-us` (+ shared test fixtures if the suite requires). NEVER touch `lumen-web/`, `openspec/specs/`, or other services.

## Code map (verify by reading, do not trust blindly)
- Controller: `lumen-us/src/main/java/org/birdbro/lumen/us/report/controller/` — handler `GET /api/v1/us/reports/history`
- Service: `.../us/report/service/UsReportHistoryService.java` (interface, `listHistory(Integer patUid, String name)`) + impl under `service/impl/`
- Mapper: the history SELECT (JOIN style) under `.../us/report/mapper/`
- DTO: `.../us/report/dto/ReportHistoryItem.java`
- Tests: `lumen-us/src/test/java/org/birdbro/lumen/us/report/UsReportHistoryApiTests.java`

## What to build
- **1.1** Handler gains two OPTIONAL `@RequestParam` values `bookingStart` / `bookingEnd`, ISO date `yyyy-MM-dd` (`@DateTimeFormat(iso = ISO.DATE) LocalDate`). Service interface gains a NEW overload `listHistory(Integer patUid, String name, LocalDate bookingStart, LocalDate bookingEnd)`; the existing 2-arg method is NEVER edited — it delegates to the new one with nulls. When BOTH dates are non-null, the mapper query filters `booking_time BETWEEN start 00:00:00 AND end 23:59:59` (inclusive, exactly these bounds — not LocalTime.MAX); only-one-present or none = NO filter. The predicate is mode-agnostic (own + same-name alike). Mapper: extend the EXISTING statement's signature with the two extra params (conditional fragment, `<script>`/dynamic if as fits its shape) — do NOT create a same-named overloaded mapper method (stale-SQL hazard).
- **1.2** Backend `ReportHistoryItem` DTO gains `bookingTime` (the order's booking_time); the history SELECT returns it. Additive field — existing fields untouched.

## Rules (project, binding)
- Never modify existing public service methods — overload (controller handler is the documented wire-compatible exception; mapper statement signature extension is D5's documented exception).
- Hutool first (`StrUtil`/`CollUtil`/`DateUtil`); entities carry `@Data @Builder @AllArgsConstructor @NoArgsConstructor`; comments only non-obvious facts, English; `@author birdbro` in new class headers; new files kebab-case n/a (Java classes PascalCase as usual).
- No new dependency versions; no schema/Flyway change (booking_time already exists on the order).

## TDD discipline (project-adapted — READ CAREFULLY)
- You MUST NOT run `./mvnw` (user ruling: backend builds/tests run from the user's IDEA). Do not attempt compile either.
- Write the NEW test cases FIRST in `UsReportHistoryApiTests` (they encode the WHEN/THEN scenarios: window bounds inclusive — first/last day hit, day-before/day-after excluded; absent-params regression; rows carry bookingTime in both modes), then the implementation. Follow the suite's existing harness idioms exactly (it hits the shared test PG; cleanup = hard DELETE, never soft-delete).
- The report records "tests written, pending user IDEA run" as the TDD evidence — that is expected here, not a gap.
- If existing test cases need updating because of these changes (e.g. fixture rows must now carry booking_time), fix them IN THIS BATCH — the working tree never stays red across a session boundary.

## Commit
One commit, English message, subject prefix `fix(sev):`. No push.

## Report
Write `openspec/sdd/reports/us-same-name-date-query-backend.md` (<80 lines): what you implemented; TDD evidence (tests written first, file:line of new cases); files changed (paths only); self-review findings; the numbered list of test classes/cases the user should run in IDEA. Then reply with status DONE|DONE_WITH_CONCERNS|BLOCKED|NEEDS_CONTEXT + one-line summary + report path.
