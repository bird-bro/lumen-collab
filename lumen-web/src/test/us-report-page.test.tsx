import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { ApiError } from '@/api/client'
import { ConfigProvider } from 'antd'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import UsReportPage from '@/pages/us/report'
import * as usReportApi from '@/api/us-report'
import * as usOrdersApi from '@/api/us-orders'
import type { UsOrderView } from '@/api/us-orders'
import * as dictsApi from '@/api/dicts'
import { invalidateDictItemsCache } from '@/utils/dict-items'
import { useAuthStore } from '@/stores/auth'
import { useNavigate, useParams } from 'react-router-dom'
import { themeConfig } from '@/theme'

/**
 * The US report workbench (us-report-workflow-web spec delta `web-us-station`
 * § Diagnosis Page Shell + Diagnosis Queue Rail) — task 1.3's RED test: the
 * page and the api seams do not exist yet; this file greens across tasks
 * 2.1-2.3 (shell + api clients) and stays the slot-contract net for the
 * shared rail consumption.
 *
 * Stubbing idiom mirrors us-registration-page.test.tsx (api seam mocked —
 * no page data flows through a mock at runtime, ruling 2026-11-05).
 */
vi.mock('@/api/us-report')
vi.mock('@/api/us-orders')
vi.mock('@/api/dicts')
vi.mock('react-router-dom', async (importOriginal) => ({
  ...(await importOriginal<typeof import('react-router-dom')>()),
  useNavigate: vi.fn(),
  useParams: vi.fn(),
}))

const REPORT_PERMS = [
  'us:report:enter', 'us:report:draft', 'us:report:submit', 'us:report:abandon',
  'us:report:capture', 'us:report:paste', 'us:report:order', 'us:report:history',
]

const navigateFn = vi.fn()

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
    examType: null,
    examBody: null,
    ...partial,
  }
}

