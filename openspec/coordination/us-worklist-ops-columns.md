# us-worklist-ops-columns — US 宽表列手术 + 诊断页操作列 RCP 化

> Coordination parent for the 2026-12-02 user ask stream (3 asks, one feature):
> ① `/us/worklist` ops column mirrors the RCP diagnose grammar (诊断/影像 visible,
> 申请单/下载影像 collapsed); ② 检查类型/检查部位 columns before 检查项目 on BOTH
> US wide tables; ③ 申请医生+申请科室 merged into ONE two-line column.

## Change registry

| Stack | Change | Scope |
|:--|:--|:--|
| lumen-sev | `us-order-type-body-projection` | RegistrationOrderView += examType/examBody; lumen-system setting internal batch endpoint; lumen-us catalog join |
| lumen-web | `us-worklist-ops-columns-web` | ops column RCP grammar + 申请单 modal + type/body columns + apply merge (registration + worklist) |

Deployment order: **backend first** (the web columns build against the REAL
projected rows — no mock layer). Archive gate: both changes' verify.md = PASS,
then batch-archive.

## Decisions

- **AD-1 检查类型/检查部位 = 后端投影** (user ruling 2026-12-02, chose 后端投影 over
  the frontend catalog map): the order READ carries the resolved display values —
  the frontend consumes row facts, never joins the item catalog client-side.
- **AD-2 Projection seam = the registrarName precedent** (us-order-registrar-column):
  ONE batched internal call per page over the DISTINCT itemId set; an unresolvable
  item degrades to null; the page NEVER fails on a resolution failure.
- **AD-3 Field semantics**: 检查类型 = the CATALOG `exam_item.modality` token
  (dict-1024 values are the raw tokens DR/CT/MR/DSA/US/ENDO — rendered as-is, the
  RCP modality-column mirror; a US-station page reads a constant US — accepted);
  检查部位 = `exam_item → exam_body` display name, resolved by the setting side
  (its D2 display-resolution spirit). View fields: `examType` / `examBody`
  (aggregated display strings, NOT tokens-for-filtering).
- **AD-4 Aggregation**: multi-item orders aggregate the DISTINCT resolved values
  with 「、」; zero resolvable items → null → the UI renders blank (no filler).
- **AD-5 Ops column grammar** (RCP diagnose `common-operator-wrap` mirror): the two
  visible icon actions 诊断 (FileTextOutlined — the RCP report-doc glyph, user
  ruling 2026-12-02, SUPERSEDES the enter arrow for this verb; the `enter` key
  stays in ACTION_ICONS for any other consumer) + 影像 (EyeOutlined); the 更多
  trigger (EllipsisOutlined) opens a Popover hosting the collapsed 申请单
  (FileTextOutlined) + 下载影像 (DownloadOutlined) — RCP's popover order, each
  icon+tooltip. Popover trigger = click (the house popover idiom; RCP uses hover).
  ops column 76 → 120 (three glyphs).
- **AD-6 Unbuilt-domain behavior** (user ruling: 申请单弹窗，影像类提示): 影像 and
  下载影像 click → `message.info` hint (影像调阅/下载将在影像集成提案落地后开放) —
  visible but honest, the user-ruled override of the dead-button default; 申请单
  opens a READ-ONLY modal built from the row facts (申请科室/申请医生/申请时间 +
  patient identity + 检查项目 + 检查号 + 检查室/检查时间 + 临床诊断).
- **AD-7 申请医生/科室 merge**: the two columns retire into ONE 「申请医生/科室」
  (160px) — the 就诊卡号/住院号 merged-column grammar: L1 申请医生 (default ink,
  ellipsis+title), L2 申请科室 (16px tertiary). Row tail: 申请时间(200) →
  申请医生/科室(160).
- **AD-8 Type/body columns** insert 检查类型 (100, the centered family) → 检查部位
  (120, left, secondary ink) after 检查时间, BEFORE 检查项目 (the RCP column order,
  user ask verbatim). Column-pref keys BUMP (the default-order-change rule):
  `us-registration.columns.v2` → `v3`, `us-worklist.columns.v1` → `v2`.
- **AD-9 打印报告 reserved**: RCP hosts it in the collapsed popover CONDITIONAL on
  已完成/已打印; lumen defers it to the print proposal (打印机制剥离另立提案 —
  landed ruling). No other ops additions this round (患者档案/历史对比 suggestions
  unanswered — out of scope).

## Cross-stack notes

- The setting internal endpoint joins the `/api/v1/setting/**` URL family +
  `setting:*` perms-string family (the hosted-domain identity; additive, no
  existing method touched — the house overloading rule).
- The Feign client lands additively in `org.birdbro.lumen.feign.system` (the
  SystemUserApi host package — the setting domain IS hosted in lumen-system) with
  its own `*InternalSummary` DTO, following `UserInternalSummary`.
- Frontend columns ride the projection; NO frontend catalog read, NO dict-1024
  read (the token renders raw).
