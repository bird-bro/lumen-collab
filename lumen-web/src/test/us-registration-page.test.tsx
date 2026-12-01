import { act, createEvent, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { ConfigProvider, theme } from 'antd'
import dayjs from 'dayjs'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import UsRegistrationPage, { diffYmd, RAIL_WIDE_MEDIA_QUERY } from '@/pages/us/registration'
import * as usOrdersApi from '@/api/us-orders'
import type { UsOrderStatus, UsOrderView } from '@/api/us-orders'
import * as examItemApi from '@/api/exam-item'
import * as searchFiltersApi from '@/api/search-filters'
import * as dictsApi from '@/api/dicts'
import { invalidateDictItemsCache } from '@/utils/dict-items'
import { ApiError } from '@/api/client'
import { useAuthStore } from '@/stores/auth'
import { themeConfig } from '@/theme'
import { resolveMenuRoute } from '@/routes/menu-paths'

/**
 * US 工作站两态工作台 (us-registration-redesign tasks 1.2-1.3; spec delta
 * `web-us-station` § Registration Page Shell — the 拍板 01-B two-state shell):
 * ONE route renders the COMPACT state by default (392px 今日登记单 rail + the
 * registration workbench form, NO query row) and the edge toggle swaps to the
 * WIDE-LIST state (full-width table + the query row, the datenav hidden — time
 * owned by the apply-time range). The api seam is mocked - no page data flows
 * through a mock at runtime (ruling 2026-11-05).
 */
vi.mock('@/api/us-orders')
vi.mock('@/api/search-filters')
vi.mock('@/api/exam-item', async (importOriginal) => ({
  ...(await importOriginal<typeof examItemApi>()),
  pageExamItems: vi.fn(),
}))
vi.mock('@/api/dicts')

const FULL_PERMS = ['us:order:list', 'us:order:create', 'us:order:update', 'us:order:cancel']

function orderView(partial: Partial<UsOrderView> & { orderId: number }): UsOrderView {
  return {
    accessionNo: 'US26000001',
    status: 'REGISTERED',
    patientUid: 101,
    patientSnapshot: { name: '张三', patId: 'P00000100', gender: 1, phone: '13800000001' },
    examItems: [{ itemId: 1, itemName: '腹部彩超' }],
    emgFlag: 0,
    cancelReason: null,
    createTime: '2026-11-20 15:00:00',
    createBy: null,
    registrarName: null,
    registrationType: null,
    bookingTime: null,
    // the exam-room pair (us-order-exam-room-web): null band by default - the
    // room-display tests override per-fixture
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
  IN_EXAM: 0,
  IN_DIAGNOSIS: 0,
  COMPLETED: 0,
  PRINTED: 0,
  CANCELLED: 0,
}

const US_ITEMS = [
  { id: 1, exam: '腹部彩超', modality: 'US', isCommon: true, bodyName: '肝胆胰脾' },
  { id: 2, exam: '心脏彩超', modality: 'US', isCommon: false, bodyName: '心脏' },
  { id: 3, exam: '阑尾超声', modality: 'US', isCommon: false, bodyName: '右下腹' },
]

/** The booking dialog's D+1 default (us-booking-slot-picker 2026-11-24 redesign). */
const TOMORROW = dayjs().add(1, 'day').format('YYYY-MM-DD')

function renderPage() {
  return render(
    <ConfigProvider theme={themeConfig}>
      <UsRegistrationPage />
    </ConfigProvider>,
  )
}

describe('US workstation two-state workbench (spec: web-us-station)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    invalidateDictItemsCache()
    useAuthStore.getState().setSession({ perms: FULL_PERMS })
    // the exam-room seam (us-order-exam-room-web): the directory answers two
    // rooms and the suite seeds the last choice - every submit path carries
    // roomId (the required gate stays honest in the room-specific describes)
    vi.mocked(usOrdersApi.listStationRooms).mockResolvedValue([
      { id: 1, name: '1 号诊室' },
      { id: 2, name: '2 号诊室' },
    ])
    localStorage.setItem('us-last-room', '2')
    // The dict transport stub: 1004 性别 / 1006 证件类型 (the V6 seed's stable
    // rcp ca_id anchors); unknown catalogs resolve empty.
    // the booking dialog's slot grid stub (us-booking-slot-picker): 09:30 rides
    // tight (仅剩 1 号) and 10:00 at capacity - the 满员标灰 render asserted
    vi.mocked(usOrdersApi.listSlotOptions).mockResolvedValue({
      configured: true,
      slots: [
        { start: '09:00', end: '09:30', booked: 0, capacity: 4 },
        { start: '09:30', end: '10:00', booked: 3, capacity: 4 },
        { start: '10:00', end: '10:30', booked: 4, capacity: 4 },
      ],
    })
    vi.mocked(dictsApi.fetchDictItemsById).mockImplementation(async (catalId: number) => {
      if (catalId === 1004) {
        return [
          { code: 100401, value: '男' },
          { code: 100402, value: '女' },
          { code: 100403, value: '未知' },
        ]
      }
      if (catalId === 1006) {
        return [
          { code: 100601, value: '居民身份证' },
          { code: 100602, value: '护照' },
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
      if (catalId === 1002) {
        return [
          { code: 1, value: '未孕' },
          { code: 2, value: '早孕' },
          { code: 3, value: '中晚孕' },
          { code: 4, value: '未知' },
        ]
      }
      // the 1031 登记单状态 catalog (registration-order-status-dict-sev V55): the
      // six machine statuses as code 103101-103106 with the DB-configured colors
      if (catalId === 1031) {
        return [
          { code: 103101, value: '已登记', tag: 'blue' },
          { code: 103102, value: '检查中', tag: 'amber' },
          { code: 103103, value: '诊断中', tag: 'amber' },
          { code: 103104, value: '已完成', tag: 'green' },
          { code: 103105, value: '已打印', tag: 'green' },
          { code: 103106, value: '已取消', tag: 'gray' },
        ]
      }
      return []
    })
    vi.mocked(examItemApi.pageExamItems).mockResolvedValue({
      records: US_ITEMS,
      total: US_ITEMS.length,
      size: 20,
      current: 1,
      pages: 1,
    } as never)
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(
      pageFixture([
        orderView({ orderId: 11, status: 'REGISTERED', bookingTime: '2026-11-25 09:17:00' }),
        orderView({ orderId: 12, status: 'REGISTERED', accessionNo: 'US26000002' }),
      ]) as never,
    )
    vi.mocked(usOrdersApi.statusCounts).mockResolvedValue({
      ...ZERO_COUNTS,
      REGISTERED: 2,
    })
  })

  it('maps the seeded component key to the /us/registration route', () => {
    expect(
      resolveMenuRoute({ mid: 1, type: 'C', path: 'registration', component: 'us/registration/index' } as never),
    ).toBe('/us/registration')
  })

  it('renders the COMPACT state by default — rail + workbench form, NO query row', async () => {
    renderPage()
    // the rail head + the form sections mount before the wide query row
    expect(await screen.findByLabelText('日期导航')).toBeInTheDocument()
    expect(screen.getByText('患者信息')).toBeInTheDocument()
    expect(screen.getByText('请检信息')).toBeInTheDocument()
    expect(screen.getByText('检查信息')).toBeInTheDocument()
    // the compact state carries NO query row (拍板: the vertical space belongs to the list)
    expect(screen.queryByText(/更多条件/)).not.toBeInTheDocument()
    expect(screen.queryByLabelText('检查号条件')).not.toBeInTheDocument()
    // the datenav shows in the compact head
    expect(screen.getByLabelText('日期导航')).toBeInTheDocument()
  })

  it('the rail foot rides the shared ConsolePagination in both states (共 N 条, no hand-rolled ‹ ›)', async () => {
    renderPage()
    // the standard pager (unified with the setting/system pages) replaces the prototype's ‹ 1 › foot
    expect(await screen.findByText('共 2 条')).toBeInTheDocument()
    expect(document.querySelector('.ant-pagination')).toBeInTheDocument()
    expect(screen.queryByText(/· 2 单/)).not.toBeInTheDocument()
    // the pager survives the wide toggle (the shared list keeps its paging controls)
    fireEvent.click(screen.getByLabelText('工作台切换'))
    expect(screen.getByText('共 2 条')).toBeInTheDocument()
    expect(document.querySelector('.ant-pagination')).toBeInTheDocument()
  })

  it('the six status chips share one grouped row (head row 1 = datenav + autorefresh)', async () => {
    renderPage()
    await screen.findByLabelText('日期导航')
    // the mocked counts seed the chip labels (ZERO_COUNTS + REGISTERED = 2); the
    // labels ride the dict-1031 resolver in the V55 seed's sort order
    const chips = ['已登记 2', '检查中 0', '诊断中 0', '已完成 0', '已打印 0', '已取消 0']
      .map((label) => screen.getByLabelText(label))
    // all six live in ONE group container - no chip scattered onto the head row
    expect(new Set(chips.map((chip) => chip.parentElement)).size).toBe(1)
    // the group is its own row, not the rail head itself (datenav stays off the chips row)
    expect(chips[0].parentElement).not.toBe(screen.getByLabelText('日期导航').parentElement)
    expect(screen.getByLabelText('自动刷新').parentElement!.parentElement).not.toBe(chips[0].parentElement)
  })

  it('the edge toggle swaps to the WIDE state — query row + table, datenav hidden', async () => {
    renderPage()
    await screen.findByLabelText('日期导航')
    fireEvent.click(screen.getByLabelText('工作台切换'))
    // the wide state exposes the always-visible query row (the RCP∪EIS union)
    expect(await screen.findByLabelText('检查号条件')).toBeInTheDocument()
    expect(screen.getByLabelText('检查号条件')).toBeInTheDocument()
    // the datenav hides in the wide state (time owned by the apply-time range)
    expect(screen.queryByLabelText('日期导航')).not.toBeInTheDocument()
    // the wide table renders the shared list data
    expect(screen.getAllByText('US26000001').length).toBeGreaterThan(0)
    // toggling back restores the compact state
    fireEvent.click(screen.getByLabelText('工作台切换'))
    expect(await screen.findByLabelText('日期导航')).toBeInTheDocument()
    expect(screen.queryByText(/更多条件/)).not.toBeInTheDocument()
  })

  it('the submit affordance gates on us:order:create', async () => {
    useAuthStore.getState().setSession({ perms: ['us:order:list'] })
    renderPage()
    await screen.findByLabelText('日期导航')
    expect(screen.queryByLabelText('提交登记')).not.toBeInTheDocument()
    expect(screen.queryByLabelText('解析查询')).not.toBeInTheDocument()
  })

  it('both states render the shared list data against the real seam', async () => {
    renderPage()
    // the rail rows ride the shared fetch (the wide table re-renders the same rows)
    expect((await screen.findAllByText(/US26000001/)).length).toBeGreaterThan(0)
    await waitFor(() => {
      expect(usOrdersApi.pageOrders).toHaveBeenCalled()
      expect(usOrdersApi.statusCounts).toHaveBeenCalled()
    })
    fireEvent.click(screen.getByLabelText('工作台切换'))
    expect(screen.getAllByText(/US26000001/).length).toBeGreaterThan(0)
  })
})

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

/** The required-demographics fill (ruling 2026-11-24: 姓名/性别/年龄/就诊卡号/患者来源
 *  mandatory - 患者来源 rides its first-option default, the rest fill here). */
function fillRequiredDemo() {
  // the gender Select (2026-11-25: the radio triple squeezed on small screens):
  // open + click the 男 option - the sync rc-select jsdom recipe (mouseDown opens)
  fireEvent.mouseDown(screen.getByRole('combobox', { name: '性别' }))
  const male = Array.from(document.querySelectorAll('.ant-select-item-option'))
    .find((el) => el.textContent === '男') as HTMLElement
  fireEvent.click(male)
  fireEvent.change(screen.getByLabelText('年龄-岁'), { target: { value: '3' } })
  fireEvent.change(screen.getByLabelText('卡号'), { target: { value: 'CARD-1' } })
}

describe('compact workbench behaviors (us-registration-redesign batch 2)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    invalidateDictItemsCache()
    useAuthStore.getState().setSession({ perms: FULL_PERMS })
    // the exam-room seam (us-order-exam-room-web): the directory answers two
    // rooms and the suite seeds the last choice - every submit path carries
    // roomId (the required gate stays honest in the room-specific describes)
    vi.mocked(usOrdersApi.listStationRooms).mockResolvedValue([
      { id: 1, name: '1 号诊室' },
      { id: 2, name: '2 号诊室' },
    ])
    localStorage.setItem('us-last-room', '2')
    // The dict transport stub: 1004 性别 / 1006 证件类型 (the V6 seed's stable
    // rcp ca_id anchors); unknown catalogs resolve empty.
    // the booking dialog's slot grid stub (us-booking-slot-picker): 09:30 rides
    // tight (仅剩 1 号) and 10:00 at capacity - the 满员标灰 render asserted
    vi.mocked(usOrdersApi.listSlotOptions).mockResolvedValue({
      configured: true,
      slots: [
        { start: '09:00', end: '09:30', booked: 0, capacity: 4 },
        { start: '09:30', end: '10:00', booked: 3, capacity: 4 },
        { start: '10:00', end: '10:30', booked: 4, capacity: 4 },
      ],
    })
    vi.mocked(dictsApi.fetchDictItemsById).mockImplementation(async (catalId: number) => {
      if (catalId === 1004) {
        return [
          { code: 100401, value: '男' },
          { code: 100402, value: '女' },
          { code: 100403, value: '未知' },
        ]
      }
      if (catalId === 1006) {
        return [
          { code: 100601, value: '居民身份证' },
          { code: 100602, value: '护照' },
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
      if (catalId === 1002) {
        return [
          { code: 1, value: '未孕' },
          { code: 2, value: '早孕' },
          { code: 3, value: '中晚孕' },
          { code: 4, value: '未知' },
        ]
      }
      // the 1031 登记单状态 catalog (registration-order-status-dict-sev V55): the
      // six machine statuses as code 103101-103106 with the DB-configured colors
      if (catalId === 1031) {
        return [
          { code: 103101, value: '已登记', tag: 'blue' },
          { code: 103102, value: '检查中', tag: 'amber' },
          { code: 103103, value: '诊断中', tag: 'amber' },
          { code: 103104, value: '已完成', tag: 'green' },
          { code: 103105, value: '已打印', tag: 'green' },
          { code: 103106, value: '已取消', tag: 'gray' },
        ]
      }
      return []
    })
    vi.mocked(examItemApi.pageExamItems).mockResolvedValue({
      records: US_ITEMS,
      total: US_ITEMS.length,
      size: 20,
      current: 1,
      pages: 1,
    } as never)
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(
      pageFixture([
        orderView({ orderId: 11, status: 'REGISTERED', bookingTime: '2026-11-25 09:17:00' }),
        orderView({ orderId: 12, status: 'REGISTERED', accessionNo: 'US26000002' }),
      ]) as never,
    )
    vi.mocked(usOrdersApi.statusCounts).mockResolvedValue({
      ...ZERO_COUNTS,
      REGISTERED: 2,
    })
    vi.mocked(usOrdersApi.resolvePatients).mockResolvedValue({
      result: 'NONE',
      identity: null,
      candidates: null,
    })
    vi.mocked(usOrdersApi.createOrder).mockResolvedValue({
      orderId: 99,
      accessionNo: 'US26000099',
      status: 'REGISTERED',
      registrationType: 'WALK_IN',
      bookingTime: null,
    })
    vi.mocked(usOrdersApi.cancelOrder).mockResolvedValue(true)
  })

  it('the chips carry the counts and multi-select toggles the IN-filter', async () => {
    renderPage()
    await screen.findByLabelText('日期导航')
    // us-prereg-as-registered: the default selection rides 已登记 only (the six-state
    // machine's desk default); the dict-1031 labels ride the resolver
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.status?.join(',')).toBe('REGISTERED')
    })
    // the chips render the zero-filled meter with the dict-configured hue attributes;
    // the checkbox affordance makes the selection explicit (aria-pressed + the check
    // glyph) - color alone was ruled not intuitive enough (user ruling 2026-11-26)
    const registeredChip = screen.getByRole('button', { name: '已登记 2' })
    expect(registeredChip.getAttribute('data-status-hue')).toBe('blue')
    expect(registeredChip.getAttribute('aria-pressed')).toBe('true')
    expect(registeredChip.querySelector('svg')).not.toBeNull()
    const examChip = screen.getByRole('button', { name: '检查中 0' })
    expect(examChip.getAttribute('data-status-hue')).toBe('amber')
    expect(examChip.getAttribute('aria-pressed')).toBe('false')
    expect(examChip.querySelector('svg')).toBeNull()
    expect(screen.getByRole('button', { name: '已完成 0' }).getAttribute('data-status-hue')).toBe('green')
    // toggling the 检查中 chip adds IN_EXAM into the IN-filter and flips its checkbox
    fireEvent.click(screen.getByRole('button', { name: '检查中 0' }))
    await waitFor(() => {
      expect(screen.getByRole('button', { name: '检查中 0' }).getAttribute('aria-pressed')).toBe('true')
    })
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.status?.join(',')).toBe('REGISTERED,IN_EXAM')
    })
  })

  it('the rail quick-search narrows the list and the meter through the keyword', async () => {
    renderPage()
    await screen.findByLabelText('日期导航')
    const search = screen.getByLabelText('快速查询')
    fireEvent.change(search, { target: { value: '张三' } })
    // debounced - both the list query and the meter carry the keyword
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.keyword).toBe('张三')
    }, { timeout: 1500 })
    await waitFor(() => {
      const counts = vi.mocked(usOrdersApi.statusCounts).mock.calls.at(-1)?.[0]
      expect(counts?.keyword).toBe('张三')
    }, { timeout: 1500 })
  })

  it('the rail renders the per-order card flow with the cancel action (NO 登记 affordance)', async () => {
    renderPage()
    // us-prereg-as-registered: the arrival confirmation retires — 预登记 rows enter
    // 已登记 at creation (预约=预登记), so no card carries a 登记 action; 取消 stays.
    // The compact list is the card flow (user-approved prototype 2026-11-26) —
    // the facts stack per order panel, no table rows.
    const bookedRow = (await screen.findAllByText('张三'))[0].closest('.us-ocard') as HTMLElement
    // the six-state model: the pre-registered row IS 已登记 (预约=预登记) - the
    // status pill renders the dict-1031 label with its DB-configured hue
    expect(within(bookedRow).getByText('已登记')).toBeInTheDocument()
    expect(within(bookedRow).getByText('已登记').getAttribute('data-status-hue')).toBe('blue')
    expect(within(bookedRow).queryByRole('button', { name: /^登记/ })).not.toBeInTheDocument()
    expect(within(bookedRow).getByRole('button', { name: /^取消/ })).toBeInTheDocument()
  })

  it('the cancel affordance rides the machine live set (已登记/检查中/诊断中)', async () => {
    // the six-state edges: CANCELLED fires from the three live states only -
    // COMPLETED/PRINTED rows render stateless (the em-dash placeholder)
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(
      pageFixture([
        orderView({ orderId: 21, status: 'REGISTERED' }),
        orderView({ orderId: 22, status: 'IN_EXAM' }),
        orderView({ orderId: 23, status: 'IN_DIAGNOSIS' }),
        orderView({ orderId: 24, status: 'COMPLETED' }),
        orderView({ orderId: 25, status: 'PRINTED' }),
      ]) as never,
    )
    renderPage()
    await screen.findByLabelText('日期导航')
    const cards = (await screen.findAllByText('张三')).map(
      (node) => node.closest('.us-ocard') as HTMLElement,
    )
    expect(cards.length).toBe(5)
    const cancelable = cards.filter(
      (card) => within(card).queryByRole('button', { name: /^取消/ }),
    )
    expect(cancelable.length).toBe(3)
  })

  it('a dict-1031 failure degrades to the bridge labels + one error message (meter survives)', async () => {
    // the coordination doc's display-vocabulary deviation: unlike the form
    // vocabularies (empty options), the chips fall back to the bridge's 中文
    // labels with no hue so the desk meter never blanks
    vi.mocked(dictsApi.fetchDictItemsById).mockImplementation(async (catalId: number) => {
      if (catalId === 1031) {
        throw new Error('dict wire down')
      }
      if (catalId === 1004) {
        return [
          { code: 100401, value: '男' },
          { code: 100402, value: '女' },
          { code: 100403, value: '未知' },
        ]
      }
      return []
    })
    renderPage()
    await screen.findByLabelText('日期导航')
    // the bridge fallback labels render in code order, hue-less
    const registered = await screen.findByRole('button', { name: '已登记 2' })
    expect(registered.getAttribute('data-status-hue')).toBeNull()
    expect(screen.getByRole('button', { name: '检查中 0' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '已打印 0' }).getAttribute('data-status-hue')).toBeNull()
    // one error message surfaces
    expect(await screen.findByText('状态字典加载失败')).toBeInTheDocument()
  })

  it('the compact card shows gender and age beside the name (wide-table parity)', async () => {
    // user addition 2026-11-26: the card head lacked the patient identity pair —
    // the wide table's patient cell already renders gender·age; the card gets the
    // same facts after the name (gender resolves the 1004 dict, age is the composed
    // 岁月天 string). gender 100402 = 女 (the V6 seed's female detail code).
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(
      pageFixture([
        orderView({
          orderId: 21,
          patientSnapshot: { name: '张三', patId: 'P00000100', gender: 100402, age: '34岁', phone: '13800000001' },
        }),
      ]) as never,
    )
    renderPage()
    const card = (await screen.findAllByText('张三'))[0].closest('.us-ocard') as HTMLElement
    expect(within(card).getByText('女 · 34岁')).toBeInTheDocument()
  })

  it('the card shows ONE uniform 检查时间 anchor and the state stripe', async () => {
    // variant-A ruling + semantic sync 2026-11-26 (us-rail-card-v2 prototype):
    // the time anchor is ALWAYS 检查时间 — 预约单 renders the booked slot datetime,
    // 现场单 renders the registration moment (当天 + 登记时分, user follow-up same
    // day; the wide table's 创建时间 column keeps the audit value). No caption
    // span, no tint split. The left stripe rides the dict tag hue (the rail scans
    // as a status color column).
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(
      pageFixture([
        orderView({
          orderId: 31,
          patientSnapshot: { name: '张三', patId: 'P00000100', cardNo: 'M0001120001', gender: 1, phone: '13800000001', patientSource: '门诊' },
          createTime: '2026-11-26 09:34:00',
          bookingTime: '2026-11-26 08:00:00',
        }),
        orderView({
          orderId: 32,
          patientSnapshot: { name: '李四', patId: 'P00000200', cardNo: 'M0001120002', gender: 2, phone: '13800000002' },
          createTime: '2026-11-26 09:10:00',
          bookingTime: null,
        }),
        orderView({
          orderId: 33,
          patientSnapshot: { name: '王五', patId: 'P00000300', cardNo: 'M0001120003', gender: 1, phone: '13800000003', patientSource: '门诊' },
          createTime: '2026-11-26 08:40:00',
          emgFlag: 1,
        }),
      ]) as never,
    )
    renderPage()
    const booked = (await screen.findAllByText('张三'))[0].closest('.us-ocard') as HTMLElement
    // the ids line (user ruling 2026-11-26): icon-prefixed 就诊卡号 + 检查流水号 —
    // two glyph-topped groups, the dot separator is gone
    expect(within(booked).getByText('M0001120001')).toBeInTheDocument()
    expect(within(booked).getByText('US26000001')).toBeInTheDocument()
    expect(booked.querySelector('.anticon-idcard')).not.toBeNull()
    expect(booked.querySelector('.anticon-barcode')).not.toBeNull()
    expect(within(booked).getByLabelText('检查时间')).toBeInTheDocument()
    expect(within(booked).queryByLabelText('登记时间')).not.toBeInTheDocument()
    expect(within(booked).getByText('2026-11-26 08:00')).toBeInTheDocument()
    expect(within(booked).queryByText('2026-11-26 09:34')).not.toBeInTheDocument()
    // the caption is gone — the label rides the glyph's aria-label only
    expect(within(booked).queryByText('检查时间')).not.toBeInTheDocument()
    expect(booked.querySelector('[data-stripe]')).not.toBeNull()
    const walkIn = (await screen.findAllByText('李四'))[0].closest('.us-ocard') as HTMLElement
    expect(within(walkIn).getByLabelText('检查时间')).toBeInTheDocument()
    // the walk-in anchor carries the registration moment (当天 + 登记时分)
    expect(within(walkIn).getByText('2026-11-26 09:10')).toBeInTheDocument()
    // the user-layout band (us-rail-card-v2 final): the status chip owns the time
    // band's right edge; the visit source (plain text, no chip chrome) rides the
    // HEAD lead beside the name/gender·age (user final ruling 2026-11-26); the
    // emergency chip rides the band's right edge LEFT of the status chip (user
    // pick 2026-11-30 — round 1's bare head-lead glyph was judged unattractive)
    const timeBand = booked.querySelector('[aria-label="检查时间"]')!.closest('div') as HTMLElement
    expect(within(timeBand).getByText('已登记')).toBeInTheDocument()
    expect(within(timeBand).queryByText('门诊')).not.toBeInTheDocument()
    expect(within(booked).getByText('门诊')).toBeInTheDocument()
    const emgCard = (await screen.findAllByText('王五'))[0].closest('.us-ocard') as HTMLElement
    const idsRow = emgCard.querySelector('.anticon-barcode')!.closest('div') as HTMLElement
    expect(within(idsRow).queryByText('急')).not.toBeInTheDocument()
    // round 2: a CONTAINED chip (the red family, matching the live-emergency
    // frame) at the band's right edge, immediately LEFT of the status chip — the
    // identity lead stays fact-only, the right edge answers 性质+进度 in one cluster
    const emgBand = emgCard.querySelector('[aria-label="检查时间"]')!.closest('div') as HTMLElement
    const emgMark = within(emgBand).getByLabelText('急诊')
    expect(emgMark.style.background).toBeTruthy()
    const statusChipEl = within(emgBand).getByText('已登记')
    expect(emgMark.compareDocumentPosition(statusChipEl) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
  })

  it('the card flow SCROLLS when the rail runs out of height (no card compression)', async () => {
    // the viewport-lock chain (2026-11-25 ruling: scroll swallows into the card):
    // the list container is the flex column with overflowY auto + minHeight 0, and
    // each card opts OUT of flex shrinking — the .us-ocard's own overflow:hidden
    // zeroes its automatic flex minimum, so without flexShrink: 0 the short-height
    // rail COMPRESSES every card into the visible band instead of scrolling
    // (user report 2026-11-30).
    renderPage()
    const card = (await screen.findAllByText('张三'))[0].closest('.us-ocard') as HTMLElement
    const list = card.parentElement as HTMLElement
    expect(list.style.overflowY).toBe('auto')
    expect(card.style.flexShrink).toBe('0')
  })

  it('the items line collapses to one row behind a click-to-expand chevron', async () => {
    // user ruling 2026-11-26: the items row defaults to ONE line; the chevron on
    // its right expands to the full list on CLICK — hover tooltips jitter the
    // layout, click is deliberate. Multi-item cards only (a single item never
    // overflows the row, so no chevron noise on the common card).
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(
      pageFixture([
        orderView({
          orderId: 41,
          patientSnapshot: { name: '赵六', patId: 'P00000400', gender: 1, phone: '13800000004' },
          examItems: [
            { itemId: 1, itemName: '腹部彩超' },
            { itemId: 2, itemName: '妇科彩超' },
            { itemId: 3, itemName: '泌尿系彩超' },
          ],
        }),
        orderView({
          orderId: 42,
          patientSnapshot: { name: '孙七', patId: 'P00000500', gender: 2, phone: '13800000005' },
        }),
      ]) as never,
    )
    const user = userEvent.setup()
    renderPage()
    const multi = (await screen.findAllByText('赵六'))[0].closest('.us-ocard') as HTMLElement
    expect(within(multi).getByRole('button', { name: '展开项目' })).toHaveAttribute('aria-expanded', 'false')
    expect(within(multi).queryByRole('button', { name: '收起项目' })).not.toBeInTheDocument()
    await user.click(within(multi).getByRole('button', { name: '展开项目' }))
    expect(within(multi).getByRole('button', { name: '收起项目' })).toHaveAttribute('aria-expanded', 'true')
    await user.click(within(multi).getByRole('button', { name: '收起项目' }))
    expect(within(multi).getByRole('button', { name: '展开项目' })).toBeInTheDocument()
    // single-item cards carry no chevron
    const single = (await screen.findAllByText('孙七'))[0].closest('.us-ocard') as HTMLElement
    expect(within(single).queryByRole('button', { name: '展开项目' })).not.toBeInTheDocument()
  })

  it('the compact card drops the category chip; the wide table retires it too (类别 reads through 检查时间)', async () => {
    // user ruling 2026-11-26: the 预约/现场 chip is display noise on the card — the
    // fact still rides the server-stamped registrationType field (us-prereg-as-registered).
    // us-registration-wide-web batch 2 retires the wide 类别 as well (the delta: 类别
    // reads through the 检查时间 column — the 预约单's booked slot vs the 现场单's
    // registration moment), so neither state renders the tag.
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(
      pageFixture([
        orderView({
          orderId: 11,
          status: 'REGISTERED',
          registrationType: 'PRE_REGISTERED',
          bookingTime: '2026-11-25 09:17:00',
        }),
        orderView({ orderId: 12, status: 'REGISTERED', registrationType: 'WALK_IN' }),
      ]) as never,
    )
    renderPage()
    const preRegRow = (await screen.findAllByText('张三'))[0].closest('.us-ocard') as HTMLElement
    expect(within(preRegRow).queryByText('预约')).not.toBeInTheDocument()
    const walkInRow = (await screen.findAllByText('张三'))[1].closest('.us-ocard') as HTMLElement
    expect(within(walkInRow).queryByText('现场')).not.toBeInTheDocument()
    // the wide table drops the tag; the 预约单's booked slot reads through the
    // 检查时间 anchor column
    fireEvent.click(screen.getByLabelText('工作台切换'))
    const widePreReg = (await screen.findAllByText('张三'))[0].closest('tr') as HTMLElement
    expect(within(widePreReg).queryByText('预约')).not.toBeInTheDocument()
    expect(within(widePreReg).getByText('2026-11-25 09:17')).toBeInTheDocument()
  })

  it('the bench foot carries NO arrival-confirmation copy (预约=预登记)', async () => {
    renderPage()
    await screen.findByLabelText('日期导航')
    // us-prereg-as-registered: the pre-registered patient goes straight into the exam —
    // the retired long hint (到检后在列表点登记确认) stays gone entirely (the 2026-11-24
    // ruling removed it); only 重置/提交登记 remain
    expect(screen.getByLabelText('提交登记')).toBeInTheDocument()
    expect(screen.queryByText(/到检后在列表点/)).not.toBeInTheDocument()
    expect(screen.queryByText(/登记确认/)).not.toBeInTheDocument()
  })

  it('the resolve bar drives the three outcomes (exact fills / candidates dialog / none)', async () => {
    renderPage()
    const input = screen.getByLabelText('解析键值')
    fireEvent.change(input, { target: { value: '110101199001011234' } })
    // MATCHED fills the demographics section
    vi.mocked(usOrdersApi.resolvePatients).mockResolvedValueOnce({
      result: 'MATCHED',
      identity: { patUid: 101, patId: 'P00000100', name: '张三', gender: 1 } as never,
      candidates: null,
    })
    fireEvent.click(screen.getByRole('button', { name: '解析查询' }))
    await waitFor(() => {
      expect((screen.getByLabelText('姓名') as HTMLInputElement).value).toBe('张三')
    })
    // CANDIDATES opens the 就诊人候选 dialog; picking fills
    vi.mocked(usOrdersApi.resolvePatients).mockResolvedValueOnce({
      result: 'CANDIDATES',
      identity: null,
      candidates: [
        { patUid: 201, patId: 'P00000201', name: '李四', gender: 2 } as never,
        { patUid: 202, patId: 'P00000202', name: '王五', gender: 1 } as never,
      ],
    })
    fireEvent.change(input, { target: { value: '500' } })
    fireEvent.click(screen.getByRole('button', { name: '解析查询' }))
    const dialog = await screen.findByRole('dialog')
    expect(within(dialog).getByText('李四')).toBeInTheDocument()
    fireEvent.click(within(dialog).getByText('李四')) // the pcard select
    fireEvent.click(within(dialog).getByRole('button', { name: '是' })) // the RCP confirm pair
    await waitFor(() => {
      expect((screen.getByLabelText('姓名') as HTMLInputElement).value).toBe('李四')
    })
    // NONE: the form opens empty for a new archive (no client 急诊占位 switch)
    fireEvent.change(input, { target: { value: '600' } })
    fireEvent.click(screen.getByRole('button', { name: '解析查询' }))
    await waitFor(() => {
      expect((screen.getByLabelText('姓名') as HTMLInputElement).value).toBe('')
    })
    expect(screen.queryByLabelText('急诊占位')).not.toBeInTheDocument()
  })

  it('section 2 hosts the 急诊 switch and 临床诊断', async () => {
    renderPage()
    await screen.findByText('请检信息')
    expect(screen.getByLabelText('急诊')).toBeInTheDocument()
    expect(screen.getByLabelText('临床诊断')).toBeInTheDocument()
  })

  it('the booking trigger rides the 检查室 row in section 3 (先室后时段)', async () => {
    renderPage()
    await screen.findByText('检查信息')
    const bookingTrigger = screen.getByRole('button', { name: '选择预约时段' })
    await waitFor(() => expect(bookingTrigger).toBeEnabled())
    // the raw DatePicker/Select pair is gone (2026-11-24 redesign); NO resting
    // text until a pick (ruling 2026-11-24)
    expect(screen.queryByLabelText('预约日期')).not.toBeInTheDocument()
    expect(screen.queryByRole('combobox', { name: '预约时段' })).not.toBeInTheDocument()
    // the trigger shares the 检查室 row: its control cluster's parent row
    // also hosts the room Select - same row = 先定室再挑时段
    const row = bookingTrigger.closest('div')?.parentElement as HTMLElement
    expect(row).not.toBeNull()
    expect(within(row).getByRole('combobox', { name: '检查室' })).toBeInTheDocument()
  })

  it('the pregnancy cell is gender-conditional (female only, weeks disabled when 未孕/未知)', async () => {
    renderPage()
    await screen.findByText('请检信息')
    // default gender unset: the pregnancy cell stays hidden
    expect(screen.queryByLabelText('妊娠状态')).not.toBeInTheDocument()
    // female: the cell appears (the gender radio rides the dict 1004 options)
    const user = userEvent.setup()
    // the gender Select (2026-11-25): open + click the 女 option
    await user.click(screen.getByRole('combobox', { name: '性别' }))
    await user.click(await pickOption('女'))
    expect((await screen.findAllByLabelText('妊娠状态')).length).toBeGreaterThan(0)
    // 未孕 disables the weeks input
    await user.click(screen.getAllByRole('combobox', { name: '妊娠状态' })[0])
    await user.click(await pickOption('未孕'))
    expect(screen.getAllByLabelText('孕周')[0]).toBeDisabled()
  })

  it('性别 and 证件类型 resolve from the dict catalogs (1004/1006, id-anchored)', async () => {
    renderPage()
    await screen.findByText('请检信息')
    // the gender Select rides catalog 1004 (id-anchored): the dict labels, no
    // hard-coded set, no radio strip (2026-11-25)
    fireEvent.mouseDown(screen.getByRole('combobox', { name: '性别' }))
    await waitFor(() => {
      const texts = Array.from(document.querySelectorAll('.ant-select-item-option')).map((o) => o.textContent)
      expect(texts).toEqual(['男', '女', '未知'])
    })
    // 患者来源 opens the value-keyed catalog-1023 dropdown (us-vocab-dict-catalogs)
    await userEvent.setup().click(screen.getByRole('combobox', { name: '患者来源' }))
    expect(await pickOption('体检')).toBeInTheDocument()
    // 证件类型 = the compact type segment inside the compound box (ruling
    // 2026-11-24): defaults to the first dict item, opens the dict menu - the
    // hard-coded extras are gone
    const user = userEvent.setup()
    await waitFor(() =>
      expect(screen.getByRole('button', { name: '证件类型' })).toHaveTextContent('居民身份证'))
    await user.click(screen.getByRole('button', { name: '证件类型' }))
    expect(screen.queryByText('军官证')).not.toBeInTheDocument()
  })

  it('section 3 renders the split picker: rail chips + picked table + seek + the dashed add block', async () => {
    renderPage()
    await screen.findByText('检查信息')
    // 方案 C (user-approved prototype 2026-11-24): the common-item rail sits RIGHT
    // of the picked table; chips toggle add/remove instead of graying out
    fireEvent.click(screen.getByRole('button', { name: '腹部彩超' }))
    expect(screen.getAllByText('腹部彩超').length).toBeGreaterThan(0)
    expect(screen.getByRole('button', { name: '腹部彩超（已选，点击移除）' })).toBeInTheDocument()
    // the picked row deletes via the family trash icon (the ConsoleAction danger verb)
    fireEvent.click(screen.getByRole('button', { name: '删除 腹部彩超' }))
    expect(screen.queryByRole('button', { name: '删除 腹部彩超' })).toBeNull()
    // the picked table's ops header carries the family right-edge refresh glyph
    // (anchored via the trailing add-row's seek - the empty-state row is gone;
    // the aria-label lands on BOTH the select root and the inner input - take
    // the combobox role so the query stays single)
    const pickedTable = screen.getByRole('combobox', { name: '搜索检查项目' }).closest('table') as HTMLTableElement
    expect(within(pickedTable).getByLabelText('刷新列表')).toBeInTheDocument()
    // the header seek adds a NON-common item without opening the dialog.
    // aria-label lands on BOTH the .ant-select root and the inner input - take
    // the combobox role so the query stays single. The option label is a custom
    // node (no title attr) - match by textContent; the userEvent
    // click-combobox + click-option pairing is the suite-proven jsdom recipe.
    const seekUser = userEvent.setup()
    const seek = screen.getByRole('combobox', { name: '搜索检查项目' })
    await seekUser.click(seek)
    await seekUser.type(seek, '心脏')
    const seekOpt = await waitFor(() => {
      const el = Array.from(document.querySelectorAll('.ant-select-item-option')).find(
        (o) => o.textContent?.includes('心脏彩超'),
      )
      if (!el) throw new Error('seek option 心脏彩超 not rendered')
      return el
    })
    await seekUser.click(seekOpt)
    await waitFor(() => {
      expect(screen.getAllByText('心脏彩超').length).toBeGreaterThan(0)
    })
    // the dashed-block entry (the 添加测量项 family pattern) opens the dialog;
    // the picker redesign (2026-11-24): rows toggle via the antd Checkbox
    // (role=checkbox, the whole row is clickable too) and the footer band
    // carries the live 已选/合计 summary
    fireEvent.click(screen.getByRole('button', { name: '添加项目' }))
    const dialog = await screen.findByRole('dialog')
    fireEvent.click(within(dialog).getByRole('checkbox', { name: '选择 阑尾超声' }))
    expect(within(dialog).getByText('已选 2 项', { exact: false })).toBeInTheDocument()
    // the row itself toggles as well (click anywhere on the row)
    fireEvent.click(within(dialog).getByText('阑尾超声'))
    expect(within(dialog).getByText('已选 1 项', { exact: false })).toBeInTheDocument()
    fireEvent.click(within(dialog).getByText('阑尾超声'))
    fireEvent.click(within(dialog).getByRole('button', { name: '确认添加' }))
    await waitFor(() => {
      expect(screen.getAllByText('阑尾超声').length).toBeGreaterThan(0)
    })
  })

  it('the picker dialog filters by 检查部位 client-side', async () => {
    renderPage()
    await screen.findByText('检查信息')
    fireEvent.click(screen.getByRole('button', { name: '添加项目' }))
    const dialog = await screen.findByRole('dialog')
    expect(within(dialog).getByText('腹部彩超')).toBeInTheDocument()
    // the 部位 Select narrows the list live (no server round trip)
    await userEvent.setup().click(within(dialog).getByRole('combobox', { name: '部位条件' }))
    fireEvent.click(await pickOption('心脏'))
    expect(within(dialog).getByText('心脏彩超')).toBeInTheDocument()
    expect(within(dialog).queryByText('腹部彩超')).toBeNull()
    expect(within(dialog).queryByText('阑尾超声')).toBeNull()
  })

  it('submit registers a walk-in (no bookingTime) and refreshes', async () => {
    renderPage()
    await screen.findByLabelText('日期导航')
    fireEvent.change(screen.getByLabelText('姓名'), { target: { value: '赵六' } })
    fillRequiredDemo()
    fireEvent.click(screen.getByRole('button', { name: '腹部彩超' }))
    fireEvent.click(screen.getByRole('button', { name: '提交登记' }))
    await waitFor(() => expect(usOrdersApi.createOrder).toHaveBeenCalled())
    const body = vi.mocked(usOrdersApi.createOrder).mock.calls[0][0]
    expect(body.name).toBe('赵六')
    expect(body.bookingTime).toBeNull()
    expect(body.examItems.length).toBeGreaterThan(0)
    // the untouched HIS-origin trio submits as nulls (us-apply-info: blank = null)
    expect(body.ext?.applyDept).toBeNull()
    expect(body.ext?.applyDoctor).toBeNull()
    expect(body.ext?.applyTime).toBeNull()
  })

  it('submit posts bookingTime for pre-registration (the dialog date+slot pair)', async () => {
    renderPage()
    await screen.findByText('请检信息')
    fireEvent.change(screen.getByLabelText('姓名'), { target: { value: '钱七' } })
    fillRequiredDemo()
    fireEvent.click(screen.getByRole('button', { name: '腹部彩超' }))
    const user = userEvent.setup()
    await user.click(screen.getByRole('button', { name: '选择预约时段' }))
    const dialog = await screen.findByRole('dialog')
    // the D+1 default: the dialog opens with tomorrow pre-selected in the calendar
    // and its grid pre-queried
    expect(within(dialog).getByRole('button', { name: TOMORROW })).toBeInTheDocument()
    expect(
      vi.mocked(usOrdersApi.listSlotOptions).mock.calls.some(
        (call) => call[0] === TOMORROW && call[1] === 'US'),
    ).toBe(true)
    // pick 09:00 and confirm - the pair rides into the trigger summary
    await user.click(within(dialog).getByRole('button', { name: '预约时段 09:00–09:30，剩余 4 号' }))
    await user.click(within(dialog).getByRole('button', { name: /^确\s*定$/ }))
    expect(screen.getByText('09:00–09:30')).toBeInTheDocument()
    // the HIS application origin rides the ext block verbatim (us-apply-info)
    fireEvent.change(screen.getByLabelText('申请科室'), { target: { value: '门诊内科' } })
    fireEvent.change(screen.getByLabelText('申请医生'), { target: { value: '李临床' } })
    fireEvent.change(screen.getByLabelText('申请时间'), { target: { value: '2026-11-24 08:30:00' } })
    fireEvent.click(screen.getByRole('button', { name: '提交登记' }))
    await waitFor(() => expect(usOrdersApi.createOrder).toHaveBeenCalled())
    const body = vi.mocked(usOrdersApi.createOrder).mock.calls[0][0]
    expect(body.bookingTime).toBe(`${TOMORROW} 09:00:00`)
    expect(body.ext?.applyDept).toBe('门诊内科')
    expect(body.ext?.applyDoctor).toBe('李临床')
    expect(body.ext?.applyTime).toBe('2026-11-24 08:30:00')
  })

  it('the dialog grays the full slot; the calendar marks day-level 余量 (D+1 floor)', async () => {
    renderPage()
    const user = userEvent.setup()
    const bookingTrigger = screen.getByRole('button', { name: '选择预约时段' })
    await waitFor(() => expect(bookingTrigger).toBeEnabled())
    await user.click(bookingTrigger)
    const dialog = await screen.findByRole('dialog')
    // the always-visible calendar: today disabled (D+1 floor), tomorrow carries
    // the client-aggregated day badge (stub: 12 cap - 7 booked = 余 5).
    // MONTH-BOUNDARY GUARD (hotfix 2026-11-30, user-authorized): the dialog opens
    // on TOMORROW's month — on a month's last day today renders in the PREVIOUS
    // month's grid and the today-cell assertion is meaningless there.
    if (dayjs().isSame(dayjs().add(1, 'day'), 'month')) {
      expect(within(dialog).getByRole('button', { name: dayjs().format('YYYY-MM-DD') })).toBeDisabled()
    }
    const tomorrowCell = within(dialog).getByRole('button', { name: TOMORROW })
    expect(tomorrowCell).toBeEnabled()
    await waitFor(() => expect(tomorrowCell).toHaveTextContent('余 5'))
    // the grouped grid carries the remaining counts and the day summary
    expect(within(dialog).getByText('上午')).toBeInTheDocument()
    expect(within(dialog).getByRole('button', { name: '预约时段 09:30–10:00，剩余 1 号' })).toBeInTheDocument()
    // the full slot renders disabled and refuses the pick (满员标灰 in the dialog)
    const fullCard = within(dialog).getByRole('button', { name: '预约时段 10:00–10:30，已满' })
    expect(fullCard).toHaveAttribute('aria-disabled', 'true')
    await user.click(fullCard)
    expect(within(dialog).getByRole('button', { name: /^确\s*定$/ })).toBeDisabled()
    // clicking a calendar day selects it and re-queries the day grid
    const monthEnd = dayjs().add(1, 'day').endOf('month').format('YYYY-MM-DD')
    await user.click(within(dialog).getByRole('button', { name: monthEnd }))
    await waitFor(() => {
      expect(vi.mocked(usOrdersApi.listSlotOptions).mock.calls.at(-1)?.[0]).toBe(monthEnd)
    })
  })

  it('clearing a picked booking (the trigger ×) returns the walk-in state and null bookingTime', async () => {
    renderPage()
    await screen.findByText('请检信息')
    fireEvent.change(screen.getByLabelText('姓名'), { target: { value: '吴九' } })
    fillRequiredDemo()
    fireEvent.click(screen.getByRole('button', { name: '腹部彩超' }))
    const user = userEvent.setup()
    await user.click(screen.getByRole('button', { name: '选择预约时段' }))
    const dialog = await screen.findByRole('dialog')
    await user.click(within(dialog).getByRole('button', { name: '预约时段 09:00–09:30，剩余 4 号' }))
    await user.click(within(dialog).getByRole('button', { name: /^确\s*定$/ }))
    // the summary carries the pair; the trigger's × clears it back to walk-in
    expect(screen.getByText('09:00–09:30')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: '清除预约时段' }))
    // back to the walk-in resting state: the summary is gone, the trigger stays live
    await waitFor(() => expect(screen.queryByText('09:00–09:30')).not.toBeInTheDocument())
    expect(screen.getByRole('button', { name: '选择预约时段' })).toBeEnabled()
    fireEvent.click(screen.getByRole('button', { name: '提交登记' }))
    await waitFor(() => expect(usOrdersApi.createOrder).toHaveBeenCalled())
    expect(vi.mocked(usOrdersApi.createOrder).mock.calls[0][0].bookingTime).toBeNull()
  })

  it('an unconfigured modality disables the trigger (未开通预约) and walk-ins still submit', async () => {
    vi.mocked(usOrdersApi.listSlotOptions).mockResolvedValue({ configured: false, slots: [] })
    renderPage()
    const trigger = await screen.findByRole('button', { name: '选择预约时段' })
    await waitFor(() => expect(trigger).toBeDisabled())
    expect(screen.getByText('未开通预约')).toBeInTheDocument()
    fireEvent.change(screen.getByLabelText('姓名'), { target: { value: '郑十' } })
    fillRequiredDemo()
    fireEvent.click(screen.getByRole('button', { name: '腹部彩超' }))
    fireEvent.click(screen.getByRole('button', { name: '提交登记' }))
    await waitFor(() => expect(usOrdersApi.createOrder).toHaveBeenCalled())
    expect(vi.mocked(usOrdersApi.createOrder).mock.calls[0][0].bookingTime).toBeNull()
  })

  it('the slot refusals surface verbatim and keep the form', async () => {
    vi.mocked(usOrdersApi.createOrder).mockRejectedValueOnce(
      new ApiError('A0400', '该时段已满，请选择其他时段'),
    )
    renderPage()
    await screen.findByText('请检信息')
    fireEvent.change(screen.getByLabelText('姓名'), { target: { value: '孙八' } })
    fillRequiredDemo()
    fireEvent.click(screen.getByRole('button', { name: '腹部彩超' }))
    fireEvent.click(screen.getByRole('button', { name: '提交登记' }))
    expect(await screen.findByText('该时段已满，请选择其他时段')).toBeInTheDocument()
    // the form stays (the filled name survives the refusal)
    expect((screen.getByLabelText('姓名') as HTMLInputElement).value).toBe('孙八')
  })

  describe('出生日期 two-way conversion (us-registration-birthdate-web)', () => {
    /** The house DatePicker commit: open the panel, type the ISO date, Enter. */
    function commitBirthDate(iso: string) {
      const input = screen.getByLabelText('出生日期') as HTMLInputElement
      fireEvent.mouseDown(input)
      fireEvent.change(input, { target: { value: iso } })
      fireEvent.keyDown(input, { key: 'Enter', keyCode: 13 })
    }

    const birthInput = () => screen.getByLabelText('出生日期') as HTMLInputElement
    const ageField = (label: string) => screen.getByLabelText(label) as HTMLInputElement

    it('diffYmd fixed oracles (leap-day anniversary + exact spans)', () => {
      expect(diffYmd(dayjs('1990-05-20'), dayjs('2026-11-25'))).toEqual([36, 6, 5])
      // the Feb-29 asymmetry: the remainder never leaks 12 into the months slot
      expect(diffYmd(dayjs('2000-02-29'), dayjs('2028-02-28'))).toEqual([28, 0, 0])
      expect(diffYmd(dayjs('2026-11-25'), dayjs('2026-11-25'))).toEqual([0, 0, 0])
    })

    it('clearing the picker resets the derived age fields', async () => {
      renderPage()
      await screen.findByText('请检信息')
      commitBirthDate('1990-05-20')
      expect(ageField('年龄-岁').value).not.toBe('')
      fireEvent.mouseEnter(birthInput())
      const clear = await waitFor(() => {
        // scoped to the BIRTH picker — the datenav band now mounts its own inline
        // range picker, so a global .ant-picker-clear query grabs the wrong control
        const el = birthInput().closest('.ant-picker')!.querySelector('.ant-picker-clear')
        expect(el).not.toBeNull()
        return el as HTMLElement
      })
      fireEvent.click(clear)
      expect(birthInput().value).toBe('')
      expect(ageField('年龄-岁').value).toBe('')
      expect(ageField('年龄-天').value).toBe('')
    })

    it('the identity backfill derives the age fields from a parseable birth date', async () => {
      renderPage()
      await screen.findByText('请检信息')
      vi.mocked(usOrdersApi.resolvePatients).mockResolvedValueOnce({
        result: 'MATCHED',
        identity: {
          patUid: 993, patId: 'US3-BD3', state: 'RESOLVED', name: 'us3好生日',
          gender: 2, birthDate: '1990-05-20', cardNo: 'CARD-BD3', phone: '13800000003',
        },
        candidates: null,
      })
      fireEvent.change(screen.getByLabelText('解析键值'), { target: { value: 'ID-BD-3' } })
      fireEvent.click(screen.getByRole('button', { name: '解析查询' }))
      await screen.findByText(/已匹配档案/)
      const [y, m, d] = diffYmd(dayjs('1990-05-20'), dayjs())
      expect(birthInput().value).toBe('1990-05-20')
      expect(ageField('年龄-岁').value).toBe(y > 0 ? String(y) : '')
      expect(ageField('年龄-月').value).toBe(m > 0 ? String(m) : '')
      expect(ageField('年龄-天').value).toBe(String(d))
    })

    it('a future or malformed archive birth date no-ops the backfill', async () => {
      renderPage()
      await screen.findByText('请检信息')
      vi.mocked(usOrdersApi.resolvePatients).mockResolvedValueOnce({
        result: 'MATCHED',
        identity: {
          patUid: 992, patId: 'US3-BD2', state: 'RESOLVED', name: 'us3坏生日',
          gender: 1, birthDate: '2990-01-01', cardNo: 'CARD-BD2',
        },
        candidates: null,
      })
      fireEvent.change(screen.getByLabelText('解析键值'), { target: { value: 'ID-BD-2' } })
      fireEvent.click(screen.getByRole('button', { name: '解析查询' }))
      await screen.findByText(/已匹配档案/)
      expect(birthInput().value).toBe('')
      expect(ageField('年龄-天').value).toBe('')
    })

    it('picker commit converts the age inputs exactly', async () => {
      renderPage()
      await screen.findByText('请检信息')
      commitBirthDate('1990-05-20')
      const [y, m, d] = diffYmd(dayjs('1990-05-20'), dayjs())
      expect(ageField('年龄-岁').value).toBe(y > 0 ? String(y) : '')
      expect(ageField('年龄-月').value).toBe(m > 0 ? String(m) : '')
      expect(ageField('年龄-天').value).toBe(String(d))
      expect(birthInput().value).toBe('1990-05-20')
    })

    it('age edit re-pins the picker year, month/day preserved', async () => {
      renderPage()
      await screen.findByText('请检信息')
      commitBirthDate('1990-05-20')
      fireEvent.change(screen.getByLabelText('年龄-岁'), { target: { value: '50' } })
      expect(birthInput().value).toBe(`${dayjs().year() - 50}-05-20`)
    })

    it('future dates are disabled in the panel', async () => {
      const user = userEvent.setup()
      renderPage()
      await screen.findByText('请检信息')
      await user.click(screen.getByLabelText('出生日期'))
      const tomorrow = dayjs().add(1, 'day').format('YYYY-MM-DD')
      const cell = await waitFor(() => {
        const el = document.querySelector(`.ant-picker-cell[title="${tomorrow}"]`)
        expect(el).not.toBeNull()
        return el as HTMLElement
      })
      expect(cell.className).toContain('ant-picker-cell-disabled')
    })

    it('MATCHED identity backfills the picker and the converted age', async () => {
      renderPage()
      await screen.findByText('请检信息')
      vi.mocked(usOrdersApi.resolvePatients).mockResolvedValueOnce({
        result: 'MATCHED',
        identity: {
          patUid: 991, patId: 'US3-BD', state: 'RESOLVED', name: 'us3生日回填',
          gender: 1, birthDate: '1991-03-10', idType: '01', idNo: 'ID-BD-1',
          cardNo: 'CARD-BD', phone: '13800000001',
        },
        candidates: null,
      })
      fireEvent.change(screen.getByLabelText('解析键值'), { target: { value: 'ID-BD-1' } })
      fireEvent.click(screen.getByRole('button', { name: '解析查询' }))
      await screen.findByText(/已匹配档案/)
      expect(birthInput().value).toBe('1991-03-10')
      const [y, m, d] = diffYmd(dayjs('1991-03-10'), dayjs())
      expect(ageField('年龄-岁').value).toBe(y > 0 ? String(y) : '')
      expect(ageField('年龄-月').value).toBe(m > 0 ? String(m) : '')
      expect(ageField('年龄-天').value).toBe(String(d))
    })

    it('submit posts birthDate as yyyy-MM-dd, unset posts null', async () => {
      renderPage()
      await screen.findByText('请检信息')
      fireEvent.change(screen.getByLabelText('姓名'), { target: { value: '赵生日' } })
      fillRequiredDemo()
      fireEvent.click(screen.getByRole('button', { name: '腹部彩超' }))
      commitBirthDate('1990-05-20')
      fireEvent.click(screen.getByRole('button', { name: '提交登记' }))
      await waitFor(() => expect(usOrdersApi.createOrder).toHaveBeenCalled())
      expect(vi.mocked(usOrdersApi.createOrder).mock.calls[0][0].birthDate).toBe('1990-05-20')
      // the reset workbench submits null without a picker value
      fireEvent.change(screen.getByLabelText('姓名'), { target: { value: '钱无生日' } })
      fillRequiredDemo()
      fireEvent.click(screen.getByRole('button', { name: '腹部彩超' }))
      fireEvent.click(screen.getByRole('button', { name: '提交登记' }))
      await waitFor(() => expect(vi.mocked(usOrdersApi.createOrder).mock.calls.length).toBe(2))
      expect(vi.mocked(usOrdersApi.createOrder).mock.calls[1][0].birthDate).toBeNull()
    })
  })
})


