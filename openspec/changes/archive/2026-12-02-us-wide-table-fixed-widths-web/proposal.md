# us-wide-table-fixed-widths-web

## Why

The registration desk ruling 2026-12-01: the `/us/registration` wide table may keep a
HORIZONTAL SCROLLBAR — stop compressing the columns to fit the viewport (the felt
complaint: "不要一直压缩页面"). More columns are coming (report-workflow fields hold
their slots already), so every data column needs a comfortable FIXED width (width +
minWidth together) and the horizontal scroll becomes the release valve: when the sum of
the widths exceeds the viewport the table overflows and scrolls; when the viewport fits,
the columns may still stretch to fill. The landed min-width-only floors (70–120) let
auto-layout squeeze every column toward its floor — the squeeze the user rejects.

## What Changes

- **Stack: lumen-web only** (2 files; no backend files, no API contract change — the
  other stack has no files in Scope):
  - `src/pages/us/registration/index.tsx`
    1. `WIDE_COLUMNS.head`: every data column moves from `{ minWidth: X }` to
       `{ width: X, minWidth: X }` at comfortable values (patient stays the fixed 180 —
       the 2026-12-01 RCP pinned-info ruling is untouched; ops joins width+minWidth 76).
       Widths: items 190, examRoom 120, status 96, accessionNo 140, registrar 110,
       examTime 150, reportDoc 110, reportTime 150, createTime 150, note 170.
    2. The ellipsis caps ride the columns up (they only clip pathological content, not
       the viewport): items span cap 150 → 172, examRoom span cap 88 → 104, note td cap
       130 → 154; the note cell gains the title affordance the items/examRoom cells
       already carry (an ellipsized diagnosis was otherwise unreachable).
    3. Header comments carry the 2026-12-01 ruling (scroll is the release valve; more
       fields coming).
    4. The 工作台切换 toggle rides the head row RIGHT of the autorefresh switch in
       BOTH states (user ruling 2026-12-02 final pass): a 30px circle button
       (fontSize 20 glyph) with a deliberately wide gap (marginLeft 20 — the row's
       other gaps are 5) so the switch and the mode anchor read as two clusters.
       Inline, never absolute — no card-edge protrusion, no `.ant-layout-content`
       horizontal scrollbar.
       Supersession trail: the compact edge straddle (`right: -17`) scrolled the
       Content horizontally in the wide state (the rail is the row's last element;
       Content padding is only 5), the 17px reserved-gutter trial read as a dead
       band (rejected), the head-row LEFT-of-switch inline trial was rejected
       (这里不合适), and the pagination-foot anchor was rejected (不明显).
    5. The number-cluster merge (user ask 2026-12-02 second pass): 就诊卡号/住院号/
       床位号 fold into ONE two-line column — header 就诊卡号/住院号; cell line 1 =
       cardNo, line 2 = admissionNumber——bedNumber (present parts joined with the
       full-width dash; an absent line renders NOTHING — the no-em-dash-filler
       ruling) — at the FIXED 240 (the admission——bed nowrap pair sets the floor;
       net −175px against the retired 160+155+100 trio). The column key stays
       `cardNo` so a stored column permutation migrates free (the stale
       admissionNumber/bedNumber keys filter out of `normalizeOrder`; cardNo
       keeps its slot). 影像号 (patId) stays its own column.
    6. The 2026-12-02 second-pass rulings (same-day follow-up):
       a. Column order: 患者/状态/登记时间/检查室/检查号 → 检查项目 → 检查时间 →
          检查医生 → 影像号 → 就诊卡号/住院号 → 报告时间 → 报告医生 → 临床诊断 →
          申请时间 → 申请医生 → 申请科室. Stored permutations survive untouched
          (the prefs are keyed, not positional).
       b. 检查项目 widens 220 → 280 (cell cap 202 → 262) and the hover affordance
          becomes an AntD Tooltip listing EVERY exam item one per line — the
          native `title` retires (no double bubble).
       c. The wide row stripe thickens 3 → 6px and the first cell's left padding
          rises 8 → 16px (6px stripe + a roomier 10px gap).
    7. The 2026-12-02 third-pass rulings (same-day follow-ups):
       a. Column order again: 影像号 right after 状态; 就诊卡号/住院号 right
          after 检查项目 (everything else as in item 6a). Stored permutations
          still survive (keyed prefs).
       b. The merged number column: width → 200 (the 240 merge floor, then 220,
          settled 200 same-day); the line-2 separator `——`
          → `/`; a bare bed value gains the 床 suffix (12 → 12床; a stored
          床-ending value rides verbatim); line 1 keeps the mono stamp family,
          line 2 reads the PATIENT line-2 grammar (16px tertiary ink, default
          font, the 2px rhythm margin).
       c. The cancel-reason modal: the TextArea rows 2 → 4 (the modal height
          rides the input).
       d. The edit drawer de-dup: RegistrationEditForm gains an optional
          `inDrawer` prop — the drawer host passes it and the banner's icon +
          修改登记单 + accession unit retires (the drawer header paints exactly
          those facts); the compact bench host keeps the full banner.
       e. The storage key bumps to `us-registration.columns.v2` — v1 records'
          remembered slots masked the re-ruled order on the user's screen; the
          bump degrades stale dev artifacts to the defaults (bump per dev-stage
          default-order re-rule; stable across releases).
       f. Fourth pass (mid-turn): 检查时间 slots right after 检查号 (the exam
          chronology room → number → time → items); 检查号/影像号 join the
          centered family (body cells center alongside 检查室/状态/检查时间/
          登记时间).
  - `src/test/us-registration-page.test.tsx`
    - The EIS_MIN_WIDTHS test asserts BOTH `width` and `minWidth` per data column at the
      new values (the patient 180 test above it already pins the double form) and the
      ops th asserts width+minWidth 76; the overflowX:auto assert stays.
- **Spec sync**: `web-us-station` § Order List prose says "data columns carry
  min-widths — never squeeze-to-fit" — the scenario still holds verbatim under the
  fixed widths; the prose is amended by hand at archive (min-widths → fixed
  width+minWidth floors), the us-wide-band-collapse-web precedent (no delta specs).

## Impact

- No API change, no schema change, no new page — an existing-page edit (prototype skip).
- At 1920 the table fits with stretch; narrower viewports scroll horizontally with the
  patient column pinned left and ops pinned right (both landed 2026-12-01) unchanged.
- Archive deferred to the user visual confirm; parallel dirty-workspace commit discipline
  applies (explicit path adds only).
