# Tasks: us-wide-table-fixed-widths-web

- [x] 1. Tests first (red)
  - [x] 1.1 `src/test/us-registration-page.test.tsx`: the wide-table width test asserts
        `width` + `minWidth` per data column at the comfortable values (patient 180
        unchanged; items 190, examRoom 120, status 96, accessionNo 140, registrar 110,
        examTime 150, reportDoc 110, reportTime 150, createTime 150, note 170) and the
        ops th asserts width+minWidth 76; the overflowX:auto assert stays.
- [x] 2. Implement (green)
  - [x] 2.1 `src/pages/us/registration/index.tsx` `WIDE_COLUMNS.head`: `{ width: X,
        minWidth: X }` per the proposal's width table; ops th joins width 76.
  - [x] 2.2 The caps ride up (items 172, examRoom 104, note 154) + the note title
        affordance; header comments carry the 2026-12-01 ruling.
  - [x] 2.3 The 工作台切换 toggle rides the head row RIGHT of the autorefresh switch
        in BOTH states (marginLeft 20 + 30px circle / fontSize 20 — the wide-gap
        metric ruling; edge straddle + gutter + head-row-left + pagination-foot all
        retired, user rulings 2026-12-01/02); red first (`expected '16px' to be
        '20px'`), green — full file 116/116, `pnpm build` green.