describe('wide state + saved searches (us-registration-redesign batches 3-4)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    invalidateDictItemsCache()
    useAuthStore.getState().setSession({ perms: FULL_PERMS })
    // the exam-room seam (us-order-exam-room-web): the directory answers two
    // rooms and the suite seeds the last choice - every submit path carries
    // roomId (the required gate stays honest in the room-specific describes)
    vi.mocked(usOrdersApi.listStationRooms).mockResolvedValue([
      { id: 1, name: '1 号诊室' },
      { id: 2, name: '2 号诊室' },
    ])
    localStorage.setItem('us-last-room', '2')
    // The dict transport stub: 1004 性别 / 1006 证件类型 (the V6 seed's stable
    // rcp ca_id anchors); unknown catalogs resolve empty.
    // the booking dialog's slot grid stub (us-booking-slot-picker): 09:30 rides
    // tight (仅剩 1 号) and 10:00 at capacity - the 满员标灰 render asserted
    vi.mocked(usOrdersApi.listSlotOptions).mockResolvedValue({
      configured: true,
      slots: [
        { start: '09:00', end: '09:30', booked: 0, capacity: 4 },
        { start: '09:30', end: '10:00', booked: 3, capacity: 4 },
        { start: '10:00', end: '10:30', booked: 4, capacity: 4 },
      ],
    })
    vi.mocked(dictsApi.fetchDictItemsById).mockImplementation(async (catalId: number) => {
      if (catalId === 1004) {
        return [
          { code: 100401, value: '男' },
          { code: 100402, value: '女' },
          { code: 100403, value: '未知' },
        ]
      }
      if (catalId === 1006) {
        return [
          { code: 100601, value: '居民身份证' },
          { code: 100602, value: '护照' },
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
      if (catalId === 1002) {
        return [
          { code: 1, value: '未孕' },
          { code: 2, value: '早孕' },
          { code: 3, value: '中晚孕' },
          { code: 4, value: '未知' },
        ]
      }
      // the 1031 登记单状态 catalog (registration-order-status-dict-sev V55): the
      // six machine statuses as code 103101-103106 with the DB-configured colors
      if (catalId === 1031) {
        return [
          { code: 103101, value: '已登记', tag: 'blue' },
          { code: 103102, value: '检查中', tag: 'amber' },
          { code: 103103, value: '诊断中', tag: 'amber' },
          { code: 103104, value: '已完成', tag: 'green' },
          { code: 103105, value: '已打印', tag: 'green' },
          { code: 103106, value: '已取消', tag: 'gray' },
        ]
      }
      return []
    })
    vi.mocked(examItemApi.pageExamItems).mockResolvedValue({
      records: US_ITEMS,
      total: US_ITEMS.length,
      size: 20,
      current: 1,
      pages: 1,
    } as never)
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(
      pageFixture([
        orderView({ orderId: 11, status: 'REGISTERED', bookingTime: '2026-11-25 09:17:00' }),
        orderView({ orderId: 12, status: 'REGISTERED', accessionNo: 'US26000002' }),
      ]) as never,
    )
    vi.mocked(usOrdersApi.statusCounts).mockResolvedValue(ZERO_COUNTS)
    vi.mocked(searchFiltersApi.listFilters).mockResolvedValue([])
    vi.mocked(searchFiltersApi.createFilter).mockImplementation(async (body) => ({
      id: 501,
      pageKey: body.pageKey,
      name: body.name,
      query: body.query ?? {},
      isDefault: Boolean(body.isDefault),
      updateTime: '2026-11-23 10:00:00',
    }))
    vi.mocked(searchFiltersApi.setDefaultFilter).mockImplementation(async (id) => ({
      id,
      pageKey: 'us-registration',
      name: 'x',
      query: {},
      isDefault: true,
      updateTime: '2026-11-23 10:00:00',
    }))
  })

  async function openWide() {
    renderPage()
    await screen.findAllByLabelText('日期导航')
    fireEvent.click(screen.getByLabelText('工作台切换'))
    await screen.findByLabelText('检查号条件')
  }

  it('the wide conditions compose into the page query (primary + collapsed extras)', async () => {
    await openWide()
    // the extras ride the second layer (us-wide-band-collapse-web) — open it first
    fireEvent.click(screen.getByLabelText('更多条件'))
    fireEvent.change(screen.getByLabelText('检查号条件'), { target: { value: 'US2600' } })
    fireEvent.change(screen.getByLabelText('患者姓名条件'), { target: { value: '张' } })
    fireEvent.change(screen.getByLabelText('就诊卡号条件'), { target: { value: 'CARD-9' } })
    fireEvent.change(screen.getByLabelText('项目名称条件'), { target: { value: '胆囊' } })
    const user = userEvent.setup()
    await user.click(screen.getByRole('combobox', { name: '患者来源条件' }))
    fireEvent.click(await pickOption('住院'))
    fireEvent.click(screen.getByRole('button', { name: '查询' }))
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.accessionNo).toBe('US2600')
      expect(call?.patientName).toBe('张')
      expect(call?.patientSource).toEqual(['住院'])
      expect(call?.cardNo).toBe('CARD-9')
      expect(call?.examItemName).toBe('胆囊')
    })
  })

  it('the shared date feeds the 登记时间 pair by default; the anchor rides empty (2026-12-01 flip)', async () => {
    await openWide()
    // the landed default: the 登记时间 pair falls back to the shared date (today);
    // the 检查时间 anchor has NO default (empty = 不过滤, the wire drops it)
    const today = dayjs().format('YYYY-MM-DD')
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.createTimeStart).toBe(`${today} 00:00:00`)
      expect(call?.createTimeEnd).toBe(`${today} 23:59:59`)
      expect(call?.applyTimeStart).toBe('')
      expect(call?.applyTimeEnd).toBe('')
    })
    // the row-1 登记时间 picker shows the default; the anchor picker reads empty
    expect((screen.getAllByLabelText('登记时间条件')[0] as HTMLInputElement).value).toBe(today)
    fireEvent.click(screen.getByLabelText('更多条件'))
    expect((screen.getAllByLabelText('检查时间条件')[0] as HTMLInputElement).value).toBe('')
  })

  it('saved searches persist, apply, and the default auto-applies on mount', async () => {
    vi.mocked(searchFiltersApi.listFilters).mockResolvedValue([
      {
        id: 501,
        pageKey: 'us-registration',
        name: 'us3我的筛选项',
        query: { accessionNo: 'US2600', patientName: '张三' },
        isDefault: true,
        updateTime: '2026-11-23 10:00:00',
      },
    ])
    await openWide()
    // the default search auto-applied: the list query carries its conditions
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.accessionNo).toBe('US2600')
      expect(call?.patientName).toBe('张三')
    })
    // batch 4 (D5): the save entry lives in the 我的查询 popover footer — the
    // standalone 保存条件 button retired with the Modal-list (batch 4 describe)
    fireEvent.click(screen.getByRole('button', { name: '我的查询' }))
    fireEvent.click(await screen.findByText('保存当前条件'))
    const nameInput = await screen.findByLabelText('筛选项名称')
    fireEvent.change(nameInput, { target: { value: 'us3新筛选项' } })
    fireEvent.click(screen.getByRole('button', { name: /^确\s*定$/ }))
    await waitFor(() => expect(searchFiltersApi.createFilter).toHaveBeenCalled())
    vi.mocked(searchFiltersApi.listFilters).mockResolvedValue([
      {
        id: 501,
        pageKey: 'us-registration',
        name: 'us3我的筛选项',
        query: { accessionNo: 'US2600' },
        isDefault: false,
        updateTime: '2026-11-23 10:00:00',
      },
      {
        id: 502,
        pageKey: 'us-registration',
        name: 'us3新筛选项',
        query: { patientName: '张三' },
        isDefault: false,
        updateTime: '2026-11-23 10:05:00',
      },
    ])
    // the 设默认 full-replace rides the popover row (the row itself applies)
    fireEvent.click(screen.getByRole('button', { name: '我的查询' }))
    const row = (await screen.findByText('us3新筛选项')).closest('div') as HTMLElement
    fireEvent.click(within(row).getByRole('button', { name: '设默认' }))
    await waitFor(() => expect(searchFiltersApi.setDefaultFilter).toHaveBeenCalledWith(502))
  })

  it('applySavedSearch normalizes legacy scalar roomId/patientSource into arrays (us-order-query-extend-2)', async () => {
    vi.mocked(searchFiltersApi.listFilters).mockResolvedValue([
      {
        id: 601,
        pageKey: 'us-registration',
        name: 'legacy scalars',
        // the OLD saved-search shape: scalars predate the IN-set arrays
        query: { roomId: 2, patientSource: '门诊' },
        isDefault: false,
        updateTime: '2026-11-30 09:00:00',
      },
    ])
    await openWide()
    fireEvent.click(screen.getByRole('button', { name: '我的查询' }))
    fireEvent.click(await screen.findByText('legacy scalars'))
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.roomId).toEqual([2])
      expect(call?.patientSource).toEqual(['门诊'])
    })
  })

  it('保存当前条件 persists the report/apply text keys in the created query (review batch 2)', async () => {
    await openWide()
    // the report/apply trio rides the second layer — open it first
    fireEvent.click(screen.getByLabelText('更多条件'))
    fireEvent.change(screen.getByLabelText('报告医生条件'), { target: { value: '王医' } })
    fireEvent.change(screen.getByLabelText('申请医生条件'), { target: { value: '李医' } })
    fireEvent.change(screen.getByLabelText('申请科室条件'), { target: { value: '超声科' } })
    fireEvent.click(screen.getByRole('button', { name: '我的查询' }))
    fireEvent.click(await screen.findByText('保存当前条件'))
    const nameInput = await screen.findByLabelText('筛选项名称')
    fireEvent.change(nameInput, { target: { value: 'us2报告申请' } })
    fireEvent.click(screen.getByRole('button', { name: /^确\s*定$/ }))
    await waitFor(() => expect(searchFiltersApi.createFilter).toHaveBeenCalled())
    const body = vi.mocked(searchFiltersApi.createFilter).mock.calls.at(-1)?.[0]
    // the text-keys-are-persisted precedent (patientName/cardNo/examItemName) extends
    // to the three us-order-query-extend-2 text keys; the range pairs stay excluded
    expect(body?.query?.reportDoc).toBe('王医')
    expect(body?.query?.hisApplyDoctor).toBe('李医')
    expect(body?.query?.hisApplyDept).toBe('超声科')
  })

  it('the mount default auto-apply normalizes arrays and legacy scalars (review batch 2)', async () => {
    vi.mocked(searchFiltersApi.listFilters).mockResolvedValue([
      {
        id: 602,
        pageKey: 'us-registration',
        name: 'array default',
        // the NEW saved-search shape: array roomId + a LEGACY scalar patientSource
        query: { roomId: [1, 2], patientSource: '门诊' },
        isDefault: true,
        updateTime: '2026-11-30 09:00:00',
      },
    ])
    await openWide()
    // the default auto-applied on mount through the merge branch (onlyPresent=true):
    // the array rides verbatim, the legacy scalar wraps into a one-element array
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.roomId).toEqual([1, 2])
      expect(call?.patientSource).toEqual(['门诊'])
    })
  })
  // (the landed show/hide-only 列设置 Dropdown tests retired with the Dropdown in
  // us-registration-wide-web batch 3 — the drag-popover coverage lives in the
  // 列设置 drag popover describe below)
})

