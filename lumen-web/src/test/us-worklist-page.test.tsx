import { createEvent, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { ConfigProvider, message } from 'antd'
import dayjs from 'dayjs'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import UsWorklistPage from '@/pages/us/worklist'
import * as usOrdersApi from '@/api/us-orders'
import type { UsOrderStatus, UsOrderView } from '@/api/us-orders'
import * as searchFiltersApi from '@/api/search-filters'
import * as dictsApi from '@/api/dicts'
import { useNavigate } from 'react-router-dom'
import { invalidateDictItemsCache } from '@/utils/dict-items'
import { themeConfig, themeTokens } from '@/theme'

/** hex token → the browser's rgb() serialization (inline-style comparisons). */
const rgbOf = (hex: string): string => {
  const n = parseInt(hex.slice(1), 16)
  return `rgb(${(n >> 16) & 255}, ${(n >> 8) & 255}, ${n & 255})`
}

/**
 * US 诊断页 (us-worklist-web tasks 3.1-3.2; spec delta `web-us-station` §
 * Worklist Page — the FOUR scenarios, the 2026-12-01 band-grammar revision, the
 * 2026-12-02 report-status vocabulary, the 2026-12-02 exam-time default): the
 * page opens on the TODAY 检查时间 range (the diagnostic day query IS exam-time
 * — the anchor COALESCE(booking_time, create_time) catches today's walk-ins AND
 * today's scheduled pre-registrations; the 登记时间 pair rides EMPTY) with the
 * chips ALL selected (user ruling 2026-12-02 — the full token union across the
 * bridge; formerly the merged 待诊断 chip only, REGISTERED + IN_EXAM), the
 * dict-1032 five report-status chips
 * filter the list through the IN-set (each chip expands to its token set; the
 * meter aggregates per-chip), the band mirrors the registration grid (default
 * six fields + the 更多条件 extras), and the row's 诊断 icon action navigates to
 * the workbench placeholder route — no list mutation, no lock change. The api
 * seam is mocked - no page data flows through a mock at runtime (ruling
 * 2026-11-05).
 */
vi.mock('@/api/us-orders')
vi.mock('@/api/search-filters')
vi.mock('@/api/dicts')
vi.mock('react-router-dom', async (importOriginal) => ({
  ...(await importOriginal<typeof import('react-router-dom')>()),
  useNavigate: vi.fn(),
}))

function orderView(partial: Partial<UsOrderView> & { orderId: number }): UsOrderView {
  return {
    accessionNo: 'US26000001',
    status: 'REGISTERED',
    patientUid: 101,
    patientSnapshot: {
      name: '张三',
      patId: 'P00000100',
      gender: 100401,
      age: '45岁',
      cardNo: 'C0001',
      patientSource: '门诊',
    },
    examItems: [{ itemId: 1, itemName: '腹部彩超' }],
    emgFlag: 0,
    cancelReason: null,
    createTime: '2026-11-20 15:00:00',
    createBy: null,
    registrarName: null,
    registrationType: null,
    bookingTime: null,
    roomId: null,
    deviceId: null,
    deviceName: null,
    roomName: null,
    pregnancyStatus: null,
    gestationalWeeks: null,
    note: null,
    applyDept: null,
    applyDoctor: null,
    applyTime: null,
    applyDeptId: null,
    applyDoctorId: null,
    // the catalog-joined display projection (us-order-type-body-projection):
    // null by default - the type/body cells render BLANK (the no-filler grammar)
    examType: null,
    examBody: null,
    ...partial,
  }
}

function pageFixture(records: UsOrderView[]) {
  return { records, total: records.length, size: 20, current: 1, pages: 1 }
}

const ZERO_COUNTS: Record<UsOrderStatus, number> = {
  REGISTERED: 0,
  IN_EXAM: 3,
  IN_DIAGNOSIS: 1,
  COMPLETED: 0,
  PRINTED: 0,
  CANCELLED: 0,
}

const TODAY_START = () => dayjs().format('YYYY-MM-DD 00:00:00')
const TODAY_END = () => dayjs().format('YYYY-MM-DD 23:59:59')

function renderPage() {
  return render(
    <ConfigProvider theme={themeConfig}>
      <UsWorklistPage />
    </ConfigProvider>,
  )
}

const navigateFn = vi.fn()

/** The house combobox option picker: the rc-select dropdown renders the option
 *  nodes with title attributes - retry until present, take the LAST (the antd
 *  closing-animation keeps the previous dropdown in the DOM). */
async function pickOption(title: string): Promise<HTMLElement> {
  return waitFor(() => {
    const els = Array.from(document.querySelectorAll(`.ant-select-item-option[title="${title}"]`))
    if (els.length === 0) throw new Error(`option ${title} not found`)
    return els.at(-1) as HTMLElement
  })
}

describe('US worklist page (spec: web-us-station § Worklist Page)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    invalidateDictItemsCache()
    vi.mocked(useNavigate).mockReturnValue(navigateFn)
    // the exam-room seam (the 检查室 multi-select's data source)
    vi.mocked(usOrdersApi.listStationRooms).mockResolvedValue([
      { id: 1, name: '1 号诊室' },
      { id: 2, name: '超声2室' },
    ])
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(
      pageFixture([
        orderView({ orderId: 11, roomName: '超声1室', examType: 'US', examBody: '肝胆' }),
        orderView({
          orderId: 12,
          accessionNo: 'US26000002',
          createTime: '2026-11-20 16:30:00',
          patientSnapshot: { name: '李四', patId: 'P00000200', gender: 100402, age: '30岁' },
          examItems: [{ itemId: 2, itemName: '心脏彩超' }],
        }),
      ]) as never,
    )
    vi.mocked(usOrdersApi.statusCounts).mockResolvedValue({
      ...ZERO_COUNTS,
      REGISTERED: 2,
      IN_EXAM: 3,
      IN_DIAGNOSIS: 1,
    })
    // the saved-search seam: the 我的查询 list answers empty (per-test overrides)
    vi.mocked(searchFiltersApi.listFilters).mockResolvedValue([])
    // the dict transport stub: 1004 性别 / 1023 患者来源 / 1032 超声报告状态 (the
    // dict-1032 id-anchored lookup rides the real dict-items resolver — the V59
    // seed rows with their tags; the page consumes the REPORT vocabulary now)
    vi.mocked(dictsApi.fetchDictItemsMap).mockResolvedValue({
      1004: [
          { code: 100401, value: '男' },
          { code: 100402, value: '女' },
          { code: 100403, value: '未知' },
        ],
      1023: [
          { code: 1, value: '门诊' },
          { code: 2, value: '住院' },
          { code: 3, value: '急诊' },
          { code: 4, value: '体检' },
        ],
      1032: [
          { code: 103201, value: '待诊断', tag: 'blue' },
          { code: 103202, value: '诊断中', tag: 'amber' },
          { code: 103203, value: '已诊断', tag: 'green' },
          { code: 103204, value: '已打印', tag: 'green' },
          { code: 103205, value: '已取消', tag: 'gray' },
        ],
    })
  })

  // Scenario: Worklist opens on today's pending queue
  it('opens on the TODAY 检查时间 range with every report chip selected, the six-field band, and the two-line patient rows', async () => {
    renderPage()
    expect(await screen.findByText('张三')).toBeInTheDocument()
    // the default query = the 检查时间 pair bounded to today (the day query IS
    // exam-time, 2026-12-02: the anchor COALESCE(booking_time, create_time)
    // catches today's walk-ins AND today's scheduled pre-registrations) + EVERY
    // chip selected (user ruling 2026-12-02: the full token union across the
    // bridge — deselecting a chip is the explicit narrowing act; this supersedes
    // the old MERGED 待诊断-only default); the 登记时间 pair rides EMPTY (不过滤)
    const call = vi.mocked(usOrdersApi.pageOrders).mock.calls[0]?.[0]
    expect(call?.status).toEqual(['REGISTERED', 'IN_EXAM', 'IN_DIAGNOSIS', 'COMPLETED', 'PRINTED', 'CANCELLED'])
    expect(call?.applyTimeStart).toBe(TODAY_START())
    expect(call?.applyTimeEnd).toBe(TODAY_END())
    expect(call?.createTimeStart).toBe('')
    expect(call?.createTimeEnd).toBe('')
    // the chips meter rides /orders/status-counts with the same scope
    expect(usOrdersApi.statusCounts).toHaveBeenCalled()
    // every chip rides ACTIVE on open; the 待诊断 meter count is still the SUM of
    // the member tokens (REGISTERED 2 + IN_EXAM 3 = 5, the per-chip aggregation)
    expect(await screen.findByRole('button', { name: '待诊断 5' })).toHaveAttribute('aria-pressed', 'true')
    expect(screen.getByRole('button', { name: '诊断中 1' })).toHaveAttribute('aria-pressed', 'true')
    // the band's default six fields + the action cluster render with the
    // 检查时间 pair as the LEAD (the diagnostic day query's home, 2026-12-02);
    // the demoted 登记时间 pair parks in the collapsed extras — a RangePicker's
    // aria-label rides BOTH its start/end inputs — query all
    expect(screen.getAllByLabelText('检查时间条件').length).toBeGreaterThan(0)
    expect(screen.queryAllByLabelText('登记时间条件')).toHaveLength(0)
    expect(screen.getAllByLabelText('检查室条件').length).toBeGreaterThan(0)
    expect(screen.getByLabelText('检查号条件')).toBeInTheDocument()
    expect(screen.getByLabelText('患者姓名条件')).toBeInTheDocument()
    expect(screen.getByLabelText('就诊卡号条件')).toBeInTheDocument()
    expect(screen.getAllByLabelText('患者来源条件').length).toBeGreaterThan(0)
    expect(screen.getByRole('button', { name: '查询' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '重置条件' })).toBeInTheDocument()
    expect(screen.getByLabelText('我的查询')).toBeInTheDocument()
    expect(screen.getByLabelText('更多条件')).toBeInTheDocument()
    // the extras ride collapsed by default — the demoted 登记时间 pair (asserted
    // above) and the remaining extras fields stay off
    expect(screen.queryByLabelText('项目名称条件')).not.toBeInTheDocument()
    expect(screen.queryByLabelText('报告医生条件')).not.toBeInTheDocument()
    expect(screen.queryAllByLabelText('报告时间条件')).toHaveLength(0)
    expect(screen.queryAllByLabelText('申请时间条件')).toHaveLength(0)
    expect(screen.queryByLabelText('申请医生条件')).not.toBeInTheDocument()
    expect(screen.queryByLabelText('申请科室条件')).not.toBeInTheDocument()
    // the two-line patient cell (the 2026-12-02 registration mirror): L1 姓名
    // ALONE, L2 来源 tag + 性别·年龄; the merged 就诊卡号/住院号 column owns
    // C0001 (cardNo LEFT the patient cell with the registration ruling)
    expect(screen.getByText('男 · 45岁')).toBeInTheDocument()
    expect(screen.getByText('C0001')).toBeInTheDocument()
    expect(screen.getAllByText('门诊').length).toBeGreaterThanOrEqual(1)
    // the wide columns render the wire facts: 检查项目 / 检查号 / 检查室 / the
    // time pair — the stamps can COINCIDE across 登记时间/检查时间 when the order
    // carries no booking anchor (examTime falls back to createTime), so the
    // query scopes by column
    expect(screen.getByText('腹部彩超')).toBeInTheDocument()
    expect(screen.getByText('US26000001')).toBeInTheDocument()
    expect(screen.getByText('超声1室')).toBeInTheDocument()
    const row = screen.getByText('张三').closest('tr') as HTMLElement
    expect(row.querySelector('td[data-col="createTime"]')!.textContent).toBe('2026-11-20 15:00')
    expect(row.querySelector('td[data-col="examTime"]')!.textContent).toBe('2026-11-20 15:00')
    // the type/body pair (us-worklist-ops-columns AD-8 — the backend projection
    // verbatim): 检查类型 rides the centered family, 检查部位 the left
    // secondary-ink family; the raw token renders as-is (dict-1024 values ARE
    // the tokens)
    expect(row.querySelector('td[data-col="examType"]')!.textContent).toBe('US')
    expect((row.querySelector('td[data-col="examType"]') as HTMLElement).style.textAlign).toBe('center')
    // the RCP .modality-tag mirror (user ruling 2026-12-03, size 26px 2026-12-07):
    // the token renders as the tagged span — primary hue at 30% alpha + weight 600
    const modalityTag = row.querySelector('td[data-col="examType"] [data-modality-tag]') as HTMLElement | null
    expect(modalityTag).not.toBeNull()
    expect(modalityTag!.style.fontWeight).toBe('600')
    expect(modalityTag!.style.fontSize).toBe('26px')
    // the app theme's primary (the suite renders the ConfigProvider themeConfig —
    // themeTokens IS the page's token source); the inline style serializes hex to
    // the browser's rgb() form, so the expectation converts
    expect(modalityTag!.style.color).toBe(rgbOf(themeTokens.colorPrimary as string))
    expect(modalityTag!.style.opacity).toBe('0.3')
    // 检查部位 rides the items grammar (user ruling 2026-12-03: 和检查项目一样) —
    // the column-width cap + the AntD hover Tooltip carrying the full text
    const bodyCell = row.querySelector('td[data-col="examBody"]')!
    expect(bodyCell.textContent).toBe('肝胆')
    expect((bodyCell as HTMLElement).style.textAlign).not.toBe('center')
    const bodySpan = bodyCell.querySelector('span[style]') as HTMLElement | null
    expect(bodySpan!.style.maxWidth).toBe('142px')
    expect(bodySpan!.style.textOverflow).toBe('ellipsis')
    // the wrapped Tooltip carries the full value for the hover reveal
    expect(bodyCell.querySelector('.ant-tooltip') === null).toBe(true) // closed by default
    expect(screen.getAllByText('肝胆').length).toBeGreaterThan(0)
    // the second row renders (its null room/doctor/note slots render BLANK — the
    // no-data-no-display project rule 2026-12-03: no em-dash filler anywhere)
    expect(screen.getByText('李四')).toBeInTheDocument()
    const row2 = screen.getByText('李四').closest('tr') as HTMLElement
    expect(row2.querySelector('td[data-col="createTime"]')!.textContent).toBe('2026-11-20 16:30')
    expect(within(row2).queryAllByText('—')).toHaveLength(0)
    // the null-projection row renders BLANK type/body cells (AD-4: zero
    // resolvable items → null → blank, no filler)
    expect(row2.querySelector('td[data-col="examType"]')!.textContent).toBe('')
    expect(row2.querySelector('td[data-col="examBody"]')!.textContent).toBe('')
  })

  // Scenario: Status chips filter the list
  it('renders the FIVE dict-1032 report chips with the aggregated meter; toggling 诊断中 refetches with the token union', async () => {
    renderPage()
    await screen.findByText('张三')
    // the five report statuses, each with its per-chip meter sum (待诊断 = the
    // merged chip: REGISTERED 2 + IN_EXAM 3 = 5)
    await screen.findByRole('button', { name: '待诊断 5' })
    expect(screen.getByRole('button', { name: '诊断中 1' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '已诊断 0' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '已打印 0' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '已取消 0' })).toBeInTheDocument()
    // the multi-select toggle DROPS 诊断中 off the all-selected default → the
    // status IN-filter carries the UNION of the remaining chips' token sets
    fireEvent.click(screen.getByRole('button', { name: '诊断中 1' }))
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.status).toEqual(['REGISTERED', 'IN_EXAM', 'COMPLETED', 'PRINTED', 'CANCELLED'])
    })
    // the meter re-runs with the current query scope
    await waitFor(() => {
      expect(vi.mocked(usOrdersApi.statusCounts).mock.calls.length).toBeGreaterThan(1)
    })
  })

  // the merged-chip toggle granularity: clicking 待诊断 OFF drops BOTH its tokens
  // (a chip toggles its whole token set — the chip, not the member token, is the
  // selection unit)
  it('toggling the merged 待诊断 chip off drops BOTH member tokens from the filter', async () => {
    renderPage()
    await screen.findByText('张三')
    fireEvent.click(screen.getByRole('button', { name: '待诊断 5' }))
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.status).toEqual(['IN_DIAGNOSIS', 'COMPLETED', 'PRINTED', 'CANCELLED'])
    })
    // toggling it back ON restores the whole token set onto the remaining chips
    fireEvent.click(screen.getByRole('button', { name: '待诊断 5' }))
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.status).toEqual(['IN_DIAGNOSIS', 'COMPLETED', 'PRINTED', 'CANCELLED', 'REGISTERED', 'IN_EXAM'])
    })
  })

  it('the IN-set multi-selects commit ARRAYS on the wire (检查室 roomId / 患者来源 patientSource)', async () => {
    renderPage()
    await screen.findByText('张三')
    // the 检查室 multi-select: open + click the option (the house jsdom recipe)
    fireEvent.mouseDown(screen.getByRole('combobox', { name: '检查室条件' }))
    fireEvent.click(await pickOption('超声2室'))
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.roomId).toEqual([2])
    })
    // the 患者来源 multi-select: the same ARRAY semantics
    fireEvent.mouseDown(screen.getByRole('combobox', { name: '患者来源条件' }))
    fireEvent.click(await pickOption('门诊'))
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.patientSource).toEqual(['门诊'])
      // both IN-sets ride together on the refetch
      expect(call?.roomId).toEqual([2])
    })
  })

  it('the 更多条件 toggle expands/collapses the extras layer without losing entries', async () => {
    renderPage()
    await screen.findByText('张三')
    // expand: the extras fields appear (the demoted 登记时间 pair heads them,
    // EMPTY by default; the 检查时间 lead keeps its default-owns home in the key
    // fields per the 2026-12-02 ruling)
    fireEvent.click(screen.getByLabelText('更多条件'))
    expect(screen.getAllByLabelText('登记时间条件').length).toBeGreaterThan(0)
    expect(screen.getAllByLabelText('检查时间条件').length).toBeGreaterThan(0)
    expect(screen.getByLabelText('项目名称条件')).toBeInTheDocument()
    expect(screen.getAllByLabelText('报告时间条件').length).toBeGreaterThan(0)
    expect(screen.getByLabelText('报告医生条件')).toBeInTheDocument()
    expect(screen.getAllByLabelText('申请时间条件').length).toBeGreaterThan(0)
    expect(screen.getByLabelText('申请医生条件')).toBeInTheDocument()
    expect(screen.getByLabelText('申请科室条件')).toBeInTheDocument()
    // the extras are LIVE inputs — 检查项目 rides the examItemName wire param
    fireEvent.change(screen.getByLabelText('项目名称条件'), { target: { value: '腹部' } })
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.examItemName).toBe('腹部')
    })
    // collapse: the extras leave the DOM, the value survives the round-trip
    fireEvent.click(screen.getByLabelText('更多条件'))
    expect(screen.queryByLabelText('项目名称条件')).not.toBeInTheDocument()
    fireEvent.click(screen.getByLabelText('更多条件'))
    expect((screen.getByLabelText('项目名称条件') as HTMLInputElement).value).toBe('腹部')
  })

  // Scenario: Diagnosis action navigates to the real report workbench
  it('the row 诊断 icon action navigates to /us/report/{id} (no list mutation)', async () => {
    renderPage()
    await screen.findByText('张三')
    // one icon-only action per row (the ConsoleAction chrome: glyph + Tooltip)
    const diagButtons = screen.getAllByLabelText('诊断')
    expect(diagButtons).toHaveLength(2)
    // us-worklist-ops-columns-web W2 + user ruling 2026-12-07: 诊断 rides the
    // RCP `report` glyph (the verbatim iconfont port in ops-icons.tsx)
    expect(diagButtons[0].querySelector('.rcp-glyph-report')).toBeTruthy()
    fireEvent.click(diagButtons[0])
    // the carry (user ruling 2026-12-07): the row + the rail-expressible
    // conditions ride the history state — the workbench renders the strip from
    // the row and re-enters the queue under the diagnostic list's conditions
    expect(navigateFn).toHaveBeenCalledWith('/us/report/11', expect.objectContaining({
      state: expect.objectContaining({
        row: expect.objectContaining({ orderId: 11 }),
        query: expect.objectContaining({
          keyword: '',
          examStart: dayjs().format('YYYY-MM-DD 00:00:00'),
          examEnd: dayjs().format('YYYY-MM-DD 23:59:59'),
          status: expect.arrayContaining(['REGISTERED']),
          roomId: [],
        }),
      }),
    }))
    // no refetch, no lock side effect — pure navigation
    expect(vi.mocked(usOrdersApi.pageOrders).mock.calls.length).toBe(1)
  })

  // us-worklist-ops-columns-web W2 (the RCP diagnose grammar mirror — the
  // common-operator-wrap): each row carries the TWO visible icon actions
  // (诊断/影像) + the 更多 popover trigger, and the popover lists the collapsed
  // 申请单 + 下载影像 pair in the RCP order (申请单 first). The ops th widens
  // 76 → 120 → 140 (the 2026-12-07 second pass: uniform 22px icons + gap 10).
  it('the ops trio mirrors the RCP grammar: 诊断/影像 + the 更多 popover (申请单 first)', async () => {
    renderPage()
    await screen.findByText('张三')
    // three icon-only tooltip'd actions per row (the ConsoleAction chrome)
    expect(screen.getAllByLabelText('诊断')).toHaveLength(2)
    expect(screen.getAllByLabelText('影像')).toHaveLength(2)
    expect(screen.getAllByLabelText('更多')).toHaveLength(2)
    // 诊断 rides the RCP `report` glyph, NOT the enter arrow
    const row = screen.getByText('张三').closest('tr') as HTMLElement
    const diagBtn = within(row).getByLabelText('诊断')
    expect(diagBtn.querySelector('.rcp-glyph-report')).toBeTruthy()
    expect(diagBtn.querySelector('.anticon-arrow-right')).toBeNull()
    // the ops th width doubles (the trio's room — BOTH pins)
    const opsTh = document.querySelector('thead th[data-col="ops"]') as HTMLElement
    expect(opsTh.style.width).toBe('140px')
    expect(opsTh.style.minWidth).toBe('140px')
    // the popover content mounts ON click (the jsdom overlay gotcha: never
    // assert before mount)
    fireEvent.click(within(row).getByLabelText('更多'))
    const applyBtn = await screen.findByLabelText('申请单')
    const downloadBtn = screen.getByLabelText('下载影像')
    // the RCP order: 申请单 precedes 下载影像
    expect(applyBtn.compareDocumentPosition(downloadBtn) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
  })

  // W2 2.3① the click semantics: the imaging verbs are honest hints until the
  // 影像集成 proposal lands — message.info, no navigation, no list mutation.
  it('影像 and 下载影像 hint via message.info (no navigation, no refetch)', async () => {
    // the narrow seam: spy the message namespace's useMessage hook (the page
    // renders messageApi from it) — the rest of antd stays untouched
    const info = vi.fn()
    const spy = vi.spyOn(message, 'useMessage').mockReturnValue([
      { info, error: vi.fn(), warning: vi.fn(), success: vi.fn() } as never,
      null as never,
    ])
    try {
      renderPage()
      await screen.findByText('张三')
      const row = screen.getByText('张三').closest('tr') as HTMLElement
      fireEvent.click(within(row).getByLabelText('影像'))
      expect(info).toHaveBeenCalledWith('影像调阅将在影像集成提案落地后开放')
      // 下载影像 rides inside the 更多 popover
      fireEvent.click(within(row).getByLabelText('更多'))
      fireEvent.click(await screen.findByLabelText('下载影像'))
      expect(info).toHaveBeenCalledWith('影像下载将在影像集成提案落地后开放')
      // no navigation, no refetch — the hints are pure chrome
      expect(navigateFn).not.toHaveBeenCalled()
      expect(vi.mocked(usOrdersApi.pageOrders).mock.calls.length).toBe(1)
    } finally {
      spy.mockRestore()
    }
  })

  // W2 2.3② the 申请单 modal: the READ-ONLY 检查申请单 fact sheet built ONLY
  // from the row (the 16px fact idiom; the anchor bookingTime wins over
  // createTime — the card's read), footer close-ONLY.
  it('申请单 opens the read-only 检查申请单 modal built from the row (anchor + close-only footer)', async () => {
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(
      pageFixture([
        orderView({
          orderId: 11,
          roomName: '超声1室',
          examItems: [{ itemId: 1, itemName: '腹部彩超' }, { itemId: 3, itemName: '泌尿彩超' }],
          bookingTime: '2026-11-20 15:30:00',
          note: '胆囊息肉',
          applyDept: '门诊超声科',
          applyDoctor: '王医生',
          applyTime: '2026-11-20 14:00:00',
        }),
        orderView({
          orderId: 12,
          accessionNo: 'US26000002',
          patientSnapshot: { name: '李四', patId: 'P00000200', gender: 100402, age: '30岁' },
        }),
      ]) as never,
    )
    renderPage()
    await screen.findByText('张三')
    const row = screen.getByText('张三').closest('tr') as HTMLElement
    fireEvent.click(within(row).getByLabelText('更多'))
    fireEvent.click(await screen.findByLabelText('申请单'))
    const dialog = await screen.findByRole('dialog')
    expect(within(dialog).getByText('检查申请单')).toBeInTheDocument()
    // the fact pair: the label node's next sibling carries the value
    const factValue = (label: string) =>
      within(dialog).getByText(label).nextElementSibling!.textContent
    expect(factValue('患者姓名')).toBe('张三')
    expect(factValue('性别·年龄')).toBe('男 · 45岁')
    expect(factValue('就诊卡号')).toBe('C0001')
    expect(factValue('检查号')).toBe('US26000001')
    // the item names join 、 (the items column's read)
    expect(factValue('检查项目')).toBe('腹部彩超、泌尿彩超')
    expect(factValue('检查室')).toBe('超声1室')
    // the anchor: bookingTime wins over createTime
    expect(factValue('检查时间')).toBe('2026-11-20 15:30')
    expect(factValue('临床诊断')).toBe('胆囊息肉')
    expect(factValue('申请科室')).toBe('门诊超声科')
    expect(factValue('申请医生')).toBe('王医生')
    expect(factValue('申请时间')).toBe('2026-11-20 14:00')
    // the footer is close-ONLY (no ok/cancel pair); the two-CJK label rides
    // antd's default inter-char balance (关 闭) — normalize before matching
    const footer = dialog.querySelector('.ant-modal-footer') as HTMLElement
    expect(within(footer).getAllByRole('button').map((b) => (b.textContent ?? '').replace(/\s/g, ''))).toEqual(['关闭'])
  })

  // the no-filler grammar INSIDE the fact sheet: absent values render BLANK,
  // never a dash filler (the cell stamp's em dash never enters the modal)
  it('the 申请单 modal renders absent values BLANK (no dash filler)', async () => {
    renderPage()
    await screen.findByText('张三')
    // row 12 (李四): no room/note/apply facts/bookingTime/cardNo
    const row2 = screen.getByText('李四').closest('tr') as HTMLElement
    fireEvent.click(within(row2).getByLabelText('更多'))
    fireEvent.click(await screen.findByLabelText('申请单'))
    const dialog = await screen.findByRole('dialog')
    const factValue = (label: string) =>
      within(dialog).getByText(label).nextElementSibling!.textContent
    // 检查时间 falls back to createTime (the anchor read), the rest ride BLANK
    expect(factValue('检查时间')).toBe('2026-11-20 16:30')
    expect(factValue('就诊卡号')).toBe('')
    expect(factValue('检查室')).toBe('')
    expect(factValue('临床诊断')).toBe('')
    expect(factValue('申请科室')).toBe('')
    expect(factValue('申请医生')).toBe('')
    expect(factValue('申请时间')).toBe('')
  })

  it('重置 clears the typed filters back to the defaults (today 检查时间 + empty fields, chips untouched)', async () => {
    renderPage()
    await screen.findByText('张三')
    fireEvent.change(screen.getByLabelText('检查号条件'), { target: { value: 'US26000009' } })
    fireEvent.change(screen.getByLabelText('患者姓名条件'), { target: { value: '王五' } })
    fireEvent.mouseDown(screen.getByRole('combobox', { name: '检查室条件' }))
    fireEvent.click(await pickOption('1 号诊室'))
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.roomId).toEqual([1])
    })
    fireEvent.click(screen.getByRole('button', { name: '重置条件' }))
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.accessionNo).toBe('')
      expect(call?.patientName).toBe('')
    })
    const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
    // the IN-sets clear to the empty arrays (不过滤)
    expect(call?.roomId).toEqual([])
    expect(call?.patientSource).toEqual([])
    // the 检查时间 pair falls back to the TODAY default bounds; the demoted
    // 登记时间 pair stays EMPTY (不过滤)
    expect(call?.applyTimeStart).toBe(TODAY_START())
    expect(call?.applyTimeEnd).toBe(TODAY_END())
    expect(call?.createTimeStart).toBe('')
    expect(call?.createTimeEnd).toBe('')
    // the chips own the status filter — the default state rides unchanged (the
    // ALL-selected token union, user ruling 2026-12-02)
    expect(call?.status).toEqual(['REGISTERED', 'IN_EXAM', 'IN_DIAGNOSIS', 'COMPLETED', 'PRINTED', 'CANCELLED'])
  })

  it('renders NO dead verbs and no removed field: 打印/解锁/呼叫 never appear', async () => {
    renderPage()
    await screen.findByText('张三')
    // the verbs whose domains are not yet built SHALL NOT render (the spec's
    // dead-button prohibition) — they re-enter with the report-kernel proposals.
    // (列设置 + the 影像号 COLUMN re-entered with the 2026-12-02 column sync —
    // the registration model's mirror; the 影像号 QUERY FIELD stays off the band.)
    expect(screen.queryByLabelText('打印')).not.toBeInTheDocument()
    expect(screen.queryByLabelText('解锁')).not.toBeInTheDocument()
    expect(screen.queryByLabelText('呼叫')).not.toBeInTheDocument()
    // 影像号 left the band per the 2026-12-01 row ruling — the field AND its
    // patientId wire key stay off this page (the COLUMN is not the QUERY FIELD)
    expect(screen.queryByLabelText('影像号条件')).not.toBeInTheDocument()
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls[0]?.[0]
      expect(call?.patientId).toBeUndefined()
    })
    // the pager rides the shared ConsolePagination shape
    expect(screen.getByText('共 2 条')).toBeInTheDocument()
  })

  it('the 我的查询 popover renders over PAGE_KEY us/worklist (apply/设默认/删除/保存)', async () => {
    renderPage()
    await screen.findByText('张三')
    // the saved-search rides the shared search-filters API with the page key
    expect(searchFiltersApi.listFilters).toHaveBeenCalledWith('us/worklist')
    fireEvent.click(screen.getByLabelText('我的查询'))
    // the empty list state confirms the popover opened
    expect(await screen.findByText('暂无保存的查询')).toBeInTheDocument()
    expect(screen.getByText('保存当前条件')).toBeInTheDocument()
  })

  // us-worklist-style-sync-web: the registration wide stripe grammar (the worklist
  // spec rides the live idiom — the registration wide table's landed ruling)
  it('rows ride the registration stripe grammar (dict-hue bar, CANCELLED hatch + dim)', async () => {
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(
      pageFixture([
        orderView({ orderId: 21, patientSnapshot: { name: '张三', patId: 'P00000100', gender: 100401, age: '45岁', cardNo: 'C0001', patientSource: '门诊' } }),
        // the prereg future-ness pair (the registration 2026-12-02 ruling's
        // mirror): the FUTURE booking keeps the gray dash, the ARRIVED one reads
        // the solid hue
        orderView({
          orderId: 23,
          status: 'REGISTERED',
          registrationType: 'PRE_REGISTERED',
          bookingTime: dayjs().add(2, 'day').format('YYYY-MM-DD 09:17:00'),
          patientSnapshot: { name: '周八', patId: 'P00000400', gender: 100401, age: '40岁' },
        }),
        orderView({
          orderId: 24,
          status: 'REGISTERED',
          registrationType: 'PRE_REGISTERED',
          bookingTime: '2026-11-25 09:17:00',
          patientSnapshot: { name: '钱九', patId: 'P00000500', gender: 100402, age: '33岁' },
        }),
        orderView({ orderId: 22, status: 'CANCELLED', cancelReason: '重复登记', patientSnapshot: { name: '赵六', patId: 'P00000300', gender: 100401, age: '50岁' } }),
      ]) as never,
    )
    renderPage()
    await screen.findByText('张三')
    // the live row rides the dict-1032 hue (待诊断 = blue) via the row attribute
    const regRow = screen.getByText('张三').closest('tr') as HTMLElement
    expect(regRow.getAttribute('data-stripe')).toBe('blue')
    // the first cell carries the 6px stripe bar (the 2026-12-02 registration mirror)
    const bar = regRow.children[0].querySelector('[data-stripe]') as HTMLElement
    expect(bar).toBeTruthy()
    expect(bar.style.width).toBe('6px')
    // CANCELLED hatches + dims (the card stripe grammar)
    const cancelledRow = screen.getByText('赵六').closest('tr') as HTMLElement
    expect(cancelledRow.getAttribute('data-stripe')).toBe('hatch')
    expect(cancelledRow.style.opacity).toBe('0.55')
    // the prereg dash rides FUTURE-NESS (the registration 2026-12-02 ruling's
    // mirror): the FUTURE booking (today+2) keeps the gray dash; the ARRIVED
    // booking (the static fixture predates the run date) reads the solid hue
    const futureBar = (screen.getByText('周八').closest('tr') as HTMLElement).children[0].querySelector('[data-stripe]') as HTMLElement
    expect(futureBar.style.background).toContain('repeating-linear-gradient(180deg')
    const arrivedBar = (screen.getByText('钱九').closest('tr') as HTMLElement).children[0].querySelector('[data-stripe]') as HTMLElement
    expect(arrivedBar.style.background).not.toContain('repeating-linear-gradient')
  })

  it('the 2026-12-02 registration mirror sync: 16px first-cell pad + centered stamps on the default font', async () => {
    renderPage()
    await screen.findByText('张三')
    const row = screen.getByText('张三').closest('tr') as HTMLElement
    // the registration gap ruling: the 6px stripe pushes the first cell's left
    // padding to 16 (the 8px/5px pair retired there)
    expect((row.children[0] as HTMLElement).style.paddingLeft).toBe('16px')
    // the worklist's members of the registration centered family center
    // (检查室/状态/登记时间/检查号); the unlisted stay left
    for (const key of ['examRoom', 'status', 'createTime', 'accessionNo']) {
      const td = row.querySelector(`td[data-col="${key}"]`) as HTMLElement
      expect(td.style.textAlign, key).toBe('center')
    }
    // the stamps read the DEFAULT font (the 全部换默认 settlement — the worklist
    // table mono retires with it; the patient line 2 drops its mono too)
    expect((row.querySelector('td[data-col="accessionNo"]') as HTMLElement).style.fontFamily).toBe('')
    expect((row.querySelector('td[data-col="createTime"]') as HTMLElement).style.fontFamily).toBe('')
    const patientCell = row.querySelector('td[data-col="patient"]') as HTMLElement
    const line2 = patientCell.querySelector('div:nth-of-type(2)') as HTMLElement
    expect(line2.style.fontFamily).toBe('')
  })

  // the 2026-12-02 column sync: the 来源 COLUMN retires — the visit source rides
  // the patient cell's line 2 ALONE, in the registration tag grammar (the 24px
  // box + 8px side padding, never shrunk)
  it('the visit source rides the outlined tag (border + hue) on the patient line 2', async () => {
    renderPage()
    await screen.findByText('张三')
    // the fixture row rides 门诊 on the patient cell line 2 — the hue is the
    // registration pick's ruled cool trio (sage, the `sourceTagHues` token)
    const instances = screen.getAllByText('门诊')
    expect(instances.length).toBe(1)
    // cssstyle serializes hex as rgb() — normalize through a detached probe
    const probe = document.createElement('span')
    probe.style.color = '#7aa393'
    probe.style.borderColor = '#7aa393'
    for (const el of instances) {
      expect(el.style.color.toLowerCase()).toBe(probe.style.color.toLowerCase())
      expect(el.style.borderColor.toLowerCase()).toBe(probe.style.borderColor.toLowerCase())
      // the registration "边框压到文字" fix: the BOX grows (24px + 8px side
      // padding), never the font — the 16px glyphs breathe
      expect(el.style.height).toBe('24px')
      expect(el.style.padding).toBe('0px 8px')
      expect(el.style.fontSize).toBe('16px')
    }
    // row 2 (no snapshot source) renders NO tag at all (the no-filler grammar)
    const row2 = screen.getByText('李四').closest('tr') as HTMLElement
    expect(within(row2).queryByText('门诊')).toBeNull()
  })

  // us-worklist-style-sync-web: the empty-state copy syncs to the registration
  // unification (the 当日 prefix retired)
  it('the empty table renders 暂无诊断单 (the registration empty-state copy)', async () => {
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(pageFixture([]) as never)
    renderPage()
    expect(await screen.findByText('暂无诊断单')).toBeInTheDocument()
    expect(screen.queryByText(/当日/)).not.toBeInTheDocument()
  })

  // us-worklist-style-sync-web 2026-12-01 (user review follow-up): the ONE rail
  // card hosts the chips head, the query zone, the table and the pager — no split
  // bands, no ConsolePage gaps (the registration wide-state surface)
  it('the ONE rail card hosts the head, the query zone, the table and the pager', async () => {
    renderPage()
    await screen.findByText('张三')
    const card = screen.getByText('张三').closest('[data-rail-card]') as HTMLElement
    expect(card).toBeTruthy()
    // the chips head, the query grid and the shared pager all ride the SAME card
    expect(screen.getByRole('group', { name: '状态筛选' }).closest('[data-rail-card]')).toBe(card)
    expect(screen.getByLabelText('检查号条件').closest('[data-rail-card]')).toBe(card)
    expect(screen.getByText('共 2 条').closest('[data-rail-card]')).toBe(card)
    // the auto-refresh switch shares the tinted head row with the chips group
    // (the registration wide railHead idiom — button → wrapper span → head div)
    const sw = screen.getByLabelText('自动刷新')
    expect(sw.parentElement!.parentElement).toBe(screen.getByRole('group', { name: '状态筛选' }).parentElement)
  })

  // us-worklist-style-sync-web 2026-12-01 (user review follow-up): the auto-refresh
  // defaults ON (the 2026-12-01 registration board pick's mirror) and toggles off
  it('the auto-refresh switch defaults ON and toggles off', async () => {
    renderPage()
    await screen.findByText('张三')
    const sw = screen.getByRole('switch', { name: '自动刷新' })
    expect(sw.getAttribute('aria-checked')).toBe('true')
    fireEvent.click(sw)
    await waitFor(() => expect(sw.getAttribute('aria-checked')).toBe('false'))
  })

  // us-worklist-style-sync-web 2026-12-01 (user review follow-up): the action cell
  // rides the grid flow AFTER the extras (the registration DOM order) — expanded,
  // it is the LAST grid child; the collapsed default puts it after the six fields
  it('the action cell rides LAST in the band grid (extras expand before it)', async () => {
    renderPage()
    await screen.findByText('张三')
    fireEvent.click(screen.getByLabelText('更多条件'))
    await screen.findByLabelText('项目名称条件')
    // the action div is the grid's last child (the 更多条件 trigger lives in it)
    const grid = screen.getByLabelText('更多条件').closest('div')!.parentElement!
    expect(grid.lastElementChild!.contains(screen.getByLabelText('更多条件'))).toBe(true)
  })
})

