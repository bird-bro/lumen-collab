# Design: us-same-name-date-query

## Context

The history read (`GET /api/v1/us/reports/history`, `UsReportHistoryService.listHistory(patUid, name)`) has two modes: own-patient (历史检查) and pure-name (同名检查). The web currently prefetches the same-name list on page entry to feed a red-dot badge, and the drawer renders whatever came back. This is the first date-window query in the project — the param convention set here becomes the precedent. `booking_time` is the order's 检查时间锚, never NULL on exam orders (booking-time-fixed-exam-anchor ruling). See proposal.md for motivation.

## Goals / Non-Goals

- Goals: bounded on-demand same-name read; kill the meaningless dot + prefetch; keep the 历史 panel untouched.
- Non-Goals: pagination on the same-name list (the day window bounds it; consistent with the existing drawer); same-name panel scope/patience changes (the panel stays the pure-name query incl. own patient's other reports, ruling 2026-12-16); a date control on the 历史 drawer.

## Decisions

- **D1 — Extend the existing endpoint, not a new one.** The read model is identical; a dedicated endpoint or client-side filtering duplicates it (client-side filtering also re-creates the unbounded fetch this change removes). Alternative rejected: new `/reports/same-name` endpoint.
- **D2 — Params `bookingStart`/`bookingEnd`, `yyyy-MM-dd` day granularity, inclusive.** The server expands to `[start 00:00:00, end 23:59:59]` against `booking_time`. Day granularity matches how a doctor remembers "when the exam happened" and keeps the picker simple. Invalid formats fail param binding into the framework's standard error shape — no dedicated error code.
- **D3 — Window applies mode-agnostically.** The mapper adds one `booking_time BETWEEN` predicate regardless of mode; the 历史 drawer simply never sends the params. Less special-casing than a same-name-only filter, and the contract stays "when present, restrict".
- **D4 — Rows gain `bookingTime`; the same-name panel displays 检查时间, the history panel keeps 诊断时刻.** The displayed time must match the filter anchor or the picked window won't line up with what rows show (user approved this pairing). `bookingTime` is additive; history rows are untouched.
- **D5 — Backend layering under the never-modify rule.** Controller: the existing handler gains the two optional `@RequestParam` values in place (Spring cannot overload one mapping; adding optional params is wire-compatible). Service interface: NEW overload `listHistory(patUid, name, bookingStart, bookingEnd)`; the existing 2-arg method delegates with nulls and is never edited. Mapper: same — the window predicate rides the existing query additively (no mapper-method "overload by name" hazard — the new parameters join the existing statement's signature).
- **D6 — Frontend state machine: `unqueried → queried`.** Opening the drawer renders the empty state (hint + picker + disabled 查询); only a click fires `listReportHistory({ name, bookingStart, bookingEnd })`. The same-name prefetch effect and the same-name `Badge dot` are deleted; the history prefetch/dot stay. Patient switch (existing patient-scope effect) additionally clears same-name results + picked dates back to `unqueried`. The shared row renderer grows a per-panel time column: sameName → `bookingTime` labeled 检查时间, history → `signedAt` labeled 诊断时刻. Selection/compare mechanics per panel are untouched (independent picks ruling stands).
- **D7 — Param naming precedent.** camelCase query params (`patUid` precedent), `booking{Start,End}` after the column they filter. First date-window query in the repo — later date filters copy this shape.

## Risks / Trade-offs

- [A wide picked window can still return many rows] → The doctor chose the window deliberately; no pagination matches the 历史 drawer. Revisit only if a real window overflows.
- [Server-local timezone interpretation of `yyyy-MM-dd` bounds] → Server JVM and DB share the deployment zone (jackson-date-unify baseline); bounds expand in the same zone `booking_time` is stored in. No client-side expansion.
- [Spec tension: exam-report same-name scenario says own reports excluded while the web omits patUid (pure-name ruling)] → Pre-existing, untouched by this change; the booking window rides whichever mode the request takes.

## Migration Plan

Additive only — no schema change, no Flyway. Deploy backend then frontend; absent params keep old behavior so either side can land first. Rollback = revert.

## Open Questions

(none)