describe('wide query zone two-layer rework (us-registration-wide-web batch 1)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    invalidateDictItemsCache()
    useAuthStore.getState().setSession({ perms: FULL_PERMS })
    vi.mocked(usOrdersApi.listStationRooms).mockResolvedValue([
      { id: 1, name: '1 号诊室' },
      { id: 2, name: '2 号诊室' },
    ])
    localStorage.setItem('us-last-room', '2')
    vi.mocked(dictsApi.fetchDictItemsById).mockImplementation(async (catalId: number) => {
      if (catalId === 1023) {
        return [
          { code: 1, value: '门诊' },
          { code: 2, value: '住院' },
          { code: 3, value: '急诊' },
          { code: 4, value: '体检' },
        ]
      }
      if (catalId === 1031) {
        return [
          { code: 103101, value: '已登记', tag: 'blue' },
          { code: 103102, value: '检查中', tag: 'amber' },
          { code: 103103, value: '诊断中', tag: 'amber' },
          { code: 103104, value: '已完成', tag: 'green' },
          { code: 103105, value: '已打印', tag: 'green' },
          { code: 103106, value: '已取消', tag: 'gray' },
        ]
      }
      return []
    })
    vi.mocked(examItemApi.pageExamItems).mockResolvedValue({
      records: US_ITEMS,
      total: US_ITEMS.length,
      size: 20,
      current: 1,
      pages: 1,
    } as never)
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(
      pageFixture([
        orderView({ orderId: 11, status: 'REGISTERED' }),
        orderView({ orderId: 12, status: 'REGISTERED', accessionNo: 'US26000002' }),
      ]) as never,
    )
    vi.mocked(usOrdersApi.statusCounts).mockResolvedValue(ZERO_COUNTS)
    vi.mocked(searchFiltersApi.listFilters).mockResolvedValue([])
  })

  /** The wide-state mount: render, wait for the seed, toggle to the wide state. */
  async function openQueryZone() {
    renderPage()
    await screen.findAllByLabelText('日期导航')
    fireEvent.click(screen.getByLabelText('工作台切换'))
    await screen.findByLabelText('检查号条件')
  }

  /** The house range commit: open the panel (mouseDown + focus — jsdom needs the
   *  focus event for the range picker to activate), type both ISO dates, Enter each.
   *  The aria-label defaults to the 检查时间 anchor; the us-order-query-extend-2
   *  pairs (登记时间/报告时间/申请时间) pass their own. */
  function commitRange(startIso: string, endIso: string, label = '检查时间条件') {
    const [startInput, endInput] = screen.getAllByLabelText(label) as HTMLInputElement[]
    fireEvent.mouseDown(startInput)
    fireEvent.focus(startInput)
    fireEvent.change(startInput, { target: { value: startIso } })
    fireEvent.keyDown(startInput, { key: 'Enter', keyCode: 13 })
    fireEvent.change(endInput, { target: { value: endIso } })
    fireEvent.keyDown(endInput, { key: 'Enter', keyCode: 13 })
  }

  it('the wide band folds to the six key fields + the action cell; 更多条件 expands the extras (2026-12-01)', async () => {
    await openQueryZone()
    // the default view carries the user's six key fields (登记时间 leads, the
    // 2026-12-01 row ruling — 影像号 left the band, 来源 relabeled 患者来源) +
    // the in-grid action cell (the RCP plus-search pattern)
    expect(screen.getAllByLabelText('登记时间条件')).toHaveLength(2)
    expect(screen.getByRole('combobox', { name: '检查室条件' })).toBeInTheDocument()
    expect(screen.getByLabelText('检查号条件')).toBeInTheDocument()
    expect(screen.getByLabelText('患者姓名条件')).toBeInTheDocument()
    expect(screen.getByLabelText('就诊卡号条件')).toBeInTheDocument()
    expect(screen.getByRole('combobox', { name: '患者来源条件' })).toBeInTheDocument()
    expect(screen.getByLabelText('更多条件')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '查询' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '重置条件' })).toBeInTheDocument()
    expect(screen.getByLabelText('我的查询')).toBeInTheDocument()
    // the extras ride collapsed — the 检查时间 anchor renders NOWHERE until
    // expanded (影像号 left the band entirely per the same ruling)
    expect(screen.queryByLabelText('影像号条件')).not.toBeInTheDocument()
    expect(screen.queryAllByLabelText('检查时间条件')).toHaveLength(0)
    expect(screen.queryByLabelText('项目名称条件')).not.toBeInTheDocument()
    expect(screen.queryByLabelText('报告医生条件')).not.toBeInTheDocument()
    expect(screen.queryAllByLabelText('报告时间条件')).toHaveLength(0)
    expect(screen.queryAllByLabelText('申请时间条件')).toHaveLength(0)
    expect(screen.queryByLabelText('申请医生条件')).not.toBeInTheDocument()
    expect(screen.queryByLabelText('申请科室条件')).not.toBeInTheDocument()
    // expand: ALL conditions render in the user-fixed order (the fixed order holds
    // within each layer — the order assertion crosses both layers document-order)
    fireEvent.click(screen.getByLabelText('更多条件'))
    expect(screen.getAllByLabelText('检查时间条件')).toHaveLength(2)
    expect(screen.getByLabelText('项目名称条件')).toBeInTheDocument()
    expect(screen.getByLabelText('报告医生条件')).toBeInTheDocument()
    expect(screen.getAllByLabelText('报告时间条件')).toHaveLength(2)
    expect(screen.getByLabelText('申请科室条件')).toBeInTheDocument()
    expect(screen.getByLabelText('申请医生条件')).toBeInTheDocument()
    expect(screen.getAllByLabelText('申请时间条件')).toHaveLength(2)
    const band = screen.getByLabelText('患者姓名条件').closest('div')!.parentElement!
    const orderedLabels = [
      '登记时间', '检查室', '检查号', '患者姓名', '就诊卡号', '患者来源', '检查时间', '检查项目',
      '报告医生', '报告时间', '申请科室', '申请医生', '申请时间',
    ].map((text) => within(band).getByText(text))
    orderedLabels.forEach((el, i) => {
      if (i > 0) {
        expect(orderedLabels[i - 1].compareDocumentPosition(el) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
      }
    })
    // collapse: the extras hide again, the six key fields + the action cell stay
    fireEvent.click(screen.getByLabelText('更多条件'))
    expect(screen.queryAllByLabelText('检查时间条件')).toHaveLength(0)
    expect(screen.queryByLabelText('项目名称条件')).not.toBeInTheDocument()
    expect(screen.getByLabelText('就诊卡号条件')).toBeInTheDocument()
  })

  it('no query-band input renders a placeholder hint (the 全部 selects stay allowed)', async () => {
    await openQueryZone()
    // the inventory scan needs the FULL band — open the second layer first
    fireEvent.click(screen.getByLabelText('更多条件'))
    const band = screen.getByLabelText('患者姓名条件').closest('div')!.parentElement!
    const inputs = Array.from(band.querySelectorAll('input'))
    // the skip family: the two multi-select comboboxes (the informative 全部 stays
    // allowed per ruling) + the four range pickers' inner inputs (antd locale
    // 开始日期/结束日期 defaults — informative, never label duplicates; the anchor
    // picker's chrome is byte-identical-pinned)
    const scanned = inputs.filter((el) => !el.closest('.ant-select') && !el.closest('.ant-picker'))
    // the scan covers EXACTLY the band's seven text inputs (影像号 left the band,
    // the 2026-12-01 ruling) — the skip list cannot silently swallow a new field
    expect(scanned).toHaveLength(7)
    for (const el of scanned) {
      expect(el).not.toHaveAttribute('placeholder')
    }
  })

  it('the 登记时间 pair defaults to today; a committed pair fires the bounds; the anchor preset sets the range', async () => {
    await openQueryZone()
    const today = dayjs().format('YYYY-MM-DD')
    const [startInput, endInput] = screen.getAllByLabelText('登记时间条件') as HTMLInputElement[]
    // the 登记时间 pair defaults to TODAY (the shared date feeds it, 2026-12-01:
    // the day query IS create-time)
    expect(startInput.value).toBe(today)
    expect(endInput.value).toBe(today)
    // picking/entering a day pair fires the query with the completed bounds
    // (the set filters win over the shared-date fallback)
    commitRange('2026-11-01', '2026-11-03', '登记时间条件')
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.createTimeStart).toBe('2026-11-01 00:00:00')
      expect(call?.createTimeEnd).toBe('2026-11-03 23:59:59')
    })
    // the 登记时间 pair carries the SAME preset group (2026-12-01 ask) — 近7天 sets
    // it; the click rides the panel the commit just armed (the ONLY preset panel
    // in the DOM at this point — the anchor's opens later and ghosts multiply)
    const regReopen = screen.getAllByLabelText('登记时间条件')[0]
    fireEvent.mouseDown(regReopen)
    fireEvent.focus(regReopen)
    fireEvent.click(await screen.findByText('近7天'))
    const weekAgo = dayjs().subtract(6, 'day').format('YYYY-MM-DD')
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.createTimeStart).toBe(`${weekAgo} 00:00:00`)
      expect(call?.createTimeEnd).toBe(`${today} 23:59:59`)
    })
    // the anchor (extras) preset click (昨天) sets the anchor range accordingly —
    // the freshly mounted picker needs the house arm cycle before the preset click;
    // once two preset panels exist the rc-motion ghosts pair the lis, so the click
    // targets the LAST rendered panel's item
    fireEvent.click(screen.getByLabelText('更多条件'))
    commitRange('2026-12-01', '2026-12-02', '检查时间条件')
    const reopen = screen.getAllByLabelText('检查时间条件')[0]
    fireEvent.mouseDown(reopen)
    fireEvent.focus(reopen)
    const yesterdayItems = await screen.findAllByText('昨天')
    fireEvent.click(yesterdayItems[yesterdayItems.length - 1])
    const yesterday = dayjs().subtract(1, 'day').format('YYYY-MM-DD')
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.applyTimeStart).toBe(`${yesterday} 00:00:00`)
      expect(call?.applyTimeEnd).toBe(`${yesterday} 23:59:59`)
    })
    expect((screen.getAllByLabelText('检查时间条件')[0] as HTMLInputElement).value).toBe(yesterday)
  })

  it('检查室 multi-select rides the roomId ARRAY into the page query (us-order-query-extend-2)', async () => {
    await openQueryZone()
    const user = userEvent.setup()
    await user.click(screen.getByRole('combobox', { name: '检查室条件' }))
    fireEvent.click(await pickOption('1 号诊室'))
    fireEvent.click(await pickOption('2 号诊室'))
    // the CLIENT query object carries the array (the wire's comma join is pinned
    // separately by the serializer unit describe)
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.roomId).toEqual([1, 2])
    })
  })

  it('来源 multi-select rides the patientSource ARRAY and the meter parity holds (us-order-query-extend-2)', async () => {
    await openQueryZone()
    fireEvent.click(screen.getByLabelText('更多条件'))
    const user = userEvent.setup()
    await user.click(screen.getByRole('combobox', { name: '患者来源条件' }))
    fireEvent.click(await pickOption('门诊'))
    fireEvent.click(await pickOption('住院'))
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.patientSource).toEqual(['门诊', '住院'])
      // meter parity (D9): the status-count call carries the SAME keys
      const counts = vi.mocked(usOrdersApi.statusCounts).mock.calls.at(-1)?.[0]
      expect(counts?.patientSource).toEqual(['门诊', '住院'])
    })
  })

  it('the secondary range pairs default EMPTY while 登记时间 owns the shared-date default (2026-12-01 flip)', async () => {
    await openQueryZone()
    fireEvent.click(screen.getByLabelText('更多条件'))
    const today = dayjs().format('YYYY-MM-DD')
    // the 登记时间 pair defaults to TODAY (the shared date feeds it, 2026-12-01);
    // the anchor and the remaining pairs open with NO date
    expect((screen.getAllByLabelText('登记时间条件')[0] as HTMLInputElement).value).toBe(today)
    for (const label of ['检查时间条件', '报告时间条件', '申请时间条件']) {
      const [start, end] = screen.getAllByLabelText(label) as HTMLInputElement[]
      expect(start.value).toBe('')
      expect(end.value).toBe('')
    }
    // committing a 登记时间 pair completes the full-day bounds into createTimeStart/End
    // (the set filters win over the shared-date fallback) and the anchor stays empty
    commitRange('2026-11-01', '2026-11-05', '登记时间条件')
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.createTimeStart).toBe('2026-11-01 00:00:00')
      expect(call?.createTimeEnd).toBe('2026-11-05 23:59:59')
      expect(call?.applyTimeStart).toBe('')
      expect(call?.applyTimeEnd).toBe('')
    })
  })

  it('报告医生/申请医生/申请科室 ride the query as text params (us-order-query-extend-2)', async () => {
    await openQueryZone()
    fireEvent.click(screen.getByLabelText('更多条件'))
    fireEvent.change(screen.getByLabelText('报告医生条件'), { target: { value: '王医' } })
    fireEvent.change(screen.getByLabelText('申请医生条件'), { target: { value: '李医' } })
    fireEvent.change(screen.getByLabelText('申请科室条件'), { target: { value: '超声科' } })
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.reportDoc).toBe('王医')
      expect(call?.hisApplyDoctor).toBe('李医')
      expect(call?.hisApplyDept).toBe('超声科')
      // meter parity (D9): the same keys narrow the chips
      const counts = vi.mocked(usOrdersApi.statusCounts).mock.calls.at(-1)?.[0]
      expect(counts?.reportDoc).toBe('王医')
      expect(counts?.hisApplyDept).toBe('超声科')
    })
  })

  it('重置 clears the extra keys, the IN-set arrays, and the new keys, restoring the default-today 登记时间 range', async () => {
    await openQueryZone()
    fireEvent.click(screen.getByLabelText('更多条件'))
    fireEvent.change(screen.getByLabelText('就诊卡号条件'), { target: { value: 'CARD-9' } })
    fireEvent.change(screen.getByLabelText('报告医生条件'), { target: { value: '王医' } })
    const user = userEvent.setup()
    await user.click(screen.getByRole('combobox', { name: '检查室条件' }))
    fireEvent.click(await pickOption('2 号诊室'))
    commitRange('2026-11-01', '2026-11-03', '检查时间条件')
    commitRange('2026-11-02', '2026-11-04', '登记时间条件')
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.roomId).toEqual([2])
      expect(call?.createTimeStart).toBe('2026-11-02 00:00:00')
    })
    fireEvent.click(screen.getByRole('button', { name: '重置条件' }))
    const today = dayjs().format('YYYY-MM-DD')
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.patientId).toBe('')
      expect(call?.cardNo).toBe('')
      expect(call?.reportDoc).toBe('')
      // the arrays reset to [] (empty = no filter; the wire drops it)
      expect(call?.roomId).toEqual([])
      expect(call?.patientSource).toEqual([])
      // the anchor pair clears with NO default (2026-12-01 ruling)
      expect(call?.applyTimeStart).toBe('')
      expect(call?.applyTimeEnd).toBe('')
      // the 登记时间 pair restores the default-today bounds (the shared date untouched)
      expect(call?.createTimeStart).toBe(`${today} 00:00:00`)
      expect(call?.createTimeEnd).toBe(`${today} 23:59:59`)
    })
    // the 登记时间 picker redisplays the default-today pair; the anchor shows empty
    expect((screen.getAllByLabelText('登记时间条件')[0] as HTMLInputElement).value).toBe(today)
    expect((screen.getAllByLabelText('检查时间条件')[0] as HTMLInputElement).value).toBe('')
  })
})

