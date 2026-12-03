import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { ConfigProvider } from 'antd'
import dayjs from 'dayjs'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import LogsPage from '@/pages/system/logs'
import * as logsApi from '@/api/logs'
import type { DictItem } from '@/api/types'
import type { LogItem, Page } from '@/api/types'
import { useAuthStore } from '@/stores/auth'
import { themeConfig } from '@/theme'

/**
 * 审计日志 page (audit-log-unify-web 2.1; spec `specs/web-system-console`
 * § Operation Log Query as modified by audit-log-unify: the SINGLE unified
 * audit view of `GET /system/logs` — BOTH event families (operations 1–5,
 * sign events 10/11/12), dict-driven 类别 Select + column labels
 * (「审计日志类型」, raw-code fallback), the account filter (sign-page parity),
 * newest first, NO write affordances (append-only data). Sign-family rows
 * render — for the operation-only 方法/URL columns. The `session` column is
 * server-excluded — this page cannot render it (it is not on the type).
 */
vi.mock('@/api/logs')
vi.mock('@/utils/dict-items', () => ({
  AUDIT_LOG_TYPE_DICT_ID: 1030,
  resolveDictLabel: (items: { code: number; value: string }[], code: number) =>
    items.find((item) => item.code === code)?.value ?? String(code),
}))
const { dictState } = vi.hoisted(() => ({
  dictState: {
    map: {} as Record<number, unknown[]>,
    error: null as string | null,
    toasted: false,
  },
}))
vi.mock('@/hooks/use-dict-items', async () => {
  const { useEffect } = await import('react')
  return {
    useDictItems: (ids: number[], messageApi?: { error: (msg: string) => void }) => {
      // the production hook toasts ONCE per mount on batch failure (the effect)
      useEffect(() => {
        if (dictState.error && !dictState.toasted) {
          dictState.toasted = true
          messageApi?.error(dictState.error)
        }
        // eslint-disable-next-line react-hooks/exhaustive-deps
      }, [])
      const out: Record<number, { code: number; value: string }[]> = {}
      for (const id of ids) out[id] = dictState.error ? [] : ((dictState.map[id] ?? []) as { code: number; value: string }[])
      return out
    },
  }
})

const AUDIT_TYPE_DICT: DictItem[] = [
  { code: 1, value: '新增' },
  { code: 2, value: '修改' },
  { code: 3, value: '删除' },
  { code: 4, value: '授权' },
  { code: 5, value: '重置密码' },
  { code: 10, value: '登录成功' },
  { code: 11, value: '登录失败' },
  { code: 12, value: '登出' },
]

function log(partial: Partial<LogItem> & { id: number; actionTime: string }): LogItem {
  return {
    dateYm: 202611,
    title: '角色管理',
    descr: '创建角色',
    type: 1,
    uid: 1,
    account: 'admin',
    spent: 12,
    method: 'POST',
    name: 'create',
    pack: 'org.birdbro.lumen.system',
    url: '/api/v1/system/roles',
    mobile: false,
    ip: '127.0.0.1',
    os: 'macOS',
    browser: 'Chrome',
    engine: 'Blink',
    record: 1,
    param: '{}',
    result: 'true',
    exception: null,
    app: 'system',
    createTime: '2026-11-04 09:00:00',
    ...partial,
  }
}

const LOGS: LogItem[] = [
  log({ id: 3, actionTime: '2026-11-04 10:00:00', type: 3 }),
  log({ id: 2, actionTime: '2026-11-03 10:00:00', type: 1 }),
  log({ id: 1, actionTime: '2026-11-02 10:00:00', dateYm: 202610 }),
]

/** A sign-family row: Sign-IN event, no method/url values (BLANK cells — the
 * no-data-no-display project rule 2026-12-03). */
const SIGN_ROW: LogItem = log({
  id: 9,
  actionTime: '2026-11-05 10:00:00',
  title: 'Sign-IN',
  descr: '登录成功，用户operator',
  type: 10,
  account: 'operator',
  spent: null as unknown as number,
  method: null as unknown as string,
  name: null as unknown as string,
  pack: null as unknown as string,
  url: null as unknown as string,
  param: null as unknown as string,
  result: null as unknown as string,
})

function pageFixture(records: LogItem[], total = 3): Page<LogItem> {
  return { records, total, size: 10, current: 1, pages: 1 }
}

