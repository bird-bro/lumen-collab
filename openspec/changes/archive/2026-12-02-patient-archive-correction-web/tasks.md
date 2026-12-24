# Tasks

## 1. Tests first (red)

- [x] 1.1 `src/test/patient-archive-page.test.tsx`：查询带驱动分页列表（mono 过滤值
      verbatim）+ 列表列形/mono 回显/来源色板 + 修正抽屉开合（锁定条只读 + 六字段）
      + 保存走 update 端点 + 合并行拒绝原样呈现 + 证件号 diff 确认步 + 深链
      `?patUid=` 自动展开 + 无权降级
- [x] 1.2 `us-registration-page.test.tsx` 增量断言：抽屉双态（us:order-only 隐藏 /
      +patient:archive:update 出现并点击 → navigateFn('/system/patients?patUid=101')）
      ——诚实记录：该断言随实现同批编写（页面套件先红了），链接本体无独立红跑

## 2. Implement (green)

- [x] 2.1 `src/api/patients.ts` 类型化客户端（分页/详情/修正/合并四函数）
- [x] 2.2 `src/pages/system/patients/index.tsx` 页面（查询带/列表/修正抽屉/确认步/
      深链预选/权限降级）+ `menu-paths.ts` 路由行
- [x] 2.3 RegistrationEditForm 身份锁定行加"档案纠错 ↗"（双宿主）

## 3. Verify

- [x] 3.1 四套件 153/153（patient-archive 7/7 + registration 118/118 + worklist
      16/16 + console-shell 12/12）+ `pnpm build` 绿；wire 真相列修正已同步
      spec/coordination/原型
- [x] 3.1b 列表横向滚动（2026-12-02 用户点名本页自行处理——并行线只做了共享层与
      logs/users/menus）：迁移 ConsoleTable scrollX fill 习语——七列定宽
      140/70/70/200/150/100/175 + 110 操作列 = scrollX 1015，卡片内滚动、分页条
      48px 不被挤压（先红：fill 断言 → 绿；依赖并行线的共享层 scrollX/console-
      shell + basic-layout.css 改动——归档排序必须让共享层先落）
- [x] 3.2 用户视觉确认（2026-12-02 "确认"——含 scrollX 滚动行为与 console 统一态）；
      跨栈 gate 全 PASS → 与 sev 批量归档（共享层随本批先落：console-shell scrollX
      + basic-layout.css fill chrome 与页面迁移同提交，保证该提交点可独立构建）