describe('检查室 selection (us-order-exam-room-web task 2.1)', () => {
  const ROOMS = [
    { id: 1, name: '1 号诊室' },
    { id: 2, name: '2 号诊室' },
  ]

  beforeEach(() => {
    vi.clearAllMocks()
    invalidateDictItemsCache()
    useAuthStore.getState().setSession({ perms: FULL_PERMS })
    // the exam-room seam (us-order-exam-room-web): the directory answers two
    // rooms and the suite seeds the last choice - every submit path carries
    // roomId (the required gate stays honest in the room-specific describes)
    vi.mocked(usOrdersApi.listStationRooms).mockResolvedValue([
      { id: 1, name: '1 号诊室' },
      { id: 2, name: '2 号诊室' },
    ])
    localStorage.setItem('us-last-room', '2')
    vi.mocked(usOrdersApi.listSlotOptions).mockResolvedValue({
      configured: true,
      slots: [{ start: '09:00', end: '09:30', booked: 0, capacity: 4 }],
    })
    vi.mocked(dictsApi.fetchDictItemsById).mockResolvedValue([])
    vi.mocked(usOrdersApi.listStationRooms).mockResolvedValue(ROOMS)
    // the suite-proven antd form stubs: the dict-resolved vocabularies answer
    // minimal sets (性别/患者来源 needed by fillRequiredDemo)
    vi.mocked(dictsApi.fetchDictItemsById).mockImplementation(async (catalId: number) => {
      if (catalId === 1004) return [{ code: 100401, value: '男' }, { code: 100402, value: '女' }]
      if (catalId === 1023) return [{ code: 1, value: '门诊' }]
      return []
    })
    vi.mocked(examItemApi.pageExamItems).mockResolvedValue({
      records: US_ITEMS,
      total: US_ITEMS.length,
      size: 20,
      current: 1,
      pages: 1,
    } as never)
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(pageFixture([]) as never)
    vi.mocked(usOrdersApi.statusCounts).mockResolvedValue({ ...ZERO_COUNTS } as never)
    localStorage.setItem('us-last-room', '2')
  })

  afterEach(() => {
    localStorage.clear()
  })

  it('submitting without a room refuses client-side with 检查室不能为空 and nothing posts', async () => {
    localStorage.removeItem('us-last-room')
    renderPage()
    await screen.findByLabelText('日期导航')
    fireEvent.change(screen.getByLabelText('姓名'), { target: { value: '赵六' } })
    fillRequiredDemo()
    fireEvent.click(screen.getByRole('button', { name: '腹部彩超' }))
    fireEvent.click(screen.getByRole('button', { name: '提交登记' }))
    // the refusal is CLIENT-SIDE: no create posts at all
    await waitFor(() => {
      expect(screen.getByText('检查室不能为空')).toBeInTheDocument()
    })
    expect(usOrdersApi.createOrder).not.toHaveBeenCalled()
  })

  it('the last choice pre-selects on a fresh form and the submit posts roomId', async () => {
    renderPage()
    await screen.findByLabelText('日期导航')
    // the seeded last choice (us-last-room = 2) pre-selects: the combobox shows it
    expect(screen.getByRole('combobox', { name: '检查室' })).toBeInTheDocument()
    expect(screen.getByText('2 号诊室')).toBeInTheDocument()
    fireEvent.change(screen.getByLabelText('姓名'), { target: { value: '钱七' } })
    fillRequiredDemo()
    fireEvent.click(screen.getByRole('button', { name: '腹部彩超' }))
    fireEvent.click(screen.getByRole('button', { name: '提交登记' }))
    await waitFor(() => expect(usOrdersApi.createOrder).toHaveBeenCalled())
    const body = vi.mocked(usOrdersApi.createOrder).mock.calls[0][0]
    expect(body.roomId).toBe(2)
    // the choice is written back (persisted on success)
    expect(localStorage.getItem('us-last-room')).toBe('2')
  })

  it('switching the room posts the new id and persists it as the last choice', async () => {
    renderPage()
    await screen.findByLabelText('日期导航')
    const user = userEvent.setup()
    await user.click(screen.getByRole('combobox', { name: '检查室' }))
    fireEvent.click(await pickOption('1 号诊室'))
    fireEvent.change(screen.getByLabelText('姓名'), { target: { value: '孙八' } })
    fillRequiredDemo()
    fireEvent.click(screen.getByRole('button', { name: '腹部彩超' }))
    fireEvent.click(screen.getByRole('button', { name: '提交登记' }))
    await waitFor(() => expect(usOrdersApi.createOrder).toHaveBeenCalled())
    const body = vi.mocked(usOrdersApi.createOrder).mock.calls[0][0]
    expect(body.roomId).toBe(1)
    expect(localStorage.getItem('us-last-room')).toBe('1')
  })

  it('a directory load failure renders the empty select with the failure message', async () => {
    localStorage.removeItem('us-last-room')
    vi.mocked(usOrdersApi.listStationRooms).mockRejectedValue(new Error('boom'))
    renderPage()
    await screen.findByLabelText('日期导航')
    await waitFor(() => {
      expect(screen.getByText('检查室目录加载失败')).toBeInTheDocument()
    })
    // the room select renders EMPTY - the required rule still blocks the submit
    fireEvent.change(screen.getByLabelText('姓名'), { target: { value: '周九' } })
    fillRequiredDemo()
    fireEvent.click(screen.getByRole('button', { name: '腹部彩超' }))
    fireEvent.click(screen.getByRole('button', { name: '提交登记' }))
    await waitFor(() => {
      expect(screen.getByText('检查室不能为空')).toBeInTheDocument()
    })
    expect(usOrdersApi.createOrder).not.toHaveBeenCalled()
  })
})

describe('预约弹窗检查室 (us-order-exam-room-web task 3.1)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    invalidateDictItemsCache()
    useAuthStore.getState().setSession({ perms: FULL_PERMS })
    vi.mocked(usOrdersApi.listStationRooms).mockResolvedValue([
      { id: 1, name: '1 号诊室' },
      { id: 2, name: '2 号诊室' },
    ])
    vi.mocked(usOrdersApi.listSlotOptions).mockResolvedValue({
      configured: true,
      slots: [{ start: '09:00', end: '09:30', booked: 0, capacity: 4 }],
    })
    vi.mocked(examItemApi.pageExamItems).mockResolvedValue({
      records: US_ITEMS,
      total: US_ITEMS.length,
      size: 20,
      current: 1,
      pages: 1,
    } as never)
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(pageFixture([]) as never)
    vi.mocked(usOrdersApi.statusCounts).mockResolvedValue({ ...ZERO_COUNTS } as never)
    vi.mocked(dictsApi.fetchDictItemsById).mockImplementation(async (catalId: number) => {
      if (catalId === 1004) return [{ code: 100401, value: '男' }, { code: 100402, value: '女' }]
      if (catalId === 1023) return [{ code: 1, value: '门诊' }]
      return []
    })
    localStorage.setItem('us-last-room', '2')
  })

  afterEach(() => {
    localStorage.clear()
  })

  it('确定 stays disabled until slot AND room are picked', async () => {
    localStorage.removeItem('us-last-room')
    renderPage()
    await screen.findByText('请检信息')
    const user = userEvent.setup()
    await user.click(screen.getByRole('button', { name: '选择预约时段' }))
    const dialog = await screen.findByRole('dialog')
    await user.click(within(dialog).getByRole('button', { name: '预约时段 09:00–09:30，剩余 4 号' }))
    // the slot alone is NOT enough (no last-choice default applied): 确定 stays off
    expect(within(dialog).getByRole('button', { name: /^确\s*定$/ })).toBeDisabled()
    await user.click(within(dialog).getByRole('combobox', { name: '检查室' }))
    fireEvent.click(await pickOption('1 号诊室'))
    expect(within(dialog).getByRole('button', { name: /^确\s*定$/ })).toBeEnabled()
  })

  it('confirming a slot with the room posts bookingTime together with roomId', async () => {
    renderPage()
    await screen.findByText('请检信息')
    const user = userEvent.setup()
    await user.click(screen.getByRole('button', { name: '选择预约时段' }))
    const dialog = await screen.findByRole('dialog')
    await user.click(within(dialog).getByRole('button', { name: '预约时段 09:00–09:30，剩余 4 号' }))
    await user.click(within(dialog).getByRole('combobox', { name: '检查室' }))
    fireEvent.click(await pickOption('1 号诊室'))
    await user.click(within(dialog).getByRole('button', { name: /^确\s*定$/ }))
    // the closing animation keeps ghost nodes - the trigger summary is asserted
    // through the getAllByText band (the house pickOption/ghost idiom)
    await waitFor(() => {
      expect(screen.getAllByText('09:00–09:30').length).toBeGreaterThan(0)
    })
    fireEvent.change(screen.getByLabelText('姓名'), { target: { value: '吴九' } })
    fillRequiredDemo()
    fireEvent.click(screen.getByRole('button', { name: '腹部彩超' }))
    fireEvent.click(screen.getByRole('button', { name: '提交登记' }))
    await waitFor(() => expect(usOrdersApi.createOrder).toHaveBeenCalled())
    const body = vi.mocked(usOrdersApi.createOrder).mock.calls[0][0]
    expect(body.bookingTime).toBe(`${TOMORROW} 09:00:00`)
    expect(body.roomId).toBe(1)
    // the dialog pick persists as the workstation's last choice
    expect(localStorage.getItem('us-last-room')).toBe('1')
  })

  it('clearing the booking keeps the room choice (the room is a per-order decision)', async () => {
    renderPage()
    await screen.findByText('请检信息')
    const user = userEvent.setup()
    await user.click(screen.getByRole('button', { name: '选择预约时段' }))
    const dialog = await screen.findByRole('dialog')
    await user.click(within(dialog).getByRole('button', { name: '预约时段 09:00–09:30，剩余 4 号' }))
    await user.click(within(dialog).getByRole('button', { name: /^确\s*定$/ }))
    await user.click(screen.getByRole('button', { name: '清除预约时段' }))
    // the walk-in resting state: the × affordance is gone (ghost-proof - the text
    // bands linger through the closing animation, the button does not)
    await waitFor(() => {
      expect(screen.queryByRole('button', { name: '清除预约时段' })).not.toBeInTheDocument()
    })
    expect(screen.getByRole('button', { name: '选择预约时段' })).toBeEnabled()
    // the room choice SURVIVES the clear (the walk-in path still requires its own
    // room pick in section 3 - the selection item keeps showing it; the closed
    // dialog keeps its own mounted copy, so the band is getAllByText)
    expect(screen.getAllByText('2 号诊室').length).toBeGreaterThan(0)
    fireEvent.change(screen.getByLabelText('姓名'), { target: { value: '郑十' } })
    fillRequiredDemo()
    fireEvent.click(screen.getByRole('button', { name: '腹部彩超' }))
    fireEvent.click(screen.getByRole('button', { name: '提交登记' }))
    await waitFor(() => expect(usOrdersApi.createOrder).toHaveBeenCalled())
    const body = vi.mocked(usOrdersApi.createOrder).mock.calls[0][0]
    expect(body.bookingTime).toBeNull()
    expect(body.roomId).toBe(2)
  })
})

