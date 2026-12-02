# Verify: patient-archive-correction-web

## L1 Build

`pnpm build`（tsc + vite）→ exit 0（实现期四跑均绿）；受影响套件 vitest 全绿。

## L2 Spec Alignment (WHEN/THEN → evidence)

web-patient-archive delta 三 requirement：

| 场景 | 证据 |
|:--|:--|
| The query band drives the paged list | `patient-archive-page.test.tsx` 第一例：证件号/就诊卡号 verbatim 入参 + mono 回显 + 重置清带 |
| A perm-less session degrades honestly | `an unprivileged session degrades honestly` — A0301 原样呈现、无伪造行、修正按钮缺席 |
| A correction saves the five editable fields | `修正档案 opens the drawer; 保存 posts...` — by-id 预填 + 五字段块 POST + 保存后列表重读；锁定条只读断言 |
| A merged archive surfaces the refusal verbatim | `a merged refusal surfaces verbatim` — A0715 文案进抽屉 hint，不假装成功 |
| 证件号变更 triggers the confirmation | `a 证件号 diff asks before saving` — stored 快照 diff → 确认框（重复档案检测语义）→ 确认后才 POST |
| The deep link opens the drawer pre-selected | `the deep link opens the patient drawer pre-selected` — `?patUid=104` → by-id 读 + 抽屉预展开 |
| The amendment surface stays identity-unwritable + the deep-link entry | `us-registration-page.test.tsx` 抽屉双态断言（us:order-only 隐藏 / +update 出现 → navigateFn('/system/patients?patUid=101')）；身份字段恒只读 |

## L3 Suite

- patient-archive-page: 7/7（含 scrollX fill 断言——2026-12-02 用户点名的横向滚动迁移）
- us-registration-page: 118/118（入口② 增量 + router seam）
- us-worklist-page: 16/16（镜像回归）
- console-shell.test: 12/12（并行线共享层回归，未触碰其文件）
- `pnpm build` 绿

## Conclusion

PASS（待用户视觉确认 → 与 sev 批量归档；归档排序依赖并行线共享层先落）。
