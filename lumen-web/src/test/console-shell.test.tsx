import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { ConfigProvider } from 'antd'
import type { ReactNode } from 'react'
import { describe, expect, it, vi } from 'vitest'
import {
  ConsoleAction,
  ConsolePage,
  ConsolePagination,
  ConsolePanel,
  ConsoleStationColumn,
  ConsoleStationTable,
  ConsoleTable,
  ConsoleToolRow,
} from '@/pages/system/console-shell'
import { themeConfig } from '@/theme'

/**
 * Shared console chrome (batch 6a of web-foundation-auth-console, tasks 6.1-6.3;
 * brief § 页面公共规范 - the three pages must present one OPS pattern):
 *
 * - compact page: NO page-head title block - the panel holds tool row -> table
 *   -> pagination only (prototype `console-shell.html` / `org-deps.html`
 *   `.main > .panel`);
 * - tool row: query controls LEFT, the primary add button pushed to the right
 *   (prototype `.tool-row` + `.push { margin-left:auto }`);
 * - table: 操作 header is the only header carrying a small refresh icon
 *   (prototype `.th-act` + `.th-refresh`);
 * - pagination: centered 48px row with the OPS `共 N 条` counter, hidden when
 *   there is nothing to page through (prototype `.pager`);
 * - action cells: icon-only buttons whose text lives in the tooltip (and is
 *   therefore the accessible name - `.act` + `title=`).
 *
 * Colors are never asserted here (hex discipline): the components read the
 * AntD token pipeline.
 */

interface Row {
  id: number
  name: string
}

const ROWS: Row[] = [
  { id: 1, name: '放射科' },
  { id: 2, name: '超声科' },
]

function renderWithTheme(ui: ReactNode) {
  return render(<ConfigProvider theme={themeConfig}>{ui}</ConfigProvider>)
}