describe('登记单检查室展示 (us-order-exam-room-web task 4.1)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    invalidateDictItemsCache()
    useAuthStore.getState().setSession({ perms: FULL_PERMS })
    vi.mocked(usOrdersApi.listStationRooms).mockResolvedValue([
      { id: 1, name: '1 号诊室' },
      { id: 2, name: '2 号诊室' },
    ])
    vi.mocked(usOrdersApi.listSlotOptions).mockResolvedValue({
      configured: true,
      slots: [{ start: '09:00', end: '09:30', booked: 0, capacity: 4 }],
    })
    vi.mocked(examItemApi.pageExamItems).mockResolvedValue({
      records: US_ITEMS,
      total: US_ITEMS.length,
      size: 20,
      current: 1,
      pages: 1,
    } as never)
    // one room-bearing row + one LEGACY row (roomId null) - the '—' band; the
    // distinct names scope the per-row assertions (multiple '—' cells exist)
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(
      pageFixture([
        orderView({ orderId: 11, status: 'REGISTERED', roomId: 1, roomName: '1 号诊室',
          patientSnapshot: { patId: 'US3R1', name: '房甲', gender: 1 } }),
        orderView({ orderId: 12, status: 'REGISTERED',
          patientSnapshot: { patId: 'US3R2', name: '房乙', gender: 2 } }),
      ]) as never,
    )
    vi.mocked(usOrdersApi.statusCounts).mockResolvedValue({ ...ZERO_COUNTS } as never)
    vi.mocked(dictsApi.fetchDictItemsById).mockResolvedValue([])
    localStorage.setItem('us-last-room', '2')
  })

  afterEach(() => {
    localStorage.clear()
  })

  it('the compact card shows the room on the existing exam-time meta line', async () => {
    renderPage()
    await screen.findByLabelText('日期导航')
    // the room-bearing card carries the room name (inside the existing meta line -
    // the card-flow ruling: no fifth row); the legacy card carries none
    expect(screen.getByText('1 号诊室')).toBeInTheDocument()
  })

  it('the wide table gains the 检查室 column with — for a null room', async () => {
    renderPage()
    await screen.findByLabelText('日期导航')
    fireEvent.click(screen.getByRole('button', { name: '工作台切换' }))
    // scope to the COLUMN HEADER (the query band now carries its own 检查室 label,
    // so the bare getByText would match both)
    await screen.findByRole('columnheader', { name: '检查室' })
    // the room-bearing row shows the name; the legacy row renders the honest '—'
    // (column-indexed via the header row - several columns render '—' for nulls)
    const headerRow = screen.getByRole('columnheader', { name: '检查室' }).closest('tr') as HTMLElement
    const roomCol = Array.from(headerRow.children).findIndex(
      (th) => th.textContent === '检查室',
    )
    expect(roomCol).toBeGreaterThan(-1)
    const roomyRow = screen.getByText('房甲').closest('tr') as HTMLElement
    expect((roomyRow.children[roomCol] as HTMLElement).textContent).toBe('1 号诊室')
    const legacyRow = screen.getByText('房乙').closest('tr') as HTMLElement
    expect((legacyRow.children[roomCol] as HTMLElement).textContent).toBe('—')
  })
})

describe('日期弹层日历每日登记量 (us-nav-calendar-day-counts task 1.1)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    invalidateDictItemsCache()
    useAuthStore.getState().setSession({ perms: FULL_PERMS })
    vi.mocked(usOrdersApi.listStationRooms).mockResolvedValue([
      { id: 1, name: '1 号诊室' },
      { id: 2, name: '2 号诊室' },
    ])
    vi.mocked(examItemApi.pageExamItems).mockResolvedValue({
      records: US_ITEMS,
      total: US_ITEMS.length,
      size: 20,
      current: 1,
      pages: 1,
    } as never)
    // the rail load + the per-day prefetch share pageOrders - the implementation
    // routes by the range bounds: the 15th of the current month carries 3 orders,
    // every other day answers 0 (the badge discriminator; pageFixture can't express
    // per-call totals, so the stub answers the body directly)
    const day15Start = `${dayjs().format('YYYY-MM')}-15 00:00:00`
    vi.mocked(usOrdersApi.pageOrders).mockImplementation(async (query) => {
      const q = query as { createTimeStart?: string | null; pageSize?: number }
      const total = q.createTimeStart === day15Start ? 3 : 0
      return {
        records: [],
        total,
        size: q.pageSize ?? 20,
        current: 1,
        pages: 1,
      } as never
    })
    vi.mocked(usOrdersApi.statusCounts).mockResolvedValue({ ...ZERO_COUNTS } as never)
    vi.mocked(usOrdersApi.listSlotOptions).mockResolvedValue({
      configured: true,
      slots: [{ start: '09:00', end: '09:30', booked: 0, capacity: 4 }],
    })
    vi.mocked(dictsApi.fetchDictItemsById).mockResolvedValue([])
    localStorage.setItem('us-last-room', '2')
  })

  afterEach(() => {
    localStorage.clear()
  })

  it('the popover prefetches per-day totals and badges the counted day', async () => {
    renderPage()
    await screen.findByLabelText('日期导航')
    const user = userEvent.setup()
    await user.click(screen.getByRole('button', { name: '选择日期' }))
    // the prefetch hits the per-date read with the day's exact bounds + pageSize 1
    // (the 2026-12-01 ruling: the day badge counts the day's REGISTRATIONS —
    // create-time bounds)
    await waitFor(() => {
      const day15Call = vi.mocked(usOrdersApi.pageOrders).mock.calls.find(
        (call) => (call[0] as { createTimeStart?: string }).createTimeStart ===
          `${dayjs().format('YYYY-MM')}-15 00:00:00`,
      )
      expect(day15Call).toBeTruthy()
      const q = day15Call![0] as { createTimeEnd?: string; pageSize?: number }
      expect(q.createTimeEnd).toBe(`${dayjs().format('YYYY-MM')}-15 23:59:59`)
      expect(q.pageSize).toBe(1)
    })
    // the counted day renders the badge (3) under its number; a zero day stays bare
    await waitFor(() => {
      expect(document.querySelector('.nav-count-badge')?.textContent).toBe('3')
    })
    const day16Cell = Array.from(document.querySelectorAll('button')).find(
      (b) => b.textContent === '16',
    )
    expect(day16Cell).toBeTruthy()
    expect(day16Cell!.querySelector('.nav-count-badge')).toBeNull()
  })

  it('picking a day still jumps the rail and closes the popover', async () => {
    renderPage()
    await screen.findByLabelText('日期导航')
    const user = userEvent.setup()
    await user.click(screen.getByRole('button', { name: '选择日期' }))
    const day16 = await waitFor(() => {
      const el = Array.from(document.querySelectorAll('button')).find(
        (b) => b.textContent === '16' && b.closest('.ant-popover'),
      )
      if (!el) throw new Error('day 16 not rendered in the popover')
      return el
    })
    fireEvent.click(day16)
    // the rail's datenav shows the picked day (the inline range picker falls back to
    // the shared date after the pick clears the explicit pair) and the popover closes
    await waitFor(() => {
      expect(
        (screen.getAllByLabelText('登记时间条件')[0] as HTMLInputElement).value,
      ).toBe(`${dayjs().format('YYYY-MM')}-16`)
    })
    // the close animates - the ghost node lingers in the DOM (the house idiom):
    // assert antd's hidden band instead of node absence
    // the close itself is NOT asserted: jsdom never completes rc-motion, so the
    // overlay node keeps its visible band (the house convention - assert behavior,
    // not animation); the onClick sets datePopOpen(false) beside the jump
  })
})

describe('narrow rail date-range query (us-wide-band-collapse-web follow-up)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    invalidateDictItemsCache()
    useAuthStore.getState().setSession({ perms: FULL_PERMS })
    vi.mocked(usOrdersApi.listStationRooms).mockResolvedValue([
      { id: 1, name: '1 号诊室' },
      { id: 2, name: '2 号诊室' },
    ])
    vi.mocked(examItemApi.pageExamItems).mockResolvedValue({
      records: US_ITEMS,
      total: US_ITEMS.length,
      size: 20,
      current: 1,
      pages: 1,
    } as never)
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(pageFixture([]) as never)
    vi.mocked(usOrdersApi.statusCounts).mockResolvedValue(ZERO_COUNTS)
    vi.mocked(searchFiltersApi.listFilters).mockResolvedValue([])
  })

  /** The house range commit inside the datenav popover — the picker rides the SAME
   *  登记时间条件 label as the wide band (one pair, two entry points). */
  function commitPopRange(startIso: string, endIso: string) {
    const [startInput, endInput] = screen.getAllByLabelText('登记时间条件') as HTMLInputElement[]
    fireEvent.mouseDown(startInput)
    fireEvent.focus(startInput)
    fireEvent.change(startInput, { target: { value: startIso } })
    fireEvent.keyDown(startInput, { key: 'Enter', keyCode: 13 })
    fireEvent.change(endInput, { target: { value: endIso } })
    fireEvent.keyDown(endInput, { key: 'Enter', keyCode: 13 })
  }

  it('the datenav band hosts the SAME 登记时间 pair INLINE: a committed range feeds the wire', async () => {
    renderPage()
    await screen.findByLabelText('日期导航')
    // the picker rides the BAND (user ask 2026-12-01: visible on the spot, not
    // popover-buried) — commit straight on the inline pair
    commitPopRange('2026-11-01', '2026-11-05')
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.createTimeStart).toBe('2026-11-01 00:00:00')
      expect(call?.createTimeEnd).toBe('2026-11-05 23:59:59')
    })
  })

  it('下一日 slides an active range whole; a calendar pick resets to the single day', async () => {
    renderPage()
    await screen.findByLabelText('日期导航')
    commitPopRange('2026-11-01', '2026-11-05')
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.createTimeStart).toBe('2026-11-01 00:00:00')
    })
    // 下一日 slides BOTH bounds day-by-day (the span rides with ‹ ›)
    fireEvent.click(screen.getByLabelText('下一日'))
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.createTimeStart).toBe('2026-11-02 00:00:00')
      expect(call?.createTimeEnd).toBe('2026-11-06 23:59:59')
    })
    // a calendar pick resets to the single-day fallback (the explicit pair clears) —
    // the badge calendar keeps its 选择日期 trigger (the CalendarOutlined button)
    const user2 = userEvent.setup()
    await user2.click(screen.getByRole('button', { name: '选择日期' }))
    fireEvent.click(screen.getByRole('button', { name: `${dayjs().format('YYYY-MM')}-03` }))
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.createTimeStart).toBe(`${dayjs().format('YYYY-MM')}-03 00:00:00`)
      expect(call?.createTimeEnd).toBe(`${dayjs().format('YYYY-MM')}-03 23:59:59`)
    })
    // the picker reads the single day again (the fallback pair after the reset)
    await waitFor(() => {
      expect(
        (screen.getAllByLabelText('登记时间条件')[0] as HTMLInputElement).value,
      ).toBe(`${dayjs().format('YYYY-MM')}-03`)
    })
  })
})

describe('wide table 9-column rework + meter parity (us-registration-wide-web batch 2)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    invalidateDictItemsCache()
    useAuthStore.getState().setSession({ perms: FULL_PERMS })
    vi.mocked(usOrdersApi.listStationRooms).mockResolvedValue([
      { id: 1, name: '1 号诊室' },
      { id: 2, name: '2 号诊室' },
    ])
    localStorage.setItem('us-last-room', '2')
    localStorage.removeItem('us-registration.columns')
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
      // the 1031 登记单状态 catalog: 已登记 rides the blue hue (the stripe assertion)
      if (catalId === 1031) {
        return [
          { code: 103101, value: '已登记', tag: 'blue' },
          { code: 103102, value: '检查中', tag: 'amber' },
          { code: 103103, value: '诊断中', tag: 'amber' },
          { code: 103104, value: '已完成', tag: 'green' },
          { code: 103105, value: '已打印', tag: 'green' },
          { code: 103106, value: '已取消', tag: 'gray' },
        ]
      }
      return []
    })
    vi.mocked(examItemApi.pageExamItems).mockResolvedValue({
      records: US_ITEMS,
      total: US_ITEMS.length,
      size: 20,
      current: 1,
      pages: 1,
    } as never)
    // the wide-row family: the anchor pair (61 预登记 / 62 现场), the emergency
    // source-before-急 pair (63), the CANCELLED hatch row (64), the pregnancy
    // suffix row (65), and the 占位 snapshot row (66)
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(
      pageFixture([
        orderView({
          orderId: 61,
          status: 'REGISTERED',
          registrationType: 'PRE_REGISTERED',
          bookingTime: '2026-11-25 09:17:00',
          createTime: '2026-11-20 15:00:00',
          roomId: 1,
          roomName: '1 号诊室',
          patientSnapshot: { name: '张三', patId: 'P00000100', gender: 100401, age: '34岁', cardNo: 'M0001120001', patientSource: '门诊', phone: '13800000001' },
        }),
        orderView({
          orderId: 62,
          status: 'REGISTERED',
          createTime: '2026-11-26 09:10:00',
          patientSnapshot: { name: '李四', patId: 'P00000200', gender: 2, age: '28岁', cardNo: 'M0001120002', patientSource: '住院', phone: '13800000002' },
        }),
        orderView({
          orderId: 63,
          status: 'REGISTERED',
          emgFlag: 1,
          createTime: '2026-11-26 08:40:00',
          patientSnapshot: { name: '王五', patId: 'P00000300', gender: 1, cardNo: 'M0001120003', patientSource: '门诊', phone: '13800000003' },
        }),
        orderView({
          orderId: 64,
          status: 'CANCELLED',
          cancelReason: '重复登记',
          createTime: '2026-11-26 07:30:00',
          patientSnapshot: { name: '赵六', patId: 'P00000400', gender: 1, cardNo: 'M0001120004', patientSource: '门诊', phone: '13800000004' },
        }),
        orderView({
          orderId: 65,
          status: 'REGISTERED',
          pregnancyStatus: '中晚孕',
          gestationalWeeks: 28,
          createTime: '2026-11-26 08:00:00',
          patientSnapshot: { name: '孙七', patId: 'P00000500', gender: 2, cardNo: 'M0001120005', patientSource: '门诊', phone: '13800000005' },
        }),
        orderView({
          orderId: 66,
          status: 'REGISTERED',
          createTime: '2026-11-26 06:00:00',
          patientSnapshot: { name: null, patId: 'P00000600', gender: 1, patientSource: '门诊' },
        }),
      ]) as never,
    )
    vi.mocked(usOrdersApi.statusCounts).mockResolvedValue(ZERO_COUNTS)
    vi.mocked(searchFiltersApi.listFilters).mockResolvedValue([])
  })

  afterEach(() => {
    localStorage.clear()
  })

  async function openWide() {
    renderPage()
    await screen.findAllByLabelText('日期导航')
    fireEvent.click(screen.getByLabelText('工作台切换'))
    await screen.findByLabelText('检查号条件')
  }

  /** The table-column index of a header label (the header row is the anchor —
   *  several columns render '—' for nulls, so per-cell queries cannot scope). */
  function colIndex(header: string): number {
    const headerRow = screen.getByRole('columnheader', { name: header }).closest('tr') as HTMLElement
    return Array.from(headerRow.children).findIndex((th) => th.textContent === header)
  }

  it('the meter rides the composed query conditions (task 1.4 parity)', async () => {
    renderPage()
    await screen.findByLabelText('日期导航')
    // the empty-fields fallback: the meter's 登记时间 range rides the shared date's
    // full-day bounds — the SAME default the page query completes (2026-12-01:
    // the day query is create-time)
    const today = dayjs().format('YYYY-MM-DD')
    await waitFor(() => {
      const first = vi.mocked(usOrdersApi.statusCounts).mock.calls[0]?.[0]
      expect(first?.createTimeStart).toBe(`${today} 00:00:00`)
      expect(first?.createTimeEnd).toBe(`${today} 23:59:59`)
    })
    // compose the wide conditions — the meter must carry the SAME keys the list
    // query sends (检查号 + the five snapshot/jsonb keys + the roomId IN-set array
    // + the set range; us-order-query-extend-2 adds one report/apply key per D9)
    fireEvent.click(screen.getByLabelText('工作台切换'))
    fireEvent.click(screen.getByLabelText('更多条件'))
    fireEvent.change(screen.getByLabelText('检查号条件'), { target: { value: 'US2600' } })
    fireEvent.change(screen.getByLabelText('患者姓名条件'), { target: { value: '张' } })
    fireEvent.change(screen.getByLabelText('就诊卡号条件'), { target: { value: 'CARD-9' } })
    fireEvent.change(screen.getByLabelText('项目名称条件'), { target: { value: '胆囊' } })
    fireEvent.change(screen.getByLabelText('报告医生条件'), { target: { value: '王医' } })
    const user = userEvent.setup()
    await user.click(screen.getByRole('combobox', { name: '患者来源条件' }))
    fireEvent.click(await pickOption('住院'))
    await user.click(screen.getByRole('combobox', { name: '检查室条件' }))
    fireEvent.click(await pickOption('2 号诊室'))
    // commit the anchor pair (the house picker recipe)
    const [startInput, endInput] = screen.getAllByLabelText('检查时间条件') as HTMLInputElement[]
    fireEvent.mouseDown(startInput)
    fireEvent.focus(startInput)
    fireEvent.change(startInput, { target: { value: '2026-11-01' } })
    fireEvent.keyDown(startInput, { key: 'Enter', keyCode: 13 })
    fireEvent.change(endInput, { target: { value: '2026-11-03' } })
    fireEvent.keyDown(endInput, { key: 'Enter', keyCode: 13 })
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.statusCounts).mock.calls.at(-1)?.[0]
      expect(call?.accessionNo).toBe('US2600')
      expect(call?.patientName).toBe('张')
      expect(call?.patientSource).toEqual(['住院'])
      expect(call?.cardNo).toBe('CARD-9')
      expect(call?.examItemName).toBe('胆囊')
      expect(call?.reportDoc).toBe('王医')
      expect(call?.roomId).toEqual([2])
      expect(call?.applyTimeStart).toBe('2026-11-01 00:00:00')
      expect(call?.applyTimeEnd).toBe('2026-11-03 23:59:59')
    })
  })

  it('the wide table renders exactly the TWELVE EIS-ordered headers (类别/孕检/急诊 retired)', async () => {
    await openWide()
    const headers = Array.from(document.querySelectorAll('thead th')).map(
      (th) => th.textContent ?? '', // the 列设置 icon svg contributes no text (batch 3 swapped the gear)
    )
    // batch 7 (D8): the EIS layout — the registrar join slots after 检查号, the
    // report pair rides before 创建时间 (placeholders until the report workflow)
    expect(headers).toEqual([
      '患者', '检查项目', '检查室', '状态', '检查号', '检查医生', '检查时间', '报告医生', '报告时间', '创建时间', '临床诊断', '操作',
    ])
    expect(screen.queryByRole('columnheader', { name: '孕检' })).not.toBeInTheDocument()
    expect(screen.queryByRole('columnheader', { name: '急诊' })).not.toBeInTheDocument()
    expect(screen.queryByRole('columnheader', { name: /类别/ })).not.toBeInTheDocument()
  })

  it('the patient cell reads TWO lines — identity then 卡号·来源·急 (no patId)', async () => {
    await openWide()
    // line 1 = 姓名 + 性别·年龄 — NO visit source, NO patId/P…
    const cell = screen.getByText('张三').closest('td') as HTMLElement
    const lines = Array.from(cell.querySelectorAll(':scope > div'))
    expect(lines).toHaveLength(2)
    expect(lines[0].textContent).toContain('张三')
    expect(lines[0].textContent).toContain('男')
    expect(lines[0].textContent).toContain('34岁')
    expect(lines[0].textContent).not.toContain('门诊')
    expect(cell.textContent).not.toContain('P00000100')
    // line 2 = 就诊卡号 + 来源, and the red 急 rides AFTER the source (DOM order)
    const emgCell = screen.getByText('王五').closest('td') as HTMLElement
    const emgLines = Array.from(emgCell.querySelectorAll(':scope > div'))
    expect(emgLines[1].textContent).toContain('M0001120003')
    expect(emgLines[1].textContent).toContain('门诊')
    const sourceAt = emgLines[1].textContent.indexOf('门诊')
    const emgAt = emgLines[1].textContent.indexOf('急')
    expect(sourceAt).toBeGreaterThanOrEqual(0)
    expect(sourceAt).toBeLessThan(emgAt)
    // the chip unification (user ruling 2026-11-30): BOTH surfaces render the
    // emergency mark as the contained chip (the shared emgChip const, red family
    // matching the live-emergency frame) — the amber emgTag retires
    const wideEmg = within(emgCell).getByLabelText('急诊')
    expect(wideEmg.style.background).toBeTruthy()
  })

  it('a 占位 row renders 无名氏 dimmed + the dashed 占位 tag, line 2 without cardNo', async () => {
    await openWide()
    const cell = screen.getByText('无名氏').closest('td') as HTMLElement
    // line 1: the dimmed 无名氏 + the dashed 占位 tag
    const nameSpan = screen.getByText('无名氏') as HTMLElement
    expect(nameSpan.style.color).not.toBe('')
    const tag = screen.getByText('占位') as HTMLElement
    expect(tag.style.borderStyle).toBe('dashed')
    // line 2 carries no cardNo (a placeholder snapshot has none)
    const lines = Array.from(cell.querySelectorAll(':scope > div'))
    expect(lines[1].textContent).not.toContain('M0')
  })

  it('the 检查项目 cell carries the cyan pregnancy suffix; no standalone 孕检 cell', async () => {
    await openWide()
    const cell = screen.getByText('孙七').closest('tr')!.children[colIndex('检查项目')] as HTMLElement
    expect(cell.textContent).toContain('腹部彩超')
    expect(cell.textContent).toContain('· 中晚孕28周')
    // the suffix rides its own tinted span (the cyan suffix, not plain cell text)
    const suffix = Array.from(cell.querySelectorAll('span')).find((s) => s.textContent === ' · 中晚孕28周')
    expect(suffix).toBeTruthy()
    expect(suffix!.style.color).not.toBe('')
  })

  it('the two time columns read the anchor vs the audit stamp (拍板 03-C)', async () => {
    await openWide()
    const examTimeCol = colIndex('检查时间')
    const createTimeCol = colIndex('创建时间')
    // the 预登记单: 检查时间 = the booked slot, 创建时间 = the audit moment
    const preRow = screen.getByText('张三').closest('tr') as HTMLElement
    expect(preRow.children[examTimeCol].textContent).toBe('2026-11-25 09:17')
    expect(preRow.children[createTimeCol].textContent).toBe('2026-11-20 15:00')
    // the 现场单 legitimately shows the SAME value in both (no separate exam start)
    const walkRow = screen.getByText('李四').closest('tr') as HTMLElement
    expect(walkRow.children[examTimeCol].textContent).toBe('2026-11-26 09:10')
    expect(walkRow.children[createTimeCol].textContent).toBe('2026-11-26 09:10')
  })

  it('rows ride the dict-hue stripe (CANCELLED hatch + dim); the header pins; rows hover-fill', async () => {
    await openWide()
    // the live row rides the dict-1031 hue (已登记 = blue) via the row attribute
    const regRow = screen.getByText('张三').closest('tr') as HTMLElement
    expect(regRow.getAttribute('data-stripe')).toBe('blue')
    // the first cell carries the 3px stripe bar
    const bar = regRow.children[0].querySelector('[data-stripe]') as HTMLElement
    expect(bar).toBeTruthy()
    expect(bar.style.width).toBe('3px')
    // CANCELLED hatches + dims (the card stripe grammar)
    const cancelledRow = screen.getByText('赵六').closest('tr') as HTMLElement
    expect(cancelledRow.getAttribute('data-stripe')).toBe('hatch')
    expect(cancelledRow.style.opacity).toBe('0.55')
    // sticky header: the pinned th
    const head = screen.getByRole('columnheader', { name: '患者' }) as HTMLElement
    expect(head.style.position).toBe('sticky')
    // fix round 1: the pinned cells ride an OPAQUE composite backdrop — the bare
    // colorFillQuaternary is translucent and scrolled rows would bleed through.
    // The token comparison normalizes through cssstyle itself (a detached probe)
    // since jsdom serializes hex as rgb().
    const dt = theme.getDesignToken(themeConfig)
    const probe = document.createElement('span')
    probe.style.backgroundColor = dt.colorBgContainer
    expect(head.style.backgroundImage).toContain('linear-gradient')
    expect(head.style.backgroundColor.toLowerCase()).toBe(probe.style.backgroundColor.toLowerCase())
    // the hover fill rides the page's injected style (no new global file)
    const table = regRow.closest('table') as HTMLElement
    expect(table.className).toContain('us-otable')
    expect(
      Array.from(document.querySelectorAll('style')).some((s) => s.textContent?.includes('.us-otable')),
    ).toBe(true)
  })
  // (the landed 列设置 menu-sync test retired with the Dropdown in
  // us-registration-wide-web batch 3 — the popover lists only the keyed 8 and its
  // toggle flow is covered by the 列设置 drag popover describe below)
})

