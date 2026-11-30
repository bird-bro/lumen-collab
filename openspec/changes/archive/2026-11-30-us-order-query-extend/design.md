# Design — us-order-query-extend

## Context

`RegistrationOrderServiceImpl.appendWideConditions` is the ONE predicate builder shared by
the page query (`wideQueryWrapper`) and the status-count meter (design D5) — both deltas
ride it, so list/meter parity is structural, not a discipline. Current tail:

```java
.ge(query.getApplyTimeStart() != null, "create_time", query.getApplyTimeStart())
.le(query.getApplyTimeEnd() != null, "create_time", query.getApplyTimeEnd());
```

`exam_order` already carries `booking_time` (us-prereg-as-registered kernel DDL) and
`room_id` (us-order-exam-room); no schema work. The QueryWrapper is the string-column
route (enum values bind through the house enum-name handler), so the anchor predicate goes
through `apply(...)` with positional binds, exactly like the existing jsonb conditions.

## Goals / Non-Goals

**Goals:**
- 拍板 05-A: time range bounds `COALESCE(booking_time, create_time)` — one predicate swap.
- 拍板 04-A: `roomId` exact condition on `room_id`.
- Meter parity by construction (shared builder untouched in shape).

**Non-Goals:**
- No index work yet: the anchor is a COALESCE over two indexed-in-spirit columns; a
  functional index is deferred until the desk feels it (US single-department row counts
  are small in v1) — HERO scope: no speculative index.
- No 申请/报告/审核 doctor-time conditions (v1 boundary, coordination doc).
- No contract rename: `applyTimeStart`/`applyTimeEnd` keep their names.

## Decisions

- **D1 — anchor via `apply` positional binds**: `.apply("COALESCE(booking_time, create_time) >= {0}", start)`
  / `.apply("... <= {0}", end)`, each guarded by its own non-null check, AND-composed. Matches the
  jsonb-condition idiom already in the builder; `booking_time` is nullable-by-design (walk-ins) and
  COALESCE is total, so no NULL-trap (the icon-guard `IS DISTINCT FROM` hazard does not apply —
  this is a range predicate, not an inequality filter over nullable keys).
- **D2 — `roomId` via typed `.eq`**: `wrapper.eq(query.getRoomId() != null, "room_id", query.getRoomId())`.
  The query DTO gains `private Integer roomId;` (JSON number per the house Integer-id rule). Null =
  no condition (全部). No NOT-NULL anchoring needed: legacy rows with null `room_id` simply never
  match a room-filtered query — the spec states this (they are the pre-us-order-exam-room backlog).
- **D3 — meter rides the same builder**: `statusCounts` keeps calling `appendWideConditions(..., false)`;
  the room + anchor conditions land in the meter for free. The spec's meter clauses are covered by
  the shared-builder structure, asserted by the existing parity test family.
- **D4 — label governance stays frontend**: the backend never sees a label; 「检查时间」 is the
  frontend's display name for the anchor range (us-registration-wide-web). The spec keeps the API
  params' names with the anchor semantics documented, per the us-prereg-as-registered naming ruling
  (never 申请时间).

## Risks / Trade-offs

- **现场单两列同值 (拍板 03-C accepted)**: the anchor equals `create_time` for walk-ins — the wide
  table's two time columns will show the same value on those rows. Data-model fact, not a defect.
- **Anchor range vs the compact datenav**: the datenav shares the same key (coordination doc), so
  flipping to a booked day surfaces that day's arrivals in BOTH states — intended (v2 拍板⑩).
- **Performance**: COALESCE defeats a plain `create_time` index when `booking_time` rows are mixed
  in. v1 row counts make this moot; if the desk grows, the fix is a functional index
  `CREATE INDEX ... ON ((COALESCE(booking_time, create_time)))` — a one-migration follow-up, not
  pre-built here.
