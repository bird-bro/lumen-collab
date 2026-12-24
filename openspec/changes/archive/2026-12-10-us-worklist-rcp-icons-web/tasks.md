# Tasks: us-worklist-rcp-icons-web

1. [x] Port the 4 RCP glyphs verbatim into `src/components/ops-icons.tsx` (report/chakanyingxiang/dayin/xiazai; sizes 24/26/26/24 baked)
2. [x] Swap `ConsoleAction` ACTION_ICONS verbs `report`/`image`/`applyForm`/`download` to the ports; drop the retired antd imports (FileTextOutlined/EyeOutlined/DownloadOutlined)
3. [x] Worklist type scale: patient name 18px/500, 检查类型 26px/600 (`worklist/index.tsx`)
4. [x] Update `us-worklist-page.test.tsx`: glyph probes `.rcp-glyph-*`, modality size 26px
5. [x] Regression: vitest us-worklist-page + console-shell 39/39 PASS; `tsc --noEmit` clean
6. [x] User visual confirmation on the running page (`pnpm dev`) - user confirmed 2026-12-10
7. [ ] `/opsx:verify` + archive after confirmation