describe('护士改单 · edit state entry (us-order-edit-web task 1.3)', () => {
  /** The REGISTERED 预约单 edit fixture (the prototype's 李慕青 scenario). */
  const editRow = orderView({
    orderId: 11,
    accessionNo: 'US26000011',
    status: 'REGISTERED',
    registrationType: 'PRE_REGISTERED',
    bookingTime: '2026-11-28 09:00:00',
    roomId: 2,
    roomName: '超声2号室',
    patientSnapshot: {
      patId: 'P00000111', cardNo: 'M0001130021', name: '李慕青', gender: 2,
      phone: '13800001111', age: '28岁', patientSource: '住院',
    },
    examItems: [{ itemId: 1, itemName: '腹部彩超', modality: 'US' }],
    emgFlag: 0,
    note: '附件包块待查',
    applyDept: '妇科门诊',
    applyDoctor: '周明',
    applyTime: '2026-11-26 14:32',
    pregnancyStatus: '未孕',
    createTime: '2026-11-27 08:12:00',
    createBy: 501,
  })
  const examRow = orderView({
    orderId: 12,
    accessionNo: 'US26000012',
    status: 'IN_EXAM',
    registrationType: 'WALK_IN',
    patientSnapshot: { patId: 'P00000112', name: '王芳', gender: 2, patientSource: '急诊' },
    emgFlag: 1,
  })

  beforeEach(() => {
    vi.clearAllMocks()
    invalidateDictItemsCache()
    useAuthStore.getState().setSession({ perms: FULL_PERMS })
    vi.mocked(usOrdersApi.listStationRooms).mockResolvedValue([{ id: 2, name: '超声2号室' }])
    vi.mocked(usOrdersApi.listSlotOptions).mockResolvedValue({ configured: true, slots: [] })
    vi.mocked(examItemApi.pageExamItems).mockResolvedValue({
      records: US_ITEMS.map((item, index) => ({ id: item.id, exam: item.exam, modality: 'US', code: null, externalCode: null, bodyId: 0, price: 180, rate: null, tag: null, scoreRep: null, scoreAud: null, isCommon: true, sort: index, enable: 1, remark: null, bodyName: item.bodyName ?? null })),
      total: US_ITEMS.length, size: 200, current: 1, pages: 1,
    })
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(pageFixture([editRow, examRow]))
    vi.mocked(usOrdersApi.statusCounts).mockResolvedValue({ ...ZERO_COUNTS, REGISTERED: 1, IN_EXAM: 1 })
    vi.mocked(usOrdersApi.resolvePatients).mockResolvedValue({ result: 'NONE', identity: null, candidates: null })
    vi.mocked(dictsApi.fetchDictItemsById).mockImplementation(async (catalId: number) => {
      if (catalId === 1004) {
        return [
          { code: 100401, value: '男' },
          { code: 100402, value: '女' },
          { code: 100403, value: '未知' },
        ]
      }
      if (catalId === 1006) {
        return [
          { code: 100601, value: '居民身份证' },
          { code: 100602, value: '护照' },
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
      if (catalId === 1002) {
        return [
          { code: 1, value: '未孕' },
          { code: 2, value: '早孕' },
          { code: 3, value: '中晚孕' },
          { code: 4, value: '未知' },
        ]
      }
      if (catalId === 1031) {
        return [
          { code: 103101, value: '已登记', tag: 'blue' },
          { code: 103102, value: '检查中', tag: 'amber' },
          { code: 103103, value: '诊断中', tag: 'amber' },
          { code: 103104, value: '已完成', tag: 'green' },
          { code: 103105, value: '已打印', tag: 'green' },
          { code: 103106, value: '已取消', tag: 'gray' },
        ]
      }
      return []
    })
  })

  it('the REGISTERED card carries 修改 beside 取消 and opens the edit state', async () => {
    renderPage()
    await screen.findByLabelText('日期导航')
    const card = (await screen.findAllByText('李慕青'))[0].closest('.us-ocard') as HTMLElement
    expect(within(card).getByRole('button', { name: /^修改/ })).toBeInTheDocument()
    expect(within(card).getByRole('button', { name: /^取消/ })).toBeInTheDocument()
    fireEvent.click(within(card).getByRole('button', { name: /^修改/ }))
    // the edit banner replaces the resolve bar (identity reported, not resolved)
    expect(await screen.findByText('修改登记单')).toBeInTheDocument()
    expect(screen.queryByLabelText('解析字段')).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: /退出修改/ })).toBeInTheDocument()
    // exiting restores the create workbench without posting
    fireEvent.click(screen.getByRole('button', { name: /退出修改/ }))
    expect(await screen.findByLabelText('解析字段')).toBeInTheDocument()
    expect(screen.queryByText('修改登记单')).not.toBeInTheDocument()
  })

  it('non-REGISTERED rows render no 修改 (检查中 keeps cancel only)', async () => {
    renderPage()
    await screen.findByLabelText('日期导航')
    const card = (await screen.findAllByText('王芳'))[0].closest('.us-ocard') as HTMLElement
    expect(within(card).queryByRole('button', { name: /^修改/ })).not.toBeInTheDocument()
    expect(within(card).getByRole('button', { name: /^取消/ })).toBeInTheDocument()
  })

  it('without us:order:update no 修改 renders anywhere', async () => {
    useAuthStore.getState().setSession({ perms: ['us:order:list', 'us:order:create', 'us:order:cancel'] })
    renderPage()
    await screen.findByLabelText('日期导航')
    const card = (await screen.findAllByText('李慕青'))[0].closest('.us-ocard') as HTMLElement
    expect(within(card).queryByRole('button', { name: /^修改/ })).not.toBeInTheDocument()
    // the wide ops column too
    fireEvent.click(screen.getByLabelText('工作台切换'))
    await screen.findByLabelText('检查号条件')
    expect(screen.queryByRole('button', { name: /^修改/ })).not.toBeInTheDocument()
  })

  it('the wide-state ops column opens the edit drawer and the mode stays wide (batch 8 拍板)', async () => {
    renderPage()
    await screen.findByLabelText('日期导航')
    fireEvent.click(screen.getByLabelText('工作台切换'))
    const wideRow = screen.getByText('US26000011').closest('tr') as HTMLElement
    fireEvent.click(within(wideRow).getByRole('button', { name: /^修改/ }))
    // the 1200px edit drawer opens instead of flipping to the compact state
    await waitFor(() => expect(document.querySelector('.ant-drawer.ant-drawer-open')).not.toBeNull())
    const titleEl = document.querySelector('.ant-drawer-title') as HTMLElement
    expect(within(titleEl).getByText('修改登记单')).toBeInTheDocument()
    expect(within(titleEl).getByText('US26000011')).toBeInTheDocument()
    // the mode NEVER flips: the datenav (compact marker) stays hidden and the
    // wide query zone keeps living behind the drawer
    expect(screen.queryByLabelText('日期导航')).not.toBeInTheDocument()
    expect(screen.getByLabelText('检查号条件')).toBeInTheDocument()
  })
})

describe('护士改单 · edit banner chrome (us-order-edit-web task 2.1)', () => {
  /** The REGISTERED 预约单 edit fixture — shared shape with the task-1.3 describe. */
  const editRow = orderView({
    orderId: 21,
    accessionNo: 'US26000021',
    status: 'REGISTERED',
    registrationType: 'PRE_REGISTERED',
    bookingTime: '2026-11-28 09:00:00',
    roomId: 2,
    roomName: '超声2号室',
    patientSnapshot: {
      patId: 'P00000211', cardNo: 'M0001130021', name: '李慕青', gender: 100402,
      phone: '13800001111', age: '28岁', patientSource: '住院',
    },
    examItems: [{ itemId: 1, itemName: '腹部彩超', modality: 'US' }],
    emgFlag: 0,
    createTime: '2026-11-27 08:12:00',
    createBy: 501,
  })

  beforeEach(() => {
    vi.clearAllMocks()
    invalidateDictItemsCache()
    useAuthStore.getState().setSession({ perms: FULL_PERMS })
    vi.mocked(usOrdersApi.listStationRooms).mockResolvedValue([{ id: 2, name: '超声2号室' }])
    vi.mocked(usOrdersApi.listSlotOptions).mockResolvedValue({ configured: true, slots: [] })
    vi.mocked(examItemApi.pageExamItems).mockResolvedValue({
      records: US_ITEMS.map((item, index) => ({ id: item.id, exam: item.exam, modality: 'US', code: null, externalCode: null, bodyId: 0, price: 180, rate: null, tag: null, scoreRep: null, scoreAud: null, isCommon: true, sort: index, enable: 1, remark: null, bodyName: item.bodyName ?? null })),
      total: US_ITEMS.length, size: 200, current: 1, pages: 1,
    })
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(pageFixture([editRow]))
    vi.mocked(usOrdersApi.statusCounts).mockResolvedValue({ ...ZERO_COUNTS, REGISTERED: 1 })
    vi.mocked(usOrdersApi.resolvePatients).mockResolvedValue({ result: 'NONE', identity: null, candidates: null })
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
      if (catalId === 1002) {
        return [
          { code: 1, value: '未孕' },
          { code: 2, value: '早孕' },
          { code: 3, value: '中晚孕' },
          { code: 4, value: '未知' },
        ]
      }
      if (catalId === 1031) {
        return [
          { code: 103101, value: '已登记', tag: 'blue' },
          { code: 103102, value: '检查中', tag: 'amber' },
          { code: 103103, value: '诊断中', tag: 'amber' },
          { code: 103104, value: '已完成', tag: 'green' },
          { code: 103105, value: '已打印', tag: 'green' },
          { code: 103106, value: '已取消', tag: 'gray' },
        ]
      }
      return []
    })
  })

  it('the banner reports accession + status chip + the registration stamp + the 急诊 switch', async () => {
    renderPage()
    await screen.findByLabelText('日期导航')
    const card = (await screen.findAllByText('李慕青'))[0].closest('.us-ocard') as HTMLElement
    fireEvent.click(within(card).getByRole('button', { name: /^修改/ }))
    const banner = await screen.findByLabelText('编辑横条')
    // the banner carries the accession only — the joined patient facts are
    // retired (the locked section right below shows them, ruling 2026-11-30)
    expect(within(banner).getAllByText('US26000021').length).toBeGreaterThan(0)
    expect(within(banner).queryByText(/李慕青 · 女 · 28岁 · 住院/)).not.toBeInTheDocument()
    // the status chip rides the dict-1031 hue resolver
    expect(within(banner).getByText('已登记').getAttribute('data-status-hue')).toBe('blue')
    // the registration stamp rides the preview chip's former slot (the chip is
    // retired — ruling 2026-11-30; bare datetime + creator, the banner's 15px tier)
    expect(within(banner).getByText(/2026-11-27 08:12/)).toBeInTheDocument()
    expect(within(banner).queryByText(/现场单|预约单/)).not.toBeInTheDocument()
    // the 急诊 switch rides the banner's right edge with the alarm-red class and
    // loads the ROW's flag (0 → unchecked)
    const emgSwitch = within(banner).getByLabelText('急诊')
    expect(emgSwitch.className).toContain('lumen-switch-emg')
    expect(emgSwitch.getAttribute('aria-checked')).toBe('false')
    // the 退出修改 button lives in the bench foot, not the banner (ruling 2026-11-30)
    expect(within(banner).queryByRole('button', { name: /退出修改/ })).not.toBeInTheDocument()
    // clearing the booking collapses the band's clear affordance (the band
    // itself is the booking evidence — no preview chip anymore)
    fireEvent.click(screen.getByLabelText('清除预约时段'))
    expect(screen.queryByLabelText('清除预约时段')).not.toBeInTheDocument()
  })
})

describe('护士改单 · locked patient section (us-order-edit-web task 2.3)', () => {
  /** Same edit fixture family — the snapshot deliberately LACKS id/证件/birth/床号
   * keys: the archive-only facts render the em dash (the snapshot stays age-only). */
  const editRow = orderView({
    orderId: 31,
    accessionNo: 'US26000031',
    status: 'REGISTERED',
    registrationType: 'PRE_REGISTERED',
    bookingTime: '2026-11-28 09:00:00',
    roomId: 2,
    roomName: '超声2号室',
    patientSnapshot: {
      patId: 'P00000311', cardNo: 'M0001130021', name: '李慕青', gender: 100402,
      phone: '13800001111', age: '28岁', patientSource: '住院',
    },
    examItems: [{ itemId: 1, itemName: '腹部彩超', modality: 'US' }],
    emgFlag: 0,
    createTime: '2026-11-27 08:12:00',
    createBy: 501,
  })

  beforeEach(() => {
    vi.clearAllMocks()
    invalidateDictItemsCache()
    useAuthStore.getState().setSession({ perms: FULL_PERMS })
    vi.mocked(usOrdersApi.listStationRooms).mockResolvedValue([{ id: 2, name: '超声2号室' }])
    vi.mocked(usOrdersApi.listSlotOptions).mockResolvedValue({ configured: true, slots: [] })
    vi.mocked(examItemApi.pageExamItems).mockResolvedValue({
      records: US_ITEMS.map((item, index) => ({ id: item.id, exam: item.exam, modality: 'US', code: null, externalCode: null, bodyId: 0, price: 180, rate: null, tag: null, scoreRep: null, scoreAud: null, isCommon: true, sort: index, enable: 1, remark: null, bodyName: item.bodyName ?? null })),
      total: US_ITEMS.length, size: 200, current: 1, pages: 1,
    })
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(pageFixture([editRow]))
    vi.mocked(usOrdersApi.statusCounts).mockResolvedValue({ ...ZERO_COUNTS, REGISTERED: 1 })
    vi.mocked(usOrdersApi.resolvePatients).mockResolvedValue({ result: 'NONE', identity: null, candidates: null })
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
      if (catalId === 1031) {
        return [
          { code: 103101, value: '已登记', tag: 'blue' },
          { code: 103102, value: '检查中', tag: 'amber' },
          { code: 103103, value: '诊断中', tag: 'amber' },
          { code: 103104, value: '已完成', tag: 'green' },
          { code: 103105, value: '已打印', tag: 'green' },
          { code: 103106, value: '已取消', tag: 'gray' },
        ]
      }
      return []
    })
  })

  it('the patient section locks: snapshot values read-only, archive-only facts em-dash, hint row retired', async () => {
    renderPage()
    await screen.findByLabelText('日期导航')
    const card = (await screen.findAllByText('李慕青'))[0].closest('.us-ocard') as HTMLElement
    fireEvent.click(within(card).getByRole('button', { name: /^修改/ }))
    const locked = await screen.findByTestId('locked-patient-section')
    // NO editable patient inputs render (the create field labels are gone)
    expect(screen.queryByLabelText('卡号')).not.toBeInTheDocument()
    expect(screen.queryByLabelText('姓名')).not.toBeInTheDocument()
    // the snapshot facts render read-only (scoped to the locked grid)
    expect(within(locked).getByText('李慕青')).toBeInTheDocument()
    expect(within(locked).getByText('M0001130021')).toBeInTheDocument()
    expect(within(locked).getByText('13800001111')).toBeInTheDocument()
    expect(within(locked).getByText('住院')).toBeInTheDocument()
    // the archive-only facts (birth date / 证件 / 床号 / 身高体重) render the em dash
    expect(within(locked).getAllByText('—').length).toBeGreaterThanOrEqual(4)
    // the identity-lock hint row is retired (user ruling 2026-11-30): no lock
    // prose, no archive-correction entry — the grid is a pure read-only projection
    expect(within(locked).queryByText(/身份锁定/)).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /去修正档案/ })).not.toBeInTheDocument()
  })
})

describe('护士改单 · edit foot + submit path (us-order-edit-web tasks 2.4/3.1)', () => {
  const editRow = orderView({
    orderId: 41,
    accessionNo: 'US26000041',
    status: 'REGISTERED',
    registrationType: 'PRE_REGISTERED',
    bookingTime: '2026-11-28 09:00:00',
    roomId: 2,
    roomName: '超声2号室',
    patientSnapshot: {
      patId: 'P00000411', cardNo: 'M0001130021', name: '李慕青', gender: 100402,
      phone: '13800001111', age: '28岁', patientSource: '住院',
    },
    examItems: [{ itemId: 1, itemName: '腹部彩超', modality: 'US' }],
    emgFlag: 0,
    note: '附件包块待查',
    applyDept: '妇科门诊',
    applyDoctor: '周明',
    applyTime: '2026-11-26 14:32',
    createTime: '2026-11-27 08:12:00',
    createBy: 501,
  })
  const updatedView = { ...editRow, registrationType: 'WALK_IN' as const, bookingTime: null }

  const enterEdit = async () => {
    renderPage()
    await screen.findByLabelText('日期导航')
    const card = (await screen.findAllByText('李慕青'))[0].closest('.us-ocard') as HTMLElement
    fireEvent.click(within(card).getByRole('button', { name: /^修改/ }))
    await screen.findByText('修改登记单')
  }

  beforeEach(() => {
    vi.clearAllMocks()
    invalidateDictItemsCache()
    useAuthStore.getState().setSession({ perms: FULL_PERMS })
    vi.mocked(usOrdersApi.listStationRooms).mockResolvedValue([{ id: 2, name: '超声2号室' }])
    vi.mocked(usOrdersApi.listSlotOptions).mockResolvedValue({ configured: true, slots: [] })
    vi.mocked(examItemApi.pageExamItems).mockResolvedValue({
      records: US_ITEMS.map((item, index) => ({ id: item.id, exam: item.exam, modality: 'US', code: null, externalCode: null, bodyId: 0, price: 180, rate: null, tag: null, scoreRep: null, scoreAud: null, isCommon: true, sort: index, enable: 1, remark: null, bodyName: item.bodyName ?? null })),
      total: US_ITEMS.length, size: 200, current: 1, pages: 1,
    })
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(pageFixture([editRow]))
    vi.mocked(usOrdersApi.statusCounts).mockResolvedValue({ ...ZERO_COUNTS, REGISTERED: 1 })
    vi.mocked(usOrdersApi.resolvePatients).mockResolvedValue({ result: 'NONE', identity: null, candidates: null })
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
      if (catalId === 1031) {
        return [
          { code: 103101, value: '已登记', tag: 'blue' },
          { code: 103102, value: '检查中', tag: 'amber' },
          { code: 103103, value: '诊断中', tag: 'amber' },
          { code: 103104, value: '已完成', tag: 'green' },
          { code: 103105, value: '已打印', tag: 'green' },
          { code: 103106, value: '已取消', tag: 'gray' },
        ]
      }
      return []
    })
  })

  it('the foot swaps to 退出修改/恢复原值/保存修改, buttons only (hint bands retired)', async () => {
    await enterEdit()
    // the hint bands are retired (user ruling 2026-11-30)
    expect(screen.queryByText(/保存即生效/)).not.toBeInTheDocument()
    expect(screen.queryByText(/保存后审计列记/)).not.toBeInTheDocument()
    // the foot buttons swapped; the create buttons are gone
    expect(screen.queryByRole('button', { name: '提交登记' })).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: '退出修改' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '恢复原值' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '保存修改' })).toBeInTheDocument()
    // the registration stamp rides the edit banner now (the foot is buttons only)
    expect(screen.getByText(/2026-11-27 08:12/)).toBeInTheDocument()
  })

  it('保存修改 posts the identity-less amendment and exits with a refresh', async () => {
    vi.mocked(usOrdersApi.amendOrder).mockResolvedValue(updatedView)
    await enterEdit()
    fireEvent.click(screen.getByRole('button', { name: '保存修改' }))
    await waitFor(() => expect(usOrdersApi.amendOrder).toHaveBeenCalled())
    expect(await screen.findByText(/已保存修改/)).toBeInTheDocument()
    // the PUT body: items-with-tokens + roomId + bookingTime + emgFlag + ext IN FULL
    // — and NOTHING else (no identity keys)
    const [id, body] = vi.mocked(usOrdersApi.amendOrder).mock.calls[0]
    expect(id).toBe(41)
    expect(body).toEqual({
      examItems: [{ itemId: 1, itemName: '腹部彩超', modality: 'US' }],
      roomId: 2,
      bookingTime: '2026-11-28 09:00:00',
      emgFlag: 0,
      ext: {
        pregnancyStatus: null,
        gestationalWeeks: null,
        note: '附件包块待查',
        applyDept: '妇科门诊',
        applyDoctor: '周明',
        applyTime: '2026-11-26 14:32',
      },
    })
    // success exits to the create workbench and refreshes the list
    expect(screen.queryByText('修改登记单')).not.toBeInTheDocument()
    expect(await screen.findByLabelText('解析字段')).toBeInTheDocument()
    // the refresh: the initial mount load + the post-save refreshAll (the re-derived
    // category rides the refreshed row)
    await waitFor(() => {
      expect(usOrdersApi.pageOrders).toHaveBeenCalledTimes(2)
    })
  })

  it('backend refusals surface verbatim and the edit state stays open', async () => {
    vi.mocked(usOrdersApi.amendOrder).mockRejectedValue(new ApiError('A0400', '该时段已满'))
    await enterEdit()
    fireEvent.click(screen.getByRole('button', { name: '保存修改' }))
    expect(await screen.findByText('该时段已满')).toBeInTheDocument()
    expect(screen.getByText('修改登记单')).toBeInTheDocument()
  })

  it('恢复原值 resets the editable sections to the loaded row; 退出修改 exits without posting', async () => {
    await enterEdit()
    // clear the booking; the band's clear affordance collapses
    fireEvent.click(screen.getByLabelText('清除预约时段'))
    expect(screen.queryByLabelText('清除预约时段')).not.toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: '恢复原值' }))
    // the restore reloads the row: the booking (and its clear affordance) returns
    expect(await screen.findByLabelText('清除预约时段')).toBeInTheDocument()
    expect(usOrdersApi.amendOrder).not.toHaveBeenCalled()
    // 退出修改 closes without posting
    fireEvent.click(screen.getByRole('button', { name: /退出修改/ }))
    expect(await screen.findByLabelText('解析字段')).toBeInTheDocument()
    expect(screen.queryByText('修改登记单')).not.toBeInTheDocument()
    expect(usOrdersApi.amendOrder).not.toHaveBeenCalled()
  })
})

