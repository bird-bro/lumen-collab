# Spec Delta

## MODIFIED Requirements

### Requirement: Report Print Tile and Print View

The diagnosis page action bar SHALL wire the two print tiles and the preview dialog
(user ruling 2026-12-09: the RCP `report-preview-dialog` floating-dialog form replaces
the fullscreen print route — an AntD modal hugging the A4 width, top-anchored, no
footer, the body scrolls, buttons in the title row): 预览 opens the preview dialog
rendering the resolved template + report data through the renderer asset in an iframe
WITHOUT side effects; 打印 performs the actual print — opening the dialog with the
auto-print carry (the browser print dialog auto-runs ONCE after the renderer paints)
and recording the print action (log + status transition) when the user executes the
print. The tiles' availability follows the action matrix: both are available once the
report is signed (COMPLETED or PRINTED), and 打印 is ALSO available in 诊断中 as the
compound 完成-and-print verb (one click signs + prints + archives; the status chip
patches to 已打印 in place from the print response — no page-level re-lock roundtrip).
预览 stays unavailable before signing. Disabled tiles render the dimmed `.off` visual
state (the 2026-12-09 visual fix — a disabled tile must never look operable). The
dialog's 下载 PDF entry reads the report's latest-version archive read
(`pdf-archive/latest`, the newest row of any archive status) and shows ONLY when that
newest row is ARCHIVED and the report is signed: a PENDING newest row means the
after-commit render is still in flight — the entry stays hidden and the dialog polls
the same read (1s interval, 15 polls cap) until the row settles, ARCHIVED then showing
the fresh url and FAILED or a capped-out poll keeping the entry hidden; an older
archived version's url is never substituted (没有数据不要显示 — user ruling
2026-12-10). Reprinting from PRINTED reuses the same tiles with the status chip
unchanged.

#### Scenario: Preview tile opens the print view without side effects

- **WHEN** the operator clicks 预览 on a signed report
- **THEN** the floating preview dialog renders the paginated paper preview (resolved
  template, real data) with no print log row, no version row and no status change

#### Scenario: 打印 in 诊断中 compounds sign and print in one click

- **WHEN** the operator clicks 打印 on a 诊断中 report (lock owner) and executes the
  browser print dialog
- **THEN** the print action endpoint is called, the report signs and the status chip
  becomes 已打印 in place, the print log gains a row, and the 下载 PDF entry waits for
  the archive it just started and appears with version 1's url once the render lands

#### Scenario: Print tile records the print

- **WHEN** the operator clicks 打印 on a COMPLETED report and executes the browser
  print dialog
- **THEN** the print action endpoint is called, the status chip becomes 已打印 (dict
  1034), and the print log gains a row

#### Scenario: Tiles stay disabled before signing

- **WHEN** a report is still 诊断中 (预览 tile) or signed (完成 / 放弃 / 保存 tiles)
- **THEN** the unavailable tiles render dimmed (`.off`), never as bright operable
  buttons — 预览 stays signed-only, while 打印 unlocks at 诊断中 as the compound
  完成-and-print verb (its own scenario above)

#### Scenario: 下载 PDF rides the latest archived version

- **WHEN** the dialog reads `pdf-archive/latest` (open, or after the print action)
  and the newest row is PENDING while an older version is ARCHIVED
- **THEN** the 下载 PDF button stays hidden (the older url is never shown) and the
  dialog polls the same read until the newest row settles — ARCHIVED shows the button
  with the fresh url; FAILED or the 15-poll cap keeps it hidden

#### Scenario: A failed newest archive keeps the download hidden

- **WHEN** the newest version row settled FAILED while an older version is ARCHIVED
- **THEN** the 下载 PDF button stays hidden — a stale-content file is never offered
  as a fallback (user ruling 2026-12-10)
