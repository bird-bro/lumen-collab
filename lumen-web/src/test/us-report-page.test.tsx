import { act, fireEvent, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { ApiError } from '@/api/client'
import { ConfigProvider } from 'antd'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import UsReportPage from '@/pages/us/report'
import * as usReportApi from '@/api/us-report'
import * as usOrdersApi from '@/api/us-orders'
import * as usCaptureApi from '@/api/us-capture'
import * as usReportTemplateApi from '@/api/us-report-template'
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
vi.mock('@/api/us-capture')
vi.mock('@/api/us-report-template')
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
  afterEach(() => {
    vi.useRealTimers()
  })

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
    vi.mocked(usCaptureApi.listCaptures).mockResolvedValue([
      { id: 201, url: '/profile/c201.png', mime: 'image/png', fileName: 'c201.png' },
      { id: 202, url: '/profile/c202.png', mime: 'image/png', fileName: 'c202.png' },
    ])
    vi.mocked(usReportTemplateApi.listReportTemplates).mockResolvedValue([
      {
        id: 501, name: '心脏超声（成人常规）', flag: 1, upId: null, sectionCount: 2, children: null,
      },
    ])
    vi.mocked(usReportApi.listReportHistory).mockResolvedValue([
      {
        reportId: 701, orderId: 41, patUid: 101, patientName: '张三', gender: 1,
        examItemName: '腹部彩超', signedBy: 9, signedByName: '王医生',
        signedAt: '2026-11-20 10:31:00', accessionNo: 'US26000011',
      },
    ])
    vi.mocked(usReportApi.readReportHistoryDetail).mockResolvedValue({
      reportId: 701, orderId: 41,
      content: { version: 1, sections: [], findingsText: '历史所见', impression: '历史意见' },
      images: [],
    })
    vi.mocked(usReportTemplateApi.applyReportTemplate).mockResolvedValue({
      version: 1,
      sections: [
        { name: '心腔', measures: [{ code: 'LA', label: '左房内径（LA）', unit: 'mm', normal: { kind: 'range', min: 19, max: 40, text: null }, value: null }] },
      ],
      findingsText: '模板所见回填',
      impression: '模板意见回填',
    })
    vi.mocked(usCaptureApi.uploadCapture).mockResolvedValue({ id: 203, url: '/profile/c203.png', mime: 'image/png', fileName: 'c203.png' })
    vi.mocked(usReportApi.readReport).mockResolvedValue({
      id: 90, orderId: 33, status: 'IN_DIAGNOSIS', lockOwnerUid: 5, lockAt: null,
      signedBy: null, signedAt: null,
      content: { version: 1, sections: [], findingsText: '', impression: '' },
      images: [], captures: [],
    } as never)
    vi.mocked(usReportApi.pasteImage).mockResolvedValue({
      id: 301, captureFileId: 201, url: '/profile/c201.png', numberNo: 1,
    })
    vi.mocked(usReportApi.unpinImage).mockResolvedValue(undefined)
    vi.mocked(usReportApi.reorderImages).mockResolvedValue(undefined)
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
    // the over-range state rides the .m-num-wrap wrapper's `over` class
    // (the prototype's .m-num anatomy — the red border/value via the page CSS)
    const wrap = input.closest('.m-num-wrap') as HTMLElement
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
    // row 2: 检查室·设备 + 申请医生 + 临床诊断 on the same row
    expect(strip.textContent).toContain('超声 2 室')
    expect(strip.textContent).toContain('吴一鸣')
    expect(strip.textContent).toContain('高血压 2 级')
    // row 3: 检查项目 alone on the LAST strip row
    const rows = strip.querySelectorAll('.pstrip-row')
    expect(rows).toHaveLength(3)
    expect(rows[2].textContent).toContain('腹部彩超')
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
        // the red state rides the .m-num-wrap.over wrapper (the prototype's
        // .m-num anatomy — the red border/value via the page CSS)
        expect(document.querySelector('.m-num-wrap.over')).not.toBeNull()
      })
    } finally {
      vi.useRealTimers()
    }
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
    const openBtn = await screen.findByRole('button', { name: '采集影像' })
    await userEvent.click(openBtn)
    expect(await screen.findByRole('dialog', { name: '影像采集浮窗' })).toBeInTheDocument()
    fireEvent.keyDown(document, { key: 'F7' })
    // the debounced grab lands the upload (the apiUpload seam posts the file)
    await waitFor(() => expect(usCaptureApi.uploadCapture).toHaveBeenCalled(), { timeout: 2000 })
  })

  it('minimizes the capture window into the hanging chip and restores it', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    await userEvent.click(await screen.findByRole('button', { name: '采集影像' }))
    const win = await screen.findByRole('dialog', { name: '影像采集浮窗' })
    const minimize = screen.getByRole('button', { name: '最小化' })
    await userEvent.click(minimize)
    // the window minimizes into the hanging chip (the 预采 carrier)
    const hanging = await screen.findByRole('button', { name: '影像采集 · 已最小化' })
    expect(win).not.toBeInTheDocument()
    await userEvent.click(hanging)
    expect(await screen.findByRole('dialog', { name: '影像采集浮窗' })).toBeInTheDocument()
  })

  it('renders the two-stage image panel: staging pool and the paste list', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
        expect((await screen.findAllByText('采图临时池')).length).toBeGreaterThan(0)
    expect(screen.getAllByText('报告贴图').length).toBeGreaterThanOrEqual(1)
    // the two staging files render as pastable thumbnails
    expect(screen.getAllByRole('button', { name: /转贴图/ })).toHaveLength(2)
  })

  it('pastes a staging file on double-click and unpins it back to the pool', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    const pasteButtons = await screen.findAllByRole('button', { name: /转贴图/ })
    await userEvent.dblClick(pasteButtons[0].closest('[data-capture-id]') as HTMLElement)
    await waitFor(() => expect(usReportApi.pasteImage).toHaveBeenCalledWith(33, 201))
    // the unpin action on the pasted image returns it to the pool
    const unpin = await screen.findByRole('button', { name: '取消贴图' })
    await userEvent.click(unpin)
    await waitFor(() => expect(usReportApi.unpinImage).toHaveBeenCalledWith(33, 301))
  })

  it('drag-reorders the paste list and persists the batch sequence', async () => {
    vi.mocked(usReportApi.pasteImage).mockResolvedValueOnce({ id: 301, captureFileId: 201, url: '/profile/c201.png', numberNo: 1 } as never)
    vi.mocked(usReportApi.pasteImage).mockResolvedValueOnce({ id: 302, captureFileId: 202, url: '/profile/c202.png', numberNo: 2 } as never)
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    const pasteButtons = await screen.findAllByRole('button', { name: /转贴图/ })
    await userEvent.dblClick(pasteButtons[0].closest('[data-capture-id]') as HTMLElement)
    await userEvent.dblClick(pasteButtons[1].closest('[data-capture-id]') as HTMLElement)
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

  it('lists the template tree and applies a template after confirm', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    // the template leaf renders in the 模板库 panel
    const leaf = await screen.findByText('心脏超声（成人常规）')
    expect(leaf).toBeInTheDocument()
    // the apply verb rides a text op span (rc-tree swallows nested
    // buttons); the first click opens the imperative confirm
    const applyBtn = screen.getByRole('button', { name: '套用 心脏超声（成人常规）' })
    await userEvent.click(applyBtn)
    const confirm = await screen.findByRole('dialog', { name: '套用模板' })
    expect(confirm).toBeInTheDocument()
    // no apply call before confirmation (the overwrite guard)
    expect(usReportTemplateApi.applyReportTemplate).not.toHaveBeenCalled()
    await userEvent.click(screen.getByRole('button', { name: '确认套用' }))
    await waitFor(() => expect(usReportTemplateApi.applyReportTemplate).toHaveBeenCalledWith(501))
    // the skeleton rebuilds the sections and backfills the fixed prose
    expect(await screen.findByDisplayValue('模板所见回填')).toBeInTheDocument()
    expect(screen.getByDisplayValue('模板意见回填')).toBeInTheDocument()
    // the apply-derived section renders (its measure label)
    expect(screen.getByText('左房内径（LA）')).toBeInTheDocument()
  })

  it('opens the history popover and drives the compare drawer from row checks', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    // the far-right icon rail carries the history entry
    const historyBtn = screen.getByRole('button', { name: '历史检查' })
    // the jsdom overlay gotcha (us-worklist-page idiom): the popover content
    // mounts ON click — fireEvent avoids userEvent's pointer-event mismatch
    fireEvent.click(historyBtn)
    // the accession sits inside a split span — match by substring on the
    // popover layer's text content (the element itself is the mono span)
    // the popover layer holds the row — assert against its container
    // directly (the mono accession shares a span with the other meta;
    // the data-structure assertion below pins the content)
    const popoverContent = await screen.findByText(
      (_, node) => typeof node?.className === 'string' && node.className.includes('ant-popover-inner-content'),
      undefined,
      { timeout: 3000 },
    )
    expect(popoverContent.textContent).toContain('US26000011')
    const row = popoverContent.querySelector('[data-history-id]') as HTMLElement
    expect(row).not.toBeNull()
    // checking a row enables the compare action
    const check = screen.getByRole('checkbox')
    await userEvent.click(check)
    const compareBtn = await screen.findByRole('button', { name: '对比（1）' })
    await userEvent.click(compareBtn)
    // the drawer renders the picked report's read-only content (antd
    // Drawer portals the dialog — find it by its visible title text)
    await waitFor(() => expect(screen.getByText('历史对比')).toBeInTheDocument())
    expect(await screen.findByText('历史所见')).toBeInTheDocument()
    expect(usReportApi.readReportHistoryDetail).toHaveBeenCalledWith(701)
  })

  it('renders the action bar with the exit tile leftmost and the status-gated enablement matrix', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    const tiles = ['退出', '危急值', '打印', '保存草稿', '完成报告', '放弃']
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
    // the print tile is disabled while the order is IN_DIAGNOSIS (the
    // COMPLETED gate enables it after 提交即签)
    // exact match excludes the rail's 已打印 status chip (it carries
    // aria-pressed; the action bar's print tile does not)
    const print = screen.getByRole('button', { name: /^打印/ })
    expect(print).toBeDisabled()
    // the lifecycle tiles (save/submit/abandon) are enabled in 诊断中
    expect(screen.getByRole('button', { name: /^完成报告/ })).not.toBeDisabled()
    expect(screen.getByRole('button', { name: /^放弃/ })).not.toBeDisabled()
  })

  it('toggles the critical-value tile into the red reported state', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    const tile = screen.getByRole('button', { name: /^危急值/ })
    expect(tile.className).toContain('crit')
    expect(tile.className).not.toContain('on')
    await userEvent.click(tile)
    // the reported state rides the prototype's .tile.crit.on (the solid red
    // fill; the print marker is wired through the print proposal)
    expect(tile.className).toContain('crit on')
    await userEvent.click(tile)
    expect(tile.className).not.toContain('on')
  })

  it('opens the operation log timeline from the side rail', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <UsReportPage />
      </ConfigProvider>,
    )
    await screen.findByText('心腔')
    await userEvent.click(screen.getByRole('button', { name: '操作记录' }))
    // the modal mounts with a fade — wait for the CONTENT (the dialog role
    // rides the wrapping div whose labelledby id toggles during the fade)
    const modal = await screen.findByText('操作时间线（后续提案接入）')
    const dialog = modal.closest('.ant-modal')
    expect(dialog).not.toBeNull()
    expect(dialog!.textContent).toContain('操作记录')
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
