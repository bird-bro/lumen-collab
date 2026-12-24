# Tasks — us-order-query-extend

## 1. 检查室键 (拍板 04-A, TDD)

- [x] 1.1 Red: `UsRegistrationApiTests` — a room-filtered page query returns only that room's orders and an empty/absent `roomId` returns all; the meter narrows identically (the existing page/meter parity fixture gains the room case)
- [x] 1.2 Green: `RegistrationOrderPageQuery` gains `Integer roomId`; `appendWideConditions` adds `wrapper.eq(query.getRoomId() != null, "room_id", query.getRoomId())`
- [x] 1.3 API spec/type client: the delta's 检查室 scenario stays the L2 anchor; the frontend consumes via `us-registration-wide-web` (no lumen-web work in this change)

## 2. 检查时间锚点谓词 (拍板 05-A, TDD)

- [x] 2.1 Red: `UsRegistrationApiTests` — the pre-registered fixture (created D1, `booking_time` D2): a D2-only range MATCHES (page + meter), a D1-only range does NOT; a 现场单 anchors `create_time` (both ranges behave as before)
- [x] 2.2 Green: `appendWideConditions` swaps the two `create_time` bounds for `.apply("COALESCE(booking_time, create_time) >= {0}", ...)` / `<= {0}` (design D1, positional binds, per-bound null guard)
- [x] 2.3 Refactor check: the shared-builder shape is untouched (no copy-paste into the meter path — D3 is structural); `./mvnw -pl lumen-us -am test -q` green

## 3. Verify

- [x] 3.1 `openspec verify` L1/L2/L3 — the full `lumen-us` suite green (JDK 11, reactor build from `lumen-sev/`); verify.md overall PASS
