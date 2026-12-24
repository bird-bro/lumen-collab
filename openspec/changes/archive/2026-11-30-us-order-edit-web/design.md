# Design: us-order-edit-web

> Shared decisions and the five user rulings (2026-11-27) live in
> `openspec/coordination/us-order-edit.md`. This file records the frontend-side how.
> UI authority: `docs/prototypes/us-order-edit.html`.

## D1 — One page state machine, no dialog

The registration page gains a third form mode beside create: `edit` (the workbench
form is the editor). `mode` today is the rail toggle (compact/wide); the edit state
is a FORM-level mode riding the compact state — entering edit from the wide state
first switches the rail to compact. The order being edited rides a state slot
(`editingOrder: RegistrationOrderRow | null`); create mode = null. 退出修改 /
success / cancel-path navigation all clear it.

## D2 — Entry points

- Compact card head tail: `修改` (EditOutlined-family edit glyph) then the existing
  `取消` (cancel glyph) — 修改 renders only when `row.status === 'REGISTERED'` AND
  `hasPerm('us:order:update')`; the cancelled row's em-dash / non-live empty tail
  behavior unchanged.
- Wide ops column: 修改 prepended before 取消 in the actions shell (the
  ConsoleTable invariants — the ops column stays the actions/onRefresh shell), same
  status + perm gates. Clicking it sets the editing order AND flips the rail to
  compact.

## D3 — Edit banner replaces the resolve bar

When `editingOrder != null`, the resolve bar (键型 seg + 键值 + 查询 + matched chip)
renders as the EDIT BANNER instead: edit-glyph chip + 正在修改登记单 + accession
(mono) + `name · gender · age · source` + the status chip + the category chip
(`registrationType` → 预约单/现场单) + spacer + the 急诊 switch (MOVED VISUALLY NOT
LOGICALLY — the same `emg` state the resolve bar owns in create mode, alarm-red
styling preserved) + 退出修改. The banner carries NO lookup affordances — identity
is reported, not resolved.

## D4 — Section 1 locked + the archive entry

Section 1 renders the spine grey (locked variant) and every field as a read-only
value box over the REAL field set (就诊卡号/姓名/性别+来源 pair/年龄三段/出生日期/
复合证件/住院床号/身高体重/手机号 — the row snapshot's values, mirrored from the
create layout). The lock note carries 「患者信息有误？去修正档案 →」: clicking
surfaces a message that the archive-correction page is pending its proposal (the
link is the follow-up proposal's anchor — ruling 4); the note explains the
snapshot-refresh propagation. NO identity field binds into the amend form.

## D5 — Sections 2/3 prefilled, chrome unchanged

The create form's components load the order's values: the apply trio + 临床诊断 +
妊娠 (female rows only, gender from the snapshot); section 3's room select + slot
trigger (booking parsed from `bookingTime` → the `{date, slot, end}` shape the
dialog produces), items (the row's structured items with modality tokens into the
picked table), the split picker + seek row + dashed 添加项目 + summary dock +
常用项目 rail all behave exactly as in create mode. The slot dialog, the slot
options read, and the rooms read are REUSED untouched. The × clear affordance +
restore path drive the banner chip flip live (D3).

## D6 — Submit, refusals, exit

- `amendOrder(id, body)` — new additive export in `src/api/us-orders.ts` (PUT,
  the identity-less `RegistrationAmendRequest` shape; typed from the us-station
  delta). The picker refuses an empty picked list CLIENT-SIDE, so the body always
  carries non-empty items — the backend's slot-dance-first preemption (a
  items-empty + booking set body hits 该检查类型未开通预登记 before 检查项目不能为空,
  the create path's own ordering) is unreachable from this UI.
- 保存修改 posts; ApiError messages render verbatim: slot-family refusals near the
  booking trigger (the create form's refusal home), room refusals near the room
  select, 检查项目不能为空 near the picked table, 仅已登记状态可修改 as a
  stale-state message (the list refreshes; the row keeps its truth).
- Success: exit the edit state → reset to create mode → refresh the rail + meter
  (the row now carries the re-derived category; the card anchor follows the
  existing Card Rail Anchor Semantics requirement).
- 恢复原值 re-applies the loaded order's values to the editable sections (edit
  state stays open); 退出修改 closes without posting.

## D7 — Edit-state chrome

The info hint band (the console-shell hint chip family, info blue) sits pinned
above the foot, EDIT-MODE ONLY: the four save semantics (slot re-validation /
清约转现场 / 补约转预约 / 检查号不因改单变化 / items rewrite immediately). The foot
gains the left audit stamp (登记 createTime · createBy + the update-stamp note) in
edit mode only; the buttons swap 重置/提交登记 → 恢复原值/保存修改 (same right
alignment).

## D8 — Explicitly out of scope

- Patient identity editing (ruling 4 — locked section + inert archive link only).
- MWL linkage; edit-log UI; radiology/endo adoption.
- The archive-correction page itself (patient-domain proposal).
