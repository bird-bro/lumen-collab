# Tasks

## 1. Preview print gate (TDD)

- [x] 1.1 Red: REGISTERED preview hides the toolbar 打印 (and 下载 PDF); IN_DIAGNOSIS keeps it
- [x] 1.2 Green: render the toolbar 打印 only for IN_DIAGNOSIS/COMPLETED/PRINTED (the main print tile's `signed || editable` contract)

## 2. Muted VIEW face (style — no assertion)

- [x] 2.1 `data-locked` on `.paper` + op-box mute rules (grey fill, secondary ink) in pageCss

## 3. Regression

- [x] 3.1 (88/88 + build PASS) Affected test file + `pnpm build`; record counts + log path
