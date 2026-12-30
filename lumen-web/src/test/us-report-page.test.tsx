import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import dayjs from 'dayjs'
import { ApiError } from '@/api/client'
import { ConfigProvider } from 'antd'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import UsReportPage from '@/pages/us/report'
import { HistorySideRail } from '@/pages/us/report/HistorySideRail'
import * as usReportApi from '@/api/us-report'
import * as usOrdersApi from '@/api/us-orders'
import * as usCaptureApi from '@/api/us-capture'
import * as usReportTemplateApi from '@/api/us-report-template'
import * as userPrefApi from '@/api/user-pref'
import type { UsOrderView } from '@/api/us-orders'
import * as dictsApi from '@/api/dicts'
import * as captureRetryDb from '@/utils/capture-retry-db'
import type { PendingVideoUpload } from '@/utils/capture-retry-db'
import { invalidateDictItemsCache } from '@/utils/dict-items'
import { useAuthStore } from '@/stores/auth'
import { useLocation, useNavigate, useParams } from 'react-router-dom'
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
vi.mock('@/api/us-capture')
vi.mock('@/api/us-report-template')
vi.mock('@/api/user-pref')
vi.mock('@/api/dicts')
vi.mock('@/utils/capture-retry-db', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@/utils/capture-retry-db')>()
  return {
    ...actual,
    putPendingVideo: vi.fn(),
    listPendingVideos: vi.fn(),
    deletePendingVideo: vi.fn(),
  }
})
vi.mock('react-router-dom', async (importOriginal) => ({
  ...(await importOriginal<typeof import('react-router-dom')>()),
  useNavigate: vi.fn(),
  useParams: vi.fn(),
  useLocation: vi.fn(),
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
    patientSnapshot: { name: '张三', patId: 'P00000100', gender: 1, phone: '13800000001', cardNo: 'C1001', admissionNumber: 'ZY2026001', bedNumber: '3床' },
    examItems: [{ itemId: 1, itemName: '腹部彩超' }],
    emgFlag: 0,
    deviceId: 880002,
    deviceName: 'US-2 号机',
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
  afterEach(() => {
    vi.useRealTimers()
  })

  beforeEach(() => {
    vi.clearAllMocks()
    // the desktop dock: jsdom's 1024 default would dock the queue out of the
    // shell — every test pins the wide viewport (the narrow-dock test overrides)
    Object.defineProperty(window, 'innerWidth', { value: 1600, configurable: true })
    vi.mocked(useNavigate).mockReturnValue(navigateFn)
    vi.mocked(useParams).mockReturnValue({ orderId: '33' })
    // the editors' font preference: no stored row -> the 14 default applies
    vi.mocked(userPrefApi.getUserPref).mockResolvedValue({ key: 'us.report.editorFontSize', value: null })
    vi.mocked(userPrefApi.putUserPref).mockResolvedValue({ key: 'us.report.editorFontSize', value: null })
    // the deep-link default: no carry state (the worklist 诊断 action supplies it)
    vi.mocked(useLocation).mockReturnValue({ pathname: '/us/report/33', search: '', hash: '', state: null, key: 'test' } as never)
    invalidateDictItemsCache()
    useAuthStore.getState().setSession({
      perms: REPORT_PERMS,
      profile: { uid: 5, username: 'doctor', name: '王医生', enable: 1, mustChangePassword: 0, roles: [] },
    })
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
    vi.mocked(usCaptureApi.listCaptures).mockResolvedValue([
      { id: 201, url: '/profile/c201.png', mime: 'image/png', fileName: 'c201.png' },
      { id: 202, url: '/profile/c202.png', mime: 'image/png', fileName: 'c202.png' },
    ])
    vi.mocked(usReportTemplateApi.listReportTemplates).mockResolvedValue([
      {
        id: 501, name: '心脏超声（成人常规）', flag: 1, upId: null, sectionCount: 2, children: null,
      },
      {
        id: 502, name: '乳腺常规（文字模板）', flag: 1, upId: null, sectionCount: null, children: null,
      },
    ])
    // the default order anchors nothing (the one-level fallback is the norm here)
    vi.mocked(usReportTemplateApi.listTemplateExpandKeys).mockResolvedValue([])
    vi.mocked(usReportApi.listReportHistory).mockResolvedValue([
      {
        reportId: 701, orderId: 41, patUid: 101, patientName: '张三', gender: 1,
        patId: 'P00000101', examItemName: '腹部彩超', signedBy: 9, signedByName: '王医生',
        signedAt: '2026-11-20 10:31:00', bookingTime: null, accessionNo: 'US26000011',
      },
    ])
    vi.mocked(usReportApi.readReportHistoryDetail).mockResolvedValue({
      reportId: 701, orderId: 41,
      content: { version: 1, sections: [], findingsText: '历史所见', impression: '历史意见' },
      images: [],
    })
    // the operation log default: an empty payload (only the log-drawer tests override it)
    vi.mocked(usReportApi.listRecordDoctorOptions).mockResolvedValue([
      { uid: 5, name: '王医生' },
      { uid: 9, name: '李医生' },
    ])
    vi.mocked(usReportApi.updateRecordDoctor).mockResolvedValue({
      id: 90, orderId: 33, status: 'IN_DIAGNOSIS', lockOwnerUid: 5, lockAt: null,
      signedBy: null, signedAt: null, recordBy: 9, recordByName: '李医生', signedByName: null,
      content: { version: 1, sections: [], findingsText: '', impression: '' },
      images: [], captures: [],
    } as never)
    vi.mocked(usReportApi.listReportOperations).mockResolvedValue([])
    vi.mocked(usReportTemplateApi.listPersonalReportTemplates).mockResolvedValue([
      {
        id: 903, name: '我的常用', flag: 0, upId: null, sectionCount: null,
        children: [{ id: 905, name: '个人腹部模板', flag: 1, upId: 903, sectionCount: 1, children: null }],
      },
    ])
    vi.mocked(usReportTemplateApi.applyPersonalReportTemplate).mockResolvedValue({
      version: 1, sections: [], findingsText: '个人所见', impression: '个人意见',
    })
    vi.mocked(usReportTemplateApi.savePersonalReportTemplate).mockImplementation(async () => 801)
    vi.mocked(usReportTemplateApi.applyReportTemplate).mockResolvedValue({
      version: 1,
      sections: [
        { name: '心腔', measures: [{ code: 'LA', label: '左房内径（LA）', unit: 'mm', normal: { kind: 'range', min: 19, max: 40, text: null }, value: null }] },
      ],
      findingsText: '模板所见回填',
      impression: '模板意见回填',
    })
    vi.mocked(usCaptureApi.uploadCapture).mockResolvedValue({ id: 203, url: '/profile/c203.png', mime: 'image/png', fileName: 'c203.png' })
    vi.mocked(captureRetryDb.putPendingVideo).mockResolvedValue(undefined)
    vi.mocked(captureRetryDb.listPendingVideos).mockResolvedValue([])
    vi.mocked(captureRetryDb.deletePendingVideo).mockResolvedValue(undefined)
    vi.mocked(usReportApi.readReport).mockResolvedValue({
      id: 90, orderId: 33, status: 'IN_DIAGNOSIS', lockOwnerUid: 5, lockAt: null,
      signedBy: null, signedAt: null,
      content: { version: 1, sections: [], findingsText: '', impression: '' },
      images: [], captures: [],
    } as never)
    // the paste/unpin/reorder responses ARE the instance view (the server
    // renumbers) — the page re-syncs the strip from view.images
    vi.mocked(usReportApi.pasteImage).mockResolvedValue({
      id: 90, orderId: 33, status: 'IN_DIAGNOSIS', lockOwnerUid: 5, lockAt: null,
      signedBy: null, signedAt: null,
      content: { version: 1, sections: [], findingsText: '', impression: '' },
      images: [{ id: 301, captureFileId: 201, url: '/profile/c201.png', numberNo: 1 }],
      captures: [],
    } as never)
    vi.mocked(usReportApi.unpinImage).mockResolvedValue({
      id: 90, orderId: 33, status: 'IN_DIAGNOSIS', lockOwnerUid: 5, lockAt: null,
      signedBy: null, signedAt: null,
      content: { version: 1, sections: [], findingsText: '', impression: '' },
      images: [],
      captures: [],
    } as never)
    vi.mocked(usReportApi.reorderImages).mockResolvedValue({
      id: 90, orderId: 33, status: 'IN_DIAGNOSIS', lockOwnerUid: 5, lockAt: null,
      signedBy: null, signedAt: null,
      content: { version: 1, sections: [], findingsText: '', impression: '' },
      images: [],
      captures: [],
    } as never)
    vi.mocked(usOrdersApi.listStationRooms).mockResolvedValue([
      { id: 1, name: '1 号诊室' },
    ])
    vi.mocked(usOrdersApi.statusCounts).mockResolvedValue({
      REGISTERED: 1, IN_EXAM: 0, IN_DIAGNOSIS: 0, COMPLETED: 0, PRINTED: 0, CANCELLED: 0,
    })
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue({
      records: [orderView({
        orderId: 33, status: 'REGISTERED',
        applyDept: '心血管内科', applyDoctor: '吴一鸣',
        roomName: '超声 2 室',
        examType: '超声心动图', examBody: '成人常规',
        note: '高血压 2 级 · 2 型糖尿病',
      })],
      total: 1, size: 20, current: 1, pages: 1,
    } as never)
    vi.mocked(usReportApi.saveDraft).mockResolvedValue({
      report: {
        id: 90, orderId: 33, status: 'IN_DIAGNOSIS', lockOwnerUid: 5, lockAt: null,
        signedBy: null, signedAt: null,
        content: { version: 1, sections: [], findingsText: '', impression: '' },
      },
      overRangeFlags: [],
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
    // the device snapshot rides the strip (检查室 · 设备, 2026-12-08 ruling)
    expect(await screen.findByText('超声 2 室 · US-2 号机')).toBeInTheDocument()
  })

  it('fetches the template expand keys for the order (the tree anchor chain)', async () => {
    vi.mocked(usReportTemplateApi.listTemplateExpandKeys).mockResolvedValue([901, 903])
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByLabelText('报告侧栏')
    await waitFor(() =>
      expect(usReportTemplateApi.listTemplateExpandKeys).toHaveBeenCalledWith(33, 'US'),
    )
  })

  it('docks the queue out into a floating drawer on a narrow viewport and re-docks on resize', async () => {
    Object.defineProperty(window, 'innerWidth', { value: 1100, configurable: true })
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    // the inline rail is gone; the bench-top carries the drawer opener
    expect(screen.queryByRole('complementary', { name: '诊断队列' })).not.toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: '打开诊断队列' }))
    // the drawer rides the SAME card-flow rail body (the shared anchors —
    // never a simplified surface)
    const drawer = await screen.findByRole('dialog', { name: '诊断队列' })
    expect(within(drawer).getByText('诊断队列')).toBeInTheDocument()
    expect(await within(drawer).findByLabelText('快速查询')).toBeInTheDocument()
    expect(within(drawer).getByLabelText('自动刷新')).toBeInTheDocument()
    // the low-freq tail collapses into the 更多操作 dropdown (the EIS ≤1440
    // idiom): the four-tile group is gone, the shell verbs stay inline
    expect(screen.queryByRole('button', { name: '危急上报' })).not.toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: '更多操作' }))
    // the menuitem accessible name carries the icon's aria-label — regex idiom
    const menuItems = await screen.findAllByRole('menuitem')
    const labels = menuItems.map((item) => item.textContent)
    const criticalIndex = labels.findIndex((label) => label?.includes('危急上报'))
    expect(labels.indexOf('申请信息')).toBeLessThan(criticalIndex)
    expect(criticalIndex).toBeLessThan(labels.indexOf('患者信息'))
    // the save-as-template entry left the bench (and the 更多 tail) for the
    // template panel header
    expect(labels).not.toContain('另存模板')
    // re-docking on resize closes the drawer and restores the inline rail
    Object.defineProperty(window, 'innerWidth', { value: 1600, configurable: true })
    window.dispatchEvent(new Event('resize'))
    expect(await screen.findByRole('complementary', { name: '诊断队列' })).toBeInTheDocument()
    expect(screen.queryByRole('dialog', { name: '诊断队列' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: '更多操作' })).not.toBeInTheDocument()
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
    const banner = await screen.findByText(/报告正被操作员 7/)
    expect(banner).toBeInTheDocument()
    const usrp = banner.closest('.usrp') as HTMLElement
    // eslint-disable-next-line no-console
    console.log('DBG pos:', getComputedStyle(usrp).position, 'rect:', JSON.stringify(usrp.getBoundingClientRect()))
    expect(banner.textContent).toContain('2026-11-26 10:02:00')
    // the banner offers the exit (the lock-conflict surface)
    const exit = screen.getByRole('button', { name: '退出诊断' })
    await userEvent.click(exit)
    expect(navigateFn).toHaveBeenCalledWith('/us/worklist')
  })

  it('renders the signed report read-only with the 修改报告 recall verb', async () => {
    vi.mocked(usReportApi.enterReport).mockResolvedValueOnce({
      id: 90, orderId: 33, status: 'COMPLETED', lockOwnerUid: null, lockAt: null,
      signedBy: 5, signedAt: '2026-12-08 10:00:00',
      content: { version: 1, sections: [], findingsText: '已签所见', impression: '' },
      images: [], captures: [],
    } as never)
    vi.mocked(usReportApi.reopenReport).mockResolvedValueOnce({
      id: 90, orderId: 33, status: 'IN_DIAGNOSIS', lockOwnerUid: 5, lockAt: null,
      signedBy: null, signedAt: null,
      content: { version: 1, sections: [], findingsText: '已签所见', impression: '' },
      images: [], captures: [],
    } as never)
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('已签所见')
    // the editing surface is gated on a signed report (2026-12-08 view enter)
    expect(screen.getByLabelText('影像学所见')).toHaveAttribute('readOnly')
    expect(screen.getByRole('button', { name: '保存草稿' })).toBeDisabled()
    expect(screen.getByRole('button', { name: '修改报告' })).toBeInTheDocument()
    // the EXPLICIT recall verb re-opens the report for editing
    await userEvent.click(screen.getByRole('button', { name: '修改报告' }))
    await waitFor(() => expect(usReportApi.reopenReport).toHaveBeenCalledWith(33))
  })

  it('edits the patient info via the bench-top tile and writes back through the amend', async () => {
    vi.mocked(usOrdersApi.amendOrder).mockResolvedValueOnce(orderView({
      orderId: 33,
      status: 'IN_DIAGNOSIS',
      roomName: '超声 2 室',
    }) as never)
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    // the entry is a bench-top tile (2026-12-11: the strip's floating ✎ retires) —
    // a labeled button in the action bar, never a strip-corner icon
    const editBtn = screen.getByRole('button', { name: '患者信息' })
    expect(editBtn.closest('.bench-top')).not.toBeNull()
    expect(editBtn.closest('.pstrip')).toBeNull()
    await userEvent.click(editBtn)
    const nameInput = await screen.findByLabelText('姓名') as HTMLInputElement
    expect(nameInput.value).toBe('张三')
    await userEvent.clear(nameInput)
    await userEvent.type(nameInput, '张建邦')
    await userEvent.click(screen.getByRole('button', { name: /^保\s*存$/ }))
    await waitFor(() => expect(usOrdersApi.amendOrder).toHaveBeenCalledWith(33, expect.objectContaining({
      examItems: [{ itemId: 1, itemName: '腹部彩超' }],
      patientSnapshot: expect.objectContaining({ name: '张建邦' }),
    })))
  })

  it('surfaces non-lock enter refusals in the banner (a signed report never hangs the page)', async () => {
    vi.mocked(usReportApi.enterReport).mockRejectedValueOnce(
      new ApiError('A0400', '检查单状态流转失败：COMPLETED 不能转回 IN_DIAGNOSIS'),
    )
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    // the refusal rides the same banner (2026-12-08: the silent swallow pinned
    // the page at the 进入报告中 placeholder forever)
    expect(await screen.findByText(/COMPLETED 不能转回/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '退出诊断' })).toBeInTheDocument()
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
    expect(Number.parseInt(findings.style.minHeight, 10)).toBeGreaterThanOrEqual(240)
    expect(Number.parseInt(impression.style.minHeight, 10)).toBeGreaterThanOrEqual(140)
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
    // the grid is the prototype's .m-para auto-fill class (300px floor)
    const grid = spinButtons[0].closest('.m-para') as HTMLElement
    expect(grid).not.toBeNull()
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
    // the over-range state rides the .m-num control's `over` class
    // (the red border/value via the page CSS)
    const wrap = input.closest('.m-num') as HTMLElement
    expect(wrap).not.toBeNull()
    expect(wrap.className).toContain('over')
  })

  it('renders the patient strip in the four-row order with the chip top-right and the US watermark bottom-right', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    expect(await screen.findByText('心腔')).toBeInTheDocument()
    const strip = document.querySelector('.pstrip') as HTMLElement
    expect(strip).toBeInTheDocument()
    // row 1: identity (name · 性别·年龄 · 影像号 · 检查号) — the name leads
    expect(strip.textContent).toContain('张三')
    expect(strip.textContent).toContain('P00000100')
    // row 2: 就诊卡号/住院号/床号 + 检查室·设备 + 申请科室/申请医生 (split — the
    // dept gets its own field)
    expect(strip.textContent).toContain('C1001')
    expect(strip.textContent).toContain('ZY2026001')
    expect(strip.textContent).toContain('3床')
    expect(strip.textContent).toContain('超声 2 室')
    expect(strip.textContent).toContain('心血管内科')
    expect(strip.textContent).toContain('吴一鸣')
    // row 3: 临床诊断 alone on its OWN line (always-present slot, blank when absent)
    expect(strip.textContent).toContain('高血压 2 级')
    // row 4: 检查项目 alone on the LAST strip row
    const rows = strip.querySelectorAll('.pstrip-row')
    expect(rows).toHaveLength(4)
    expect(rows[2].textContent).toContain('高血压 2 级')
    expect(rows[3].textContent).toContain('腹部彩超')
    // the status chip rides the strip's row 1 (top-right; no title row); the
    // chip's data-status-hue arrives with the async dict labels (the fallback
    // seed carries hue: null) — waitFor covers the re-render
    // the chip hue arrives with the async reportStatusLabels resolve —
    // flush the microtask queue first (the fallback seed carries hue: null)
    await act(async () => {
      await Promise.resolve()
      await Promise.resolve()
    })
    // eslint-disable-next-line no-console
    console.log('DBG4 pstrips:', document.querySelectorAll('.pstrip').length,
      'rows:', document.querySelectorAll('.pstrip .pstrip-row').length,
      'hue-attrs:', document.querySelectorAll('.pstrip [data-status-hue]').length,
      'sample:', document.querySelector('.pstrip')?.innerHTML.slice(0, 220))
    expect(document.querySelectorAll('.pstrip [data-status-hue]').length).toBeGreaterThan(0)
    // the US watermark rides the strip's bottom-right
    expect(document.querySelector('.pstrip .paper-watermark')).not.toBeNull()
    // the paper has NO document-title row (the 超声检查报告单 heading retired)
    expect(screen.queryByText('超声检查报告单')).not.toBeInTheDocument()
  })

  it('autosaves the full content after the 5s debounce and paints the saved indicator', async () => {
    vi.useFakeTimers()
    try {
      render(
        <ConfigProvider theme={themeConfig}>
          <UsReportPage />
        </ConfigProvider>,
      )
      await act(async () => {
        vi.advanceTimersByTime(0)
      })
      const findings = screen.getByLabelText('影像学所见') as HTMLTextAreaElement
      expect(screen.queryByLabelText('已自动保存')).not.toBeInTheDocument()
      fireEvent.change(findings, { target: { value: `${findings.value}追加所见` } })
      await act(async () => {
        vi.advanceTimersByTime(0)
      })
      // the debounce holds the save for 5s
      vi.advanceTimersByTime(4999)
      expect(usReportApi.saveDraft).not.toHaveBeenCalled()
      vi.advanceTimersByTime(1)
      expect(usReportApi.saveDraft).toHaveBeenCalledTimes(1)
      const call = vi.mocked(usReportApi.saveDraft).mock.calls[0]
      expect(call[0]).toBe(33)
      expect(call[1].findingsText).toContain('追加所见')
      // restore real timers so the save promise's microtask settles (the
      // fake clock holds the microtask queue, not just setTimeout)
      vi.useRealTimers()
      await act(async () => {
        await Promise.resolve()
      })
      expect(screen.getByLabelText('已自动保存')).toBeInTheDocument()
    } finally {
      vi.useRealTimers()
    }
  })

  it('writes the draft envelope over-range flags back to the red controls', async () => {
    vi.mocked(usReportApi.saveDraft).mockResolvedValue({
      report: {
        id: 90, orderId: 33, status: 'IN_DIAGNOSIS', lockOwnerUid: 5, lockAt: null,
        signedBy: null, signedAt: null,
        content: { version: 1, sections: [], findingsText: '', impression: '' },
      },
      overRangeFlags: [{ sectionIndex: 0, measureIndex: 0, overRange: true }],
    } as never)
    vi.useFakeTimers()
    try {
      render(
        <ConfigProvider theme={themeConfig}>
          <UsReportPage />
        </ConfigProvider>,
      )
      await act(async () => {
        vi.advanceTimersByTime(0)
      })
      const findings = screen.getByLabelText('影像学所见') as HTMLTextAreaElement
      fireEvent.change(findings, { target: { value: `${findings.value}x` } })
      await act(async () => {
        vi.advanceTimersByTime(0)
      })
      vi.advanceTimersByTime(5000)
      expect(usReportApi.saveDraft).toHaveBeenCalled()
      // restore real timers so the save promise settles and the envelope
      // flags paint the red control (the fake clock holds microtasks); waitFor
      // polls until the red wrapper renders regardless of microtask timing
      vi.useRealTimers()
      await waitFor(() => {
        // the red state rides the .m-num.over control (the red border/value
        // via the page CSS)
        expect(document.querySelector('.m-num.over')).not.toBeNull()
      })
    } finally {
      vi.useRealTimers()
    }
  })

  it('auto-opens capture for an in-diagnosis report but not a completed report', async () => {
    localStorage.removeItem('us-capture.maximized')
    const first = render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    const win = await screen.findByRole('dialog', { name: '影像采集浮窗' })
    expect(parseFloat(win.style.width)).toBe(480)
    first.unmount()

    vi.mocked(usReportApi.enterReport).mockResolvedValueOnce({
      id: 90, orderId: 33, status: 'PRINTED', lockOwnerUid: null, lockAt: null,
      signedBy: 5, signedAt: '2026-12-17 10:00:00',
      content: { version: 1, sections: [], findingsText: '已签所见', impression: '' },
      images: [], captures: [],
    } as never)
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('已签所见')
    expect(screen.queryByRole('dialog', { name: '影像采集浮窗' })).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: '采集影像' })).toBeInTheDocument()
  })

  it('remembers the browser maximize/restore choice for a later diagnostic entry', async () => {
    localStorage.removeItem('us-capture.maximized')
    const first = render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    const win = await screen.findByRole('dialog', { name: '影像采集浮窗' })
    expect(parseFloat(win.style.width)).toBe(480)
    await userEvent.click(screen.getByRole('button', { name: '最大化' }))
    expect(localStorage.getItem('us-capture.maximized')).toBe('true')
    first.unmount()

    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    const restored = await screen.findByRole('dialog', { name: '影像采集浮窗' })
    expect(parseFloat(restored.style.width)).toBe(600)
    expect(screen.getByRole('button', { name: '还原' })).toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: '还原' }))
    expect(localStorage.getItem('us-capture.maximized')).toBe('false')
  })

  it('opens the capture floating window and grabs a frame on F7', async () => {
    // the fake stream carries a video element with real dimensions (jsdom
    // has no camera; the canvas guard would otherwise skip the upload)
    vi.spyOn(HTMLCanvasElement.prototype, 'getContext').mockReturnValue({
      drawImage: vi.fn(),
    } as unknown as CanvasRenderingContext2D)
    vi.spyOn(HTMLCanvasElement.prototype, 'toBlob').mockImplementation((cb) => {
      cb(new Blob(['x'], { type: 'image/png' }))
    })
    vi.spyOn(HTMLVideoElement.prototype, 'play').mockResolvedValue(undefined)
    // the canvas guard reads videoWidth/videoHeight — the jsdom video
    // element reports 0, so define the pair on the prototype BEFORE the
    // window's stream assignment (the srcObject setter just accepts it)
    Object.defineProperty(HTMLVideoElement.prototype, 'videoWidth', { configurable: true, get: () => 640 })
    Object.defineProperty(HTMLVideoElement.prototype, 'videoHeight', { configurable: true, get: () => 480 })
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    expect(await screen.findByRole('dialog', { name: '影像采集浮窗' })).toBeInTheDocument()
    fireEvent.keyDown(document, { key: 'F7' })
    // the debounced grab lands the upload (the apiUpload seam posts the file)
    await waitFor(() => expect(usCaptureApi.uploadCapture).toHaveBeenCalled(), { timeout: 2000 })
  })

  it('minimizes the capture window into the side 采集 button and restores it', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    const win = await screen.findByRole('dialog', { name: '影像采集浮窗' })
    const minimize = screen.getByRole('button', { name: '最小化' })
    await userEvent.click(minimize)
    // the window minimizes INTO the side 采集 button (the merged restore
    // affordance — the hanging chip retired, 2026-12-08 ruling)
    expect(win).not.toBeInTheDocument()
    const restore = await screen.findByRole('button', { name: '影像采集 · 已最小化' })
    expect(restore.textContent).toContain('已最小化')
    await userEvent.click(restore)
    expect(await screen.findByRole('dialog', { name: '影像采集浮窗' })).toBeInTheDocument()
  })

  it('keeps a maximized capture window maximized while dragging', async () => {
    localStorage.removeItem('us-capture.maximized')
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    const win = await screen.findByRole('dialog', { name: '影像采集浮窗' })
    await userEvent.click(screen.getByRole('button', { name: '最大化' }))
    const header = win.firstElementChild as HTMLElement
    fireEvent.pointerDown(header, { pointerId: 1, clientX: 100, clientY: 100 })
    fireEvent.pointerMove(header, { pointerId: 1, clientX: 260, clientY: 340 })
    fireEvent.pointerUp(header, { pointerId: 1 })
    expect(parseFloat(win.style.width)).toBe(600)
    expect(parseFloat(win.style.left)).toBe(160)
    expect(parseFloat(win.style.top)).toBe(240)
    expect(localStorage.getItem('us-capture.maximized')).toBe('true')
    expect(JSON.parse(localStorage.getItem('us-capture.maximizedPosition')!)).toEqual({ left: 160, top: 240 })
  })

  it('drags the capture window by its title bar (capture on the header, buttons excluded)', async () => {
    localStorage.removeItem('us-capture.maximized')
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    const win = await screen.findByRole('dialog', { name: '影像采集浮窗' })
    const header = win.firstElementChild as HTMLElement
    const left0 = parseFloat(win.style.left)
    const top0 = parseFloat(win.style.top)
    fireEvent.pointerDown(header, { pointerId: 1, clientX: 100, clientY: 100 })
    fireEvent.pointerMove(header, { pointerId: 1, clientX: 160, clientY: 140 })
    fireEvent.pointerUp(header, { pointerId: 1 })
    expect(parseFloat(win.style.left)).toBeCloseTo(left0 + 60)
    expect(parseFloat(win.style.top)).toBeCloseTo(top0 + 40)
    // a pointerdown on the header's buttons never starts a drag
    const maximize = screen.getByRole('button', { name: '最大化' })
    fireEvent.pointerDown(maximize, { pointerId: 1, clientX: 100, clientY: 100 })
    fireEvent.pointerMove(header, { pointerId: 1, clientX: 260, clientY: 340 })
    expect(parseFloat(win.style.left)).toBeCloseTo(left0 + 60)
  })

  it('records a WebM on stop and uploads it into the capture pool', async () => {
    class MockMediaRecorder {
      static isTypeSupported = vi.fn(() => true)
      ondataavailable: ((event: { data: Blob }) => void) | null = null
      onstop: (() => void) | null = null
      state = 'inactive'
      start = vi.fn(() => { this.state = 'recording' })
      stop = vi.fn(() => {
        this.state = 'inactive'
        this.ondataavailable?.({ data: new Blob(['video-chunk'], { type: 'video/webm' }) })
        this.onstop?.()
      })
      constructor(public stream: MediaStream, public options: MediaRecorderOptions) {}
    }
    vi.stubGlobal('MediaRecorder', MockMediaRecorder)
    Object.defineProperty(window.navigator, 'mediaDevices', {
      configurable: true,
      value: { getUserMedia: vi.fn(async () => ({ getTracks: () => [] } as unknown as MediaStream)) },
    })

    try {
      render(
        <ConfigProvider theme={themeConfig}>
          <UsReportPage />
        </ConfigProvider>,
      )
      const win = await screen.findByRole('dialog', { name: '影像采集浮窗' })
      await waitFor(() => expect(screen.getByRole('button', { name: '开始录像' })).toBeEnabled())
      await userEvent.click(screen.getByRole('button', { name: '开始录像' }))
      expect(win.textContent).toContain('录制中')
      await userEvent.click(screen.getByRole('button', { name: '停止录像' }))
      await waitFor(() => expect(usCaptureApi.uploadCapture).toHaveBeenCalledTimes(1))
      const uploaded = vi.mocked(usCaptureApi.uploadCapture).mock.calls[0]
      expect(uploaded[0]).toBe(33)
      expect(uploaded[1].type).toBe('video/webm')
      expect(uploaded[1].name).toMatch(/^record-\d+\.webm$/)
      const pending = vi.mocked(captureRetryDb.putPendingVideo).mock.calls[0][0]
      expect(uploaded[2]).toBe(pending.uploadId)
      expect(pending.orderId).toBe(33)
      expect(pending.mime).toBe('video/webm')
      expect(pending.blob.size).toBeGreaterThan(0)
      await waitFor(() => expect(captureRetryDb.deletePendingVideo).toHaveBeenCalledWith(pending.uploadId))
      await waitFor(() => expect(screen.getByRole('button', { name: '开始录像' })).toBeInTheDocument())
    } finally {
      vi.unstubAllGlobals()
    }
  })

  it('does not grab a photo while recording is active', async () => {
    class MockMediaRecorder {
      static isTypeSupported = vi.fn(() => true)
      ondataavailable: ((event: { data: Blob }) => void) | null = null
      onstop: (() => void) | null = null
      state = 'inactive'
      start = vi.fn(() => { this.state = 'recording' })
      stop = vi.fn(() => {
        this.state = 'inactive'
        this.ondataavailable?.({ data: new Blob(['video-chunk'], { type: 'video/webm' }) })
        this.onstop?.()
      })
      constructor(public stream: MediaStream, public options: MediaRecorderOptions) {}
    }
    vi.stubGlobal('MediaRecorder', MockMediaRecorder)
    Object.defineProperty(window.navigator, 'mediaDevices', {
      configurable: true,
      value: { getUserMedia: vi.fn(async () => ({ getTracks: () => [] } as unknown as MediaStream)) },
    })

    try {
      render(
        <ConfigProvider theme={themeConfig}>
          <UsReportPage />
        </ConfigProvider>,
      )
      const win = await screen.findByRole('dialog', { name: '影像采集浮窗' })
      await waitFor(() => expect(screen.getByRole('button', { name: '开始录像' })).toBeEnabled())
      await userEvent.click(screen.getByRole('button', { name: '开始录像' }))
      expect(within(win).getByRole('button', { name: '采集影像' })).toBeDisabled()
      fireEvent.keyDown(document, { key: 'F7' })
      expect(usCaptureApi.uploadCapture).not.toHaveBeenCalled()
    } finally {
      vi.unstubAllGlobals()
    }
  })

  it('caches a failed recording and retries it with the same uploadId', async () => {
    class MockMediaRecorder {
      static isTypeSupported = vi.fn(() => true)
      ondataavailable: ((event: { data: Blob }) => void) | null = null
      onstop: (() => void) | null = null
      state = 'inactive'
      start = vi.fn(() => { this.state = 'recording' })
      stop = vi.fn(() => {
        this.state = 'inactive'
        this.ondataavailable?.({ data: new Blob(['video-chunk'], { type: 'video/webm' }) })
        this.onstop?.()
      })
      constructor(public stream: MediaStream, public options: MediaRecorderOptions) {}
    }
    vi.stubGlobal('MediaRecorder', MockMediaRecorder)
    Object.defineProperty(window.navigator, 'mediaDevices', {
      configurable: true,
      value: { getUserMedia: vi.fn(async () => ({ getTracks: () => [] } as unknown as MediaStream)) },
    })
    const pending = new Map<string, PendingVideoUpload>()
    vi.mocked(captureRetryDb.putPendingVideo).mockImplementation(async (record) => {
      pending.set(record.uploadId, record)
    })
    vi.mocked(captureRetryDb.listPendingVideos).mockImplementation(async (orderId) => (
      [...pending.values()].filter((row) => row.orderId === orderId)
    ))
    vi.mocked(captureRetryDb.deletePendingVideo).mockImplementation(async (uploadId) => {
      pending.delete(uploadId)
    })
    vi.mocked(usCaptureApi.uploadCapture)
      .mockRejectedValueOnce(new ApiError('B0001', 'network lost'))
      .mockResolvedValueOnce({ id: 204, url: '/profile/c204.webm', mime: 'video/webm', fileName: 'c204.webm' })

    try {
      render(
        <ConfigProvider theme={themeConfig}>
          <UsReportPage />
        </ConfigProvider>,
      )
      await screen.findByRole('dialog', { name: '影像采集浮窗' })
      await waitFor(() => expect(screen.getByRole('button', { name: '开始录像' })).toBeEnabled())
      await userEvent.click(screen.getByRole('button', { name: '开始录像' }))
      await userEvent.click(screen.getByRole('button', { name: '停止录像' }))
      await waitFor(() => expect(captureRetryDb.putPendingVideo).toHaveBeenCalledTimes(1))
      const uploadId = vi.mocked(captureRetryDb.putPendingVideo).mock.calls[0][0].uploadId
      await waitFor(() => expect(usCaptureApi.uploadCapture).toHaveBeenCalledWith(
        33, expect.any(File), uploadId,
      ))

      await userEvent.click(screen.getByRole('tab', { name: /视频/ }))
      const retry = await screen.findByRole('button', { name: /重传视频 record-\d+\.webm/ })
      await userEvent.click(retry)
      await waitFor(() => expect(usCaptureApi.uploadCapture).toHaveBeenCalledTimes(2))
      expect(usCaptureApi.uploadCapture).toHaveBeenLastCalledWith(33, expect.any(File), uploadId)
      await waitFor(() => expect(captureRetryDb.deletePendingVideo).toHaveBeenCalledWith(uploadId))
      await waitFor(() => expect(screen.queryByRole('button', { name: /重传视频 record-/ })).not.toBeInTheDocument())
    } finally {
      vi.unstubAllGlobals()
    }
  })

  it('renders video captures in a non-pasteable video tab', async () => {
    vi.mocked(usCaptureApi.listCaptures).mockResolvedValue([
      { id: 201, url: '/profile/c201.png', mime: 'image/png', fileName: 'c201.png' },
      { id: 202, url: '/profile/c202.webm', mime: 'video/webm', fileName: 'c202.webm' },
    ])
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    await userEvent.click(screen.getByRole('tab', { name: /视频/ }))
    const tile = await screen.findByLabelText('播放视频 c202.webm')
    expect(screen.queryByRole('button', { name: '贴图视频 c202.webm' })).not.toBeInTheDocument()
    await userEvent.dblClick(tile)
    expect(usReportApi.pasteImage).not.toHaveBeenCalled()
    expect(await screen.findByRole('dialog', { name: '视频播放' })).toBeInTheDocument()
  })

  it('minimizes capture while video playback opens and restores it on close', async () => {
    vi.mocked(usCaptureApi.listCaptures).mockResolvedValue([
      { id: 201, url: '/profile/c201.png', mime: 'image/png', fileName: 'c201.png' },
      { id: 202, url: '/profile/c202.webm', mime: 'video/webm', fileName: 'c202.webm' },
    ])
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    await userEvent.click(screen.getByRole('tab', { name: /视频/ }))
    await userEvent.click(await screen.findByLabelText('播放视频 c202.webm'))
    expect(screen.queryByRole('dialog', { name: '影像采集浮窗' })).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: '影像采集 · 已最小化' })).toBeInTheDocument()
    expect(await screen.findByRole('dialog', { name: '视频播放' })).toBeInTheDocument()

    fireEvent.click(document.querySelector('.ant-modal-close') as HTMLElement)
    const restored = await screen.findByRole('dialog', { name: '影像采集浮窗' })
    expect(restored).toBeInTheDocument()
    expect(within(restored).getByRole('button', { name: '采集影像' })).toBeInTheDocument()
  })

  it('deletes a video pool asset without touching the report paste set', async () => {
    vi.mocked(usCaptureApi.listCaptures).mockResolvedValue([
      { id: 202, url: '/profile/c202.webm', mime: 'video/webm', fileName: 'c202.webm' },
    ])
    vi.mocked(usCaptureApi.deleteCapture).mockResolvedValue(undefined)
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    await userEvent.click(screen.getByRole('tab', { name: /视频/ }))
    await userEvent.click(await screen.findByRole('button', { name: '删除视频 c202.webm' }))
    await waitFor(() => expect(usCaptureApi.deleteCapture).toHaveBeenCalledWith(202))
    expect(usReportApi.unpinImage).not.toHaveBeenCalled()
  })

  it('renders the two-stage image panel: staging pool and the paste list', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    // the side panel carries ONLY the staging pool (no heading chrome, no
    // paste-list duplication) — bare pastable thumbs (the title hints the verb)
    await waitFor(() => expect(document.querySelectorAll('[data-capture-id]')).toHaveLength(2))
    expect(screen.getAllByText('报告贴图').length).toBeGreaterThanOrEqual(1)
    // the checked badge renders ONLY on pasted tiles (2026-12-08 ruling)
    expect(screen.queryByRole('checkbox')).not.toBeInTheDocument()
  })

  it('pastes a staging file on click and unpins it back to the pool', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    await waitFor(() => expect(document.querySelectorAll('[data-capture-id]')).toHaveLength(2))
    const tiles = document.querySelectorAll('[data-capture-id]')
    await userEvent.click(tiles[0] as HTMLElement)
    await waitFor(() => expect(usReportApi.pasteImage).toHaveBeenCalledWith(33, 201))
    // the unpin action on the pasted image returns it to the pool — the
    // affordance is HOVER-revealed (the prototype's .pimg .unpin grammar), so
    // byRole's hidden-name computation sees display:none; query by the
    // aria-label contract instead (visibility-agnostic)
    const unpin = await screen.findByLabelText('取消贴图')
    await userEvent.click(unpin)
    await waitFor(() => expect(usReportApi.unpinImage).toHaveBeenCalledWith(33, 301))
  })

  it('keeps pasted captures in the pool with the checked state and blocks re-paste', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    await waitFor(() => expect(document.querySelectorAll('[data-capture-id]')).toHaveLength(2))
    let tiles = document.querySelectorAll('[data-capture-id]')
    await userEvent.click(tiles[0] as HTMLElement)
    await waitFor(() => expect(usReportApi.pasteImage).toHaveBeenCalledWith(33, 201))
    // the pasted tile gains the green checked badge (unpasted tiles stay bare)
    const checked = await screen.findByLabelText('已贴入报告 c201.png')
    expect(checked).toHaveAttribute('aria-checked', 'true')
    // the pool still shows BOTH staging files (pasted ones never disappear)
    expect(document.querySelectorAll('[data-capture-id]')).toHaveLength(2)
    // a double-click on the pasted tile opens the browser — no re-paste fires
    // (one paste call total); the toolbar shows the paste state + the unpaste
    // verb (user ruling 2026-12-30)
    const calls = vi.mocked(usReportApi.pasteImage).mock.calls.length
    await userEvent.dblClick(screen.getByLabelText('已贴入报告 c201.png').closest('[data-capture-id]') as HTMLElement)
    expect(vi.mocked(usReportApi.pasteImage).mock.calls.length).toBe(calls)
    const unpaste = await screen.findByLabelText('取消贴图 c201.png')
    await userEvent.click(unpaste)
    await waitFor(() => expect(usReportApi.unpinImage).toHaveBeenCalledWith(33, 301))
    // the bare second tile still pastes on single click
    tiles = document.querySelectorAll('[data-capture-id]')
    await userEvent.click(tiles[1] as HTMLElement)
    await waitFor(() => expect(usReportApi.pasteImage).toHaveBeenCalledWith(33, 202))
  })

  it('drag-reorders the paste list and persists the batch sequence', async () => {
    const pasteView = (images: { id: number; captureFileId: number; url: string; numberNo: number }[]) => ({
      id: 90, orderId: 33, status: 'IN_DIAGNOSIS', lockOwnerUid: 5, lockAt: null,
      signedBy: null, signedAt: null,
      content: { version: 1, sections: [], findingsText: '', impression: '' },
      images,
      captures: [],
    })
    vi.mocked(usReportApi.pasteImage).mockResolvedValueOnce(pasteView([
      { id: 301, captureFileId: 201, url: '/profile/c201.png', numberNo: 1 },
    ]) as never)
    vi.mocked(usReportApi.pasteImage).mockResolvedValueOnce(pasteView([
      { id: 301, captureFileId: 201, url: '/profile/c201.png', numberNo: 1 },
      { id: 302, captureFileId: 202, url: '/profile/c202.png', numberNo: 2 },
    ]) as never)
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    await waitFor(() => expect(document.querySelectorAll('[data-capture-id]')).toHaveLength(2))
    const poolTiles = document.querySelectorAll('[data-capture-id]')
    await userEvent.click(poolTiles[0] as HTMLElement)
    await waitFor(() => expect(usReportApi.pasteImage).toHaveBeenCalledWith(33, 201))
    await userEvent.click(poolTiles[1] as HTMLElement)
    await waitFor(() => expect(usReportApi.pasteImage).toHaveBeenCalledWith(33, 202))
    const pinned = await screen.findAllByRole('img')
    expect(pinned.length).toBeGreaterThanOrEqual(2)
    // the HTML5 dnd pair (dragstart → drop) drives the batch reorder
    const cards = document.querySelectorAll('[data-image-id]')
    expect(cards.length).toBeGreaterThanOrEqual(2)
    fireEvent.dragStart(cards[1], { dataTransfer: {} as unknown as DataTransfer })
    fireEvent.drop(cards[0], { dataTransfer: {} as unknown as DataTransfer })
    await waitFor(() => expect(usReportApi.reorderImages).toHaveBeenCalled())
    const call = vi.mocked(usReportApi.reorderImages).mock.calls[0]
    expect(call[0]).toBe(33)
    expect(call[1]).toBeInstanceOf(Array)
  })

  it('lists the template tree and applies via the 替换/追加 verb pair directly on click (no confirm modal)', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    // the template leaf renders in the 模板库 panel
    const leaf = await screen.findByText('心脏超声（成人常规）')
    expect(leaf).toBeInTheDocument()
    // the N节 count retires; the two leaf kinds ride DISTINCT icons
    // (分节模板 = file-text, 普通模板 = plain file — user ruling 2026-12-07)
    expect(screen.queryByText('2节')).not.toBeInTheDocument()
    expect(document.querySelector('.anticon-file-text')).not.toBeNull()
    expect(document.querySelector('.anticon-file')).not.toBeNull()
    // TWO verbs per leaf (user ruling 2026-12-07): 替换 rebuilds the content,
    // 追加 merges INTO it — both ride the EIS TemplateTree glyph ports
    expect(document.querySelector('.eis-glyph-replace')).not.toBeNull()
    expect(document.querySelector('.eis-glyph-append')).not.toBeNull()
    const replaceBtn = screen.getByRole('button', { name: '替换 心脏超声（成人常规）' })
    const appendBtn = screen.getByRole('button', { name: '追加 心脏超声（成人常规）' })
    expect(replaceBtn).toBeInTheDocument()
    expect(appendBtn).toBeInTheDocument()
    // 追加: the template content merges INTO the current document (client-side
    // concat — the resolver is a pure GET content read)
    await userEvent.click(appendBtn)
    await waitFor(() => expect(usReportTemplateApi.applyReportTemplate).toHaveBeenCalledWith(501))
    const findings = screen.getByLabelText('影像学所见') as HTMLTextAreaElement
    await waitFor(() => expect(findings.value).toContain('模板所见回填'))
    expect(findings.value).toContain('左房增大。')
    // 替换: the content rebuilds from the skeleton (the append tail drops)
    await userEvent.click(replaceBtn)
    expect(await screen.findByDisplayValue('模板所见回填')).toBeInTheDocument()
    expect((screen.getByLabelText('影像学所见') as HTMLTextAreaElement).value).toBe('模板所见回填')
    expect(screen.getByText('左房内径（LA）')).toBeInTheDocument()
    expect(screen.queryByRole('dialog', { name: '套用模板' })).not.toBeInTheDocument()
  })

  it('saves the current report as a personal template and refreshes the 个人 tab', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    vi.mocked(usReportTemplateApi.savePersonalReportTemplate).mockImplementation(async () => 801)
    // the entry rides the 模板与影像 side panel's search row (report-save-template-to-panel) —
    // the bench and the 报告侧栏 icon rail carry no save-as-template affordance
    expect(screen.queryByRole('button', { name: '另存模板' })).not.toBeInTheDocument()
    const tplAside = screen.getByRole('complementary', { name: '模板与影像' })
    await userEvent.click(within(tplAside).getByRole('button', { name: '另存为模板' }))
    const dialog = await screen.findByRole('dialog', { name: '存为模板' })
    await waitFor(() => expect(usReportTemplateApi.listPersonalReportTemplates).toHaveBeenCalled())
    await userEvent.type(within(dialog).getByLabelText('模板名称'), '我的腹部常规')
    expect((within(dialog).getByLabelText('保存影像学所见') as HTMLTextAreaElement).value)
      .toContain('左房增大')
    expect((within(dialog).getByLabelText('保存影像学意见') as HTMLTextAreaElement).value)
      .toContain('心功能未见明显异常')
    await act(async () => {
      await userEvent.click(within(dialog).getByRole('button', { name: /^保\s*存$/ }))
    })
    await waitFor(() => expect(usReportTemplateApi.savePersonalReportTemplate).toHaveBeenCalledWith(
      expect.objectContaining({
        modality: 'US',
        name: '我的腹部常规',
        finding: expect.stringContaining('左房增大'),
        impression: expect.stringContaining('心功能未见明显异常'),
        sections: expect.arrayContaining([
          expect.objectContaining({
            name: '心腔',
            measures: expect.arrayContaining([
              expect.objectContaining({ label: '左房内径（LA）' }),
            ]),
          }),
        ]),
      }),
    ))
    const payload = vi.mocked(usReportTemplateApi.savePersonalReportTemplate).mock.calls[0][0]
    expect(payload.sections?.[0].measures?.[0]).not.toHaveProperty('value')
    await waitFor(() => {
      expect(vi.mocked(usReportTemplateApi.listPersonalReportTemplates).mock.calls.length)
        .toBeGreaterThanOrEqual(2)
    })
  })

  it('keeps the save modal open and surfaces the backend error when saving fails', async () => {
    vi.mocked(usReportTemplateApi.savePersonalReportTemplate)
      .mockRejectedValueOnce(new ApiError('A0400', '模板名称已存在'))
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    await userEvent.click(within(screen.getByRole('complementary', { name: '模板与影像' })).getByRole('button', { name: '另存为模板' }))
    const dialog = await screen.findByRole('dialog', { name: '存为模板' })
    await userEvent.type(within(dialog).getByLabelText('模板名称'), '我的腹部常规')
    await userEvent.click(within(dialog).getByRole('button', { name: /^保\s*存$/ }))
    expect(await screen.findByText('模板名称已存在')).toBeInTheDocument()
    expect(screen.getByRole('dialog', { name: '存为模板' })).toBeInTheDocument()
  })


  it('opens the compare drawer in the version-compare form with the current report pinned first', async () => {
    vi.mocked(usReportApi.listReportHistory).mockImplementation(((query: { patUid?: number; name?: string }) => {
      // the same-name mode excludes the current patient (contract) — an empty
      // roster here keeps the two list modes realistic
      if (query.name) return Promise.resolve([])
      return Promise.resolve([
        {
          reportId: 702, orderId: 42, patUid: 101, patientName: '张三', gender: 1,
          patId: 'P00000101', examItemName: '颈部血管超声', signedBy: 9, signedByName: '王医生',
          signedAt: '2026-12-14 09:00:00', accessionNo: 'US26000012',
        },
        {
          reportId: 701, orderId: 41, patUid: 101, patientName: '张三', gender: 1,
          patId: 'P00000101', examItemName: '腹部彩超', signedBy: 9, signedByName: '王医生',
          signedAt: '2026-11-20 10:31:00', accessionNo: 'US26000011',
        },
      ])
    }) as never)
    vi.mocked(usReportApi.readReportHistoryDetail)
      .mockResolvedValueOnce({
        reportId: 702, orderId: 42,
        content: { version: 1, sections: [], findingsText: '血管彩超所见', impression: '血管彩超意见' },
        images: [],
      })
      .mockResolvedValueOnce({
        reportId: 701, orderId: 41,
        content: { version: 1, sections: [], findingsText: '历史所见', impression: '历史意见' },
        images: [],
      })
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    // the far-right icon rail carries the history entry
    fireEvent.click(screen.getByRole('button', { name: '历史检查' }))
    const drawer = (await screen.findByText('历史检查')).closest('.ant-drawer') as HTMLElement
    const rows = drawer.querySelectorAll('[data-history-id]')
    expect(rows.length).toBe(2)
    expect(within(drawer).getAllByText('P00000101')).toHaveLength(2)
    await userEvent.click(within(rows[0] as HTMLElement).getByRole('checkbox'))
    await userEvent.click(within(rows[1] as HTMLElement).getByRole('checkbox'))
    await userEvent.click(await screen.findByRole('button', { name: '对比（2）' }))
    // the compare drawer: one panel per report — the current report pinned
    // first carrying the 当前 tag, picked panels follow newest first
    expect(await screen.findByText('检查对比')).toBeInTheDocument()
    const panels = Array.from(document.querySelectorAll('[data-compare-panel]'))
    expect(panels.map((p) => p.getAttribute('data-compare-panel'))).toEqual(['current', '702', '701'])
    // the picked details resolve through the history detail read
    expect(usReportApi.readReportHistoryDetail).toHaveBeenCalledWith(702)
    expect(usReportApi.readReportHistoryDetail).toHaveBeenCalledWith(701)
    // the picked prose renders inside its panel
    expect(await screen.findByText('历史所见')).toBeInTheDocument()
    // the compare renders as a centered modal ABOVE the selection popover —
    // the 历史 drawer stays open behind it (re-pick in place, no reopen)
    expect(document.querySelector('.ant-modal .ant-modal-content')).toBeTruthy()
    await waitFor(() => expect(drawer.className).toContain('ant-drawer-open'))
  })

  it('opens the multi-compare panel and searches signed candidates on 查询', async () => {
    vi.mocked(usReportApi.listCompareCandidates).mockResolvedValue({
      records: [{
        reportId: 801, orderId: 81, patUid: 201, patientName: '李多人', gender: 2,
        patId: 'P00000801', examItemName: '甲状腺超声', signedBy: 9, signedByName: '王医生',
        signedAt: '2026-12-14 09:00:00', accessionNo: 'US26000081',
        bookingTime: '2026-12-13 08:00:00', status: 'PRINTED',
      }],
      total: 1, size: 10, current: 1, pages: 1,
    })
    render(
      <ConfigProvider theme={themeConfig}>
        <HistorySideRail patientUid={101} patientName="张三" orderId={33} />
      </ConfigProvider>,
    )
    fireEvent.click(screen.getByRole('button', { name: '多人对比' }))
    const drawer = (await screen.findByText('多人对比')).closest('.ant-drawer') as HTMLElement
    await userEvent.type(within(drawer).getByLabelText('关键字'), '李多人')
    await userEvent.type(within(drawer).getByLabelText('检查项目'), '甲状腺')
    await userEvent.click(within(drawer).getByRole('button', { name: /查\s*询/ }))
    await waitFor(() => expect(usReportApi.listCompareCandidates).toHaveBeenCalledWith({
      keyword: '李多人', examItemName: '甲状腺', pageNum: 1, pageSize: 10,
    }))
    const row = await within(drawer).findByText('US26000081')
    expect(drawer.textContent).not.toContain('李多人')
    expect(within(drawer).getByText('甲状腺超声')).toBeInTheDocument()
    expect(within(drawer).getByText('已打印')).toBeInTheDocument()
    expect(drawer.textContent).toContain('2026-12-13 08:00')
    expect(row).toBeInTheDocument()
  })

  it('keeps multi picks across pages and opens the compare modal', async () => {
    vi.mocked(usReportApi.listCompareCandidates)
      .mockResolvedValueOnce({
        records: [
          { reportId: 801, orderId: 81, patUid: 201, patientName: '张多人', gender: 1, patId: 'P00000801', examItemName: '甲状腺超声', signedBy: 9, signedByName: '王医生', signedAt: '2026-12-14 09:00:00', accessionNo: 'US26000081', bookingTime: '2026-12-13 08:00:00', status: 'PRINTED' },
        ],
        total: 2, size: 1, current: 1, pages: 2,
      })
      .mockResolvedValueOnce({
        records: [
          { reportId: 802, orderId: 82, patUid: 202, patientName: '李多人', gender: 2, patId: 'P00000802', examItemName: '颈部血管超声', signedBy: 9, signedByName: '王医生', signedAt: '2026-12-15 09:00:00', accessionNo: 'US26000082', bookingTime: '2026-12-14 08:00:00', status: 'COMPLETED' },
        ],
        total: 2, size: 1, current: 2, pages: 2,
      })
    vi.mocked(usReportApi.readReportCompareDetail)
      .mockResolvedValueOnce({ reportId: 801, orderId: 81, content: { version: 1, sections: [], findingsText: '多人所见一', impression: '多人意见一' }, images: [] })
      .mockResolvedValueOnce({ reportId: 802, orderId: 82, content: { version: 1, sections: [], findingsText: '多人所见二', impression: '多人意见二' }, images: [] })
    render(
      <ConfigProvider theme={themeConfig}>
        <HistorySideRail patientUid={101} patientName="张三" orderId={33} compareCurrent={{
          accessionNo: 'US26000001', examItemName: '腹部彩超', patientName: '张三', gender: 1,
          signedAt: null, signedByName: null,
          content: { version: 1, sections: [], findingsText: '', impression: '' }, images: [],
        }} editable />
      </ConfigProvider>,
    )
    fireEvent.click(screen.getByRole('button', { name: '多人对比' }))
    const drawer = (await screen.findByText('多人对比')).closest('.ant-drawer') as HTMLElement
    await userEvent.click(within(drawer).getByRole('button', { name: /查\s*询/ }))
    const firstRow = await within(drawer).findByText('US26000081')
    await userEvent.click(firstRow.closest('[data-multi-id]')!.querySelector('input[type=checkbox]')!)
    await userEvent.click(within(drawer).getByRole('button', { name: '下一页' }))
    const secondRow = await within(drawer).findByText('US26000082')
    await userEvent.click(secondRow.closest('[data-multi-id]')!.querySelector('input[type=checkbox]')!)
    await userEvent.click(await within(drawer).findByRole('button', { name: '对比（2）' }))
    await screen.findByText('检查对比')
    await waitFor(() => expect(document.querySelector('.ant-spin-spinning')).toBeNull())
    expect(usReportApi.readReportCompareDetail).toHaveBeenCalledWith(801)
    expect(usReportApi.readReportCompareDetail).toHaveBeenCalledWith(802)
    expect(usReportApi.readReportHistoryDetail).not.toHaveBeenCalled()
    expect(document.querySelector('.ant-modal .ant-modal-content')).toBeTruthy()
  })

  it('filters the current order out of multi candidates', async () => {
    vi.mocked(usReportApi.listCompareCandidates).mockResolvedValue({
      records: [
        { reportId: 803, orderId: 33, patUid: 101, patientName: '张三', gender: 1, patId: 'P00000101', examItemName: '腹部彩超', signedBy: 9, signedByName: '王医生', signedAt: '2026-12-16 09:00:00', accessionNo: 'US26000001', bookingTime: '2026-12-15 08:00:00', status: 'COMPLETED' },
        { reportId: 804, orderId: 84, patUid: 202, patientName: '李多人', gender: 2, patId: 'P00000804', examItemName: '颈部血管超声', signedBy: 9, signedByName: '王医生', signedAt: '2026-12-15 09:00:00', accessionNo: 'US26000084', bookingTime: '2026-12-14 08:00:00', status: 'PRINTED' },
      ],
      total: 2, size: 10, current: 1, pages: 1,
    })
    render(
      <ConfigProvider theme={themeConfig}>
        <HistorySideRail patientUid={101} patientName="张三" orderId={33} />
      </ConfigProvider>,
    )
    fireEvent.click(screen.getByRole('button', { name: '多人对比' }))
    const drawer = (await screen.findByText('多人对比')).closest('.ant-drawer') as HTMLElement
    await userEvent.click(within(drawer).getByRole('button', { name: /查\s*询/ }))
    await within(drawer).findByText('US26000084')
    expect(within(drawer).queryByText('US26000001')).not.toBeInTheDocument()
    expect(drawer.querySelectorAll('[data-multi-id]')).toHaveLength(1)
  })

  it('resets multi picks when the workbench switches order', async () => {
    vi.mocked(usReportApi.listCompareCandidates).mockResolvedValue({
      records: [{ reportId: 805, orderId: 85, patUid: 203, patientName: '王多人', gender: 1, patId: 'P00000805', examItemName: '腹部彩超', signedBy: 9, signedByName: '王医生', signedAt: '2026-12-16 09:00:00', accessionNo: 'US26000085', bookingTime: '2026-12-15 08:00:00', status: 'COMPLETED' }],
      total: 1, size: 10, current: 1, pages: 1,
    })
    const { rerender } = render(
      <ConfigProvider theme={themeConfig}>
        <HistorySideRail patientUid={101} patientName="张三" orderId={33} />
      </ConfigProvider>,
    )
    fireEvent.click(screen.getByRole('button', { name: '多人对比' }))
    const drawer = (await screen.findByText('多人对比')).closest('.ant-drawer') as HTMLElement
    await userEvent.click(within(drawer).getByRole('button', { name: /查\s*询/ }))
    const row = await within(drawer).findByText('US26000085')
    await userEvent.click(row.closest('[data-multi-id]')!.querySelector('input[type=checkbox]')!)
    expect(await within(drawer).findByRole('button', { name: '对比（1）' })).toBeEnabled()
    rerender(
      <ConfigProvider theme={themeConfig}>
        <HistorySideRail patientUid={101} patientName="张三" orderId={34} />
      </ConfigProvider>,
    )
    expect(within(drawer).queryByRole('button', { name: /对\s*比/ })).not.toBeInTheDocument()
    expect(within(drawer).getByRole('checkbox')).not.toBeChecked()
  })

  /** Shared preamble: render the page, check every history row, open the compare drawer. */
  async function openCompareWithAllRows() {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    fireEvent.click(screen.getByRole('button', { name: '历史检查' }))
    const drawer = (await screen.findByText('历史检查')).closest('.ant-drawer') as HTMLElement
    const rows = Array.from(drawer.querySelectorAll('[data-history-id]')) as HTMLElement[]
    for (const row of rows) {
      await userEvent.click(within(row).getByRole('checkbox'))
    }
    await userEvent.click(await screen.findByRole('button', { name: `对比（${rows.length}）` }))
    await screen.findByText('检查对比')
    // the panels render only after the picked details resolve — wait out the load
    await waitFor(() => expect(document.querySelector('.ant-spin-spinning')).toBeNull())
    return drawer
  }

  it('hides and restores report panels keeping at least one', async () => {
    await openCompareWithAllRows()
    const panel701 = () => document.querySelector('[data-compare-panel="701"]') as HTMLElement | null
    // hiding a panel removes it and surfaces a restore chip
    await userEvent.click(within(panel701() as HTMLElement).getByRole('button', { name: '移出对比' }))
    await waitFor(() => expect(panel701()).toBeNull())
    const chip = await screen.findByRole('button', { name: /恢复/ })
    await userEvent.click(chip)
    await waitFor(() => expect(panel701()).not.toBeNull())
    // the last remaining panel cannot be hidden
    await userEvent.click(within(panel701() as HTMLElement).getByRole('button', { name: '移出对比' }))
    await waitFor(() => expect(panel701()).toBeNull())
    // the current panel never carries a hide control — the last panel is
    // kept structurally (hide lives on non-current panels only)
    expect(within(document.querySelector('[data-compare-panel="current"]') as HTMLElement).queryByRole('button', { name: '移出对比' })).not.toBeInTheDocument()
  })

  it('renders panel headers with the report meta and draft blanks', async () => {
    vi.mocked(usReportApi.listReportHistory).mockImplementation(((query: { patUid?: number; name?: string }) => {
      if (query.name) return Promise.resolve([])
      return Promise.resolve([
        {
          reportId: 702, orderId: 42, patUid: 101, patientName: '张三', gender: 1,
          patId: 'P00000101', examItemName: '颈部血管超声', signedBy: 9, signedByName: '王医生',
          signedAt: '2026-12-14 09:00:00', accessionNo: 'US26000012',
        },
        {
          reportId: 701, orderId: 41, patUid: 101, patientName: '张三', gender: 1,
          patId: 'P00000101', examItemName: '腹部彩超', signedBy: 9, signedByName: '王医生',
          signedAt: '2026-11-20 10:31:00', accessionNo: 'US26000011',
        },
      ])
    }) as never)
    vi.mocked(usReportApi.readReportHistoryDetail)
      .mockResolvedValueOnce({
        reportId: 702, orderId: 42,
        content: { version: 1, sections: [], findingsText: '血管彩超所见', impression: '血管彩超意见' },
        images: [],
      })
      .mockResolvedValueOnce({
        reportId: 701, orderId: 41,
        content: { version: 1, sections: [], findingsText: '历史所见', impression: '历史意见' },
        images: [],
      })
    await openCompareWithAllRows()
    const metaOf = (key: string, sel: string) =>
      document.querySelector(`[data-compare-panel="${key}"] [data-meta="${sel}"]`)?.textContent ?? null
    // field per panel header; the draft current panel leaves 签发时间/报告医生 blank
    expect(metaOf('current', 'exam')).toBe('腹部彩超')
    expect(metaOf('current', 'acc')).toBe('US26000001')
    expect(metaOf('current', 'signedAt')).toBe('')
    expect(metaOf('current', 'doctor')).toBe('')
    expect(metaOf('702', 'exam')).toBe('颈部血管超声')
    expect(metaOf('702', 'acc')).toBe('US26000012')
    expect(metaOf('702', 'signedAt')).toBe('2026-12-14 09:00:00')
    expect(metaOf('702', 'doctor')).toBe('王医生')
    expect(metaOf('701', 'acc')).toBe('US26000011')
  })

  it('renders each panel its own measure sections without a cross-report union', async () => {
    vi.mocked(usReportApi.listReportHistory).mockImplementation(((query: { patUid?: number; name?: string }) => {
      if (query.name) return Promise.resolve([])
      return Promise.resolve([
        {
          reportId: 702, orderId: 42, patUid: 101, patientName: '张三', gender: 1,
          patId: 'P00000101', examItemName: '颈部血管超声', signedBy: 9, signedByName: '王医生',
          signedAt: '2026-12-14 09:00:00', accessionNo: 'US26000012',
        },
        {
          reportId: 701, orderId: 41, patUid: 101, patientName: '张三', gender: 1,
          patId: 'P00000101', examItemName: '腹部彩超', signedBy: 9, signedByName: '王医生',
          signedAt: '2026-11-20 10:31:00', accessionNo: 'US26000011',
        },
      ])
    }) as never)
    vi.mocked(usReportApi.readReportHistoryDetail)
      .mockResolvedValueOnce({
        reportId: 702, orderId: 42,
        content: {
          version: 1,
          sections: [
            { name: '心腔', measures: [
              { code: 'LA', label: '左房内径（LA）', unit: 'mm', normal: { kind: 'range', min: 19, max: 40, text: null }, value: '36' },
              { code: 'IVS', label: '室间隔厚度（IVS）', unit: 'mm', normal: { kind: 'range', min: 7, max: 11, text: null }, value: '9' },
            ] },
          ],
          findingsText: '血管彩超所见', impression: '血管彩超意见',
        },
        images: [],
      })
      .mockResolvedValueOnce({
        reportId: 701, orderId: 41,
        content: { version: 1, sections: [], findingsText: '历史所见', impression: '历史意见' },
        images: [],
      })
    await openCompareWithAllRows()
    const panel = (key: string) => document.querySelector(`[data-compare-panel="${key}"]`) as HTMLElement
    // each panel mirrors its OWN stored skeleton — no union across panels
    const sectionsOf = (key: string) =>
      Array.from(panel(key).querySelectorAll('[data-compare-section]')).map((el) => el.textContent)
    const valuesOf = (key: string) =>
      Array.from(panel(key).querySelectorAll('[data-mv]')).map((el) => el.textContent)
    expect(sectionsOf('current')).toEqual(['心腔', '心功能'])
    expect(valuesOf('current')).toEqual(['34', '32', '58'])
    expect(sectionsOf('702')).toEqual(['心腔'])
    expect(valuesOf('702')).toEqual(['36', '9'])
    // a report without sections renders no measure block
    expect(sectionsOf('701')).toEqual([])
    expect(valuesOf('701')).toEqual([])
    // compare prose captions ride the host workbench config, not a US literal
    expect(panel('702').textContent).toContain('影像学所见')
    expect(panel('702').textContent).toContain('影像学意见')
    expect(panel('702').textContent).not.toContain('内镜所见')
    expect(panel('702').textContent).not.toContain('内镜诊断')
  })

  it('renders per-panel 贴图 thumbnails with preview and leaves imageless panels blank', async () => {
    vi.mocked(usReportApi.readReportHistoryDetail).mockResolvedValueOnce({
      reportId: 701, orderId: 41,
      content: { version: 1, sections: [], findingsText: '历史所见', impression: '历史意见' },
      images: [{ id: 801, captureFileId: 201, url: '/profile/h701.png', numberNo: 1 }],
    })
    await openCompareWithAllRows()
    const picked = document.querySelector('[data-compare-panel="701"]') as HTMLElement
    const current = document.querySelector('[data-compare-panel="current"]') as HTMLElement
    // the picked panel's thumbnail renders in paste order; the imageless
    // current panel renders no image content
    const thumbs = within(picked).getAllByRole('img', { name: '贴图 1' })
    expect(thumbs).toHaveLength(1)
    expect(thumbs[0]).toHaveAttribute('src', '/profile/h701.png')
    expect(within(current).queryByRole('img', { name: '贴图 1' })).not.toBeInTheDocument()
    // clicking a thumbnail opens the image preview
    await userEvent.click(thumbs[0])
    await waitFor(() => {
      expect(document.querySelector('.ant-image-preview-wrap, .ant-image-preview-root')).toBeTruthy()
    })
  })

  it('reports a doctor-entered critical description through the backend', async () => {
    vi.mocked(usReportApi.reportCriticalValue).mockResolvedValueOnce({
      id: 90, orderId: 33, status: 'IN_DIAGNOSIS', lockOwnerUid: 5, lockAt: null,
      signedBy: null, signedAt: null,
      content: { version: 1, sections: [], findingsText: '', impression: '' },
      images: [], captures: [],
      criticalValue: {
        id: 1, criticalText: '门静脉主干内径 16mm，提示危急值',
        status: 'REPORTED', reportedBy: 5, reportedAt: '2026-12-18 15:00:00',
        confirmedBy: null, confirmedAt: null,
      },
    } as never)
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    const tile = screen.getByRole('button', { name: /^危急上报/ })
    expect(tile.getAttribute('data-critical-status')).toBe('NONE')
    expect(tile.className).not.toContain('crit on')
    await userEvent.click(tile)
    const input = await screen.findByLabelText('危急值描述')
    expect(screen.getByRole('button', { name: /^上\s*报$/ })).toBeDisabled()
    await userEvent.type(input, '门静脉主干内径 16mm，提示危急值')
    await userEvent.click(screen.getByRole('button', { name: /^上\s*报$/ }))
    await waitFor(() => expect(usReportApi.reportCriticalValue)
      .toHaveBeenCalledWith(33, '门静脉主干内径 16mm，提示危急值'))
    await waitFor(() => expect(tile.getAttribute('data-critical-status')).toBe('REPORTED'))
    expect(tile.className).toContain('crit on')
  })

  it('confirms a reported critical value from the returned backend event', async () => {
    vi.mocked(usReportApi.enterReport).mockResolvedValue({
      id: 90, orderId: 33, status: 'IN_DIAGNOSIS', lockOwnerUid: 5, lockAt: null,
      signedBy: null, signedAt: null,
      content: {
        version: 1,
        sections: [
          { name: '心腔', measures: [
            { code: 'LA', label: '左房内径（LA）', unit: 'mm', normal: { kind: 'range', min: 19, max: 40, text: null }, value: '34' },
          ] },
        ],
        findingsText: '', impression: '',
      },
      images: [], captures: [],
      criticalValue: {
        id: 2, criticalText: '可疑睾丸扭转', status: 'REPORTED',
        reportedBy: 5, reportedAt: '2026-12-18 14:00:00',
        confirmedBy: null, confirmedAt: null,
      },
    } as never)
    vi.mocked(usReportApi.confirmCriticalValue).mockResolvedValueOnce({
      id: 90, orderId: 33, status: 'IN_DIAGNOSIS', lockOwnerUid: 5, lockAt: null,
      signedBy: null, signedAt: null,
      content: {
        version: 1,
        sections: [
          { name: '心腔', measures: [
            { code: 'LA', label: '左房内径（LA）', unit: 'mm', normal: { kind: 'range', min: 19, max: 40, text: null }, value: '34' },
          ] },
        ],
        findingsText: '', impression: '',
      },
      images: [], captures: [],
      criticalValue: {
        id: 2, criticalText: '可疑睾丸扭转', status: 'CONFIRMED',
        reportedBy: 5, reportedAt: '2026-12-18 14:00:00',
        confirmedBy: 5, confirmedAt: '2026-12-18 14:05:00',
      },
    } as never)
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    const tile = screen.getByRole('button', { name: /^危急上报/ })
    expect(tile.getAttribute('data-critical-status')).toBe('REPORTED')
    await userEvent.click(tile)
    expect(await screen.findByLabelText('危急值描述')).toHaveValue('可疑睾丸扭转')
    await userEvent.click(screen.getByRole('button', { name: /^确\s*认$/ }))
    await waitFor(() => expect(usReportApi.confirmCriticalValue).toHaveBeenCalledWith(33))
    await waitFor(() => expect(tile.getAttribute('data-critical-status')).toBe('CONFIRMED'))
    expect(tile.className).toContain('crit on')
  })

  it('revokes a confirmed critical value and returns to the cancelled state', async () => {
    vi.mocked(usReportApi.enterReport).mockResolvedValue({
      id: 90, orderId: 33, status: 'IN_DIAGNOSIS', lockOwnerUid: 5, lockAt: null,
      signedBy: null, signedAt: null,
      content: {
        version: 1,
        sections: [
          { name: '心腔', measures: [
            { code: 'LA', label: '左房内径（LA）', unit: 'mm', normal: { kind: 'range', min: 19, max: 40, text: null }, value: '34' },
          ] },
        ],
        findingsText: '', impression: '',
      },
      images: [], captures: [],
      criticalValue: {
        id: 3, criticalText: '大量腹腔积液，疑活动性出血', status: 'CONFIRMED',
        reportedBy: 5, reportedAt: '2026-12-18 13:00:00',
        confirmedBy: 9, confirmedAt: '2026-12-18 13:10:00',
        cancelledBy: null, cancelledAt: null,
      },
    } as never)
    vi.mocked(usReportApi.cancelCriticalValue).mockResolvedValueOnce({
      id: 90, orderId: 33, status: 'IN_DIAGNOSIS', lockOwnerUid: 5, lockAt: null,
      signedBy: null, signedAt: null,
      content: { version: 1, sections: [], findingsText: '', impression: '' },
      images: [], captures: [],
      criticalValue: {
        id: 3, criticalText: '大量腹腔积液，疑活动性出血', status: 'CANCELLED',
        reportedBy: 5, reportedAt: '2026-12-18 13:00:00',
        confirmedBy: 9, confirmedAt: '2026-12-18 13:10:00',
        cancelledBy: 5, cancelledAt: '2026-12-18 13:20:00',
      },
    } as never)
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    const tile = screen.getByRole('button', { name: /^危急上报/ })
    await userEvent.click(tile)
    expect(await screen.findByLabelText('危急值描述')).toBeDisabled()
    expect(screen.queryByRole('button', { name: /^上\s*报$/ })).not.toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: /^撤\s*销$/ }))
    await waitFor(() => expect(usReportApi.cancelCriticalValue).toHaveBeenCalledWith(33))
    await waitFor(() => expect(tile.getAttribute('data-critical-status')).toBe('CANCELLED'))
    expect(tile.className).not.toContain('crit on')
  })

  it('renders a cancelled critical value as neutral and allows a new report', async () => {
    vi.mocked(usReportApi.enterReport).mockResolvedValue({
      id: 90, orderId: 33, status: 'IN_DIAGNOSIS', lockOwnerUid: 5, lockAt: null,
      signedBy: null, signedAt: null,
      content: {
        version: 1,
        sections: [
          { name: '心腔', measures: [
            { code: 'LA', label: '左房内径（LA）', unit: 'mm', normal: { kind: 'range', min: 19, max: 40, text: null }, value: '34' },
          ] },
        ],
        findingsText: '', impression: '',
      },
      images: [], captures: [],
      criticalValue: {
        id: 4, criticalText: '已撤销的危急值', status: 'CANCELLED',
        reportedBy: 5, reportedAt: '2026-12-18 12:00:00',
        confirmedBy: null, confirmedAt: null,
        cancelledBy: 5, cancelledAt: '2026-12-18 12:10:00',
      },
    } as never)
    vi.mocked(usReportApi.reportCriticalValue).mockResolvedValueOnce({
      id: 90, orderId: 33, status: 'IN_DIAGNOSIS', lockOwnerUid: 5, lockAt: null,
      signedBy: null, signedAt: null,
      content: { version: 1, sections: [], findingsText: '', impression: '' },
      images: [], captures: [],
      criticalValue: {
        id: 5, criticalText: '新的危急值', status: 'REPORTED',
        reportedBy: 5, reportedAt: '2026-12-18 12:20:00',
        confirmedBy: null, confirmedAt: null,
        cancelledBy: null, cancelledAt: null,
      },
    } as never)
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    const tile = screen.getByRole('button', { name: /^危急上报/ })
    expect(tile.getAttribute('data-critical-status')).toBe('CANCELLED')
    expect(tile.className).not.toContain('crit on')
    await userEvent.click(tile)
    const dialog = screen.getByText('撤销时间：2026-12-18 12:10:00').closest('.ant-modal') as HTMLElement
    const time = within(dialog).getByText('撤销时间：2026-12-18 12:10:00')
    const footer = dialog.querySelector('.critical-value-footer') as HTMLElement
    expect(footer).toContainElement(time)
    expect(within(dialog).queryByText('上报时间：2026-12-18 12:00:00')).not.toBeInTheDocument()
    await userEvent.clear(screen.getByLabelText('危急值描述'))
    await userEvent.type(screen.getByLabelText('危急值描述'), '新的危急值')
    await userEvent.click(screen.getByRole('button', { name: /^上\s*报$/ }))
    await waitFor(() => expect(usReportApi.reportCriticalValue).toHaveBeenCalledWith(33, '新的危急值'))
    await waitFor(() => expect(tile.getAttribute('data-critical-status')).toBe('REPORTED'))
  })

  it('插入 appends the picked report\'s prose pair onto the current fields', async () => {
    await openCompareWithAllRows()
    const cmp = screen.getByText('检查对比').closest('.ant-modal') as HTMLElement
    // only the picked column carries the write-back actions (never the current one)
    expect(within(cmp).getAllByRole('button', { name: /^替\s*换$/ })).toHaveLength(1)
    await userEvent.click(within(cmp).getByRole('button', { name: /^插\s*入$/ }))
    expect((screen.getByLabelText('影像学所见') as HTMLTextAreaElement).value)
      .toBe('左房增大。二尖瓣回声纤细，CDFI 未见明显反流。\n历史所见')
    expect((screen.getByLabelText('影像学意见') as HTMLTextAreaElement).value)
      .toBe('心功能未见明显异常，建议随访复查。\n历史意见')
  })

  it('替换 overwrites both prose fields behind a confirm naming the source report', async () => {
    await openCompareWithAllRows()
    const cmp = screen.getByText('检查对比').closest('.ant-modal') as HTMLElement
    await userEvent.click(within(cmp).getByRole('button', { name: /^替\s*换$/ }))
    // antd's static confirm renders the title twice (modal header + confirm
    // header) — scope every in-dialog assert to ONE confirm container; after a
    // close the root persists, so a reopened confirm is the LAST container
    const confirmAt = async () => {
      const el = await waitFor(() => {
        const boxes = document.querySelectorAll('.ant-modal-confirm')
        expect(boxes.length).toBeGreaterThan(0)
        return boxes[boxes.length - 1] as HTMLElement
      })
      return el
    }
    let dialog = await confirmAt()
    // title + source naming live in the confirm header/content nodes (the
    // container also carries a duplicate aria title node — class-scoped asserts)
    expect(dialog.querySelector('.ant-modal-confirm-title')).toHaveTextContent('替换自历史报告')
    expect(dialog.querySelector('.ant-modal-confirm-content')).toHaveTextContent('将用报告（US26000011 · 腹部彩超）的影像学所见/影像学意见覆盖当前内容。')
    // cancel keeps the current prose untouched
    await userEvent.click(within(dialog).getByRole('button', { name: /^取\s*消$/ }))
    expect((screen.getByLabelText('影像学所见') as HTMLTextAreaElement).value)
      .toBe('左房增大。二尖瓣回声纤细，CDFI 未见明显反流。')
    // confirm overwrites both prose fields with the picked pair
    await userEvent.click(within(cmp).getByRole('button', { name: /^替\s*换$/ }))
    dialog = await confirmAt()
    await userEvent.click(within(dialog).getByRole('button', { name: /^替\s*换$/ }))
    expect((screen.getByLabelText('影像学所见') as HTMLTextAreaElement).value).toBe('历史所见')
    expect((screen.getByLabelText('影像学意见') as HTMLTextAreaElement).value).toBe('历史意见')
  })

  it('hides the write-back actions when the pair is empty on both sides', async () => {
    vi.mocked(usReportApi.readReportHistoryDetail).mockResolvedValueOnce({
      reportId: 701, orderId: 41,
      content: { version: 1, sections: [], findingsText: '', impression: '' },
      images: [],
    })
    await openCompareWithAllRows()
    const cmp = screen.getByText('检查对比').closest('.ant-modal') as HTMLElement
    expect(within(cmp).queryByRole('button', { name: /^替\s*换$/ })).not.toBeInTheDocument()
    expect(within(cmp).queryByRole('button', { name: /^插\s*入$/ })).not.toBeInTheDocument()
  })

  /** Opens the 同名检查 popover and returns the open drawer element (the title
   * anchors to the drawer root — aria-labels don't reach the drawer wrapper). */
  async function openSameNameDrawer() {
    fireEvent.click(screen.getByRole('button', { name: '同名检查' }))
    const title = await screen.findByText('同名检查')
    return title.closest('.ant-drawer') as HTMLElement
  }

  /** Drives the 同名 RangePicker by typing both days and committing via Enter
   * (the house picker idiom — portal cell clicks are unstable under jsdom). */
  async function pickSameNameWindow(drawer: HTMLElement, start: string, end: string) {
    const [fromInput, toInput] = Array.from(drawer.querySelectorAll<HTMLInputElement>('.ant-picker .ant-picker-input > input'))
    await userEvent.click(fromInput)
    fireEvent.change(fromInput, { target: { value: start } })
    fireEvent.keyDown(fromInput, { key: 'Enter' })
    await userEvent.click(toInput)
    fireEvent.change(toInput, { target: { value: end } })
    fireEvent.keyDown(toInput, { key: 'Enter' })
  }

  it('keeps the two popover selections independent even for the same report', async () => {
    // the same-name popover is a pure-name query — the patient's own report rides
    // BOTH lists; a 历史 pick must not light the same row in 同名 (user ruling
    // 2026-12-16: per-tab selection, never carried across)
    const sharedRows = [{
      reportId: 701, orderId: 41, patUid: 101, patientName: '张三', gender: 1,
      examItemName: '腹部彩超', signedBy: 9, signedByName: '王医生',
      signedAt: '2026-11-20 10:31:00', accessionNo: 'US26000011',
    }]
    vi.mocked(usReportApi.listReportHistory).mockImplementation((() => Promise.resolve(sharedRows)) as never)
    render(
      <ConfigProvider theme={themeConfig}>
        <HistorySideRail patientUid={101} patientName="张三" orderId={33} />
      </ConfigProvider>,
    )
    fireEvent.click(screen.getByRole('button', { name: '历史检查' }))
    const historyRow = await screen.findByText('US26000011')
    await userEvent.click(historyRow.closest('[data-history-id]')!.querySelector('input[type=checkbox]')!)
    expect(await screen.findByRole('button', { name: '对比（1）' })).toBeEnabled()
    // switch to the 同名检查 popover: the completed window fires the query (the
    // panel auto-fetches on pick), then the same report renders there UNCHECKED
    fireEvent.click(screen.getByRole('button', { name: '历史检查' }))
    const openDrawer = await openSameNameDrawer()
    await pickSameNameWindow(openDrawer, '2026-11-01', '2026-11-30')
    const sameNameRow = await within(openDrawer).findByText('US26000011')
    const checkbox = sameNameRow.closest('[data-history-id]')!.querySelector('input[type=checkbox]') as HTMLInputElement
    expect(checkbox.checked).toBe(false)
    expect(within(openDrawer).getByRole('button', { name: '对比（0）' })).toBeDisabled()
  })

  it('opens the 同名检查 drawer on the unqueried empty state firing no request', async () => {
    // the manual date-window query (user ruling 2026-12-16): opening fetches
    // nothing and renders the hint + picker until both days are picked
    render(
      <ConfigProvider theme={themeConfig}>
        <HistorySideRail patientUid={101} patientName="张三" orderId={33} />
      </ConfigProvider>,
    )
    const drawer = await openSameNameDrawer()
    expect(usReportApi.listReportHistory).not.toHaveBeenCalledWith({ name: '张三' })
    expect(within(drawer).getByText('选择检查时间范围后查询同名检查')).toBeInTheDocument()
    expect(drawer.querySelector('.ant-picker')).not.toBeNull()
  })

  it('queries the picked window once both days are picked and shows same-name rows with 检查时间', async () => {
    vi.mocked(usReportApi.listReportHistory).mockImplementation(((query: { patUid?: number; name?: string }) => {
      if (query.name) {
        return Promise.resolve([{
          reportId: 702, orderId: 42, patUid: 999, patientName: '张三', gender: 2,
          patId: 'P00000999', examItemName: '颈部血管超声', signedBy: 9, signedByName: '王医生',
          signedAt: '2026-12-05 10:31:00', bookingTime: '2026-12-03 09:00:00', accessionNo: 'US26000012',
        }])
      }
      return Promise.resolve([{
        reportId: 701, orderId: 41, patUid: 101, patientName: '张三', gender: 1,
        patId: 'P00000101', examItemName: '腹部彩超', signedBy: 9, signedByName: '王医生',
        signedAt: '2026-11-20 10:31:00', bookingTime: null, accessionNo: 'US26000011',
      }])
    }) as never)
    render(
      <ConfigProvider theme={themeConfig}>
        <HistorySideRail patientUid={101} patientName="张三" orderId={33} />
      </ConfigProvider>,
    )
    const drawer = await openSameNameDrawer()
    await pickSameNameWindow(drawer, '2026-12-01', '2026-12-07')
    // the request carries the picked inclusive window with the patient name
    await waitFor(() => expect(usReportApi.listReportHistory).toHaveBeenCalledWith({
      name: '张三', bookingStart: '2026-12-01', bookingEnd: '2026-12-07',
    }))
    // the rows anchor to 检查时间 (the filter anchor) — 诊断时刻 stays on the 历史 panel
    expect(await within(drawer).findByText('US26000012')).toBeInTheDocument()
    expect(within(drawer).getByText('P00000999')).toBeInTheDocument()
    expect(within(drawer).getByText('检查时间')).toBeInTheDocument()
    expect(within(drawer).getAllByText('2026-12-03 09:00:00')).toHaveLength(1)
    expect(within(drawer).queryByText('诊断时刻')).not.toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: '同名检查' }))
    fireEvent.click(screen.getByRole('button', { name: '历史检查' }))
    const historyDrawer = (await screen.findByText('历史检查')).closest('.ant-drawer') as HTMLElement
    expect(within(historyDrawer).getByText('诊断时间')).toBeInTheDocument()
  })

  it('shows the plain empty-result message when the window query returns nothing', async () => {
    vi.mocked(usReportApi.listReportHistory).mockResolvedValue([])
    render(
      <ConfigProvider theme={themeConfig}>
        <HistorySideRail patientUid={101} patientName="张三" orderId={33} />
      </ConfigProvider>,
    )
    const drawer = await openSameNameDrawer()
    await pickSameNameWindow(drawer, '2026-12-01', '2026-12-07')
    // no-data-no-display: the bare sentence — no decorative empty state, no rows
    expect(await within(drawer).findByText('该时间段内无同名检查')).toBeInTheDocument()
    expect(drawer.querySelectorAll('[data-history-id]').length).toBe(0)
    expect(within(drawer).queryByRole('button', { name: /对\s*比/ })).not.toBeInTheDocument()
  })

  it('presets complete the range and fire the query immediately', async () => {
    vi.mocked(usReportApi.listReportHistory).mockResolvedValue([])
    render(
      <ConfigProvider theme={themeConfig}>
        <HistorySideRail patientUid={101} patientName="张三" orderId={33} />
      </ConfigProvider>,
    )
    const drawer = await openSameNameDrawer()
    const [fromInput] = Array.from(drawer.querySelectorAll<HTMLInputElement>('.ant-picker .ant-picker-input > input'))
    await userEvent.click(fromInput)
    // a preset click completes the range and fires the query with no extra click
    // (user ruling 2026-12-17: pick-and-go, no 查询 button)
    await userEvent.click(screen.getByText('近7天'))
    await waitFor(() => expect(usReportApi.listReportHistory).toHaveBeenCalledWith({
      name: '张三',
      bookingStart: dayjs().subtract(6, 'day').format('YYYY-MM-DD'),
      bookingEnd: dayjs().format('YYYY-MM-DD'),
    }))
    // the 30-day shortcut rides the same pick-and-go contract
    await userEvent.click(fromInput)
    await userEvent.click(screen.getByText('近30天'))
    await waitFor(() => expect(usReportApi.listReportHistory).toHaveBeenCalledWith({
      name: '张三',
      bookingStart: dayjs().subtract(29, 'day').format('YYYY-MM-DD'),
      bookingEnd: dayjs().format('YYYY-MM-DD'),
    }))
  })

  it('resets the same-name panel to the unqueried state on a patient switch', async () => {
    vi.mocked(usReportApi.listReportHistory).mockImplementation(((query: { patUid?: number; name?: string }) => {
      if (query.name) {
        return Promise.resolve([{
          reportId: 702, orderId: 42, patUid: 999, patientName: '张三', gender: 2,
          patId: 'P00000999', examItemName: '颈部血管超声', signedBy: 9, signedByName: '王医生',
          signedAt: '2026-12-05 10:31:00', bookingTime: '2026-12-03 09:00:00', accessionNo: 'US26000012',
        }])
      }
      return Promise.resolve([])
    }) as never)
    const { rerender } = render(
      <ConfigProvider theme={themeConfig}>
        <HistorySideRail patientUid={101} patientName="张三" orderId={33} />
      </ConfigProvider>,
    )
    const drawer = await openSameNameDrawer()
    await pickSameNameWindow(drawer, '2026-12-01', '2026-12-07')
    const row = await within(drawer).findByText('US26000012')
    await userEvent.click(row.closest('[data-history-id]')!.querySelector('input[type=checkbox]')!)
    expect(await within(drawer).findByRole('button', { name: '对比（1）' })).toBeEnabled()
    // switch the patient scope: results, picked dates, and row picks all clear —
    // the panel returns to unqueried with no fetch for the new patient
    rerender(
      <ConfigProvider theme={themeConfig}>
        <HistorySideRail patientUid={202} patientName="李四" orderId={33} />
      </ConfigProvider>,
    )
    expect(usReportApi.listReportHistory).not.toHaveBeenCalledWith({ name: '李四' })
    expect(within(drawer).getByText('选择检查时间范围后查询同名检查')).toBeInTheDocument()
    expect(within(drawer).queryByText('US26000012')).not.toBeInTheDocument()
    expect(within(drawer).queryByRole('button', { name: /对\s*比/ })).not.toBeInTheDocument()
  })

  it('releases the query loading state when a patient switch orphans the in-flight query', async () => {
    let resolveQuery: (rows: unknown[]) => void = () => undefined
    vi.mocked(usReportApi.listReportHistory).mockImplementation(((query: { patUid?: number; name?: string }) => {
      if (query.name) {
        return new Promise((resolve) => {
          resolveQuery = resolve
        })
      }
      return Promise.resolve([])
    }) as never)
    const { rerender } = render(
      <ConfigProvider theme={themeConfig}>
        <HistorySideRail patientUid={101} patientName="张三" orderId={33} />
      </ConfigProvider>,
    )
    const drawer = await openSameNameDrawer()
    await pickSameNameWindow(drawer, '2026-12-01', '2026-12-07')
    expect(drawer.querySelector('.ant-spin-spinning')).not.toBeNull()
    // the response must never un-orphan the panel: the switch bumps the token,
    // so resolving the old query afterwards must not leave the spinner spinning
    rerender(
      <ConfigProvider theme={themeConfig}>
        <HistorySideRail patientUid={202} patientName="李四" orderId={33} />
      </ConfigProvider>,
    )
    await act(async () => {
      resolveQuery([{
        reportId: 702, orderId: 42, patUid: 999, patientName: '张三', gender: 2,
        examItemName: '颈部血管超声', signedBy: 9, signedByName: '王医生',
        signedAt: '2026-12-05 10:31:00', bookingTime: '2026-12-03 09:00:00', accessionNo: 'US26000012',
      }])
    })
    expect(drawer.querySelector('.ant-spin-spinning')).toBeNull()
    expect(within(drawer).getByText('选择检查时间范围后查询同名检查')).toBeInTheDocument()
    expect(within(drawer).queryByText('US26000012')).not.toBeInTheDocument()
  })

  it('keeps the compare button disabled when the only history row is the current order report', async () => {
    // order 33's own signed report rides the patient's history list — it is the
    // report being viewed, never a compare pick (user bug report 2026-12-16)
    vi.mocked(usReportApi.listReportHistory).mockImplementation(((query: { patUid?: number; name?: string }) => {
      if (query.name) return Promise.resolve([])
      return Promise.resolve([
        {
          reportId: 555, orderId: 33, patUid: 101, patientName: '张三', gender: 1,
          examItemName: '腹部彩超', signedBy: 1, signedByName: '张医生',
          signedAt: '2026-12-15 10:00:00', accessionNo: 'US26000033',
        },
      ])
    }) as never)
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    fireEvent.click(screen.getByRole('button', { name: '历史检查' }))
    const drawer = (await screen.findByText('历史检查')).closest('.ant-drawer') as HTMLElement
    await waitFor(() => expect(drawer.querySelectorAll('[data-history-id]').length).toBe(0))
    const compareBtn = screen.getByRole('button', { name: '对比（0）' })
    expect(compareBtn).toBeDisabled()
  })

  it('drops stale row checks when the patient scope switches so the button stays disabled', async () => {
    // the checked set persists across patient switches; the compare button must
    // count only picks that exist in the DISPLAYED rows (user bug report 2026-12-16)
    vi.mocked(usReportApi.listReportHistory).mockImplementation(((query: { patUid?: number; name?: string }) => {
      if (query.name || query.patUid !== 101) return Promise.resolve([])
      return Promise.resolve([
        {
          reportId: 701, orderId: 41, patUid: 101, patientName: '张三', gender: 1,
          patId: 'P00000101', examItemName: '腹部彩超', signedBy: 9, signedByName: '王医生',
          signedAt: '2026-11-20 10:31:00', accessionNo: 'US26000011',
        },
      ])
    }) as never)
    const { rerender } = render(
      <ConfigProvider theme={themeConfig}>
        <HistorySideRail patientUid={101} patientName="张三" orderId={33} />
      </ConfigProvider>,
    )
    fireEvent.click(screen.getByRole('button', { name: '历史检查' }))
    const row = await screen.findByText('US26000011')
    await userEvent.click(row.closest('[data-history-id]')!.querySelector('input[type=checkbox]')!)
    expect(await screen.findByRole('button', { name: '对比（1）' })).toBeEnabled()
    // switch the patient scope: the lists refetch (empty for 202) while the stale
    // check would persist — the button must not light up on it
    rerender(
      <ConfigProvider theme={themeConfig}>
        <HistorySideRail patientUid={202} patientName="李四" orderId={33} />
      </ConfigProvider>,
    )
    await waitFor(() => expect(usReportApi.listReportHistory).toHaveBeenCalledWith({ patUid: 202 }))
    await waitFor(() => expect(screen.getByRole('button', { name: '对比（0）' })).toBeDisabled())
  })

  it('hides the write-back actions when the current report is not editable', async () => {
    // a signed report is a VIEW — the editing surface unlocks only in IN_DIAGNOSIS
    vi.mocked(usReportApi.enterReport).mockResolvedValueOnce({
      id: 90, orderId: 33, status: 'COMPLETED', lockOwnerUid: null, lockAt: null,
      signedBy: 1, signedAt: '2026-12-15 10:00:00',
      content: {
        version: 1,
        sections: [
          { name: '心腔', measures: [
            { code: 'LA', label: '左房内径（LA）', unit: 'mm', normal: { kind: 'range', min: 19, max: 40, text: null }, value: '34' },
          ] },
        ],
        findingsText: '已签所见', impression: '已签意见',
      },
      images: [], captures: [],
    } as never)
    await openCompareWithAllRows()
    const cmp = screen.getByText('检查对比').closest('.ant-modal') as HTMLElement
    expect(within(cmp).queryByRole('button', { name: /^替\s*换$/ })).not.toBeInTheDocument()
    expect(within(cmp).queryByRole('button', { name: /^插\s*入$/ })).not.toBeInTheDocument()
  })

  it('keeps the history rail dot on page entry and never prefetches the same-name list', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    // the 历史 list prefetches on mount (by patUid) — its dot goes live with no
    // drawer ever opened; the 同名 entry carries no dot (user ruling 2026-12-16:
    // same-name hits carry no signal) and its manual query fires on 查询 only
    const historyBtn = screen.getByRole('button', { name: '历史检查' })
    const sameNameBtn = screen.getByRole('button', { name: '同名检查' })
    await waitFor(() => expect(historyBtn.querySelector('.ant-badge-dot')).not.toBeNull())
    expect(sameNameBtn.querySelector('.ant-badge-dot')).toBeNull()
    expect(usReportApi.listReportHistory).toHaveBeenCalledWith({ patUid: 101 })
    expect(usReportApi.listReportHistory).not.toHaveBeenCalledWith({ name: '张三' })
  })

  it('excludes the current order from the 历史检查 rail dot and list', async () => {
    vi.mocked(usReportApi.listReportHistory).mockImplementation(((query: { patUid?: number; name?: string }) => {
      if (query.name) return Promise.resolve([])
      return Promise.resolve([
        // the current order's own signed report (orderId 33) rides the history
        // endpoint per contract — the rail filters it out at render
        {
          reportId: 703, orderId: 33, patUid: 101, patientName: '张三', gender: 1,
          examItemName: '本次彩超', signedBy: 9, signedByName: '王医生',
          signedAt: '2026-12-16 08:00:00', accessionNo: 'US26000013',
        },
        {
          reportId: 701, orderId: 41, patUid: 101, patientName: '张三', gender: 1,
          patId: 'P00000101', examItemName: '腹部彩超', signedBy: 9, signedByName: '王医生',
          signedAt: '2026-11-20 10:31:00', accessionNo: 'US26000011',
        },
      ])
    }) as never)
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    const historyBtn = screen.getByRole('button', { name: '历史检查' })
    await waitFor(() => expect(historyBtn.querySelector('.ant-badge-dot')).not.toBeNull())
    await userEvent.click(historyBtn)
    const drawer = screen.getByText('历史检查').closest('.ant-drawer') as HTMLElement
    expect(within(drawer).getByText('腹部彩超')).toBeInTheDocument()
    expect(within(drawer).queryByText('本次彩超')).not.toBeInTheDocument()
  })

  it('renders the action bar with the exit tile leftmost and the status-gated enablement matrix', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    const tiles = ['退出', '危急上报', '打印', '保存草稿', '完成报告', '放弃']
    for (const label of tiles) {
      // the button TEXT matches exactly (the aria-label carries the full
      // verb like 退出诊断; the rail chips never carry these bare texts)
      expect(screen.getByRole('button', { name: new RegExp(`^${label}`) })).toBeInTheDocument()
    }
    // the exit tile leads the bar (the navigation action separates from docs)
    const buttons = screen.getAllByRole('button')
    const exitIndex = buttons.findIndex((b) => b.getAttribute('aria-label')?.includes('退出'))
    const saveIndex = buttons.findIndex((b) => b.getAttribute('aria-label')?.includes('保存草稿'))
    expect(exitIndex).toBeGreaterThanOrEqual(0)
    expect(exitIndex).toBeLessThan(saveIndex)
    // the print tile is ENABLED in 诊断中 - the COMPOUND 完成-and-print verb
    // (report-pdf-at-complete: one click signs + prints + archives); 预览
    // serves EVERY state (2026-12-10 ruling - a stateless look at the print
    // style), the blank-findings gate lives on the print click itself
    // exact match excludes the rail's 已打印 status chip (it carries
    // aria-pressed; the action bar's print tile does not)
    const print = screen.getByRole('button', { name: /^打印/ })
    expect(print).not.toBeDisabled()
    expect(screen.getByRole('button', { name: '预览' })).not.toBeDisabled()
    // the lifecycle tiles (save/submit/abandon) are enabled in 诊断中
    expect(screen.getByRole('button', { name: /^完成报告/ })).not.toBeDisabled()
    expect(screen.getByRole('button', { name: /^放弃/ })).not.toBeDisabled()
  })

  it('申请单 opens the application-stage fact sheet without registered identifiers', async () => {
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue({
      records: [orderView({
        orderId: 33, status: 'REGISTERED',
        applyNo: 'AP26000001', applyDept: '心血管内科', applyDoctor: '吴一鸣',
        applyTime: '2026-12-16 10:20:00',
      })],
      total: 1, size: 20, current: 1, pages: 1,
    } as never)
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    await screen.findByText('心血管内科')
    fireEvent.click(screen.getByRole('button', { name: '申请信息' }))
    await screen.findByText('US检查申请单')
    const applyNoCell = await screen.findByText('AP26000001')
    const dialog = applyNoCell.closest('.ant-modal') as HTMLElement
    expect(within(dialog).getByText('张三')).toBeInTheDocument()
    expect(within(dialog).getByText('13800000001')).toBeInTheDocument()
    expect(within(dialog).getByText('C1001')).toBeInTheDocument()
    expect(within(dialog).getByText('临床诊断')).toBeInTheDocument()
    expect(within(dialog).getByText('检查项目')).toBeInTheDocument()
    // the application form never claims registration/execution-stage facts
    expect(within(dialog).queryByText(/影像号/)).not.toBeInTheDocument()
    expect(within(dialog).queryByText(/检查号/)).not.toBeInTheDocument()
    expect(within(dialog).queryByText(/检查室/)).not.toBeInTheDocument()
  })

  it('opens the operation log drawer and renders the timeline newest-first', async () => {
    // payload ordered newest-first (operate_time desc — the read contract)
    vi.mocked(usReportApi.listReportOperations).mockResolvedValue([
      { id: 12, action: 'AMEND', detail: '姓名: 张三→李四；申请医生: 王五→赵六', operatorName: '王医生', operateTime: '2026-12-14 16:05:00' },
      { id: 10, action: 'ENTER', detail: null, operatorName: null, operateTime: '2026-12-14 15:00:00' },
    ])
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    await userEvent.click(screen.getByRole('button', { name: '操作记录' }))
    expect(usReportApi.listReportOperations).toHaveBeenCalledWith(33)
    // the drawer mounts with a slide-in motion — wait for the CONTENT, then
    // walk up to the drawer wrapper (the title rides the same wrapper)
    const drawer = (await screen.findByText('操作记录')).closest('.ant-drawer') as HTMLElement
    expect(drawer).not.toBeNull()
    // newest-first: the AMEND row precedes the ENTER row in the DOM
    const amend = within(drawer).getByText('信息修改')
    const enter = within(drawer).getByText('进入诊断')
    expect(amend.compareDocumentPosition(enter) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
    // legacy AMEND detail parses into structured changes — short values render as list rows
    const amendRow = amend.closest('[data-operation-id]') as HTMLElement
    await userEvent.click(within(amendRow).getByRole('button', { name: '查看修改内容' }))
    // the newest .ant-modal — stale static-confirm roots from earlier tests
    // stay mounted (antd never unmounts them), so first-match is wrong
    const amendModal = [...document.querySelectorAll('.ant-modal')].pop() as HTMLElement
    expect(within(amendModal).getByText('张三')).toBeInTheDocument()
    expect(within(amendModal).getByText('李四')).toBeInTheDocument()
    expect(within(amendModal).getByText('王五')).toBeInTheDocument()
    expect(within(amendModal).getByText('赵六')).toBeInTheDocument()
    await userEvent.click(document.querySelector('.ant-modal-close') as HTMLButtonElement)
    // the date sits once on the collapsible date group header, cards render HH:mm only
    expect(within(drawer).getByText('2026-12-14')).toBeInTheDocument()
    // the detail-less row: unresolved operator = BLANK slot, no dash/placeholder word
    const enterRow = enter.closest('[data-operation-id]') as HTMLElement
    expect(enterRow.textContent).toBe('进入诊断15:00')
  })

  it('renders structured report changes with expandable before/after diff and supports rail toggle + filters', async () => {
    vi.mocked(usReportApi.listReportOperations).mockResolvedValue([
      {
        id: 32,
        action: 'SUBMIT',
        detail: '重开后修改：影像学所见、心脏 · 主动脉根部内径',
        changes: [
          {
            field: '影像学所见',
            before: '原始超声检查所见描述文本：肝脏形态大小正常，包膜光滑。',
            after: '复查超声检查所见描述文本：肝右叶见约 1.2cm 囊肿，边界清。',
          },
          { field: '心脏 · 主动脉根部内径', before: '34.5 mm', after: '36.0 mm' },
        ],
        operatorName: '王医生',
        operateTime: '2026-12-15 10:00:00',
      },
      {
        id: 31,
        action: 'SAVE_DRAFT',
        detail: '修改内容：影像学意见',
        changes: [
          {
            field: '影像学意见',
            before: '原始意见文本内容：肝脏回声尚均匀，未见明显占位性病变，请结合临床随访。',
            after: '修改后意见文本内容：肝右叶囊肿可能，建议半年后超声复查对比大小变化。',
          },
        ],
        operatorName: '李医生',
        operateTime: '2026-12-15 09:58:00',
      },
      { id: 30, action: 'ENTER', detail: null, operatorName: '王医生', operateTime: '2026-12-15 09:55:00' },
    ])
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    const logBtn = screen.getByRole('button', { name: '操作记录' })
    await userEvent.click(logBtn)
    expect(logBtn).toHaveClass('on')

    const drawer = (await screen.findByText('操作记录')).closest('.ant-drawer') as HTMLElement
    // all changes (long + short) open in the modal — the drawer card shows no inline rows
    const diffTextOf = (box: Element, part: string) =>
      Array.from(box.querySelectorAll(`[data-diff="${part}"]`)).map((s) => s.textContent).join('')
    expect(within(drawer).queryByText('34.5 mm')).not.toBeInTheDocument()
    // enumeration-style details never render on the card — fields live in the modal
    expect(within(drawer).queryByText(/重开后修改/)).not.toBeInTheDocument()

    const submitCard = drawer.querySelector('[data-operation-id="32"]') as HTMLElement
    const findingsToggle = within(submitCard).getByRole('button', { name: '查看修改内容' })
    await userEvent.click(findingsToggle)
    const findingsDiff = Array.from(document.querySelectorAll('[data-diff-text]')).find((el) => el.textContent?.includes('超声检查所见'))
    expect(findingsDiff).toBeDefined()
    expect(diffTextOf(findingsDiff!, 'del')).toContain('包膜光滑')
    expect(diffTextOf(findingsDiff!, 'ins')).toContain('1.2cm')
    // measure values render as a table ABOVE the findings text (report order)
    // newest .ant-modal — see the stale-root note above
    const modalRoot = [...document.querySelectorAll('.ant-modal')].pop() as HTMLElement
    const measureBefore = within(modalRoot).getByText('34.5 mm')
    expect(measureBefore.compareDocumentPosition(findingsDiff!) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
    // measure table lists item names only — the 节 prefix is dropped
    expect(within(modalRoot).getByText('主动脉根部内径')).toBeInTheDocument()
    await userEvent.click(document.querySelector('.ant-modal-close') as HTMLButtonElement)

    // SAVE_DRAFT long diff opens in the same modal pattern
    const draftCard = drawer.querySelector('[data-operation-id="31"]') as HTMLElement
    const draftToggle = within(draftCard).getByRole('button', { name: '查看修改内容' })
    await userEvent.click(draftToggle)
    const draftDiff = Array.from(document.querySelectorAll('[data-diff-text]')).find((el) => el.textContent?.includes('囊肿可能'))
    expect(draftDiff).toBeDefined()
    expect(draftDiff!.textContent).toContain('建议半年后超声复查')
    expect(diffTextOf(draftDiff!, 'del')).toContain('未见明显占位性病变')

    // Filter to 关键节点 hides ENTER and SAVE_DRAFT
    await userEvent.click(within(drawer).getByText('关键节点'))
    expect(drawer.querySelectorAll('[data-operation-id]')).toHaveLength(1)

    // Clicking another rail button switches directly and updates active highlight; re-clicking toggles closed
    const historyBtn = screen.getByRole('button', { name: '历史检查' })
    await userEvent.click(historyBtn)
    expect(historyBtn).toHaveClass('on')
    expect(logBtn).not.toHaveClass('on')
    await userEvent.click(historyBtn)
    expect(historyBtn).not.toHaveClass('on')
  })

  it('collapses a run of same-operator no-op entries but never across operators', async () => {
    vi.mocked(usReportApi.listReportOperations).mockResolvedValue([
      { id: 21, action: 'ENTER', detail: null, operatorName: '张医生', operateTime: '2026-12-14 16:10:00' },
      { id: 20, action: 'ENTER', detail: null, operatorName: '张医生', operateTime: '2026-12-14 15:30:00' },
      { id: 19, action: 'ENTER', detail: null, operatorName: '李医生', operateTime: '2026-12-14 15:00:00' },
      { id: 18, action: 'SUBMIT', detail: null, operatorName: '王医生', operateTime: '2026-12-14 14:00:00' },
    ])
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    await userEvent.click(screen.getByRole('button', { name: '操作记录' }))
    const drawer = (await screen.findByText('操作记录')).closest('.ant-drawer') as HTMLElement
    // 4 rows → 3 items: the two 张医生 entries fold into ×2, 李医生 stays alone
    expect(drawer.querySelectorAll('[data-operation-id]')).toHaveLength(3)
    const folded = [...drawer.querySelectorAll('[data-operation-id]')]
      .find((el) => el.textContent?.includes('×2')) as HTMLElement
    expect(folded.textContent).toContain('张医生')
    expect(folded.textContent).toContain('16:10')
    expect(folded.textContent).not.toContain('2026-12-14')
    expect(folded.textContent).not.toContain('15:30')
    // the neighboring operator's entry never merges
    const liRow = [...drawer.querySelectorAll('[data-operation-id]')]
      .find((el) => el.textContent?.includes('李医生')) as HTMLElement
    expect(liRow.textContent).toContain('15:00')
  })

  it('folds the flush save-draft that immediately precedes its own submit', async () => {
    vi.mocked(usReportApi.listReportOperations).mockResolvedValue([
      { id: 25, action: 'SUBMIT', detail: null, operatorName: '王医生', operateTime: '2026-12-15 10:20:00',
        changes: [{
          field: '影像学所见',
          before: '肝内胆管未见扩张，肝实质回声均匀，未见明确占位性病变，门静脉主干不宽。',
          after: '肝内胆管轻度扩张，较宽处约 0.8cm，肝实质回声均匀，建议复查。',
        }] },
      { id: 24, action: 'SAVE_DRAFT', detail: '修改内容：影像学所见', operatorName: '王医生', operateTime: '2026-12-15 10:19:59',
        changes: [{
          field: '影像学所见',
          before: '肝内胆管未见扩张，肝实质回声均匀，未见明确占位性病变，门静脉主干不宽。',
          after: '肝内胆管轻度扩张，较宽处约 0.8cm，肝实质回声均匀，建议复查。',
        }] },
      { id: 23, action: 'SAVE_DRAFT', detail: null, operatorName: '张医生', operateTime: '2026-12-15 09:00:00' },
    ])
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    await userEvent.click(screen.getByRole('button', { name: '操作记录' }))
    const drawer = (await screen.findByText('操作记录')).closest('.ant-drawer') as HTMLElement
    // 王医生's flush save vanishes into 签发; 张医生's earlier manual save stays
    expect(drawer.querySelectorAll('[data-operation-id]')).toHaveLength(2)
    const submitRow = [...drawer.querySelectorAll('[data-operation-id]')]
      .find((el) => el.textContent?.includes('签发')) as HTMLElement
    expect(submitRow.textContent).toContain('10:20')
    expect(submitRow.textContent).not.toContain('10:19')
    // backend diffs both rows against the same base — the delta shows exactly ONCE
    const submitToggle = within(submitRow).getByRole('button', { name: '查看修改内容' })
    await userEvent.click(submitToggle)
    const submitDiffs = Array.from(document.querySelectorAll('[data-diff-text]')).filter((el) => el.textContent?.includes('肝内胆管'))
    expect(submitDiffs).toHaveLength(1)
    expect(submitDiffs[0].textContent).toContain('轻度扩张')
    await userEvent.click(document.querySelector('.ant-modal-close') as HTMLButtonElement)
    expect([...drawer.querySelectorAll('[data-operation-id]')]
      .find((el) => el.textContent?.includes('张医生'))).toBeDefined()
  })

  it('adopts the flush row diff when the submit row carries none of its own', async () => {
    vi.mocked(usReportApi.listReportOperations).mockResolvedValue([
      { id: 27, action: 'SUBMIT', detail: null, operatorName: '王医生', operateTime: '2026-12-15 11:00:00' },
      { id: 26, action: 'SAVE_DRAFT', detail: '修改内容：影像学意见', operatorName: '王医生', operateTime: '2026-12-15 10:59:59',
        changes: [{
          field: '影像学意见',
          before: '肝内回声尚均匀，肝右叶未见明显占位性病变，胆囊壁不厚，腔内未见异常回声。',
          after: '肝右叶可见囊肿声像，大小约 2.5cm，边界清晰，建议超声随访复查。',
        }] },
    ])
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    await userEvent.click(screen.getByRole('button', { name: '操作记录' }))
    const drawer = (await screen.findByText('操作记录')).closest('.ant-drawer') as HTMLElement
    expect(drawer.querySelectorAll('[data-operation-id]')).toHaveLength(1)
    const submitRow = drawer.querySelector('[data-operation-id="27"]') as HTMLElement
    await userEvent.click(within(submitRow).getByRole('button', { name: '查看修改内容' }))
    const diff = Array.from(document.querySelectorAll('[data-diff-text]')).find((el) => el.textContent?.includes('囊肿声像'))
    expect(diff).toBeDefined()
    expect(diff!.textContent).toContain('肝内回声尚均匀')
    await userEvent.click(document.querySelector('.ant-modal-close') as HTMLButtonElement)
  })

  it('shows 「暂无操作记录」 and nothing else on an empty log', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    await userEvent.click(screen.getByRole('button', { name: '操作记录' }))
    const empty = await screen.findByText('暂无操作记录')
    const drawer = empty.closest('.ant-drawer') as HTMLElement
    expect(drawer).not.toBeNull()
    expect(drawer.querySelector('[data-operation-id]')).toBeNull()
  })

  it('falls back to the raw action token for an unknown verb', async () => {
    vi.mocked(usReportApi.listReportOperations).mockResolvedValue([
      { id: 99, action: 'FUTURE_THING', detail: null, operatorName: '李医生', operateTime: '2026-12-14 09:00:00' },
    ])
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    await userEvent.click(screen.getByRole('button', { name: '操作记录' }))
    const row = (await screen.findByText('FUTURE_THING')).closest('[data-operation-id]') as HTMLElement
    expect(row).not.toBeNull()
    expect(row.textContent).toContain('李医生')
    expect(row.textContent).toContain('09:00')
  })

  it('groups operations by date, expands only the latest day by default, and toggles older dates on click', async () => {
    vi.mocked(usReportApi.listReportOperations).mockResolvedValue([
      { id: 52, action: 'PRINT', detail: null, operatorName: '王医生', operateTime: '2026-12-15 10:10:00' },
      { id: 51, action: 'SUBMIT', detail: null, operatorName: '王医生', operateTime: '2026-12-15 10:05:00' },
      { id: 50, action: 'REGISTER', detail: 'WALK_IN', operatorName: '前台', operateTime: '2026-12-13 08:30:00' },
    ])
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    await userEvent.click(screen.getByRole('button', { name: '操作记录' }))
    const drawer = (await screen.findByText('操作记录')).closest('.ant-drawer') as HTMLElement

    // latest day (2026-12-15) expanded by default; older day (2026-12-13) collapsed
    expect(within(drawer).getByText('打印')).toBeInTheDocument()
    expect(within(drawer).getByText('签发')).toBeInTheDocument()
    expect(within(drawer).queryByText('登记')).not.toBeInTheDocument()

    // clicking the collapsed 2026-12-13 header reveals its timeline card
    await userEvent.click(within(drawer).getByRole('button', { name: /2026-12-13/ }))
    expect(within(drawer).getByText('登记')).toBeInTheDocument()
    expect(within(drawer).getByText(/08:30/)).toBeInTheDocument()
  })

  it('renders the queue rail slots: 1032 chips + 我·锁定 + the room dropdown', async () => {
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
    // the lock mark rides the name row's right action slot as an icon
    expect(await screen.findByLabelText('我 · 锁定')).toBeInTheDocument()
  })

  // The worklist→workbench carry (user ruling 2026-12-07): entering from the
  // 诊断 action passes the row + the rail-expressible conditions in history
  // state. The strip renders from the carried row DIRECTLY (the rail query may
  // not hold the order — the pre-fix bug: report content/images showed while
  // the patient strip stayed empty), the rail seeds the carried conditions and
  // pins+highlights the entered card.
  it('renders the carried row\'s strip directly, seeds the rail conditions and positions the entered card', async () => {
    const carried = orderView({
      orderId: 5402,
      status: 'REGISTERED',
      patientSnapshot: { name: '李四', patId: 'P00000200', gender: 2, phone: '13800000002' },
      examItems: [{ itemId: 2, itemName: '甲状腺彩超' }],
      roomName: '超声 5 室',
      applyDoctor: '赵医生',
      note: '甲状腺结节随访',
      accessionNo: 'US26005402',
    })
    vi.mocked(useParams).mockReturnValue({ orderId: '5402' })
    vi.mocked(useLocation).mockReturnValue({
      pathname: '/us/report/5402', search: '', hash: '', key: 'carry',
      state: {
        row: carried,
        query: {
          // the worklist state is always a union of WHOLE chip token-sets
          // (待诊断 = REGISTERED+IN_EXAM, 诊断中 = IN_DIAGNOSIS)
          status: ['REGISTERED', 'IN_EXAM', 'IN_DIAGNOSIS'],
          roomId: [7],
          examStart: '2026-12-01 00:00:00',
          examEnd: '2026-12-01 23:59:59',
          keyword: '李四',
        },
      },
    } as never)
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    // the strip renders from the carried row (the mocked rail page holds
    // order 33 only — the rail query misses 5402, the pre-fix bug shape)
    await screen.findByText('心腔')
    const strip = document.querySelector('.pstrip') as HTMLElement
    expect(strip.textContent).toContain('李四')
    expect(strip.textContent).toContain('US26005402')
    expect(strip.textContent).toContain('超声 5 室')
    expect(strip.textContent).toContain('赵医生')
    expect(strip.textContent).toContain('甲状腺结节随访')
    expect(strip.textContent).toContain('甲状腺彩超')
    // the rail query seeds the carried conditions verbatim
    const pageCall = vi.mocked(usOrdersApi.pageOrders).mock.calls.at(-1)?.[0]
    expect(pageCall).toMatchObject({
      status: ['REGISTERED', 'IN_EXAM', 'IN_DIAGNOSIS'],
      roomId: [7],
      keyword: '李四',
      applyTimeStart: '2026-12-01 00:00:00',
      applyTimeEnd: '2026-12-01 23:59:59',
    })
    // the quick search box echoes the carried keyword
    expect((screen.getByLabelText('快速查询') as HTMLInputElement).value).toBe('李四')
    // the chips mirror the carried token union (待诊断 on, 已诊断 off)
    expect(screen.getByRole('button', { name: /^待诊断/ })).toHaveAttribute('aria-pressed', 'true')
    expect(screen.getByRole('button', { name: /^已诊断/ })).toHaveAttribute('aria-pressed', 'false')
    // the meter stays per-status (the worklist idiom — no status filter)
    expect(vi.mocked(usOrdersApi.statusCounts).mock.calls.at(-1)?.[0]).not.toHaveProperty('status')
    // the entered card rides the queue even when the fetched page misses it,
    // marked 我·锁定 + the cur position anchor
    expect(await screen.findByLabelText('我 · 锁定')).toBeInTheDocument()
    expect(document.querySelector('.usrp [data-ocard-cur] .us-ocard')).not.toBeNull()
  })

  // The rail's switch verb: double-clicking a queue card opens that order's
  // report — the current card is a no-op; the carry mirrors the worklist 诊断
  // action so the target workbench re-opens under the rail's own conditions.
  it('double-clicking a queue card opens that order\'s report with the rail carry', async () => {
    vi.mocked(usOrdersApi.pageOrders).mockResolvedValue({
      records: [
        orderView({ orderId: 33, status: 'REGISTERED' }),
        orderView({
          orderId: 44, status: 'REGISTERED',
          patientSnapshot: { name: '李四', patId: 'P00000200', gender: 2, phone: '13800000002' },
          examItems: [{ itemId: 2, itemName: '甲状腺彩超' }],
        }),
      ],
      total: 2, size: 20, current: 1, pages: 1,
    } as never)
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    fireEvent.doubleClick((await screen.findByTitle('李四')).closest('.us-ocard') as HTMLElement)
    await waitFor(() => {
      expect(navigateFn).toHaveBeenCalledWith('/us/report/44', {
        state: {
          row: expect.objectContaining({ orderId: 44 }),
          query: { status: [], roomId: [], examStart: expect.any(String), examEnd: expect.any(String), keyword: '' },
        },
      })
    })
    // the entered card's own double-click is a no-op
    navigateFn.mockClear()
    fireEvent.doubleClick(screen.getByTitle('张三').closest('.us-ocard') as HTMLElement)
    expect(navigateFn).not.toHaveBeenCalled()
  })

  // ── batch 6 (report-print-template) + report-pdf-at-complete: the print tiles
  // wire to the direct-print path (2026-12-10): 诊断中 unlocks 打印 as the COMPOUND
  // verb (one click signs + prints), 预览 serves EVERY state, the blank-findings
  // gate prompts before anything changes ──
  // ── report-pdf-at-complete + the in-place status contract: a sign flips the
  // rail card chip WITHOUT a refresh — the rail/strip ride `rows`, so the sign
  // handler must patch them alongside the instance (the reopen handler's
  // symmetry) ──
  it('完成 patches the rail card chip in place', async () => {
    vi.mocked(usReportApi.submitReport).mockResolvedValueOnce({
      id: 90, orderId: 33, status: 'COMPLETED', lockOwnerUid: null, lockAt: null,
      signedBy: 5, signedAt: '2026-12-08 10:00:00',
      content: { version: 1, sections: [], findingsText: '签发所见', impression: '' },
      images: [], captures: [],
    } as never)
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    // the rail card chip starts 诊断中 - no CARD 已诊断 chip yet (the filter
    // chips' inner label is excluded by the :not([role]) selector)
    expect(screen.queryByText('已诊断', { selector: 'span[data-status-hue]:not([role])' }))
      .not.toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: /^完成报告/ }))
    // the chip flips to 已诊断 IN PLACE (the rail row patched with the
    // response status) and the signed surfaces appear
    expect(await screen.findByText('已诊断', { selector: 'span[data-status-hue]:not([role])' }))
      .toBeInTheDocument()
    expect(screen.getByRole('button', { name: /^完成报告/ })).toBeDisabled()
    expect(screen.getByRole('button', { name: '修改报告' })).toBeInTheDocument()
  })

  it('诊断中 unlocks 打印 (the compound verb) and 预览 serves every state', async () => {
    vi.mocked(usReportApi.printView).mockClear().mockReturnValue(new Promise(() => undefined))
    vi.mocked(usReportApi.pdfArchiveLatest).mockResolvedValue(null)
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    expect(screen.getByRole('button', { name: '预览' })).not.toBeDisabled()
    const print = screen.getByRole('button', { name: /^打印/ })
    expect(print).not.toBeDisabled()
    // the DIRECT verb (2026-12-10): the click NEVER opens the preview dialog -
    // the transient off-screen frame rides the print view read instead
    await userEvent.click(print)
    expect(screen.queryByText('预览', { selector: '.ppd-title-bar .t' })).not.toBeInTheDocument()
    expect(vi.mocked(usReportApi.printView)).toHaveBeenCalled()
  })

  // ── us-report-view-face (2026-12-19 ruling): the preview keeps serving every
  // state, but its toolbar 打印 rides the main tile's contract (signed ||
  // editable) — a 待诊断 preview offers NO print verb ──
  it('待诊断的预览不提供打印', async () => {
    vi.mocked(usReportApi.printView).mockClear().mockResolvedValue({
      orderId: 33, reportId: 90, status: 'REGISTERED', repTempId: null,
      template: null, report: {},
    } as never)
    vi.mocked(usReportApi.pdfArchiveLatest).mockResolvedValue(null)
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    await userEvent.click(screen.getByRole('button', { name: '预览' }))
    const title = await screen.findByText('预览', { selector: '.ppd-title-bar .t' })
    const dialog = title.closest('[role="dialog"]') as HTMLElement
    expect(within(dialog).queryByRole('button', { name: '打印' })).not.toBeInTheDocument()
    expect(within(dialog).queryByRole('button', { name: '下载 PDF' })).not.toBeInTheDocument()
  })

  it('诊断中的预览保留打印', async () => {
    vi.mocked(usReportApi.printView).mockClear().mockResolvedValue({
      orderId: 33, reportId: 90, status: 'IN_DIAGNOSIS', repTempId: null,
      template: null, report: {},
    } as never)
    vi.mocked(usReportApi.pdfArchiveLatest).mockResolvedValue(null)
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    await userEvent.click(screen.getByRole('button', { name: '预览' }))
    const title = await screen.findByText('预览', { selector: '.ppd-title-bar .t' })
    const dialog = title.closest('[role="dialog"]') as HTMLElement
    expect(within(dialog).getByRole('button', { name: '打印' })).toBeInTheDocument()
  })

  // ── report-verbs-flush-autosave (2026-12-11 bug): the content verbs flush the
  // 5s autosave window before acting on stored state — the FIRST 预览 shows the
  // edits, 完成 signs the editor's content, the flush serializes after an
  // in-flight save and degrades honestly on failure ──
  it('预览 inside the autosave window flushes the pending draft PUT first', async () => {
    vi.useFakeTimers()
    try {
      vi.mocked(usReportApi.printView).mockClear().mockReturnValue(new Promise(() => undefined))
      vi.mocked(usReportApi.pdfArchiveLatest).mockResolvedValue(null)
      render(
        <ConfigProvider theme={themeConfig}>
          <UsReportPage />
        </ConfigProvider>,
      )
      await act(async () => {
        vi.advanceTimersByTime(0)
      })
      const findings = screen.getByLabelText('影像学所见') as HTMLTextAreaElement
      fireEvent.change(findings, { target: { value: `${findings.value}未保存所见` } })
      await act(async () => {
        vi.advanceTimersByTime(0)
      })
      expect(usReportApi.saveDraft).not.toHaveBeenCalled()
      fireEvent.click(screen.getByRole('button', { name: '预览' }))
      // the flush fires NOW (the debounce window is outstanding) — with the
      // LATEST content — before the dialog's print view read
      expect(usReportApi.saveDraft).toHaveBeenCalledTimes(1)
      expect((vi.mocked(usReportApi.saveDraft).mock.calls[0][1] as { findingsText: string })
        .findingsText).toContain('未保存所见')
      expect(vi.mocked(usReportApi.printView)).not.toHaveBeenCalled()
      await act(async () => {
        await vi.advanceTimersByTimeAsync(0)
      })
      // the dialog opens AFTER the flush lands — the first preview is fresh
      expect(vi.mocked(usReportApi.printView)).toHaveBeenCalled()
    } finally {
      vi.useRealTimers()
    }
  })

  it('完成 inside the window serializes the flush after an in-flight save', async () => {
    vi.useFakeTimers()
    try {
      vi.mocked(usReportApi.submitReport).mockResolvedValueOnce({
        id: 90, orderId: 33, status: 'COMPLETED', lockOwnerUid: null, lockAt: null,
        signedBy: 5, signedAt: '2026-12-11 10:00:00',
        content: { version: 1, sections: [], findingsText: '签发所见', impression: '' },
        images: [], captures: [],
      } as never)
      let releaseSave1!: (v: Awaited<ReturnType<typeof usReportApi.saveDraft>>) => void
      vi.mocked(usReportApi.saveDraft)
        .mockImplementationOnce(() => new Promise((res) => { releaseSave1 = res }))
      render(
        <ConfigProvider theme={themeConfig}>
          <UsReportPage />
        </ConfigProvider>,
      )
      await act(async () => {
        vi.advanceTimersByTime(0)
      })
      const findings = screen.getByLabelText('影像学所见') as HTMLTextAreaElement
      fireEvent.change(findings, { target: { value: `${findings.value}第一笔` } })
      await act(async () => {
        await vi.advanceTimersByTimeAsync(5000)
      })
      expect(usReportApi.saveDraft).toHaveBeenCalledTimes(1)
      fireEvent.change(findings, { target: { value: `${findings.value}第二笔` } })
      await act(async () => {
        vi.advanceTimersByTime(0)
      })
      fireEvent.click(screen.getByRole('button', { name: /^完成报告/ }))
      // the in-flight save holds the chain: no second PUT, no submit yet
      expect(usReportApi.saveDraft).toHaveBeenCalledTimes(1)
      expect(usReportApi.submitReport).not.toHaveBeenCalled()
      await act(async () => {
        releaseSave1({
          report: {
            id: 90, orderId: 33, status: 'IN_DIAGNOSIS', lockOwnerUid: 5, lockAt: null,
            signedBy: null, signedAt: null,
            content: { version: 1, sections: [], findingsText: '', impression: '' },
            images: [], captures: [],
          },
          overRangeFlags: [],
        })
        await vi.advanceTimersByTimeAsync(0)
      })
      // the flush PUT (the latest content) rides after the in-flight save...
      expect(usReportApi.saveDraft).toHaveBeenCalledTimes(2)
      await act(async () => {
        await vi.advanceTimersByTimeAsync(0)
      })
      // ...and only then does the sign read the fresh draft
      expect(usReportApi.submitReport).toHaveBeenCalledTimes(1)
    } finally {
      vi.useRealTimers()
    }
  })

  it('a failed flush still lets the verb proceed on the last saved state', async () => {
    vi.useFakeTimers()
    try {
      vi.mocked(usReportApi.saveDraft).mockRejectedValueOnce(new Error('save down'))
      vi.mocked(usReportApi.submitReport).mockResolvedValueOnce({
        id: 90, orderId: 33, status: 'COMPLETED', lockOwnerUid: null, lockAt: null,
        signedBy: 5, signedAt: '2026-12-11 10:00:00',
        content: { version: 1, sections: [], findingsText: '', impression: '' },
        images: [], captures: [],
      } as never)
      render(
        <ConfigProvider theme={themeConfig}>
          <UsReportPage />
        </ConfigProvider>,
      )
      await act(async () => {
        vi.advanceTimersByTime(0)
      })
      const findings = screen.getByLabelText('影像学所见') as HTMLTextAreaElement
      fireEvent.change(findings, { target: { value: `${findings.value}x` } })
      await act(async () => {
        vi.advanceTimersByTime(0)
      })
      fireEvent.click(screen.getByRole('button', { name: /^完成报告/ }))
      await act(async () => {
        await vi.advanceTimersByTimeAsync(0)
      })
      expect(usReportApi.saveDraft).toHaveBeenCalledTimes(1)
      // the honest degrade: the sign proceeds on the last saved state
      expect(usReportApi.submitReport).toHaveBeenCalledTimes(1)
    } finally {
      vi.useRealTimers()
    }
  })

  it('打印 on a blank 所见 prompts and touches NOTHING (the empty-findings gate)', async () => {
    vi.mocked(usReportApi.enterReport).mockResolvedValueOnce({
      id: 90, orderId: 33, status: 'IN_DIAGNOSIS', lockOwnerUid: 5, lockAt: null,
      signedBy: null, signedAt: null,
      content: { version: 1, sections: [], findingsText: '', impression: '' },
      images: [], captures: [],
    } as never)
    vi.mocked(usReportApi.printView).mockClear()
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    const print = await screen.findByRole('button', { name: /^打印/ })
    await userEvent.click(print)
    // the warning lands (2026-12-10 ruling) and NO read/write rides it
    expect(await screen.findByText('影像学所见为空，请先书写所见')).toBeInTheDocument()
    expect(vi.mocked(usReportApi.printView)).not.toHaveBeenCalled()
    expect(vi.mocked(usReportApi.print)).not.toHaveBeenCalled()
    expect(screen.queryByText('预览', { selector: '.ppd-title-bar .t' })).not.toBeInTheDocument()
  })

  it('a signed report enables the tiles: 预览 opens the route bare, 打印 carries the print mode', async () => {
    vi.mocked(usReportApi.enterReport).mockResolvedValueOnce({
      id: 90, orderId: 33, status: 'COMPLETED', lockOwnerUid: null, lockAt: null,
      signedBy: 5, signedAt: '2026-12-08 10:00:00',
      content: { version: 1, sections: [], findingsText: '已签所见', impression: '' },
      images: [], captures: [],
    } as never)
    const firstRender = render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('已签所见')
    const preview = screen.getByRole('button', { name: '预览' })
    const print = screen.getByRole('button', { name: /^打印/ })
    expect(preview).not.toBeDisabled()
    expect(print).not.toBeDisabled()
    // the tiles open the RCP-form preview dialog IN PLACE (the fullscreen
    // print route retired, 2026-12-09) - the reads stay pending so the dialog
    // header shows its fallback title
    vi.mocked(usReportApi.printView).mockReturnValue(new Promise(() => undefined))
    vi.mocked(usReportApi.pdfArchiveLatest).mockResolvedValue(null)
    // 预览 = the dialog WITHOUT side effects
    await userEvent.click(preview)
    expect(await screen.findByText('预览', { selector: '.ppd-title-bar .t' })).toBeInTheDocument()
    // 打印 = the DIRECT verb (2026-12-10): the transient off-screen frame, no dialog carry
    await userEvent.click(print)
    expect(navigateFn).not.toHaveBeenCalled()
    // the PRINTED reprint reuses the same tiles (the enablement gate covers both
    // signed tokens; the chip renders via the page's own dict vocabulary)
    firstRender.unmount()
    vi.mocked(usReportApi.enterReport).mockResolvedValueOnce({
      id: 90, orderId: 33, status: 'PRINTED', lockOwnerUid: null, lockAt: null,
      signedBy: 5, signedAt: '2026-12-08 10:00:00',
      content: { version: 1, sections: [], findingsText: '已签所见', impression: '' },
      images: [], captures: [],
    } as never)
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('已签所见')
    expect(screen.getByRole('button', { name: '预览' })).not.toBeDisabled()
    expect(screen.getByRole('button', { name: /^打印/ })).not.toBeDisabled()
  })

  it('the record doctor picker loads options and persists the picked uid', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    expect(usReportApi.listRecordDoctorOptions).toHaveBeenCalledTimes(1)
    const picker = screen.getByRole('combobox', { name: '记录医生' })
    expect(picker).toBeEnabled()
    const unsignedStrip = document.querySelector('.sign-strip') as HTMLElement
    expect(within(unsignedStrip).getAllByText('王医生').length).toBeGreaterThan(0)
    expect(within(unsignedStrip).getByText('未签署')).toBeInTheDocument()
    expect(unsignedStrip.textContent).not.toContain('提交即签')
    expect(unsignedStrip.textContent).not.toContain('完成报告后写入')
    fireEvent.mouseDown(picker)
    await userEvent.click(await pickRecordOption('李医生'))
    expect(usReportApi.updateRecordDoctor).toHaveBeenCalledWith(33, 9)
    await waitFor(() => {
      expect(document.querySelector('.sign-strip')?.textContent).toContain('李医生')
    })
    expect(vi.mocked(usReportApi.saveDraft)).not.toHaveBeenCalled()
  })

  it('a refused record doctor update keeps the prior selection and surfaces the refusal', async () => {
    vi.mocked(usReportApi.updateRecordDoctor).mockRejectedValueOnce(
      new ApiError('A0400', '记录医生不存在或未启用: 9'),
    )
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    fireEvent.mouseDown(screen.getByRole('combobox', { name: '记录医生' }))
    await userEvent.click(await pickRecordOption('李医生'))
    expect(await screen.findByText('记录医生不存在或未启用: 9')).toBeInTheDocument()
    await waitFor(() => {
      expect(document.querySelector('.sign-strip')?.textContent).toContain('王医生')
    })
    expect(document.querySelector('.sign-strip')?.textContent).not.toContain('李医生')
  })

  it('the signed strip renders backend identities read-only', async () => {
    vi.mocked(usReportApi.enterReport).mockResolvedValueOnce({
      id: 90, orderId: 33, status: 'COMPLETED', lockOwnerUid: null, lockAt: null,
      signedBy: 5, signedAt: '2026-12-17 10:22:33',
      recordBy: 9, recordByName: '李医生', signedByName: '王医生',
      content: { version: 1, sections: [], findingsText: '签发所见', impression: '' },
      images: [], captures: [],
    } as never)
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('签发所见')
    const strip = document.querySelector('.sign-strip') as HTMLElement
    expect(within(strip).getByText('李医生')).toBeInTheDocument()
    expect(within(strip).getByText('王医生')).toBeInTheDocument()
    expect(within(strip).getByText('2026-12-17 10:22:33')).toBeInTheDocument()
    expect(screen.getByRole('combobox', { name: '记录医生' })).toBeDisabled()
  })

  // ── batch 6 task 6.3: the editors' shared A−/A+ steppers (ladder 13/15/16/18,
  // unstored default 14; bounds hold WITHOUT preference writes) ──
  it('steps the editors from the unstored default: A+ renders 15px and persists the preference', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    const findings = screen.getByLabelText('影像学所见') as HTMLTextAreaElement
    const impression = screen.getByLabelText('影像学意见') as HTMLTextAreaElement
    expect(findings.style.fontSize).toBe('14px')
    expect(impression.style.fontSize).toBe('14px')
    // both captions carry the pair; either steps the SHARED size
    await userEvent.click(screen.getAllByLabelText('编辑字号增大')[0])
    expect(findings.style.fontSize).toBe('15px')
    expect(impression.style.fontSize).toBe('15px')
    expect(userPrefApi.putUserPref).toHaveBeenCalledTimes(1)
    expect(userPrefApi.putUserPref).toHaveBeenCalledWith('us.report.editorFontSize', '15')
  })

  it('A− from the unstored default lands on 13px and persists it', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    const findings = screen.getByLabelText('影像学所见') as HTMLTextAreaElement
    await userEvent.click(screen.getAllByLabelText('编辑字号减小')[1])
    expect(findings.style.fontSize).toBe('13px')
    expect(userPrefApi.putUserPref).toHaveBeenCalledWith('us.report.editorFontSize', '13')
  })

  it('a stored preference applies on mount (the account roams across workstations)', async () => {
    vi.mocked(userPrefApi.getUserPref).mockResolvedValue({ key: 'us.report.editorFontSize', value: '18' })
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    const findings = await screen.findByLabelText('影像学所见') as HTMLTextAreaElement
    expect((screen.getByLabelText('影像学意见') as HTMLTextAreaElement).style.fontSize).toBe('18px')
    expect(findings.style.fontSize).toBe('18px')
  })

  it('the ladder bounds hold without preference writes (A− at 13, A+ at 18)', async () => {
    vi.mocked(userPrefApi.getUserPref).mockResolvedValue({ key: 'us.report.editorFontSize', value: '13' })
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    const findings = await screen.findByLabelText('影像学所见') as HTMLTextAreaElement
    expect(findings.style.fontSize).toBe('13px')
    await userEvent.click(screen.getAllByLabelText('编辑字号减小')[0])
    expect(findings.style.fontSize).toBe('13px')
    expect(userPrefApi.putUserPref).not.toHaveBeenCalled()
    // step up twice onto the 18 bound, then A+ holds there without a write
    await userEvent.click(screen.getAllByLabelText('编辑字号增大')[0])
    await userEvent.click(screen.getAllByLabelText('编辑字号增大')[0])
    await userEvent.click(screen.getAllByLabelText('编辑字号增大')[0])
    expect(findings.style.fontSize).toBe('18px')
    const writes = vi.mocked(userPrefApi.putUserPref).mock.calls.length
    await userEvent.click(screen.getAllByLabelText('编辑字号增大')[0])
    expect(findings.style.fontSize).toBe('18px')
    expect(userPrefApi.putUserPref).toHaveBeenCalledTimes(writes)
  })
})

/** The report-page combobox option picker (the shared rc-select jsdom recipe). */
async function pickRecordOption(title: string): Promise<HTMLElement> {
  return waitFor(() => {
    const els = Array.from(document.querySelectorAll(`.ant-select-item-option[title="${title}"]`))
    if (els.length === 0) throw new Error(`option ${title} not found`)
    return els.at(-1) as HTMLElement
  })
}
