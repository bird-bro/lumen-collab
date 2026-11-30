# web-us-station Delta

## ADDED Requirements

### Requirement: Registration Order Edit Mode

The registration workbench SHALL open an EDIT state for a `REGISTERED` order — the
right-hand workbench form re-entering prefilled, NEVER a dialog: the compact card's
head tail and the wide table's ops column SHALL gain 修改 (the edit glyph, gated
`us:order:update`, rendered beside the existing 取消 cancel glyph ONLY on
`REGISTERED` rows; non-live rows keep their current empty/existing tails), and the
wide state's 修改 SHALL switch back to the compact state before entering the edit.
The resolve bar SHALL yield to the EDIT BANNER: the order identity summary (accession
+ name + gender·age + source), the status chip, the category chip, the 急诊 switch
KEPT on the banner's right edge (its create-mode home, alarm-red styling), and the
退出修改 exit. Section 1 患者信息 SHALL render LOCKED (grey spine + read-only value
boxes over the real field set) with a lock note carrying 「患者信息有误？去修正档案
→」 — the entry to the patient-archive-correction page is INERT until that proposal
lands its route (the note explains: archive corrections propagate back through the
patient outbox snapshot refresh; the order PUT never writes identity). Sections 2/3
SHALL be the create form prefilled from the order (items with modality tokens, room,
booking time, emergency flag, ext block) with the established chrome unchanged
(竖排书脊 / 先室后时段 room+booking row / split picker + seek row + dashed 添加项目 /
bottom summary dock / 常用项目 rail). Submitting SHALL post `PUT /api/v1/us/orders/{id}`
via a new `amendOrder` client function (additive in `src/api/us-orders.ts`, the
identity-less amend body) and SHALL surface backend refusals VERBATIM near their
fields (the slot family near the booking trigger, 检查室不能为空/检查室不存在或未启用
near the room select, 仅已登记状态可修改 as a stale-state message without altering
the row); 恢复原值 SHALL reset the editable sections to the loaded order's values;
success SHALL exit the edit state, reset the workbench to create mode, and refresh
the list (the row then shows the re-derived category and current facts). An info
hint band SHALL sit pinned above the foot (the EDIT-MODE addition — the create form
keeps its removed-hint posture): slot re-validation, 清约转现场 / 补约转预约,
检查号不因改单变化, item changes rewrite immediately.

#### Scenario: The 修改 entries open the edit state

- **WHEN** the operator clicks 修改 on a `REGISTERED` card (compact state) or wide
  row (the page switches to compact first)
- **THEN** the workbench enters the edit state: the edit banner replaces the resolve
  bar (identity summary + status chip + category chip + 急诊 switch right edge +
  退出修改), section 1 renders locked grey, sections 2/3 render prefilled from the
  order
- **WHEN** the operator looks for 修改 on a 检查中/诊断中/已完成/已打印/已取消 row
- **THEN** none renders — only 取消 on the still-live states, per the status gate

#### Scenario: The edit banner flips the category chip live

- **WHEN** the operator clears the booking via the slot trigger's × affordance (or
  restores one via the trigger + dialog)
- **THEN** the banner's category chip flips 预约单↔现场单 immediately (the
  server re-derives on save — the chip is the operator's preview), and the hint band
  explains the conversion

#### Scenario: The patient section is locked with the archive entry

- **WHEN** the edit state renders section 1
- **THEN** every patient field renders read-only (grey value boxes, no inputs), the
  lock note carries the 修正档案 entry link, and clicking it surfaces the pending
  archive-page message (the route arrives with the patient-archive-correction
  proposal) — no identity field is editable and no identity key rides the PUT body

#### Scenario: Submit posts the amendment and refusals land near their fields

- **WHEN** the operator submits a valid amendment
- **THEN** the PUT body carries items-with-tokens, roomId, bookingTime (nullable),
  emgFlag, and the ext block IN FULL (never omitted — the server treats an absent
  block as no-op) — and nothing else
- **WHEN** the backend refuses (该时段已满 / 不在开台时间窗内 / 预登记时间不能早于
  当前时间 / 该检查类型未开通预登记 / 检查室不能为空 / 检查室不存在或未启用 /
  检查项目不能为空 / 仅已登记状态可修改)
- **THEN** the refusal message renders verbatim near its field and the form keeps
  the edit state
- **WHEN** the PUT succeeds
- **THEN** the edit state exits, the workbench resets to create mode, the list
  refreshes, and the amended row shows the re-derived category and current facts

#### Scenario: 恢复原值 and 退出修改

- **WHEN** the operator clicks 恢复原值
- **THEN** the editable sections reset to the loaded order's values (the edit state
  stays open)
- **WHEN** the operator clicks 退出修改
- **THEN** the edit state closes without posting and the workbench returns to create
  mode

#### Scenario: Perms gate the affordances

- **WHEN** the user lacks `us:order:update`
- **THEN** no 修改 entry renders anywhere and the edit state is unreachable
