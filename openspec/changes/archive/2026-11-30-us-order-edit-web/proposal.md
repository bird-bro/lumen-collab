# Proposal: us-order-edit-web

> Cross-stack feature `us-order-edit` — frontend half. The backend half is
> `us-order-edit-sev`; shared decisions and the five user rulings (2026-11-27) live
> in `openspec/coordination/us-order-edit.md`. UI authority:
> `docs/prototypes/us-order-edit.html` (approved 2026-11-27; layout aligned 1:1 with
> the current `us/registration/index.tsx`).

## Why

The registration workbench has no way to correct a live order — desk exceptions
(booked patient arrives early, reschedule requests, item add/remove, mistyped ext
fields) force cancel + recreate. The backend amendment (`PUT /api/v1/us/orders/{id}`,
`us:order:update` — the F-node retired with the 登记 action left this perm seeded)
needs its edit surface.

## What Changes

- **The workbench gains an EDIT state — not a dialog**: 卡片头尾 and the wide table's
  ops column gain 修改 (edit glyph, beside the existing 取消 cancel glyph), rendered
  on `REGISTERED` rows only (`us:order:update` gated). The wide state's 修改 switches
  back to the compact state first — the workbench form IS the editor.
- **The resolve bar yields to the EDIT BANNER**: identity summary (accession + name +
  gender·age + source), the status chip and the category chip (which LIVE-flips
  预约单↔现场单 as the booking is cleared/restored — ruling 3 made visible), the 急诊
  switch KEPT on the banner's right edge (its create-mode home), and 退出修改.
- **Section 1 患者信息 renders LOCKED**: grey spine + grey value boxes (the real
  field set: 就诊卡号/姓名/性别+来源/年龄/出生日期/复合证件/住院床号/身高体重/手机号)
  with the lock note carrying 「患者信息有误？去修正档案 →」 — the entry link to the
  future patient-archive-correction page (ruling 4; inert until that proposal lands
  its route, the hint text explains the snapshot-refresh propagation).
- **Sections 2/3 = the create form prefilled** (竖排书脊 / 先室后时段 / 拆分式选项目
  unchanged): the order's items (with modality tokens), room, booking time, emergency
  flag, and ext block load for editing; item add/remove reuses the split picker and
  the seek row; re-booking reuses the slot trigger + dialog.
- **Submit = `PUT`**: 保存修改 posts the amendment (identity-less body) and surfaces
  backend refusals VERBATIM near their fields (slot family near the booking trigger,
  room refusals near the room select, 仅已登记状态可修改 as a stale-state message);
  success exits the edit state, resets to create mode, and refreshes the list (the
  row shows the re-derived category and the current facts). 恢复原值 resets the form
  to the loaded order's values.
- **An info hint band sits pinned above the foot** (EDIT-MODE ADDITION — the create
  form removed its long hint, 2026-11-24): the save semantics (slot re-validation,
  清约转现场/补约转预约, 检查号不因改单变化, items rewrite immediately).

## Capabilities

### New Capabilities

(none — new requirement inside the existing web-us-station capability)

### Modified Capabilities

- `web-us-station`: ADDED requirement **Registration Order Edit Mode** — the 修改
  entries (card tail + wide ops), the edit banner, the locked patient section with
  the archive-correction entry, the prefilled editable sections, the PUT submit +
  verbatim refusals, the live category flip, and the edit-state chrome (hint band,
  foot pair).