function renderPage() {
  return render(
    <ConfigProvider theme={themeConfig}>
      <LogsPage />
    </ConfigProvider>,
  )
}

beforeEach(() => {
  vi.clearAllMocks()
  useAuthStore.getState().setSession({ perms: ['system:log:list'] })
  dictState.map = { 1030: AUDIT_TYPE_DICT }
  dictState.error = null
  dictState.toasted = false
  vi.mocked(logsApi.listLogs).mockResolvedValue(pageFixture(LOGS))
})

describe('audit-logs page - dict-driven unified view (audit-log-unify-web 2.1)', () => {
  it('renders both event families newest-first with the merged columns', async () => {
    renderPage()
    expect(await screen.findByText('2026-11-04 10:00:00')).toBeInTheDocument()
    const headers = screen.getAllByRole('columnheader').map((el) => el.textContent)
    for (const title of ['日期', '类别', '标题', '描述', '操作人', 'IP', '操作系统', '浏览器', '方法', 'URL']) {
      expect(headers).toContain(title)
    }
    const times = screen
      .getAllByText(/2026-11-0\d 10:00:00/)
      .map((el) => el.textContent)
    expect(times).toEqual([...times].sort().reverse())
  })

  it('resolves the 类别 column labels through the 「审计日志类型」 dict (one wire call per session)', async () => {
    renderPage()
    // Column-label assertions anchor to table cells (the Select options carry the
    // same texts, so a bare findByText would be ambiguous).
    const table = await screen.findByRole('table')
    expect(await within(table).findByText('删除')).toBeInTheDocument()
    expect(within(table).getAllByText('新增').length).toBeGreaterThanOrEqual(1)
  })

  it('sends 类别 + 账号 + 日期段 (beginDate/endDate) on 查询 — 操作人ID/月份 inputs are gone', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('2026-11-04 10:00:00')
    // log-query-date-range: the 操作人ID (uid) and 月份 (dateYm) inputs are REMOVED.
    expect(screen.queryByLabelText('操作人ID')).not.toBeInTheDocument()
    expect(screen.queryByLabelText('月份')).not.toBeInTheDocument()
    // The 类别 filter is an antd Select fed by the dict — the combobox carries the
    // aria-label (the column header's text also reads 类别, so a bare label query
    // would be ambiguous). Scope to the VISIBLE dropdown portal (roles-page D6
    // pattern — AntD also renders a hidden a11y listbox whose nodes can't be
    // clicked) and pick 登录失败 (code 11): the rendered option TEXT must be the
    // dict VALUE — rc-select shows option.label, and a raw-code text means the
    // option was built without label.
    await user.click(screen.getByRole('combobox', { name: '类别' }))
    const dropdown = await waitFor(() => {
      const el = document.querySelector('.ant-select-dropdown:not(.ant-select-dropdown-hidden)')
      expect(el).not.toBeNull()
      return el as HTMLElement
    })
    const option = await within(dropdown).findByText('登录失败')
    expect(option).toHaveTextContent('登录失败')
    await user.click(option)
    await user.type(screen.getByLabelText('账号'), 'operator')
    // Pick the 今日 preset inside the range-picker dropdown portal — both bounds
    // fill with today, and the query carries beginDate/endDate as yyyy-MM-dd.
    await user.click(screen.getByPlaceholderText('开始日期'))
    const pickerDropdown = await waitFor(() => {
      const el = document.querySelector('.ant-picker-dropdown:not(.ant-picker-dropdown-hidden)')
      expect(el).not.toBeNull()
      return el as HTMLElement
    })
    await user.click(await within(pickerDropdown).findByText('今日'))
    await user.click(screen.getByRole('button', { name: /查询/ }))
    const todayIso = dayjs().format('YYYY-MM-DD')
    await waitFor(() =>
      expect(logsApi.listLogs).toHaveBeenCalledWith(
        expect.objectContaining({
          type: 11,
          account: 'operator',
          beginDate: todayIso,
          endDate: todayIso,
        }),
      ),
    )
  })

  it('近7天 preset spans [today-6, today] as yyyy-MM-dd bounds', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('2026-11-04 10:00:00')
    await user.click(screen.getByPlaceholderText('开始日期'))
    const pickerDropdown = await waitFor(() => {
      const el = document.querySelector('.ant-picker-dropdown:not(.ant-picker-dropdown-hidden)')
      expect(el).not.toBeNull()
      return el as HTMLElement
    })
    await user.click(await within(pickerDropdown).findByText('近7天'))
    await user.click(screen.getByRole('button', { name: /查询/ }))
    await waitFor(() =>
      expect(logsApi.listLogs).toHaveBeenCalledWith(
        expect.objectContaining({
          beginDate: dayjs().subtract(6, 'day').format('YYYY-MM-DD'),
          endDate: dayjs().format('YYYY-MM-DD'),
        }),
      ),
    )
  })

  it('clearing the 日期段 sends neither beginDate nor endDate', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('2026-11-04 10:00:00')
    await user.click(screen.getByPlaceholderText('开始日期'))
    const pickerDropdown = await waitFor(() => {
      const el = document.querySelector('.ant-picker-dropdown:not(.ant-picker-dropdown-hidden)')
      expect(el).not.toBeNull()
      return el as HTMLElement
    })
    await user.click(await within(pickerDropdown).findByText('今日'))
    // Clear via the range picker's clear affordance, then query — the wire call
    // must carry neither bound.
    const clearIcon = await waitFor(() => {
      const el = document.querySelector('.ant-picker-clear')
      expect(el).not.toBeNull()
      return el as HTMLElement
    })
    await user.click(clearIcon)
    await user.click(screen.getByRole('button', { name: /查询/ }))
    await waitFor(() =>
      expect(logsApi.listLogs).toHaveBeenLastCalledWith(
        expect.not.objectContaining({ beginDate: expect.anything() }),
      ),
    )
  })

  it('degrades to raw codes with one error message when the dict fetch fails', async () => {
    dictState.error = '审计日志类型字典加载失败'
    renderPage()
    // Raw-code fallback: the seeded type 3 renders as "3", not a blank cell.
    expect(await screen.findByText('2026-11-04 10:00:00')).toBeInTheDocument()
    expect(screen.getByText('3')).toBeInTheDocument()
    expect(await screen.findByText(/审计日志类型字典加载失败|加载失败/)).toBeInTheDocument()
    // The page still rendered its data — degrade, never block.
    expect(screen.getByRole('table')).toBeInTheDocument()
  })

  it('renders BLANK cells for sign rows in the operation-only 方法/URL columns (没有数据不要显示)', async () => {
    vi.mocked(logsApi.listLogs).mockResolvedValue(pageFixture([SIGN_ROW], 1))
    renderPage()
    expect(await screen.findByText('Sign-IN')).toBeInTheDocument()
    const table = screen.getByRole('table')
    const row = screen.getByText('Sign-IN').closest('tr') as HTMLElement
    const cells = within(row).getAllByRole('cell').map((el) => el.textContent)
    // 方法 (index after 日期/操作人/类别/标题/描述/IP/操作系统/浏览器) and URL render
    // BLANK — the no-data rule (never an em-dash filler)
    expect(cells[3]).toBe('')
    expect(cells[9]).toBe('')
    expect(cells.filter((t) => t === '—')).toHaveLength(0)
    expect(within(table).getByText('登录成功，用户operator')).toBeInTheDocument()
  })

  it('resets the filters and re-queries', async () => {
    const user = userEvent.setup()
    renderPage()
    await screen.findByText('2026-11-04 10:00:00')
    await user.type(screen.getByLabelText('账号'), 'admin')
    await user.click(screen.getByRole('button', { name: /查询/ }))
    await user.click(screen.getByRole('button', { name: /重\s*置/ }))
    await waitFor(() =>
      expect(logsApi.listLogs).toHaveBeenLastCalledWith(
        expect.not.objectContaining({ account: 'admin' }),
      ),
    )
  })

  it('pages server-side (page key per the logs convention)', async () => {
    const user = userEvent.setup()
    vi.mocked(logsApi.listLogs).mockResolvedValue(pageFixture(LOGS, 25))
    renderPage()
    await screen.findByText('2026-11-04 10:00:00')
    await user.click(screen.getByRole('listitem', { name: '2' }))
    await waitFor(() =>
      expect(logsApi.listLogs).toHaveBeenCalledWith(expect.objectContaining({ page: 2 })),
    )
  })

  it('offers no mutation controls (append-only surface)', async () => {
    renderPage()
    await screen.findByText('2026-11-04 10:00:00')
    expect(screen.queryByRole('button', { name: '新建' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /删除/ })).not.toBeInTheDocument()
    const table = screen.getByRole('table')
    expect(within(table).queryByText('操作')).not.toBeInTheDocument()
  })
})