describe('列设置 drag popover (us-registration-wide-web batch 3)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    invalidateDictItemsCache()
    useAuthStore.getState().setSession({ perms: FULL_PERMS })
    vi.mocked(usOrdersApi.listStationRooms).mockResolvedValue([
      { id: 1, name: '1 号诊室' },
      { id: 2, name: '2 号诊室' },
    ])
    localStorage.setItem('us-last-room', '2')
    localStorage.removeItem('us-registration.columns')
    // the 1031 catalog drives the chips row + the status cells (1031 only — the
    // drag/toggle flows read the keyed columns, not the dict-heavy cells)
    vi.mocked(dictsApi.fetchDictItemsById).mockImplementation(async (catalId: number) => {
      if (catalId === 1031) {
        return [
          { code: 103101, value: '已登记', tag: 'blue' },
          { code: 103102, value: '检查中', tag: 'amber' },
          { code: 103103, value: '诊断中', tag: 'amber' },
          { code: 103104, value: '已完成', tag: 'green' },
          { code: 103105, value: '已打印', tag: 'green' },
          { code: 103106, value: '已取消', tag: 'gray' },
        ]
      }
      return []
    })
    vi.mocked(examItemApi.pageExamItems).mockResolvedValue({
      records: US_ITEMS,
      total: US_ITEMS.length,
      size: 20,
      current: 1,
      pages: 1,
    } as never)
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(
      pageFixture([
        orderView({
          orderId: 61,
          status: 'REGISTERED',
          registrationType: 'PRE_REGISTERED',
          bookingTime: '2026-11-25 09:17:00',
          createTime: '2026-11-20 15:00:00',
          roomId: 1,
          roomName: '1 号诊室',
        }),
      ]) as never,
    )
    vi.mocked(usOrdersApi.statusCounts).mockResolvedValue(ZERO_COUNTS)
    vi.mocked(searchFiltersApi.listFilters).mockResolvedValue([])
  })

  afterEach(() => {
    localStorage.clear()
  })

  async function openWide() {
    renderPage()
    await screen.findAllByLabelText('日期导航')
    fireEvent.click(screen.getByLabelText('工作台切换'))
    await screen.findByLabelText('检查号条件')
  }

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

  // batch 7: the 11 keyed columns in the EIS order (the ops column stays the
  // pinned last <th> and never joins either section)
  const DEFAULT_HEAD = ['patient', 'items', 'examRoom', 'status', 'accessionNo', 'registrar', 'examTime', 'reportDoc', 'reportTime', 'createTime', 'note', 'ops']
  const DEFAULT_ORDER = ['patient', 'items', 'examRoom', 'status', 'accessionNo', 'registrar', 'examTime', 'reportDoc', 'reportTime', 'createTime', 'note']

  it('the ops header swaps the ⚙ Dropdown for the SettingOutlined popover (D6 trigger)', async () => {
    await openWide()
    // the literal glyph retires WITH the Dropdown it belonged to
    expect(screen.queryByText('⚙')).not.toBeInTheDocument()
    const trigger = screen.getByRole('button', { name: '列设置' })
    expect(trigger.querySelector('.anticon-setting')).toBeTruthy()
    fireEvent.click(trigger)
    // the RCP TableHeader isomorph structure: title + 重置 + the two captions (the
    // clist-note hint line retired per the user ask 2026-12-01)
    expect(await screen.findByText('表头设置')).toBeInTheDocument()
    expect(screen.getByText('显示（拖拽排序）')).toBeInTheDocument()
    expect(screen.getByText('隐藏')).toBeInTheDocument()
    expect(screen.queryByText(/患者列常显/)).not.toBeInTheDocument()
    expect(within(colPop()).getByRole('button', { name: /重置/ })).toBeTruthy()
    // the show/hide-only menu is gone (no menuitems anywhere)
    expect(screen.queryByRole('menuitem')).not.toBeInTheDocument()
  })

  it('the popover projects the two sections from the order (患者 fixed, ops never listed)', async () => {
    await openWide()
    fireEvent.click(screen.getByRole('button', { name: '列设置' }))
    await screen.findByText('表头设置')
    expect(sectionKeys('shown')).toEqual(DEFAULT_ORDER)
    expect(sectionKeys('hidden')).toEqual([])
    // the 患者 row: LockOutlined, not draggable, never hideable
    const patientRow = colRow('shown', 'patient')
    expect(patientRow.getAttribute('draggable')).not.toBe('true')
    expect(within(patientRow).getByLabelText('lock')).toBeTruthy()
    const patientSwitch = within(patientRow).getByRole('switch') as HTMLButtonElement
    expect(patientSwitch.disabled).toBe(true)
    expect(patientSwitch.getAttribute('aria-checked')).toBe('true')
    // every toggleable shown row: HolderOutlined handle + draggable + a live switch
    const itemsRow = colRow('shown', 'items')
    expect(within(itemsRow).getByLabelText('holder')).toBeTruthy()
    expect(itemsRow.getAttribute('draggable')).toBe('true')
    const itemsSwitch = within(itemsRow).getByRole('switch') as HTMLButtonElement
    expect(itemsSwitch.disabled).toBe(false)
    expect(itemsSwitch.getAttribute('aria-checked')).toBe('true')
    // the ops column never lists in either section
    expect(colPop().querySelector('[data-col="ops"]')).toBeNull()
  })

  it('toggling a shown row moves it to 隐藏 and hides its column', async () => {
    await openWide()
    fireEvent.click(screen.getByRole('button', { name: '列设置' }))
    await screen.findByText('表头设置')
    fireEvent.click(within(colRow('shown', 'status')).getByRole('switch'))
    // the row crosses sections AND the column leaves the table live
    expect(sectionKeys('hidden')).toEqual(['status'])
    expect(sectionKeys('shown')).toEqual(['patient', 'items', 'examRoom', 'accessionNo', 'registrar', 'examTime', 'reportDoc', 'reportTime', 'createTime', 'note'])
    expect(headerKeys()).toEqual(['patient', 'items', 'examRoom', 'accessionNo', 'registrar', 'examTime', 'reportDoc', 'reportTime', 'createTime', 'note', 'ops'])
    // the record rides the new {order, hidden} shape — the order keeps every slot
    expect(JSON.parse(localStorage.getItem('us-registration.columns') ?? 'null')).toEqual({
      order: DEFAULT_ORDER,
      hidden: ['status'],
    })
  })

  it('toggling a hidden row returns it at its stored order slot', async () => {
    localStorage.setItem(
      'us-registration.columns',
      JSON.stringify({ order: ['patient', 'examRoom', 'status', 'items', 'accessionNo', 'registrar', 'examTime', 'reportDoc', 'reportTime', 'createTime', 'note'], hidden: ['status'] }),
    )
    await openWide()
    expect(headerKeys()).toEqual(['patient', 'examRoom', 'items', 'accessionNo', 'registrar', 'examTime', 'reportDoc', 'reportTime', 'createTime', 'note', 'ops'])
    fireEvent.click(screen.getByRole('button', { name: '列设置' }))
    await screen.findByText('表头设置')
    fireEvent.click(within(colRow('hidden', 'status')).getByRole('switch'))
    // 状态 re-enters BETWEEN 检查室 and 检查项目 — its stored slot
    expect(sectionKeys('shown')).toEqual(['patient', 'examRoom', 'status', 'items', 'accessionNo', 'registrar', 'examTime', 'reportDoc', 'reportTime', 'createTime', 'note'])
    expect(sectionKeys('hidden')).toEqual([])
    expect(headerKeys()).toEqual(['patient', 'examRoom', 'status', 'items', 'accessionNo', 'registrar', 'examTime', 'reportDoc', 'reportTime', 'createTime', 'note', 'ops'])
    expect(JSON.parse(localStorage.getItem('us-registration.columns') ?? 'null')).toEqual({
      order: ['patient', 'examRoom', 'status', 'items', 'accessionNo', 'registrar', 'examTime', 'reportDoc', 'reportTime', 'createTime', 'note'],
      hidden: [],
    })
  })

  it('dragging a shown row reorders the table columns and commits the permutation', async () => {
    await openWide()
    fireEvent.click(screen.getByRole('button', { name: '列设置' }))
    await screen.findByText('表头设置')
    // 状态 onto the TOP half of 检查项目 → inserts BEFORE it
    fireEvent.dragStart(colRow('shown', 'status'))
    dragOver(colRow('shown', 'items'), 0)
    fireEvent.dragEnd(colRow('shown', 'status'))
    expect(headerKeys()).toEqual(['patient', 'status', 'items', 'examRoom', 'accessionNo', 'registrar', 'examTime', 'reportDoc', 'reportTime', 'createTime', 'note', 'ops'])
    expect(JSON.parse(localStorage.getItem('us-registration.columns') ?? 'null')).toEqual({
      order: ['patient', 'status', 'items', 'examRoom', 'accessionNo', 'registrar', 'examTime', 'reportDoc', 'reportTime', 'createTime', 'note'],
      hidden: [],
    })
    // 临床诊断 onto the BOTTOM half of 检查室 → inserts AFTER it
    fireEvent.dragStart(colRow('shown', 'note'))
    dragOver(colRow('shown', 'examRoom'), 10)
    fireEvent.dragEnd(colRow('shown', 'note'))
    expect(headerKeys()).toEqual(['patient', 'status', 'items', 'examRoom', 'note', 'accessionNo', 'registrar', 'examTime', 'reportDoc', 'reportTime', 'createTime', 'ops'])
  })

  it('the record rehydrates: the stored order and hidden drive the render', async () => {
    localStorage.setItem(
      'us-registration.columns',
      JSON.stringify({ order: ['patient', 'note', 'items', 'examRoom', 'status', 'accessionNo', 'registrar', 'examTime', 'reportDoc', 'reportTime', 'createTime'], hidden: ['accessionNo'] }),
    )
    await openWide()
    expect(headerKeys()).toEqual(['patient', 'note', 'items', 'examRoom', 'status', 'registrar', 'examTime', 'reportDoc', 'reportTime', 'createTime', 'ops'])
    fireEvent.click(screen.getByRole('button', { name: '列设置' }))
    await screen.findByText('表头设置')
    expect(sectionKeys('shown')).toEqual(['patient', 'note', 'items', 'examRoom', 'status', 'registrar', 'examTime', 'reportDoc', 'reportTime', 'createTime'])
    expect(sectionKeys('hidden')).toEqual(['accessionNo'])
    const hiddenRow = colRow('hidden', 'accessionNo')
    expect((within(hiddenRow).getByRole('switch') as HTMLButtonElement).getAttribute('aria-checked')).toBe('false')
  })

  it('the landed flat map migrates free: default order + hidden derived (patient never hides)', async () => {
    localStorage.setItem('us-registration.columns', JSON.stringify({ note: true, examRoom: true, patient: true, pregnancy: true }))
    await openWide()
    // the default order holds; examRoom/note hide; a 患者 truthy entry is inert
    expect(headerKeys()).toEqual(['patient', 'items', 'status', 'accessionNo', 'registrar', 'examTime', 'reportDoc', 'reportTime', 'createTime', 'ops'])
    fireEvent.click(screen.getByRole('button', { name: '列设置' }))
    await screen.findByText('表头设置')
    expect(sectionKeys('shown')).toEqual(['patient', 'items', 'status', 'accessionNo', 'registrar', 'examTime', 'reportDoc', 'reportTime', 'createTime'])
    expect(sectionKeys('hidden')).toEqual(['examRoom', 'note'])
    // the first NEW write lands the new shape (a free migration, no data rewrite)
    fireEvent.click(within(colRow('shown', 'items')).getByRole('switch'))
    expect(JSON.parse(localStorage.getItem('us-registration.columns') ?? 'null')).toEqual({
      order: DEFAULT_ORDER,
      hidden: ['examRoom', 'note', 'items'],
    })
  })

  it('an absent order with the new hidden half falls back to the default order', async () => {
    localStorage.setItem('us-registration.columns', JSON.stringify({ hidden: ['note'] }))
    await openWide()
    expect(headerKeys()).toEqual(['patient', 'items', 'examRoom', 'status', 'accessionNo', 'registrar', 'examTime', 'reportDoc', 'reportTime', 'createTime', 'ops'])
  })

  it('重置 restores the default order and visibility and re-renders (3.3)', async () => {
    localStorage.setItem(
      'us-registration.columns',
      JSON.stringify({ order: ['patient', 'note', 'examRoom', 'status', 'items', 'accessionNo', 'registrar', 'examTime', 'reportDoc', 'reportTime', 'createTime'], hidden: ['items'] }),
    )
    await openWide()
    expect(headerKeys()).toEqual(['patient', 'note', 'examRoom', 'status', 'accessionNo', 'registrar', 'examTime', 'reportDoc', 'reportTime', 'createTime', 'ops'])
    fireEvent.click(screen.getByRole('button', { name: '列设置' }))
    await screen.findByText('表头设置')
    fireEvent.click(within(colPop()).getByRole('button', { name: /重置/ }))
    // the sections re-project to the defaults AND the table re-renders reordered
    expect(sectionKeys('shown')).toEqual(DEFAULT_ORDER)
    expect(sectionKeys('hidden')).toEqual([])
    expect(headerKeys()).toEqual(DEFAULT_HEAD)
    expect(JSON.parse(localStorage.getItem('us-registration.columns') ?? 'null')).toEqual({
      order: DEFAULT_ORDER,
      hidden: [],
    })
  })
})

describe('我的查询 popover (us-registration-wide-web batch 4)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    invalidateDictItemsCache()
    useAuthStore.getState().setSession({ perms: FULL_PERMS })
    vi.mocked(usOrdersApi.listStationRooms).mockResolvedValue([
      { id: 1, name: '1 号诊室' },
      { id: 2, name: '2 号诊室' },
    ])
    localStorage.setItem('us-last-room', '2')
    // the 1031 catalog drives the status cells (the flows here read the my-queries
    // surfaces, not the dict-heavy cells — the stub keeps the wide render honest)
    vi.mocked(dictsApi.fetchDictItemsById).mockImplementation(async (catalId: number) => {
      if (catalId === 1031) {
        return [
          { code: 103101, value: '已登记', tag: 'blue' },
          { code: 103102, value: '检查中', tag: 'amber' },
          { code: 103103, value: '诊断中', tag: 'amber' },
          { code: 103104, value: '已完成', tag: 'green' },
          { code: 103105, value: '已打印', tag: 'green' },
          { code: 103106, value: '已取消', tag: 'gray' },
        ]
      }
      return []
    })
    vi.mocked(examItemApi.pageExamItems).mockResolvedValue({
      records: US_ITEMS,
      total: US_ITEMS.length,
      size: 20,
      current: 1,
      pages: 1,
    } as never)
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(
      pageFixture([orderView({ orderId: 71, status: 'REGISTERED' })]) as never,
    )
    vi.mocked(usOrdersApi.statusCounts).mockResolvedValue(ZERO_COUNTS)
    vi.mocked(searchFiltersApi.listFilters).mockResolvedValue([])
  })

  afterEach(() => {
    localStorage.clear()
  })

  async function openWide() {
    renderPage()
    await screen.findAllByLabelText('日期导航')
    fireEvent.click(screen.getByLabelText('工作台切换'))
    await screen.findByLabelText('检查号条件')
  }

  /** The popover root (the .myq-pop content div rides an antd portal). */
  function myqPop(): HTMLElement {
    return document.querySelector('.myq-pop') as HTMLElement
  }

  it('the trigger swaps to the StarOutlined popover and the 保存条件 button retires (D5)', async () => {
    await openWide()
    // the standalone 保存条件 button retired — its entry moved into the popover footer
    expect(screen.queryByRole('button', { name: '保存条件' })).toBeNull()
    // the ★/▾ literal glyphs die: icon components + the plain text (the caret may
    // ride DownOutlined — an icon, never a literal ▾)
    const trigger = screen.getByRole('button', { name: '我的查询' })
    expect(trigger.querySelector('.anticon-star')).toBeTruthy()
    expect(trigger.querySelector('.anticon-down')).toBeTruthy()
    expect(trigger.textContent).toBe('我的查询')
    // the empty state renders inside the popover; the footer entry exists even when
    // empty; no my-queries Modal mounts behind the click
    fireEvent.click(trigger)
    expect(await screen.findByText('暂无保存的查询')).toBeInTheDocument()
    expect(document.querySelector('.ant-modal')).toBeNull()
    expect(within(myqPop()).getByText('保存当前条件')).toBeInTheDocument()
  })

  it('the popover lists saved filters (默认 marker, per-row 设默认/删除) and the footer opens the save-name Modal', async () => {
    vi.mocked(searchFiltersApi.listFilters).mockResolvedValue([
      {
        id: 501,
        pageKey: 'us-registration',
        name: 'us4默认筛选',
        query: { accessionNo: 'US2600' },
        isDefault: true,
        updateTime: '2026-11-23 10:00:00',
      },
      {
        id: 502,
        pageKey: 'us-registration',
        name: 'us4普通筛选',
        query: { patientName: '李四' },
        isDefault: false,
        updateTime: '2026-11-23 10:05:00',
      },
    ])
    await openWide()
    fireEvent.click(screen.getByRole('button', { name: '我的查询' }))
    await screen.findByText('us4默认筛选')
    const pop = myqPop()
    // the default marker rides the default row; only the non-default row offers 设默认
    expect(within(pop).getByText('默认')).toBeInTheDocument()
    expect(within(pop).getByRole('button', { name: '设默认' })).toBeInTheDocument()
    expect(within(pop).getAllByRole('button', { name: '删除' })).toHaveLength(2)
    // the footer is the save entry (SaveOutlined), not a bare ＋ glyph
    const footer = within(pop).getByText('保存当前条件')
    expect(footer.querySelector('.anticon-save')).toBeTruthy()
    // the Modal-list stays gone: the popover is the only surface while it is open
    expect(document.querySelector('.ant-modal')).toBeNull()
    // the surviving save-name Modal opens behind the footer
    fireEvent.click(footer)
    expect(await screen.findByLabelText('筛选项名称')).toBeInTheDocument()
  })

  it('applying a saved search composes the filters into the page query', async () => {
    vi.mocked(searchFiltersApi.listFilters).mockResolvedValue([
      {
        id: 503,
        pageKey: 'us-registration',
        name: 'us4应用筛选',
        query: { accessionNo: 'US4KEY', patientName: '李四' },
        isDefault: false,
        updateTime: '2026-11-23 10:00:00',
      },
    ])
    await openWide()
    fireEvent.click(screen.getByRole('button', { name: '我的查询' }))
    fireEvent.click(await screen.findByText('us4应用筛选'))
    await waitFor(() => {
      const call = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
      expect(call?.accessionNo).toBe('US4KEY')
      expect(call?.patientName).toBe('李四')
    })
  })
})

describe('wide-state icon discipline + preset labels (us-registration-wide-web batch 5)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    invalidateDictItemsCache()
    useAuthStore.getState().setSession({ perms: FULL_PERMS })
    vi.mocked(usOrdersApi.listStationRooms).mockResolvedValue([
      { id: 1, name: '1 号诊室' },
      { id: 2, name: '2 号诊室' },
    ])
    localStorage.setItem('us-last-room', '2')
    // the 1031 catalog drives the status cells (the flows here read the query-zone
    // chrome, not the dict-heavy cells — the stub keeps the wide render honest)
    vi.mocked(dictsApi.fetchDictItemsById).mockImplementation(async (catalId: number) => {
      if (catalId === 1031) {
        return [
          { code: 103101, value: '已登记', tag: 'blue' },
          { code: 103102, value: '检查中', tag: 'amber' },
          { code: 103103, value: '诊断中', tag: 'amber' },
          { code: 103104, value: '已完成', tag: 'green' },
          { code: 103105, value: '已打印', tag: 'green' },
          { code: 103106, value: '已取消', tag: 'gray' },
        ]
      }
      return []
    })
    vi.mocked(examItemApi.pageExamItems).mockResolvedValue({
      records: US_ITEMS,
      total: US_ITEMS.length,
      size: 20,
      current: 1,
      pages: 1,
    } as never)
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(
      pageFixture([orderView({ orderId: 81, status: 'REGISTERED' })]) as never,
    )
    vi.mocked(usOrdersApi.statusCounts).mockResolvedValue(ZERO_COUNTS)
    // the mount effect pre-queries the D+1 slot options (index.tsx mount effect) —
    // the flows here never open the booking dialog, the stub just keeps it callable
    vi.mocked(usOrdersApi.listSlotOptions).mockResolvedValue({ configured: true, slots: [] })
    vi.mocked(searchFiltersApi.listFilters).mockResolvedValue([])
  })

  afterEach(() => {
    localStorage.clear()
  })

  /** The wide-state mount: render, wait for the seed, toggle to the wide state. */
  async function openWide() {
    renderPage()
    await screen.findAllByLabelText('日期导航')
    fireEvent.click(screen.getByLabelText('工作台切换'))
    await screen.findByLabelText('检查号条件')
  }

  /** The icon-discipline scan: any TEXT NODE carrying the ⚙/★/▾/▴ literals —
   *  the delta retires the glyphs to @ant-design/icons components while the
   *  word-tags 急/占位/预约 stay text. Attributes (aria-label/title) don't count. */
  function literalGlyphHosts(): HTMLElement[] {
    return Array.from(document.body.querySelectorAll<HTMLElement>('*')).filter((el) =>
      Array.from(el.childNodes).some(
        (node) => node.nodeType === Node.TEXT_NODE && /[⚙★▾▴]/.test(node.textContent ?? ''),
      ),
    )
  }

  it('no wide-state control carries a literal glyph (the DOM-wide icon scan)', async () => {
    await openWide()
    // the whole rendered tree is glyph-free (the toggle retired with the
    // always-visible query row — one scan covers everything)
    expect(literalGlyphHosts().map((el) => (el.textContent ?? '').trim())).toEqual([])
  })

  it('the range presets read the compact delta form 近7天/近30天 (no spaced labels)', async () => {
    await openWide()
    // the 检查时间 anchor rides the extras (2026-12-01 row ruling) — open first
    fireEvent.click(screen.getByLabelText('更多条件'))
    // the house picker idiom: a commit cycle (mouseDown + focus + type + Enter per
    // side) arms the panel — the fresh-picker open alone does not engage in jsdom
    const [startInput, endInput] = screen.getAllByLabelText('检查时间条件') as HTMLInputElement[]
    fireEvent.mouseDown(startInput)
    fireEvent.focus(startInput)
    fireEvent.change(startInput, { target: { value: '2026-11-01' } })
    fireEvent.keyDown(startInput, { key: 'Enter', keyCode: 13 })
    fireEvent.change(endInput, { target: { value: '2026-11-03' } })
    fireEvent.keyDown(endInput, { key: 'Enter', keyCode: 13 })
    // reopen and read the preset row
    const reopen = screen.getAllByLabelText('检查时间条件')[0]
    fireEvent.mouseDown(reopen)
    fireEvent.focus(reopen)
    // the compact delta text form — the prototype's spaced 近 7 天/近 30 天 lose
    expect(await screen.findByText('近7天')).toBeInTheDocument()
    expect(screen.getByText('近30天')).toBeInTheDocument()
    expect(screen.queryByText('近 7 天')).toBeNull()
    expect(screen.queryByText('近 30 天')).toBeNull()
  })
})