describe('US report workbench (spec: web-us-station § Diagnosis Page Shell)', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    vi.mocked(useNavigate).mockReturnValue(navigateFn)
    vi.mocked(useParams).mockReturnValue({ orderId: '33' })
    invalidateDictItemsCache()
    useAuthStore.getState().setSession({ perms: REPORT_PERMS })
    vi.mocked(dictsApi.fetchDictItemsMap).mockResolvedValue({
      1032: [
        // the 1032 报告状态 catalog: the merged 待诊断 chip owns REGISTERED+IN_EXAM
        { code: 103201, value: '待诊断', tag: 'blue' },
        { code: 103202, value: '诊断中', tag: 'amber' },
        { code: 103203, value: '已诊断', tag: 'green' },
        { code: 103204, value: '已打印', tag: 'green' },
        { code: 103205, value: '已取消', tag: 'gray' },
      ],
      1004: [
        { code: 1, value: '男' },
        { code: 2, value: '女' },
      ],
    })
    vi.mocked(usOrdersApi.listStationRooms).mockResolvedValue([
      { id: 1, name: '1 号诊室' },
    ])
    vi.mocked(usOrdersApi.statusCounts).mockResolvedValue({
      REGISTERED: 1, IN_EXAM: 0, IN_DIAGNOSIS: 0, COMPLETED: 0, PRINTED: 0, CANCELLED: 0,
    })
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue({
      records: [orderView({ orderId: 33, status: 'REGISTERED' })],
      total: 1, size: 20, current: 1, pages: 1,
    } as never)
    vi.mocked(usReportApi.enterReport).mockResolvedValue({
      id: 90, orderId: 33, status: 'IN_DIAGNOSIS', lockOwnerUid: 5, lockAt: null,
      signedBy: null, signedAt: null,
      content: {
          version: 1,
          sections: [
            {
              name: '心腔',
              measures: [
                { code: 'LA', label: '左房内径（LA）', unit: 'mm', normal: { kind: 'range', min: 19, max: 40, text: null }, value: '34' },
                { code: 'AO', label: '主动脉根部内径（AO）', unit: 'mm', normal: { kind: 'range', min: 20, max: 37, text: null }, value: '32' },
              ],
            },
            {
              name: '心功能',
              measures: [
                { code: 'EF', label: '射血分数（EF）', unit: '%', normal: { kind: 'range', min: 50, max: 75, text: null }, value: '58' },
              ],
            },
          ],
        findingsText: '左房增大。二尖瓣回声纤细，CDFI 未见明显反流。',
        impression: '心功能未见明显异常，建议随访复查。',
      },
      images: [],
      captures: [],
    } as never)
  })

  it('renders the three-column shell with the far-right icon rail (locked viewport)', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    // the shell anchors: the queue rail, the report paper, the side rail
    expect(await screen.findByLabelText('报告侧栏')).toBeInTheDocument()
    expect(screen.getByLabelText('日期导航')).toBeInTheDocument()
    // the lock is OURS on enter (the enter call carries the order)
    expect(usReportApi.enterReport).toHaveBeenCalled()
  })

  it('renders the frosted lock-conflict mask with the owner identity and the exit-only control', async () => {
    vi.mocked(usReportApi.enterReport).mockRejectedValueOnce(
      new ApiError('A0440', '进入失败：报告正被操作员 7 编写（自 2026-11-26 10:02:00）'),
    )
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    // the frosted mask covers the workbench and carries the server's owner + moment
    const mask = await screen.findByRole('dialog', { name: /报告锁定/ })
    expect(mask).toBeInTheDocument()
    expect(mask.textContent).toContain('操作员 7')
    expect(mask.textContent).toContain('2026-11-26 10:02:00')
    // the ONLY action is the exit (the writing surface stays covered)
    const exit = screen.getByRole('button', { name: '退出诊断' })
    await userEvent.click(exit)
    expect(navigateFn).toHaveBeenCalledWith('/us/worklist')
  })

  it('renders the three-block writing surface: bare section leads + the large findings/impression areas', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    // the measure sections lead by their BARE section name (no 节 N numbering,
    // no card chrome, no add/delete-section controls — the writing surface
    // cannot mutate the section structure)
    expect(await screen.findByText('心腔')).toBeInTheDocument()
    expect(screen.getByText('心功能')).toBeInTheDocument()
    expect(screen.queryByText(/添加节|删除节|清空节/)).not.toBeInTheDocument()
    // the measure labels/values render (the InputNumber controls arrive in 3.2)
    expect(screen.getByText('左房内径（LA）')).toBeInTheDocument()
    // the findings area is the TALLER one (260 vs 160)
    const findings = screen.getByLabelText('影像学所见') as HTMLTextAreaElement
    const impression = screen.getByLabelText('影像学意见') as HTMLTextAreaElement
    expect(findings.value).toBe('左房增大。二尖瓣回声纤细，CDFI 未见明显反流。')
    expect(impression.value).toBe('心功能未见明显异常，建议随访复查。')
    expect(findings.style.minHeight).toContain('260')
    expect(impression.style.minHeight).toContain('160')
  })

  it('renders measure rows as InputNumber controls with read-only unit suffixes and the auto-fill grid', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    expect(await screen.findByText('心腔')).toBeInTheDocument()
    // the three measures each carry an InputNumber (spinbutton role) — the
    // stepper handlers are AntD's own hover-reveal chrome, no custom button
    const spinButtons = screen.getAllByRole('spinbutton')
    expect(spinButtons).toHaveLength(3)
    // the unit suffixes are read-only labels inside the control (never an
    // editable field — the template owns unit/normal)
    expect((await screen.findAllByText('mm')).length).toBeGreaterThanOrEqual(1)
    expect(screen.getByText('%')).toBeInTheDocument()
    // the grid is the auto-fill 300px floor (two columns at the paper width)
    const grid = spinButtons[0].closest('[style*="grid-template-columns"]') as HTMLElement
    expect(grid.style.gridTemplateColumns).toContain('minmax(300px')
    // the measure value is editable and updates the content state (the write
    // lands in draft via the autosave in 3.4 — here only the control contract)
    await userEvent.clear(spinButtons[0])
    await userEvent.type(spinButtons[0], '36')
    expect((spinButtons[0] as HTMLInputElement).value).toBe('36')
  })

  it('marks over-range measures red from the draft envelope flags', async () => {
    // the over-range case: the enter view carries one red-flagged measure
    vi.mocked(usReportApi.enterReport).mockResolvedValue({
      id: 90, orderId: 33, status: 'IN_DIAGNOSIS', lockOwnerUid: 5, lockAt: null,
      signedBy: null, signedAt: null,
      content: {
        version: 1,
        sections: [
          { name: '心腔', measures: [{ code: 'LA', label: '左房内径（LA）', unit: 'mm', normal: { kind: 'range', min: 19, max: 40, text: null }, value: '99' }] },
        ],
        findingsText: '', impression: '',
      },
      overRangeFlags: [{ sectionIndex: 0, measureIndex: 0, overRange: true }],
      images: [], captures: [],
    } as never)
    vi.mocked(usReportApi.saveDraft).mockResolvedValue({
      report: {
        id: 90, orderId: 33, status: 'IN_DIAGNOSIS', lockOwnerUid: 5, lockAt: null,
        signedBy: null, signedAt: null,
        content: {
          version: 1,
          sections: [
            { name: '心腔', measures: [{ code: 'LA', label: '左房内径（LA）', unit: 'mm', normal: { kind: 'range', min: 19, max: 40, text: null }, value: '99' }] },
          ],
          findingsText: '', impression: '',
        },
      },
      overRangeFlags: [{ sectionIndex: 0, measureIndex: 0, overRange: true }],
    } as never)
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    // wait for the enter view's flags to paint the red control (the async
    // enter promise resolves after the shell mounts)
    const input = await screen.findByRole('spinbutton', { name: '左房内径（LA）' })
    const wrap = input.closest('.us-over-range') as HTMLElement
    expect(wrap).not.toBeNull()
    expect(wrap.className).toContain('us-over-range')
  })

  it('renders the queue rail slots: 1032 chips + 呼叫 + 我·锁定 + the room dropdown', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    // the 1032 chip set in dict sort order — the merged 待诊断 chip owns
    // REGISTERED+IN_EXAM (the counts sum per the bridge contract); the gate
    // waits for the RESOLVED labels (the fallback seed renders hue-less chips)
    expect(await screen.findByLabelText('待诊断 1')).toBeInTheDocument()
    const chips = [...document.querySelectorAll('[role="button"][data-status-hue]')]
    expect(chips.map((el) => el.getAttribute('aria-label'))).toEqual([
      '待诊断 1',
      '诊断中 0',
      '已诊断 0',
      '已打印 0',
      '已取消 0',
    ])
    // the quick search row carries the room dropdown (Station Room Directory)
    expect(screen.getByLabelText('快速查询')).toBeInTheDocument()
    // AntD Select mirrors its aria-label onto the inner input — the closest
    // container is the assertion target (the duplicate-label idiom)
    expect((await screen.findAllByLabelText('检查室条件')).length).toBeGreaterThanOrEqual(1)
    // the queue cards share the station anatomy with the report slots
    expect(await screen.findAllByText('张三')).toBeTruthy()
    expect(screen.getByLabelText('呼叫')).toBeInTheDocument()
    expect(await screen.findByText('我 · 锁定')).toBeInTheDocument()
  })
})
