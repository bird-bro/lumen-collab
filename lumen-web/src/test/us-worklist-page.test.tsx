import { fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { ConfigProvider } from 'antd'
import dayjs from 'dayjs'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import UsWorklistPage from '@/pages/us/worklist'
import * as usOrdersApi from '@/api/us-orders'
import type { UsOrderStatus, UsOrderView } from '@/api/us-orders'
import * as searchFiltersApi from '@/api/search-filters'
import * as dictsApi from '@/api/dicts'
import { useNavigate } from 'react-router-dom'
import { invalidateDictItemsCache } from '@/utils/dict-items'
import { themeConfig } from '@/theme'

/**
 * US 诊断页 (us-worklist-web tasks 3.1-3.2; spec delta `web-us-station` §
 * Worklist Page — the FOUR scenarios, the 2026-12-01 band-grammar revision, the
 * 2026-12-02 report-status vocabulary, the 2026-12-02 exam-time default): the
 * page opens on the TODAY 检查时间 range (the diagnostic day query IS exam-time
 * — the anchor COALESCE(booking_time, create_time) catches today's walk-ins AND
 * today's scheduled pre-registrations; the 登记时间 pair rides EMPTY) with the
 * merged 待诊断 chip active (the
 * token union REGISTERED + IN_EXAM), the dict-1032 five report-status chips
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
    roomName: null,
    pregnancyStatus: null,
    gestationalWeeks: null,
    note: null,
    applyDept: null,
    applyDoctor: null,
    applyTime: null,
    applyDeptId: null,
    applyDoctorId: null,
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
        orderView({ orderId: 11, roomName: '超声1室' }),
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
    vi.mocked(dictsApi.fetchDictItemsById).mockImplementation(async (catalId: number) => {
      if (catalId === 1004) {
        return [
          { code: 100401, value: '男' },
          { code: 100402, value: '女' },
          { code: 100403, value: '未知' },
        ]
      }
      if (catalId === 1023) {
        return [
          { code: 1, value: '门诊' },
          { code: 2, value: '住院' },
          { code: 3, value: '急诊' },
          { code: 4, value: '体检' },
        ]
      }
      if (catalId === 1032) {
        return [
          { code: 103201, value: '待诊断', tag: 'blue' },
          { code: 103202, value: '诊断中', tag: 'amber' },
          { code: 103203, value: '已诊断', tag: 'green' },
          { code: 103204, value: '已打印', tag: 'green' },
          { code: 103205, value: '已取消', tag: 'gray' },
        ]
      }
      return []
    })
  })

  // Scenario: Worklist opens on today's pending queue
  it('opens on the TODAY 检查时间 range with the 待诊断 chip active, the six-field band, and the two-line patient rows', async () => {
    renderPage()
    expect(await screen.findByText('张三')).toBeInTheDocument()
    // the default query = the 检查时间 pair bounded to today (the day query IS
    // exam-time, 2026-12-02: the anchor COALESCE(booking_time, create_time)
    // catches today's walk-ins AND today's scheduled pre-registrations) + the
    // MERGED 待诊断 chip's token union (REGISTERED + IN_EXAM — the report has
    // not started under either); the 登记时间 pair rides EMPTY (不过滤)
    const call = vi.mocked(usOrdersApi.pageOrders).mock.calls[0]?.[0]
    expect(call?.status).toEqual(['REGISTERED', 'IN_EXAM'])
    expect(call?.applyTimeStart).toBe(TODAY_START())
    expect(call?.applyTimeEnd).toBe(TODAY_END())
    expect(call?.createTimeStart).toBe('')
    expect(call?.createTimeEnd).toBe('')
    // the chips meter rides /orders/status-counts with the same scope
    expect(usOrdersApi.statusCounts).toHaveBeenCalled()
    // the 待诊断 chip is the ONLY active chip; its meter count is the SUM of the
    // member tokens (REGISTERED 2 + IN_EXAM 3 = 5, the per-chip aggregation)
    expect(await screen.findByRole('button', { name: '待诊断 5' })).toHaveAttribute('aria-pressed', 'true')
    expect(screen.getByRole('button', { name: '诊断中 1' })).toHaveAttribute('aria-pressed', 'false')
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
    // the two-line patient cell: L1 姓名 + 性别·年龄, L2 就诊卡号·来源 (the visit
    // source also rides its own 来源 column — two renders are the contract)
    expect(screen.getByText('男 · 45岁')).toBeInTheDocument()
    expect(screen.getByText('C0001')).toBeInTheDocument()
    expect(screen.getAllByText('门诊').length).toBeGreaterThanOrEqual(1)
    // the wide columns render the wire facts: 检查项目 / 检查号 / 检查室 / 登记时间
    expect(screen.getByText('腹部彩超')).toBeInTheDocument()
    expect(screen.getByText('US26000001')).toBeInTheDocument()
    expect(screen.getByText('超声1室')).toBeInTheDocument()
    expect(screen.getByText('2026-11-20 15:00')).toBeInTheDocument()
    // the second row renders (its null room/source/doctor degrade to the em dash)
    expect(screen.getByText('李四')).toBeInTheDocument()
    expect(screen.getByText('2026-11-20 16:30')).toBeInTheDocument()
    const row2 = screen.getByText('李四').closest('tr') as HTMLElement
    expect(within(row2).getAllByText('—').length).toBeGreaterThanOrEqual(2)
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
    // the multi-select toggle ADDS 诊断中 onto the default 待诊断 → the status
    // IN-filter carries the UNION of the active chips' token sets
    fireEvent.click(screen.getByRole('button', { name: '诊断中 1' }))
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.status).toEqual(['REGISTERED', 'IN_EXAM', 'IN_DIAGNOSIS'])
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
      expect(call?.status).toEqual([])
    })
    // toggling it back ON restores the whole token set
    fireEvent.click(screen.getByRole('button', { name: '待诊断 5' }))
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.status).toEqual(['REGISTERED', 'IN_EXAM'])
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

  // Scenario: Diagnosis action navigates to the workbench placeholder
  it('the row 诊断 icon action navigates to /us/diagnosis?orderId={id} (no list mutation)', async () => {
    renderPage()
    await screen.findByText('张三')
    // one icon-only action per row (the ConsoleAction chrome: glyph + Tooltip)
    const diagButtons = screen.getAllByLabelText('诊断')
    expect(diagButtons).toHaveLength(2)
    fireEvent.click(diagButtons[0])
    expect(navigateFn).toHaveBeenCalledWith('/us/diagnosis?orderId=11')
    // no refetch, no lock side effect — pure navigation
    expect(vi.mocked(usOrdersApi.pageOrders).mock.calls.length).toBe(1)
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
    // merged 待诊断 chip's token union)
    expect(call?.status).toEqual(['REGISTERED', 'IN_EXAM'])
  })

  it('renders NO dead verbs and no removed field: 打印/解锁/呼叫/列设置/影像号 never appear', async () => {
    renderPage()
    await screen.findByText('张三')
    // the verbs whose domains are not yet built SHALL NOT render (the spec's
    // dead-button prohibition) — they re-enter with the report-kernel proposals
    expect(screen.queryByLabelText('打印')).not.toBeInTheDocument()
    expect(screen.queryByLabelText('解锁')).not.toBeInTheDocument()
    expect(screen.queryByLabelText('呼叫')).not.toBeInTheDocument()
    // v1 fixes the nine columns — no column-set affordance
    expect(screen.queryByLabelText('列设置')).not.toBeInTheDocument()
    // 影像号 left the band per the 2026-12-01 row ruling — the field AND its
    // patientId wire key stay off this page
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

  // us-worklist-style-sync-web: the outlined RCP `.common-tag` port (the 2026-12-01
  // registration pick) — the visit source renders at BOTH the patient line 2 and the
  // 来源 column with the outlined chrome, never shrunk
  it('the visit source rides the outlined tag (border + hue, 20px tall) at both render spots', async () => {
    renderPage()
    await screen.findByText('张三')
    // the fixture row rides 门诊 at two spots: the patient cell line 2 AND its own
    // 来源 column — the hue is the registration pick's ruled cool trio (sage, the
    // `sourceTagHues` token; the 2026-12-02 sync retires the RCP orange)
    const instances = screen.getAllByText('门诊')
    expect(instances.length).toBeGreaterThanOrEqual(2)
    // cssstyle serializes hex as rgb() — normalize through a detached probe
    const probe = document.createElement('span')
    probe.style.color = '#7aa393'
    probe.style.borderColor = '#7aa393'
    for (const el of instances) {
      expect(el.style.color.toLowerCase()).toBe(probe.style.color.toLowerCase())
      expect(el.style.borderColor.toLowerCase()).toBe(probe.style.borderColor.toLowerCase())
      expect(el.style.height).toBe('20px')
    }
    // row 2 (no snapshot source) keeps the em dash in the 来源 column
    const row2 = screen.getByText('李四').closest('tr') as HTMLElement
    expect(within(row2).getAllByText('—').length).toBeGreaterThanOrEqual(2)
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
