# patient-archive-page-sync

## Why

User ruling 2026-12-03: the `/system/patients` list style is WRONG — it must ride the
`/us/worklist` list style, for project-level uniformity (项目级统一). The station pages
(registration wide table → worklist mirror) settled the project's list grammar over the
last weeks: the two-line RCP patient cell, the RCP status pills (black text + pastel
`*BgHover` fill + solid hue hairline), default fonts everywhere, and the `us-otable`
chrome (sticky opaque-composite header / injected row-hover fill / fixed width+minWidth
columns with the horizontal scrollbar as the release valve / 6px state stripe). The
archive list still renders the pre-station console look — three skinny identity columns
with a bold name, mono 16px digits (the audit-echo grammar), AntD colored `Tag`s —
which now reads as the outlier.

The user review of the restyled page then surfaced TWO live defects on the same surface
(same change, follow-up section below):
1. 性别·年龄 renders 未知 with no age — the archive `gender` column stores the dict-1004
   CODE (100401 男 / 100402 女 / 100403 未知 — the data spec's wire token, the worklist
   snapshot's convention) while the page mapped the stale wire ints 0/1/2 (the old page
   carried the same latent bug); `birth_date` is NULL on every live archive, so the age
   segment is honestly absent.
2. The 操作 column renders NO button for anyone — the correction-sev design gated the
   write endpoints on `patient:archive:update` (design D2) while its no-F non-goal left
   that perm UNGRANTABLE: no menu row carries it and lumen keeps the explicit role_menu
   model with no wildcard admin (the V15 header ruling) — the 修正档案 button was
   invisible to every role and the PUT answered A0301. A design hole, now closed the
   V15 way.

## What Changes