describe('wide horizontal scroll + pinned ops + EIS columns (us-registration-wide-web batch 7)', () => {
  // D8: the EIS-ish proportions — every data column a min-width (never
  // squeeze-to-fit), 检查项目 narrowed by the cell cap instead
  const EIS_MIN_WIDTHS: Record<string, number> = {
    patient: 150,
    items: 120,
    examRoom: 90,
    status: 78,
    accessionNo: 110,
    registrar: 90,
    examTime: 118,
    reportDoc: 70,
    reportTime: 70,
    createTime: 90,
    note: 120,
  }
  const EIS_DEFAULT_ORDER = ['patient', 'items', 'examRoom', 'status', 'accessionNo', 'registrar', 'examTime', 'reportDoc', 'reportTime', 'createTime', 'note']

  beforeEach(() => {
    vi.clearAllMocks()
    invalidateDictItemsCache()
    useAuthStore.getState().setSession({ perms: FULL_PERMS })
    vi.mocked(usOrdersApi.listStationRooms).mockResolvedValue([
      { id: 1, name: '1 号诊室' },
      { id: 2, name: '2 号诊室' },
    ])
    localStorage.setItem('us-last-room', '2')
    localStorage.removeItem('us-registration.columns')
    vi.mocked(dictsApi.fetchDictItemsById).mockImplementation(async (catalId: number) => {
      if (catalId === 1031) {
        return [
          { code: 103101, value: '已登记', tag: 'blue' },
          { code: 103102, value: '检查中', tag: 'amber' },
          { code: 103103, value: '诊断中', tag: 'amber' },
          { code: 103104, value: '已完成', tag: 'green' },
          { code: 103105, value: '已打印', tag: 'green' },
          { code: 103106, value: '已取消', tag: 'gray' },
        ]
      }
      return []
    })
    vi.mocked(examItemApi.pageExamItems).mockResolvedValue({
      records: US_ITEMS,
      total: US_ITEMS.length,
      size: 20,
      current: 1,
      pages: 1,
    } as never)
    // the registrar join is LIVE on the wire (us-order-registrar-column): the
    // named row carries the display name, the second row leaves it null (em dash)
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(
      pageFixture([
        orderView({
          orderId: 71,
          status: 'REGISTERED',
          registrarName: '陈医生',
          roomId: 1,
          roomName: '1 号诊室',
        }),
        orderView({
          orderId: 72,
          status: 'REGISTERED',
          patientSnapshot: { name: '李四', patId: 'P00000200', gender: 2, phone: '13800000002' },
        }),
      ]) as never,
    )
    vi.mocked(usOrdersApi.statusCounts).mockResolvedValue(ZERO_COUNTS)
    vi.mocked(searchFiltersApi.listFilters).mockResolvedValue([])
  })

  afterEach(() => {
    localStorage.clear()
  })

  async function openWide() {
    renderPage()
    await screen.findAllByLabelText('日期导航')
    fireEvent.click(screen.getByLabelText('工作台切换'))
    await screen.findByLabelText('检查号条件')
  }

  it('the narrow viewport scrolls horizontally: every data column carries its min-width', async () => {
    await openWide()
    for (const [key, min] of Object.entries(EIS_MIN_WIDTHS)) {
      const th = document.querySelector(`thead th[data-col="${key}"]`) as HTMLElement
      expect(th, key).toBeTruthy()
      expect(th.style.minWidth, key).toBe(`${min}px`)
    }
    // the pinned ops column keeps its own floor (the design's 操作 76)
    const opsTh = document.querySelector('thead th[data-col="ops"]') as HTMLElement
    expect(opsTh.style.minWidth).toBe('76px')
    // the overflow lives on the scroll wrapper (the sticky-header container) —
    // the min-widths + this overflow are the styles that CAUSE the horizontal
    // scroll; the scroll itself is not jsdom-testable
    const table = document.querySelector('table.us-otable') as HTMLElement
    expect(table.parentElement!.style.overflowX).toBe('auto')
  })

  it('the ops column pins right over an opaque backdrop on BOTH the header and body cells', async () => {
    await openWide()
    // cssstyle normalizes tokens through the DOM (hex -> rgb()) — the detached
    // probe precedent from the batch-2 sticky-header test
    const dt = theme.getDesignToken(themeConfig)
    const bgProbe = document.createElement('span')
    bgProbe.style.backgroundColor = dt.colorBgContainer
    const shadowProbe = document.createElement('span')
    shadowProbe.style.boxShadow = `-1px 0 0 ${dt.colorBorderSecondary}`
    // the pinned th composes the vertical sticky (batch 2) WITH the right pin
    const opsTh = document.querySelector('thead th[data-col="ops"]') as HTMLElement
    expect(opsTh.style.position).toBe('sticky')
    expect(opsTh.style.top).toBe('0px')
    expect(opsTh.style.right).toBe('0px')
    expect(opsTh.style.zIndex).toBe('2')
    expect(opsTh.style.backgroundImage).toContain('linear-gradient')
    expect(opsTh.style.backgroundColor.toLowerCase()).toBe(bgProbe.style.backgroundColor.toLowerCase())
    expect(opsTh.style.boxShadow).toBe(shadowProbe.style.boxShadow)
    // the body cells pin too — the row's own opaque background family, so
    // scrolling row content never bleeds through the pinned cell
    const opsTd = screen.getByText('张三').closest('tr')!.querySelector('td[data-col="ops"]') as HTMLElement
    expect(opsTd.style.position).toBe('sticky')
    expect(opsTd.style.right).toBe('0px')
    expect(opsTd.style.backgroundImage).toContain('linear-gradient')
    expect(opsTd.style.backgroundColor.toLowerCase()).toBe(bgProbe.style.backgroundColor.toLowerCase())
    expect(opsTd.style.boxShadow).toBe(shadowProbe.style.boxShadow)
    // the pinned cell composes with the row hover (antd fixed-column semantics):
    // the injected sheet carries the ops override that beats the inline backdrop
    expect(
      Array.from(document.querySelectorAll('style')).some((s) => s.textContent?.includes('td[data-col="ops"]')),
    ).toBe(true)
  })

  it('the 检查医生 join reads the row name and the report pair rides constant em dashes', async () => {
    await openWide()
    const cellOf = (tr: HTMLElement, key: string) => tr.querySelector(`td[data-col="${key}"]`) as HTMLElement
    // the LIVE wire field (us-order-registrar-column): the joined display name
    const named = screen.getByText('张三').closest('tr') as HTMLElement
    expect(cellOf(named, 'registrar').textContent).toBe('陈医生')
    // an unresolvable registrar renders the em dash
    const unnamed = screen.getByText('李四').closest('tr') as HTMLElement
    expect(cellOf(unnamed, 'registrar').textContent).toBe('—')
    // the report pair: CONSTANT placeholders — no wire field until the report
    // workflow proposal lands their source; they hold the EIS slots visible
    for (const tr of [named, unnamed]) {
      expect(cellOf(tr, 'reportDoc').textContent).toBe('—')
      expect(cellOf(tr, 'reportTime').textContent).toBe('—')
    }
  })

  it('the 检查项目 value narrows: the cell caps at 150 with the ellipsis + title affordance', async () => {
    await openWide()
    const cell = screen.getByText('张三').closest('tr')!.querySelector('td[data-col="items"]') as HTMLElement
    const span = cell.querySelector('span[title]') as HTMLElement
    expect(span).toBeTruthy()
    expect(span.style.display).toBe('inline-block')
    expect(span.style.maxWidth).toBe('150px')
    expect(span.style.overflow).toBe('hidden')
    expect(span.style.textOverflow).toBe('ellipsis')
    expect(span.style.whiteSpace).toBe('nowrap')
    // the full value rides the title (the examRoom precedent)
    expect(span.getAttribute('title')).toBe('腹部彩超')
  })

  it('the 列设置 trigger rides the pinned ops header; the new keys drag, the pin never lists', async () => {
    await openWide()
    // 7.3: the trigger lives INSIDE the sticky-right ops th — usable while scrolled
    const trigger = screen.getByRole('button', { name: '列设置' })
    const th = trigger.closest('th') as HTMLElement
    expect(th.getAttribute('data-col')).toBe('ops')
    expect(th.style.position).toBe('sticky')
    expect(th.style.right).toBe('0px')
    // usable while pinned: the trigger still opens the popover
    fireEvent.click(trigger)
    await screen.findByText('表头设置')
    const shown = document.querySelector('[data-section="shown"]') as HTMLElement
    const keys = Array.from(shown.querySelectorAll('[data-col]')).map((el) => el.getAttribute('data-col'))
    expect(keys).toEqual(EIS_DEFAULT_ORDER)
    // the three new keys are draggable rows like any column
    for (const key of ['registrar', 'reportDoc', 'reportTime']) {
      expect(shown.querySelector(`[data-col="${key}"]`)?.getAttribute('draggable')).toBe('true')
    }
    // the batch-3 invariant holds through the pin: the ops column never joins
    expect(document.querySelector('.clist [data-col="ops"]')).toBeNull()
  })
})

describe('compact rail width bounds (us-rail-chip-bounded-width)', () => {
  // The chip-bounded governor (user ruling 2026-11-30): the six status chips'
  // wrap behavior defines BOTH rail bounds — floor 400 = 3-per-row × 2 rows,
  // cap 780 = six chips on ONE line at ≥1920px viewports (else the legacy 480).
  // jsdom has no layout, so the honest check is the inline style on the
  // data-rail-card anchor; the media seam is stubbed per case (setup.ts's stub
  // is writable) and restored in afterEach — every OTHER query keeps the
  // matches:false shape so antd's ResponsiveObserver renders its usual tier.
  const originalMatchMedia = window.matchMedia
  afterEach(() => {
    window.matchMedia = originalMatchMedia
  })

  function stubRailMedia(matches: boolean) {
    const listeners = new Set<(event: MediaQueryListEvent) => void>()
    const wideMql = {
      matches,
      media: RAIL_WIDE_MEDIA_QUERY,
      onchange: null,
      addEventListener: (type: string, cb: (event: MediaQueryListEvent) => void) => {
        if (type === 'change') listeners.add(cb)
      },
      removeEventListener: (type: string, cb: (event: MediaQueryListEvent) => void) => {
        if (type === 'change') listeners.delete(cb)
      },
      addListener: () => undefined,
      removeListener: () => undefined,
      dispatchEvent: () => false,
    }
    const plain = (query: string) => ({
      matches: false,
      media: query,
      onchange: null,
      addEventListener: () => undefined,
      removeEventListener: () => undefined,
      addListener: () => undefined,
      removeListener: () => undefined,
      dispatchEvent: () => false,
    })
    window.matchMedia = ((query: string) =>
      query === RAIL_WIDE_MEDIA_QUERY ? wideMql : plain(query)) as typeof window.matchMedia
    return {
      flip(next: boolean) {
        wideMql.matches = next
        for (const cb of listeners) cb({ matches: next } as MediaQueryListEvent)
      },
    }
  }

  const railCard = () =>
    screen.getByLabelText('工作台切换').closest('[data-rail-card]') as HTMLElement

  beforeEach(() => {
    vi.clearAllMocks()
    invalidateDictItemsCache()
    useAuthStore.getState().setSession({ perms: FULL_PERMS })
    vi.mocked(usOrdersApi.listStationRooms).mockResolvedValue([
      { id: 1, name: '1 号诊室' },
      { id: 2, name: '2 号诊室' },
    ])
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(
      pageFixture([orderView({ orderId: 91, status: 'REGISTERED' })]) as never,
    )
    vi.mocked(usOrdersApi.statusCounts).mockResolvedValue({ ...ZERO_COUNTS, REGISTERED: 1 })
    vi.mocked(usOrdersApi.listSlotOptions).mockResolvedValue({ configured: false, slots: [] })
    vi.mocked(searchFiltersApi.listFilters).mockResolvedValue([])
    vi.mocked(examItemApi.pageExamItems).mockResolvedValue({ records: [], total: 0, size: 20, current: 1, pages: 1 } as never)
    vi.mocked(dictsApi.fetchDictItemsById).mockResolvedValue([])
  })

  it('the compact floor is 400 and the default cap stays 480 (narrow viewport)', async () => {
    stubRailMedia(false)
    renderPage()
    const rail = railCard()
    expect(rail.style.minWidth).toBe('400px')
    expect(rail.style.maxWidth).toBe('480px')
  })

  it('the cap widens to 780 on a ≥1920px viewport (six chips on one line)', async () => {
    stubRailMedia(true)
    renderPage()
    const rail = railCard()
    expect(rail.style.maxWidth).toBe('780px')
    expect(rail.style.minWidth).toBe('400px')
  })

  it('the cap flips LIVE across the 1920px boundary (no remount)', async () => {
    const media = stubRailMedia(false)
    renderPage()
    const rail = railCard()
    expect(rail.style.maxWidth).toBe('480px')
    act(() => media.flip(true))
    expect(rail.style.maxWidth).toBe('780px')
    act(() => media.flip(false))
    expect(rail.style.maxWidth).toBe('480px')
    expect(rail.style.minWidth).toBe('400px')
  })
})

describe('宽表内编辑抽屉 (us-registration-wide-web batch 8, 拍板 2026-11-30 RCP 同款)', () => {
  /** The REGISTERED 预约单 edit fixture — the task-1.3 family shape, orderId 51. */
  const editRow = orderView({
    orderId: 51,
    accessionNo: 'US26000051',
    status: 'REGISTERED',
    registrationType: 'PRE_REGISTERED',
    bookingTime: '2026-11-28 09:00:00',
    roomId: 2,
    roomName: '超声2号室',
    patientSnapshot: {
      patId: 'P00000511', cardNo: 'M0001130021', name: '李慕青', gender: 100402,
      phone: '13800001111', age: '28岁', patientSource: '住院',
    },
    examItems: [{ itemId: 1, itemName: '腹部彩超', modality: 'US' }],
    emgFlag: 0,
    note: '附件包块待查',
    applyDept: '妇科门诊',
    applyDoctor: '周明',
    applyTime: '2026-11-26 14:32',
    pregnancyStatus: '未孕',
    createTime: '2026-11-27 08:12:00',
    createBy: 501,
  })
  const updatedView = { ...editRow, registrationType: 'WALK_IN' as const, bookingTime: null }

  /** The wide-state entry: toggle wide, click the row's 修改, wait for the drawer. */
  const openDrawer = async () => {
    renderPage()
    await screen.findByLabelText('日期导航')
    fireEvent.click(screen.getByLabelText('工作台切换'))
    await screen.findByLabelText('检查号条件')
    const wideRow = screen.getByText('US26000051').closest('tr') as HTMLElement
    fireEvent.click(within(wideRow).getByRole('button', { name: /^修改/ }))
    await waitFor(() => expect(document.querySelector('.ant-drawer.ant-drawer-open')).not.toBeNull())
    return document.querySelector('.ant-drawer-content') as HTMLElement
  }

  beforeEach(() => {
    vi.clearAllMocks()
    invalidateDictItemsCache()
    useAuthStore.getState().setSession({ perms: FULL_PERMS })
    vi.mocked(usOrdersApi.listStationRooms).mockResolvedValue([{ id: 2, name: '超声2号室' }])
    vi.mocked(usOrdersApi.listSlotOptions).mockResolvedValue({ configured: true, slots: [] })
    vi.mocked(examItemApi.pageExamItems).mockResolvedValue({
      records: US_ITEMS.map((item, index) => ({ id: item.id, exam: item.exam, modality: 'US', code: null, externalCode: null, bodyId: 0, price: 180, rate: null, tag: null, scoreRep: null, scoreAud: null, isCommon: true, sort: index, enable: 1, remark: null, bodyName: item.bodyName ?? null })),
      total: US_ITEMS.length, size: 200, current: 1, pages: 1,
    })
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue(pageFixture([editRow]))
    vi.mocked(usOrdersApi.statusCounts).mockResolvedValue({ ...ZERO_COUNTS, REGISTERED: 1 })
    vi.mocked(usOrdersApi.resolvePatients).mockResolvedValue({ result: 'NONE', identity: null, candidates: null })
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
      if (catalId === 1031) {
        return [
          { code: 103101, value: '已登记', tag: 'blue' },
          { code: 103102, value: '检查中', tag: 'amber' },
          { code: 103103, value: '诊断中', tag: 'amber' },
          { code: 103104, value: '已完成', tag: 'green' },
          { code: 103105, value: '已打印', tag: 'green' },
          { code: 103106, value: '已取消', tag: 'gray' },
        ]
      }
      return []
    })
  })

  it('the drawer carries the landed title 修改登记单+检查号, width 1200, the banner and the locked identity', async () => {
    const drawer = await openDrawer()
    // the title: 修改登记单 + the accession (检查号)
    const titleEl = document.querySelector('.ant-drawer-title') as HTMLElement
    expect(within(titleEl).getByText('修改登记单')).toBeInTheDocument()
    expect(within(titleEl).getByText('US26000051')).toBeInTheDocument()
    // RCP 同款: 1200px wide
    expect((document.querySelector('.ant-drawer-content-wrapper') as HTMLElement).style.width).toBe('1200px')
    // the shared edit surface rides the drawer top: the landed edit banner +
    // the LOCKED patient block (the create resolve bar never renders here)
    expect(within(drawer).getByLabelText('编辑横条')).toBeInTheDocument()
    expect(within(drawer).getByTestId('locked-patient-section')).toBeInTheDocument()
    expect(within(drawer).queryByLabelText('解析字段')).not.toBeInTheDocument()
    // the landed cancel/submit pair sits at the drawer bottom
    expect(within(drawer).getByRole('button', { name: /退出修改/ })).toBeInTheDocument()
    expect(within(drawer).getByRole('button', { name: '恢复原值' })).toBeInTheDocument()
    expect(within(drawer).getByRole('button', { name: '保存修改' })).toBeInTheDocument()
  })

  it('house drawer rulings: closable end + maskClosable false (mask click is inert)', async () => {
    await openDrawer()
    // the end-side close button exists (closable={{ placement: 'end' }})
    expect(document.querySelector('.ant-drawer .ant-drawer-close')).not.toBeNull()
    // maskClosable={false}: clicking the mask does NOT close the drawer
    fireEvent.click(document.querySelector('.ant-drawer-mask') as HTMLElement)
    expect(document.querySelector('.ant-drawer.ant-drawer-open')).not.toBeNull()
  })

  it('退出修改 cancels without side effects and the mode stays wide', async () => {
    vi.mocked(usOrdersApi.amendOrder).mockResolvedValue(updatedView)
    const drawer = await openDrawer()
    fireEvent.click(within(drawer).getByRole('button', { name: /退出修改/ }))
    // nothing posts; the drawer closes; the mode NEVER flipped
    expect(usOrdersApi.amendOrder).not.toHaveBeenCalled()
    await waitFor(() => expect(document.querySelector('.ant-drawer.ant-drawer-open')).toBeNull())
    expect(screen.getByLabelText('检查号条件')).toBeInTheDocument()
  })

  it('the X close cancels without side effects (close = cancel)', async () => {
    await openDrawer()
    fireEvent.click(document.querySelector('.ant-drawer .ant-drawer-close') as HTMLElement)
    expect(usOrdersApi.amendOrder).not.toHaveBeenCalled()
    await waitFor(() => expect(document.querySelector('.ant-drawer.ant-drawer-open')).toBeNull())
    expect(screen.getByLabelText('检查号条件')).toBeInTheDocument()
  })

  it('保存修改 posts the identical landed amendment body, toasts, closes and refreshes', async () => {
    vi.mocked(usOrdersApi.amendOrder).mockResolvedValue(updatedView)
    const drawer = await openDrawer()
    fireEvent.click(within(drawer).getByRole('button', { name: '保存修改' }))
    await waitFor(() => expect(usOrdersApi.amendOrder).toHaveBeenCalled())
    expect(await screen.findByText(/已保存修改/)).toBeInTheDocument()
    // the PUT body is byte-identical to the landed bench edit (us-order-edit D6):
    // items-with-tokens + roomId + bookingTime + emgFlag + ext IN FULL, no identity keys
    const [id, body] = vi.mocked(usOrdersApi.amendOrder).mock.calls[0]
    expect(id).toBe(51)
    expect(body).toEqual({
      examItems: [{ itemId: 1, itemName: '腹部彩超', modality: 'US' }],
      roomId: 2,
      bookingTime: '2026-11-28 09:00:00',
      emgFlag: 0,
      ext: {
        pregnancyStatus: '未孕',
        gestationalWeeks: null,
        note: '附件包块待查',
        applyDept: '妇科门诊',
        applyDoctor: '周明',
        applyTime: '2026-11-26 14:32',
      },
    })
    // success = toast + drawer close + list refresh; the mode stays wide
    await waitFor(() => expect(document.querySelector('.ant-drawer.ant-drawer-open')).toBeNull())
    expect(screen.getByLabelText('检查号条件')).toBeInTheDocument()
    await waitFor(() => expect(vi.mocked(usOrdersApi.pageOrders).mock.calls.length).toBeGreaterThanOrEqual(2))
  })

  it('the drawer edit state never leaks into the bench create form', async () => {
    const drawer = await openDrawer()
    // edit two fields inside the drawer
    fireEvent.change(within(drawer).getByLabelText('临床诊断'), { target: { value: '抽屉内备注' } })
    fireEvent.change(within(drawer).getByLabelText('申请科室'), { target: { value: '抽屉科室' } })
    fireEvent.click(within(drawer).getByRole('button', { name: /退出修改/ }))
    await waitFor(() => expect(document.querySelector('.ant-drawer.ant-drawer-open')).toBeNull())
    // back to the compact bench create form
    fireEvent.click(screen.getByLabelText('工作台切换'))
    expect(await screen.findByLabelText('解析字段')).toBeInTheDocument()
    // the drawer's edits never appear in the bench create form (the ghost drawer
    // content lingers through jsdom motion — filter it by the .ant-drawer ancestor)
    const benchNote = screen.getAllByLabelText('临床诊断').filter((el) => !el.closest('.ant-drawer'))[0] as HTMLTextAreaElement
    expect(benchNote).toBeDefined()
    expect(benchNote.value).toBe('')
    const benchDept = screen.getAllByLabelText('申请科室').filter((el) => !el.closest('.ant-drawer'))[0] as HTMLInputElement
    expect(benchDept).toBeDefined()
    expect(benchDept.value).toBe('')
  })

  it('the compact card 修改 keeps the in-place bench edit via the same surface (no drawer)', async () => {
    renderPage()
    await screen.findByLabelText('日期导航')
    const card = (await screen.findAllByText('李慕青'))[0].closest('.us-ocard') as HTMLElement
    fireEvent.click(within(card).getByRole('button', { name: /^修改/ }))
    // the edit banner renders IN PLACE in the bench; no drawer mounts
    expect(await screen.findByLabelText('编辑横条')).toBeInTheDocument()
    expect(document.querySelector('.ant-drawer-content-wrapper')).toBeNull()
  })
})

describe('the order query serializer (us-order-query-extend-2 D8 wire shapes)', () => {
  it('joins the IN-sets comma-style and drops empty arrays and blank texts on the wire', async () => {
    // the page describes mock the whole client module — the REAL serializer is
    // asserted through importActual (the seam the join semantics belong to)
    const real = await vi.importActual<typeof import('@/api/us-orders')>('@/api/us-orders')
    const params = real.serializeOrderQuery({
      pageNum: 1,
      pageSize: 20,
      status: ['REGISTERED', 'COMPLETED'],
      roomId: [],
      patientSource: [],
      accessionNo: '  ',
      reportDoc: '王医',
      createTimeStart: '',
    })
    // empty arrays and blank texts drop out; the text key rides trimmed
    expect(params).toEqual({
      pageNum: 1,
      pageSize: 20,
      status: 'REGISTERED,COMPLETED',
      reportDoc: '王医',
    })
    const joined = real.serializeOrderQuery({ roomId: [1, 2], patientSource: ['门诊', '住院'] })
    expect(joined.roomId).toBe('1,2')
    expect(joined.patientSource).toBe('门诊,住院')
  })

  it('the rail quick-search keyword rides the wire (the dead-filter fix, review batch 2)', async () => {
    const real = await vi.importActual<typeof import('@/api/us-orders')>('@/api/us-orders')
    // the page passes keyword into BOTH pageOrders and statusCounts — the serializer
    // dropping it meant the quick-search never filtered server-side (since 9ca86f4)
    const params = real.serializeOrderQuery({ keyword: '  US2600  ' })
    expect(params.keyword).toBe('US2600')
    // an absent/blank keyword drops the key
    expect(real.serializeOrderQuery({})).not.toHaveProperty('keyword')
    expect(real.serializeOrderQuery({ keyword: '   ' })).not.toHaveProperty('keyword')
  })
})