describe('console page chrome (web-foundation-auth-console 6.1-6.3 shared layer)', () => {
  it('ConsolePanel renders its children as a single card with no title block', () => {
    const { container } = renderWithTheme(
      <ConsolePanel>
        <div>PANEL_CHILD</div>
      </ConsolePanel>,
    )
    expect(screen.getByText('PANEL_CHILD')).toBeInTheDocument()
    // The compact OPS page never grows a heading inside the panel.
    expect(container.querySelector('h1, h2, h3, h4, h5')).toBeNull()
    // Stacked children keep the dicts 6px rhythm (user ruling 2026-12-02).
    expect(container.firstElementChild).toHaveStyle({ gap: '6px' })
  })

  it('ConsoleToolRow keeps query controls first and the add action last (left/right split)', () => {
    const { container } = renderWithTheme(
      <ConsoleToolRow>
        <input aria-label="科室编码 / 名称" />
        <button type="button">查询</button>
      </ConsoleToolRow>
    ) // no trailing action
    const row = container.firstElementChild as HTMLElement
    expect(row).toHaveStyle({ display: 'flex', 'justify-content': 'space-between' })
    // The query row is its own white card beside the table card (user ruling
    // 2026-11-09: two independent panels on the gray page).
    expect(row.style.background).toBe('rgb(255, 255, 255)')
    expect(row.style.borderRadius).toBe('6px')
    // 48px query row (user ruling 2026-12-02, was 10px padding / 52px row).
    expect(row.style.padding).toBe('8px')
    // ...and it never donates height to an overflowing table (2026-12-02).
    expect(row.style.flexShrink).toBe('0')
    expect(row.firstElementChild).toHaveTextContent('查询')

    const withTrailing = renderWithTheme(
      <ConsoleToolRow trailing={<button type="button">新建科室</button>}>
        <input aria-label="科室编码 / 名称" />
        <button type="button">查询</button>
      </ConsoleToolRow>,
    )
    expect(withTrailing.container.firstElementChild?.lastElementChild).toHaveTextContent('新建科室')
  })

  it('ConsolePage is the transparent page container: query row and carded table float on the page background (OPS hpage pattern, user ruling 2026-11-09)', () => {
    const { container } = renderWithTheme(
      <ConsolePage>
        <div>PAGE_CHILD</div>
      </ConsolePage>,
    )
    const page = container.firstElementChild as HTMLElement
    expect(page.style.background).toBe('transparent')
    expect(page.style.display).toBe('flex')
    expect(page.style.flexDirection).toBe('column')
    expect(page.style.gap).toBe('6px')
  })

  it('floats the table on a padded white card - OPS .hpage-table padding 10px, radius, shadow (user ruling 2026-11-09)', () => {
    const { container } = renderWithTheme(
      <ConsolePage>
        <ConsoleTable<Row>
          rowKey={(row) => row.id}
          dataSource={ROWS}
          columns={[{ title: '科室名称', dataIndex: 'name' }]}
        />
      </ConsolePage>,
    )
    const table = container.querySelector<HTMLElement>('.lumen-console-table')
    const card = table?.parentElement
    expect(card?.style.padding).toBe('10px')
    expect(card?.style.borderRadius).toBe('6px')
    expect(card?.style.background).toBe('rgb(255, 255, 255)')
    // flex: 1 stretches the card to the panel bottom - short lists stay white
    // instead of exposing the gray tint below the last row (2026-11-09).
    expect(card?.style.flex).toBe('1 1 0%')
    expect(table?.style.margin).toBe('')
  })

  it('ConsoleTable scrollX fill mode clips the card and passes the horizontal scroll; plain mode stays grow-with-content (user ruling 2026-12-02)', () => {
    const wide = [
      { title: 'A', dataIndex: 'name', width: 400 },
      { title: 'B', dataIndex: 'id', width: 600 },
    ]
    const { container, rerender } = renderWithTheme(
      <ConsoleTable<Row> rowKey={(row) => row.id} dataSource={ROWS} columns={wide} scrollX={1000} />,
    )
    const card = container.querySelector<HTMLElement>('.lumen-console-table')?.parentElement
    expect(card).toHaveClass('lumen-console-table-fill')
    expect(card?.style.overflow).toBe('hidden')
    // plain mode keeps the grow-with-content card - unmigrated pages unaffected
    rerender(
      <ConfigProvider theme={themeConfig}>
        <ConsoleTable<Row> rowKey={(row) => row.id} dataSource={ROWS} columns={wide} />
      </ConfigProvider>,
    )
    expect(
      container.querySelector<HTMLElement>('.lumen-console-table')?.parentElement,
    ).not.toHaveClass('lumen-console-table-fill')
  })

  it('ConsoleTable renders the 操作 header with a refresh icon button that fires onRefresh', async () => {
    const onRefresh = vi.fn()
    renderWithTheme(
      <ConsoleTable<Row>
        rowKey={(row) => row.id}
        dataSource={ROWS}
        columns={[{ title: '科室名称', dataIndex: 'name' }]}
        actions={{
          render: (row) => [
            <ConsoleAction key="e" label="编辑" onClick={() => undefined} />,
            // proves `render` receives the row (row-scoped dialogs depend on it)
            <span key="n" aria-label={`ROW-${row.name}`} />,
          ],
        }}
        onRefresh={onRefresh}
      />,
    )
    expect(screen.getByText('放射科')).toBeInTheDocument()
    expect(screen.getByText('超声科')).toBeInTheDocument()
    expect(screen.getByLabelText('ROW-放射科')).toBeInTheDocument()
    expect(screen.getByRole('columnheader', { name: /操作/ })).toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: '刷新列表' }))
    expect(onRefresh).toHaveBeenCalledTimes(1)
  })

  it('ConsoleTable hides the 操作 column when the page passes no actions (read-only surface)', () => {
    renderWithTheme(
      <ConsoleTable<Row>
        rowKey={(row) => row.id}
        dataSource={ROWS}
        columns={[{ title: '科室名称', dataIndex: 'name' }]}
      />,
    )
    expect(screen.queryByText(/操作/)).not.toBeInTheDocument()
  })

  it('ConsoleAction renders icon-only: its label is the accessible name, never visible text', () => {
    const { container } = renderWithTheme(
      <ConsoleAction label="删除" danger onClick={() => undefined} />,
    )
    expect(screen.getByRole('button', { name: '删除' })).toBeInTheDocument()
    // Icon-only: the button carries no text node of its own.
    expect(container.querySelector('button')?.textContent).toBe('')
    expect(container.querySelector('.anticon')).toBeInTheDocument()
  })

  it('ConsoleAction shows its verb in a body-size tooltip on hover', async () => {
    renderWithTheme(<ConsoleAction label="重置密码" icon="key" onClick={() => undefined} />)
    expect(screen.getByRole('button', { name: '重置密码' })).toBeInTheDocument()
    await userEvent.hover(screen.getByRole('button', { name: '重置密码' }))
    const tooltip = await screen.findByText('重置密码')
    expect(tooltip.closest('.ant-tooltip-inner')).toHaveStyle({ fontSize: '18px' })
    await waitFor(() => expect(tooltip.closest('.ant-tooltip-inner')).toBeInTheDocument())
  })

  it('danger verbs (删除/取消) render NO hover tooltip - it covers the confirm popover', async () => {
    // User ruling 2026-12-01: the danger family is exactly the 删除/取消 verbs;
    // their tooltip anchors on the same trigger as the confirm popover (Popconfirm /
    // cancel modal) and covers its 删除/取消 choices. The aria-label keeps the verb
    // announceable, so icon-only discoverability is preserved without the tooltip.
    renderWithTheme(<ConsoleAction label="删除" icon="remove" danger onClick={() => undefined} />)
    expect(screen.getByRole('button', { name: '删除' })).toBeInTheDocument()
    await userEvent.hover(screen.getByRole('button', { name: '删除' }))
    // The same mount budget the positive control above relies on (its findByText
    // only succeeds once rc-trigger has mounted the portal) - after it elapses
    // with no .ant-tooltip, the tooltip is genuinely absent, not merely pending.
    await new Promise((resolve) => setTimeout(resolve, 150))
    expect(document.querySelector('.ant-tooltip')).toBeNull()
  })

  it('ConsolePagination shows the OPS total counter and is absent when there is nothing to page', () => {
    const { rerender } = renderWithTheme(
      <ConsolePagination total={25} current={1} pageSize={10} onChange={() => undefined} />,
    )
    const pager = document.querySelector('.ant-pagination')?.closest('div[style]') as HTMLElement | null
    // The pager is its own white card on the gray page (OPS has-pagination);
    // height 48 (user ruling 2026-12-02, was the prototype's 60px row).
    expect(pager?.style.background).toBe('rgb(255, 255, 255)')
    expect(pager?.style.borderRadius).toBe('6px')
    expect(pager?.style.height).toBe('48px')
    // ...and never compressed by an overflowing table above (2026-12-02).
    expect(pager?.style.flexShrink).toBe('0')
    expect(screen.getByText('共 25 条')).toBeInTheDocument()
    rerender(
      <ConfigProvider theme={themeConfig}>
        <ConsolePagination total={0} current={1} pageSize={10} onChange={() => undefined} />
      </ConfigProvider>,
    )
    expect(screen.queryByText(/共 0 条/)).not.toBeInTheDocument()
  })

  it('ConsolePagination drives onChange with the clicked page (client-side paging seam)', async () => {
    const onChange = vi.fn()
    renderWithTheme(
      <ConsolePagination total={25} current={1} pageSize={10} onChange={onChange} />,
    )
    await userEvent.click(screen.getByText('2'))
    expect(onChange).toHaveBeenCalledWith(2, 10)
  })
})