- **Stack: lumen-web + lumen-sev (lumen-system data seed)** — 2 web files + 2 sev files;
  no API contract change (the perm string already exists on the controller):
  - `src/pages/system/patients/index.tsx`
    1. The list swaps `ConsoleTable` for the station table grammar (the worklist
       `us-otable` mirror, D5 — duplicated, never imported; class `pt-otable`): sticky
       opaque-composite header, injected row-hover fill (`colorPrimaryBg`), `tableLayout
       fixed` + `width max-content` / `minWidth 100%` inside the clipping list card
       (h-scroll = the release valve, the console fill mode preserved), th centered
       weight-500 secondary ink on `colorFillQuaternary`, td `9px 8px` cells on
       `colorFillSecondary` hairlines. The console page chrome stays —
       `ConsolePage` / `ConsoleToolRow` / `ConsolePagination` untouched.
    2. 姓名/性别/年龄 fold into ONE two-line patient cell (the RCP UserInfoColumn
       mirror, the worklist patient grammar): L1 = name 20px / weight 500 / ellipsis +
       native title; L2 = 性别·年龄 16px / weight 500 / default ink. The column rides
       the fixed 220 and pins LEFT (head z3 over the sticky-top siblings + sticky-first
       body + divider shadow), with the 6px state stripe riding the first cell
       (PROVISIONAL → warning hue, else primary hue) and the left padding rising to 16.
    3. 证件号/联系电话/更新时间 join the number/stamp families: centered + nowrap +
       secondary ink at the DEFAULT font (the mono audit family retires); 更新时间
       stamps through the dayjs `formatStamp` mirror (`YYYY-MM-DD HH:mm`, em-dash).
    4. 档案状态 retires the AntD `Tag` for the RCP status pill (black text + pastel
       `*BgHover` fill + solid hue hairline + `6px 12px` pill, `data-status-hue`
       probe): PROVISIONAL → amber, else → blue; centered column.
    5. 操作 rides the sticky-RIGHT pinned cell (120, divider shadow); the refresh
       glyph STAYS in the ops header (the console idiom preserved verbatim —
       aria-label 刷新列表); the perm gate (`patient:archive:update`) unchanged.
    6. Empty state = the plain tertiary centered row 暂无患者档案 (the station
       idiom), replacing the AntD empty.
    7. FOLLOW-UP (the review defect 1): the page fetches dict 1004 (id-anchored, the
       worklist mirror; a failed fetch degrades to the 未知 fallback + one error
       message) and resolves the L2 gender word through it (null/0/unmapped → 未知,
       never the raw number); the correction drawer's 性别 radio rides the dict codes
       verbatim (value = the stored code, label = the dict text — the stale 0/1/2
       ints retire; a null gender pre-selects 未知 = 100403); the stale
       `GENDER_WORDS` map deletes.
    8. FOLLOW-UP (the review ruling 2026-12-03 与其他抽屉页统一): the correction
       drawer joins the house drawer rulings verbatim — the `Form layout="vertical"`
       instance (the hand-rolled 74px left-label grid retires), the footer save
       button (the in-body flex row retires), and the bottom sticky cluster: the
       建档/最近修正 facts strip moves to the 2026-11-24 pinned slot above the
       footer with the save refusal riding above it; the PATIENT_CHANGED outbox
       hint DELETES (user ruling 删除不需要).
    9. FOLLOW-UP (the review rulings 2026-12-03, the same session's second pass):
       a. The row stripe is OFF — every row shares one hue on this list, the line
          carried no data (user ruling 左侧蓝色线条不需要), superseding the stripe
          mirror in item 2; the patient pin and the RCP pill stay.
       b. **没有数据不要显示 — PROJECT RULE** (user ruling, standing): absent
          values render BLANK — never an em-dash filler, never a placeholder
          word (未知 for a null gender retires alongside); recorded for every
          future list/cell/element.
       c. The column set re-ruled: 出生日期 rides its OWN centered stamp column
          (the stored date, the computed age stays in the patient cell's
          identity line); 证件号/联系电话 retire from the list (user ruling
          不要显示).
  - `src/api/patients.ts` — the `gender` type comment states the truth: the dict-1004
    CODE is the wire token (the stale "0/1/2 dict wire ints" claim deletes).
  - `src/test/patient-archive-page.test.tsx`
    - The mono-cell probe flips to the station probes: the two-line patient cell (L1
      name 20px/500 + the `女 · 38岁` L2 at 16px/500), the 6px stripe bar, the pill's
      `data-status-hue` (blue 已建档 + amber 预建档 via a PROVISIONAL fixture row), the
      centered/nowrap number family, and the fill-mode card (`data-list-card`, overflow
      hidden + inner h-scroll). The fixture gender rides the dict code (100402 女) and
      the drawer post asserts `gender: 100402`; the dict api seam mocks dict 1004 (the
      cache invalidates per suite, the worklist guard). Behavior tests verbatim.
  - `lumen-system/src/main/resources/db/migration/V61__patient_archive_button_perm.sql`
    - FOLLOW-UP (the review defect 2): ONE F button node 修正档案
      (`patient:archive:update`) under the 患者档案 page (anchored on the page perms
      contract, never an id) + the role-1 auto-grant (the V28 statement shape) — the
      V15 F-node idiom closing the correction-sev deadlock; content-anchored
      NOT EXISTS, re-runs converge.
  - `lumen-system/src/test/java/org/birdbro/lumen/manage/PatientArchiveButtonPermSeedTests.java`
    - The seed proof (the PatientArchiveMenuSeedTests discipline): the F node hangs
      under the page with the ruled payload, the admin role owns it, and re-executing
      the seed statements is a row-count no-op.
- **Spec sync (hand-amended at archive, no delta specs — the
  us-wide-table-fixed-widths-web precedent)**: `web-patient-archive` § Patient Archive
  Page prose (the flat column set, the mono audit family, the stale 查询/重置 +
  source-tag lines) AND `patient-archive` § Patient Archive Menu Seed (the "NO F button
  nodes" sentence — the V61 F node supersedes it; 修正 rides the seeded button node).

## Impact

- No API/schema change beyond the data seed; no new page — an existing-page edit
  (prototype skip).
- The list becomes the station grammar's third mirror (registration → worklist →
  patients archive); sibling console pages may ride the same treatment on later asks —
  out of scope here.
- Deployment order: the V61 seed (Flyway, applied on the next lumen-system boot — the
  shared dev DB already carries it via the test run) BEFORE the web build; operators
  re-login so the session perms pick up the granted button node.
- Archive deferred to the user visual confirm; parallel dirty-workspace commit
  discipline applies (explicit path adds only).