// 列设置 drag popover (the registration batch-3 model's mirror — the 2026-12-02
// user ask 诊断页缺少列设置): the RCP TableHeader isomorph lives in the ops th,
// the {order, hidden} record rides localStorage us-worklist.columns.v2 (the
// us-worklist-ops-columns AD-8 bump — the type/body insert + the apply merge
// re-ruled the default order), the projection + drag + toggle grammar is the
// registration suite's mirror over the worklist's own key.
describe('列设置 drag popover (the registration model mirror)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    invalidateDictItemsCache()
    vi.mocked(useNavigate).mockReturnValue(navigateFn)
    vi.mocked(usOrdersApi.listStationRooms).mockResolvedValue([
      { id: 1, name: '1 号诊室' },
      { id: 2, name: '超声2室' },
    ])
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(
      pageFixture([
        orderView({ orderId: 11, roomName: '超声1室' }),
      ]) as never,
    )
    vi.mocked(usOrdersApi.statusCounts).mockResolvedValue(ZERO_COUNTS)
    vi.mocked(searchFiltersApi.listFilters).mockResolvedValue([])
    vi.mocked(dictsApi.fetchDictItemsMap).mockResolvedValue({
      1032: [
          { code: 103201, value: '待诊断', tag: 'blue' },
          { code: 103202, value: '诊断中', tag: 'amber' },
          { code: 103203, value: '已诊断', tag: 'green' },
          { code: 103204, value: '已打印', tag: 'green' },
          { code: 103205, value: '已取消', tag: 'gray' },
        ],
    })
    localStorage.removeItem('us-worklist.columns.v2')
  })

  afterEach(() => {
    localStorage.clear()
  })

  /** The popover root (the .clist content div rides an antd portal). */
  function colPop(): HTMLElement {
    return document.querySelector('.clist') as HTMLElement
  }
  function section(name: 'shown' | 'hidden'): HTMLElement {
    return colPop().querySelector(`[data-section="${name}"]`) as HTMLElement
  }
  /** The section's data-col sequence (the section IS the order projection). */
  function sectionKeys(name: 'shown' | 'hidden'): (string | null)[] {
    return Array.from(section(name).querySelectorAll('[data-col]')).map((el) => el.getAttribute('data-col'))
  }
  function headerKeys(): (string | null)[] {
    return Array.from(document.querySelectorAll('thead th')).map((th) => th.getAttribute('data-col'))
  }
  function colRow(name: 'shown' | 'hidden', key: string): HTMLElement {
    return section(name).querySelector(`[data-col="${key}"]`) as HTMLElement
  }
  /** jsdom has no DragEvent: fireEvent.dragOver builds a plain Event and the
   *  clientY init never survives the Event constructor — stamp the pointer half
   *  onto the event directly (0 = top half → insert before; >0 → insert after). */
  function dragOver(row: Element, clientY: number) {
    const event = createEvent.dragOver(row, { bubbles: true, cancelable: true })
    Object.defineProperty(event, 'clientY', { value: clientY })
    fireEvent(row, event)
  }

  async function openPopover() {
    renderPage()
    await screen.findByText('张三')
    fireEvent.click(screen.getByRole('button', { name: '列设置' }))
    await screen.findByText('表头设置')
  }

  // the 2026-12-02 final ruling (把列都加上) + the us-worklist-ops-columns
  // surgery (AD-7/AD-8): the FULL 18-column set renders — 检查类型/检查部位
  // insert between 检查时间 and 检查项目 (the backend projection), and the apply
  // doctor+dept pair merges into ONE applyDocDept column at the row tail
  const DEFAULT_ORDER = ['patient', 'status', 'patId', 'createTime', 'examRoom', 'accessionNo', 'examTime', 'examType', 'examBody', 'items', 'cardNo', 'registrar', 'reportTime', 'reportDoc', 'note', 'applyTime', 'applyDocDept']
  const DEFAULT_HEAD = [...DEFAULT_ORDER, 'ops']

  it('the ops header hosts the gear popover (title + 重置 + the two sections)', async () => {
    await openPopover()
    expect(screen.getByText('显示（拖拽排序）')).toBeInTheDocument()
    expect(screen.getByText('隐藏')).toBeInTheDocument()
    expect(within(colPop()).getByRole('button', { name: /重置/ })).toBeTruthy()
    expect(screen.queryByRole('menuitem')).not.toBeInTheDocument()
  })

  it('the popover projects the two sections from the order (患者 fixed, ops never listed)', async () => {
    await openPopover()
    expect(sectionKeys('shown')).toEqual(DEFAULT_ORDER)
    expect(sectionKeys('hidden')).toEqual([])
    const patientRow = colRow('shown', 'patient')
    expect(patientRow.getAttribute('draggable')).not.toBe('true')
    expect(within(patientRow).getByLabelText('lock')).toBeTruthy()
    const patientSwitch = within(patientRow).getByRole('switch') as HTMLButtonElement
    expect(patientSwitch.disabled).toBe(true)
    expect(patientSwitch.getAttribute('aria-checked')).toBe('true')
    const itemsRow = colRow('shown', 'items')
    expect(within(itemsRow).getByLabelText('holder')).toBeTruthy()
    expect(itemsRow.getAttribute('draggable')).toBe('true')
    expect(colPop().querySelector('[data-col="ops"]')).toBeNull()
  })

  it('toggling a shown row moves it to 隐藏 and hides its column (the record persists)', async () => {
    await openPopover()
    fireEvent.click(within(colRow('shown', 'status')).getByRole('switch'))
    expect(sectionKeys('hidden')).toEqual(['status'])
    expect(headerKeys()).toEqual([...DEFAULT_ORDER.filter((key) => key !== 'status'), 'ops'])
    expect(JSON.parse(localStorage.getItem('us-worklist.columns.v2') ?? 'null')).toEqual({
      order: DEFAULT_ORDER,
      hidden: ['status'],
    })
  })

  it('dragging a shown row reorders the table columns and commits the permutation', async () => {
    await openPopover()
    // 状态 onto the TOP half of 检查项目 → inserts BEFORE it (after the
    // type/body pair — 检查类型/检查部位 sit between 检查时间 and 检查项目)
    fireEvent.dragStart(colRow('shown', 'status'))
    dragOver(colRow('shown', 'items'), 0)
    fireEvent.dragEnd(colRow('shown', 'status'))
    expect(headerKeys()).toEqual(['patient', 'patId', 'createTime', 'examRoom', 'accessionNo', 'examTime', 'examType', 'examBody', 'status', 'items', 'cardNo', 'registrar', 'reportTime', 'reportDoc', 'note', 'applyTime', 'applyDocDept', 'ops'])
    expect(JSON.parse(localStorage.getItem('us-worklist.columns.v2') ?? 'null')).toEqual({
      order: ['patient', 'patId', 'createTime', 'examRoom', 'accessionNo', 'examTime', 'examType', 'examBody', 'status', 'items', 'cardNo', 'registrar', 'reportTime', 'reportDoc', 'note', 'applyTime', 'applyDocDept'],
      hidden: [],
    })
  })

  it('the record rehydrates: the stored order and hidden drive the render; 重置 restores', async () => {
    localStorage.setItem(
      'us-worklist.columns.v2',
      JSON.stringify({ order: ['patient', 'note', 'items', 'examRoom', 'status', 'accessionNo', 'registrar', 'examTime', 'reportDoc', 'reportTime', 'createTime'], hidden: ['accessionNo'] }),
    )
    await openPopover()
    // the stored shown keys hold their slots; the keys missing from the seed
    // repair-append at the tail IN THE DEFAULT ORDER
    expect(headerKeys()).toEqual(['patient', 'note', 'items', 'examRoom', 'status', 'registrar', 'examTime', 'reportDoc', 'reportTime', 'createTime', 'patId', 'examType', 'examBody', 'cardNo', 'applyTime', 'applyDocDept', 'ops'])
    expect(sectionKeys('shown')).toEqual(['patient', 'note', 'items', 'examRoom', 'status', 'registrar', 'examTime', 'reportDoc', 'reportTime', 'createTime', 'patId', 'examType', 'examBody', 'cardNo', 'applyTime', 'applyDocDept'])
    expect(sectionKeys('hidden')).toEqual(['accessionNo'])
    // 重置 restores the full default (the record rides it too)
    fireEvent.click(within(colPop()).getByRole('button', { name: /重置/ }))
    expect(headerKeys()).toEqual(DEFAULT_HEAD)
    expect(JSON.parse(localStorage.getItem('us-worklist.columns.v2') ?? 'null')).toEqual({
      order: DEFAULT_ORDER,
      hidden: [],
    })
  })

  // the AD-8 key bump: records under the OLD us-worklist.columns.v1 key carry
  // slots remembered from the retired order (the old applyDoctor/applyDept keys
  // among them) — they must NOT mask the new default; the reader reads the v2
  // key only, so fresh defaults win with NO migration code
  it('a stale record under the OLD v1 key degrades to the defaults (fresh defaults win, no migration)', async () => {
    localStorage.setItem(
      'us-worklist.columns.v1',
      JSON.stringify({ order: ['patient', 'note', 'items', 'examRoom', 'status', 'accessionNo', 'registrar', 'examTime', 'reportDoc', 'reportTime', 'createTime', 'applyDoctor', 'applyDept'], hidden: ['patId'] }),
    )
    await openPopover()
    expect(headerKeys()).toEqual(DEFAULT_HEAD)
    // the old record stays inert chrome — the first write lands the v2 key
    fireEvent.click(within(colRow('shown', 'items')).getByRole('switch'))
    expect(JSON.parse(localStorage.getItem('us-worklist.columns.v2') ?? 'null')).toEqual({
      order: DEFAULT_ORDER,
      hidden: ['items'],
    })
    expect(localStorage.getItem('us-worklist.columns.v1')).not.toBeNull()
  })
})