- [x] 3. Verify
  - [x] 3.1 Page test file green (red first at `items: expected '' to be '190px'`;
        green at 113/113 after the parallel-session seam fix — the describe's missing
        `listSlotOptions` mock errored every openWide test before any assertion), and
        the old items-cap test synced to 172. `pnpm build` (tsc) green.
  - [x] 3.2 User visual confirm (confirmed 2026-12-02 "就这样" through the full
        session's iterations) → archive `--skip-specs` + manual § Order List prose
        sync (min-widths → fixed width+minWidth floors — DONE, both spots amended).
- [x] 4. The number-cluster merge (user ask 2026-12-02 second pass: 就诊卡号/住院号/
      床位号 合并一列 — 表头 就诊卡号/住院号，第一行 就诊卡号，第二行 住院号——床位号)
  - [x] 4.1 Tests first (red — 7 failures across headers / merged cell / popover
        order / rehydrate / flat-map / reset / widths; the batch-3 permutation
        fixtures synced in the same pass): header trio → 就诊卡号/住院号; the
        number-cells test reads the merged two-line cell (李四 = 2 lines
        `M0001120002` + `ZY20261126001——12 床`; 张三 = 1 line, the absent line
        renders nothing); EIS_WIDTHS cardNo → 240 with admissionNumber/bedNumber
        retired; DEFAULT_HEAD/DEFAULT_ORDER shrink.
  - [x] 4.2 Implement (green): `WIDE_COLUMNS` trio → ONE entry keyed `cardNo`
        (label 就诊卡号/住院号, FIXED 240 — the admission——bed nowrap pair sets
        the floor; stored permutations migrate free: stale keys filter out of
        `normalizeOrder`, cardNo keeps its slot); `wideCellStyle` drops the two
        cases; `wideCellContent` case `cardNo` renders the two-line node (present
        parts joined ——, absent line renders nothing — the no-em-dash-filler
        ruling; 影像号/patId stays its own column). Full file 116/116, `pnpm
        build` green.
  - [x] 4.3 User visual confirm (rides 3.2's archive — confirmed 2026-12-02 "就这样").
- [x] 5. The 2026-12-02 second pass (user ask: 顺序调整 + 检查项目加宽/悬停提示 +
      状态线 6px + 首列间距加大)
  - [x] 5.1 Tests first (red — 13 failures: header order / stripe width / popover
        permutations / widths / tooltip): the header list + DEFAULT_HEAD/
        DEFAULT_ORDER + EIS_DEFAULT_ORDER + every batch-3 permutation literal move
        to the new order (检查项目 after 检查号; 影像号 precedes 就诊卡号/住院号;
        报告时间 precedes 报告医生; the apply trio closes reversed 申请时间→申请
        医生→申请科室); EIS_WIDTHS items 280; the stripe asserts 6px + the first
        cell's 16px paddingLeft; the cap test becomes the all-items Tooltip test
        (李四 carries 泌尿系彩超/门静脉彩超/甲状腺彩超 in BOTH fixtures — the
        joined cell clips, the hover portal lists every item one per line, the
        native title retires).
  - [x] 5.2 Implement (green): WIDE_COLUMNS reordered + items 280; the items cell
        wraps an AntD Tooltip (one div per item name) around the 262-capped
        ellipsis span; the wide stripe span 3 → 6px; the idx-0 td gains
        paddingLeft 16 (6px stripe + 10px roomier gap — the 8px/5px pair retires).
        Stored column permutations survive untouched (prefs are keyed, not
        positional). Full file 116/116, `pnpm build` green.
  - [x] 5.3 User visual confirm (rides 3.2's archive — confirmed 2026-12-02 "就这样").
- [x] 6. The 2026-12-02 third pass (user asks: 卡号列 220 + `/` 分隔 + 床 suffix +
      第二行患者列字体色 + 再排序 + 取消弹框加大 + 抽屉标题去重)
  - [x] 6.1 Tests first (red — 12 failures): header order (影像号 after 状态,
        就诊卡号/住院号 after 检查项目); DEFAULT_HEAD/DEFAULT_ORDER/
        EIS_DEFAULT_ORDER + the DEFAULT-derived permutation literals move with
        it (the stored-seed append sets are order-stable — no edits); EIS_WIDTHS
        cardNo 220; the number test pins line 1 mono + line 2
        `ZY20261126001/12床` at 16px tertiary non-mono (fixture bed `12 床` →
        `12` exercises the suffix); the drawer test pins the banner's identity
        unit retired in the drawer host (chip + 急 keep riding); a new test pins
        the cancel modal's 4-row textarea.
  - [x] 6.2 Implement (green): WIDE_COLUMNS reordered + cardNo 220;
        wideCellStyle cardNo leaves the mono group (td nowrap secondary ink,
        mono rides line 1's div); wideCellContent cardNo joins with `/`, appends
        the 床 suffix to a bare bed value (a stored 床-ending value rides
        verbatim), line 2 styled 16px/tertiary/2px rhythm (the patient line-2
        grammar); the cancel TextArea rows 2 → 4 (modal height rides it);
        RegistrationEditForm gains the optional `inDrawer` prop — the drawer
        host passes it and the banner's icon + 修改登记单 + accession unit
        retires there (the compact bench host keeps the full banner — its
        banner IS the title). Full file 117/117, `pnpm build` green.
  - [x] 6.3 User visual confirm (rides 3.2's archive — confirmed 2026-12-02 "就这样").
- [x] 7. The storage-key bump to v2 (user re-ask ×3: 就诊卡号/住院号 after 检查
      项目 — the code default WAS there; a v1 record's remembered slots masked
      the re-ruled order on the user's screen)
  - [x] 7.1 Tests first (red — 8): the stored-prefs fixtures move to
        `us-registration.columns.v2`; a new test pins a stale v1 record under
        the OLD key degrading to the defaults (and staying inert chrome — the
        first write lands v2).
  - [x] 7.2 Implement (green): `COLUMNS_KEY` → `us-registration.columns.v2` with
        the bump convention comment (bump per dev-stage default-order re-rule;
        stable across releases so real users' arrangements survive). Full file
        118/118, `pnpm build` green.
  - [x] 7.3 User visual confirm on plain refresh (confirmed 2026-12-02 "就这样").
- [x] 8. The 2026-12-02 fourth pass (mid-turn asks: cardNo 200 + 检查时间 after
      检查号 + 检查号/影像号 居中)
  - [x] 8.1 Tests first (red — 11): EIS_WIDTHS cardNo 200; the header/consts/
        permutation literals slot examTime right after accessionNo (the exam
        chronology room → number → time → items); the centered-four test
        becomes the centered-SIX test (检查号/影像号 body cells center, 检查
        项目/就诊卡号/住院号 stay left).
  - [x] 8.2 Implement (green): WIDE_COLUMNS examTime re-slotted + cardNo 200;
        wideCellStyle groups examTime/accessionNo/patId as the centered mono
        family (center + mono + nowrap; applyTime stays the left mono stamp).
        Full file 118/118, `pnpm build` green.
  - [x] 8.3 User visual confirm (rides 3.2's archive — confirmed 2026-12-02 "就这样").
- [x] 9. The ledger-mono unification (user ask 2026-12-02: 统一字体样式，注意一行
      和二行的字体样式区别)
  - [x] 9.1 Tests first (red — 1): the two-time-columns test pins BOTH 登记时间
        and 检查时间 td fontFamily = monospace (the cardNo line-1 mono / line-2
        default distinction rides untouched).
  - [x] 9.2 Implement (green): `createTime` leaves the examRoom group and joins
        the centered mono family (examTime/createTime/accessionNo/patId —
        center + mono + nowrap; 检查室 stays the lone non-mono centered cell).
        Full file 118/118, `pnpm build` green.
  - [x] 9.3 User visual confirm (rides 3.2's archive — confirmed 2026-12-02 "就这样").
- [x] 10. The 2026-12-02 fifth pass (user asks: 申请时间居中 + the 诊断 rename +
      workspace junk)
  - [x] 10.1 申请时间 joins the centered mono family (red first: the centered-six
        test becomes the centered-SEVEN test; green — 118/118, `pnpm build` green).
  - [x] 10.2 The 诊断 rename (user ruling: the worklist menu title is 诊断, renamed
        for the menu-name uniformity; the live DB row was renamed by hand
        2026-12-01) — ledger-carried by the new `V61__us_worklist_menu_title_rename.sql`
        (content-guarded by component + OLD title, idempotent no-op on the live DB;
      a fresh install converges via the V58 seed → V61 rename); the backend seed
        tests expect 诊断 (UsWorklistMenuSeedTests title assertion + prose,
        UsMenuSeedTests prose) — lumen-us suite 122/122 (the pre-existing drift
        failure GONE); the frontend mock title + the worklist error message + prose
        follow (26/26 affected tests, build green).
  - [x] 10.3 Workspace junk: the four `*.remote.bak` env backups gitignored (root
        `.gitignore`) — kept ON DISK deliberately: they hold the remote-target env
        values and are the only copy; they leave git status.
- [x] 11. The default-font TRIAL, now SETTLED (user ask 2026-12-02: 先全部换默认
      试试 — verdict received "就这样" — the mono ledger grammar is RETIRED in the
      wide table and may return only by a NEW user ask).
  - [x] 11.1 Tests first (red — 2): the two-time-columns + the number-cell line-1
        asserts flip monospace → ''.
  - [x] 11.2 Implement (green): the wide stamp family (examRoom/examTime/
        createTime/accessionNo/patId/applyTime) merges into ONE centered default-
        font group (the duplicate examRoom case retired); the cardNo line-1 div
        drops its mono. The query inputs / compact card / picker mono stay (out
        of the table-cell scope). Full file 118/118, `pnpm build` green.
