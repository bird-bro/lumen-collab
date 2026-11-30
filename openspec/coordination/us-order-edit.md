# us-order-edit — Coordination

> Feature: 护士改单（登记单修改）— the registration workbench's EDIT state over
> `PUT /api/v1/us/orders/{id}`. Cross-stack pair tracked here. Created 2026-11-27.
> UI authority: `docs/prototypes/us-order-edit.html` (approved 2026-11-27, layout
> aligned 1:1 with the current `us/registration/index.tsx` implementation).

## Problem

Every order field is stamped at CREATION (items / booking time / room / emergency /
ext) and the only later writes are state transitions and cancel — the kernel defines
NO edit operation on a live order. Desk exceptions have no surface: a booked patient
arrives early (needs the slot cleared → walk-in), a patient asks to reschedule, items
need adding/removing, ext fields were mistyped. The only workaround is cancel +
recreate, which burns the accession number and the order history.
`us-order-exam-room` (2026-11-26) explicitly deferred room editing to this proposal.

## User rulings (2026-11-27)

1. **改单范围 = 除患者身份外全量**: 检查室 / 预登记时间（改期、清约、补约）/ 检查项目
   加减 / 急诊 / 妊娠孕周 / 临床诊断 / 申请三元组 — everything editable EXCEPT the
   patient identity block.
2. **状态门 = 仅已登记（REGISTERED）**: 检查中/诊断中起锁死（前端双钮分层 + 后端 PUT
   同门拒绝）；需要改动走取消重登。
3. **类别随当下事实翻转**: `registration_type` is SERVER-RE-DERIVED from the final
   `booking_time` (NULL → `WALK_IN`, future → `PRE_REGISTERED`) — 清空预约时间转现场、
   补上未来时间转预约；类别与检查时间锚点跟随时点事实。
4. **患者身份修正走患者域**: the order snapshot is a COPY of the archive — a direct
   edit would be overwritten by the next snapshot refresh and diverge from the
   archive. The PUT NEVER touches identity fields; the edit UI's locked patient
   section carries a 「患者信息有误？去修正档案」 entry link, and archive corrections
   propagate back through the EXISTING `PATIENT_CHANGED` → snapshot-refresh wiring.
   The archive-correction PAGE is a separate patient-domain proposal (registered
   below as a follow-up pointer).
5. **留痕 = 审计列（v1）**: `update_by` / `update_time` only — no edit-log table, no
   mandatory 修改原因 (取消 keeps its reason). Recorded as YAGNI.

## Shared design

- **Kernel amendment operation (NO DDL)**: every column already exists
  (`booking_time` / `registration_type` / `room_id` / the us ext table). lumen-core
  gains an amendment service: full-replace of `exam_items` (each reference carries
  its modality token), `booking_time` (NULL allowed), `room_id`, the emergency flag —
  gated to `REGISTERED` (client-error refusal otherwise), run in ONE transaction.
  The capacity self-exclusion is CALLER-SIDE: the host's occupancy count query adds
  `.ne(order id)` (the kernel validator takes the caller-precomputed count — its
  signature is untouched; the create path's count dance already lives host-side).
  A same-slot re-save never refuses its own move. `accession_no` is NEVER re-issued (numbers are issued once —
  the issuer-port fail-fast posture); item changes do not touch the accession.
- **registration_type re-derivation**: server-owned at amend time from the final
  `booking_time` (mirrors the create-branch stamp; a client body value has no
  effect).
- **Room validation = host-side reuse**: the same exists/enabled/department check the
  create path runs (the us-order-exam-room validation read, fail-closed), then the
  amendment stamps `room_id`.
- **US surface**: `PUT /api/v1/us/orders/{id}` behind `us:order:update` — the F-node
  retired with the 登记 action left this perm seeded and unused; NO menu migration.
  Body = the create body minus the patient identity block. The ext block updates
  `us_registration_ext` 1:1 in the same service transaction. The response is the
  refreshed order view row (all view fields already exist).
- **UI = the workbench EDIT state (not a dialog)**: card tail / wide ops column gain
  修改 (edit glyph) beside 取消 (cancel glyph) — 修改 renders on REGISTERED only;
  the wide state's 修改 switches back to the compact state first. The resolve bar
  yields to the EDIT BANNER (identity summary + status/type chips + the 急诊 switch
  KEPT on the banner's right edge — its create-mode home — + 退出修改). Section 1
  renders LOCKED (grey spine + grey value boxes) with the fix-link entry; sections
  2/3 are the create form prefilled (竖排书脊 / 先室后时段 / split picker unchanged);
  the info hint band sits pinned above the foot (EDIT-MODE ADDITION — the create form
  removed its long hint, ruling 2026-11-24); the foot = 恢复原值 + 保存修改 with the
  registration audit stamp on the left. Refusals surface VERBATIM near their fields.
- **Editability gate client-side too**: the row actions render 修改 only on
  REGISTERED rows; a stale-state PUT refusal surfaces verbatim without altering the
  row.

## Stacking

- Applies AFTER `us-order-exam-room` (archived 2026-11-26; V57 + the room validation
  path + the station rooms directory are in place). **No new ledger version** — the
  change adds no column and no menu node.
- The booking slot dialog / slot-options surfaces are untouched (the edit reuses the
  same slot trigger + dialog for re-booking).

## Change registry

| Change | Stack | Scope |
|---|---|---|
| us-order-edit-sev | lumen-core + lumen-us | kernel amendment operation + host-side self-excluded occupancy count + `PUT /api/v1/us/orders/{id}` + ext update + REGISTERED gate |
| us-order-edit-web | lumen-web | workbench edit state (edit banner + locked section 1 + prefilled 2/3 + PUT submit) + card/wide 修改 entries + form-hint band |

## Spec touch map

- exam-workflow-kernel: ADDED — Order Amendment (the aggregate's edit operation)
- us-station: ADDED — Registration Order Amendment (the PUT surface + validation
  semantics)
- web-us-station: ADDED — Registration Order Edit Mode (entries + edit banner +
  locked/editable sections + submit semantics)

## Out of scope

- **Patient archive-correction page** (follow-up patient-domain proposal; this pair
  ships the entry link only — ruling 4).
- 无名氏占位档案补全 / wrong-archive rebinding & merge (patient-domain transactions).
- MWL update linkage (MWL push not live yet).
- Edit-log table / mandatory 修改原因 (audit columns only — ruling 5).
- Radiology/endo adoption (the kernel operation is department-neutral; each department
  service adopts it with its own proposal).
- Concurrent-edit detection (last-write-wins via the audit stamps — YAGNI).