describe('ConsoleStationTable (console-station-table-web: the station grammar generalized)', () => {
  interface ProbeRow { id: number; name: string; stamp: string | null }
  const probeRows: ProbeRow[] = [
    { id: 1, name: '张三', stamp: '2026-12-03 10:00' },
    { id: 2, name: '李四', stamp: null },
  ]
  const probeCols: ConsoleStationColumn<ProbeRow>[] = [
    { key: 'name', title: '名称', width: 220, render: (row) => row.name },
    { key: 'stamp', title: '时间', width: 175, align: 'center', ink: 'secondary', render: (row) => row.stamp ?? '' },
  ]

  it('rides the station chrome: sticky head backdrop, the width+minWidth double pin, the hover/selected injection', () => {
    renderWithTheme(
      <ConsoleStationTable<ProbeRow>
        rowKey={(row) => row.id}
        columns={probeCols}
        dataSource={probeRows}
      />,
    )
    const head = document.querySelector('.station-otable thead th') as HTMLElement
    expect(head.style.position).toBe('sticky')
    expect(head.style.width).toBe('220px')
    expect(head.style.minWidth).toBe('220px')
    expect(head.style.textAlign).toBe('center')
    // the hover fill + the selected-row rule inject over the table (selected
    // LAST so a selected row keeps its chrome while hovered)
    const styles = Array.from(document.querySelectorAll('style'))
      .map((s) => s.textContent ?? '')
      .join('\n')
    expect(styles).toContain('.station-otable > tbody > tr:hover > td')
    expect(styles).toContain('.station-otable > tbody > tr[data-selected="true"] > td')
    expect(styles.indexOf('data-selected')).toBeGreaterThan(styles.indexOf('tr:hover > td {'))
    // the first column pins LEFT (the station identity-column grammar)
    const firstBody = document.querySelector('td[data-col="name"]') as HTMLElement
    expect(firstBody.getAttribute('data-station-pin')).toBe('first')
    expect(firstBody.style.position).toBe('sticky')
  })

  it('absent values render BLANK (没有数据不要显示) and the centered ink family applies', () => {
    renderWithTheme(
      <ConsoleStationTable<ProbeRow>
        rowKey={(row) => row.id}
        columns={probeCols}
        dataSource={probeRows}
      />,
    )
    const row2 = screen.getByText('李四').closest('tr') as HTMLElement
    expect(row2.querySelector('td[data-col="stamp"]')!.textContent).toBe('')
    const stampTd = row2.querySelector('td[data-col="stamp"]') as HTMLElement
    expect(stampTd.style.textAlign).toBe('center')
    expect(stampTd.style.whiteSpace).toBe('nowrap')
  })

  it('renders the ops column (refresh glyph verbatim) only when actions pass', async () => {
    const user = userEvent.setup()
    const onRefresh = vi.fn()
    renderWithTheme(
      <ConsoleStationTable<ProbeRow>
        rowKey={(row) => row.id}
        columns={probeCols}
        dataSource={probeRows}
        actions={{ render: () => <button type="button">动作</button> }}
        onRefresh={onRefresh}
      />,
    )
    const opsTh = document.querySelector('th[data-col="ops"]') as HTMLElement
    expect(opsTh.style.width).toBe('120px')
    expect(opsTh.style.position).toBe('sticky')
    await user.click(screen.getByRole('button', { name: '刷新列表' }))
    expect(onRefresh).toHaveBeenCalledTimes(1)
    // the read-only page (no actions) gets NO ops column (scoped to the second
    // render's container — both renders coexist in the document)
    const readOnly = renderWithTheme(
      <ConsoleStationTable<ProbeRow>
        rowKey={(row) => row.id}
        columns={probeCols}
        dataSource={probeRows}
      />,
    )
    expect(readOnly.container.querySelector('th[data-col="ops"]')).toBeNull()
  })

  it('the selected-row rule and the onRow passthrough ride the same row', () => {
    const onClick = vi.fn()
    renderWithTheme(
      <ConsoleStationTable<ProbeRow>
        rowKey={(row) => row.id}
        columns={probeCols}
        dataSource={probeRows}
        selectedRowKey={2}
        onRow={(row) => ({ onClick: () => onClick(row.id) })}
      />,
    )
    const row2 = screen.getByText('李四').closest('tr') as HTMLElement
    expect(row2.getAttribute('data-selected')).toBe('true')
    fireEvent.click(row2)
    expect(onClick).toHaveBeenCalledWith(2)
  })

  it('the empty source renders the plain tertiary row (never the AntD empty)', () => {
    renderWithTheme(
      <ConsoleStationTable<ProbeRow>
        rowKey={(row) => row.id}
        columns={probeCols}
        dataSource={[]}
      />,
    )
    expect(screen.getByText('暂无数据')).toBeInTheDocument()
  })
})
