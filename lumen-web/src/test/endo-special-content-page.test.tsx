import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import type { BodyMapItem } from '@/api/setting-bodymap'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { ConfigProvider } from 'antd'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import EndoReportPage from '@/pages/endo/report'
import type { ReportInstanceView } from '@/components/station/report/report-contracts'
import * as endoReportApi from '@/api/endo-reports'
import * as endoOrdersApi from '@/api/endo-orders'
import * as settingBodyMapApi from '@/api/setting-bodymap'
import * as userPrefApi from '@/api/user-pref'
import * as dictsApi from '@/api/dicts'
import * as captureRetryDb from '@/utils/capture-retry-db'
import { invalidateDictItemsCache } from '@/utils/dict-items'
import { useAuthStore } from '@/stores/auth'
import { themeConfig } from '@/theme'

vi.mock('@/api/endo-reports')
vi.mock('@/api/endo-orders')
vi.mock('@/api/setting-bodymap')
vi.mock('@/api/user-pref')
vi.mock('@/api/dicts')
vi.mock('@/utils/capture-retry-db', async (importOriginal) => ({
  ...(await importOriginal<typeof captureRetryDb>()),
  putPendingVideo: vi.fn(),
  listPendingVideos: vi.fn(),
  deletePendingVideo: vi.fn(),
}))
vi.mock('@/components/station/report/sketch-snapshot', () => ({
  uploadSketchSnapshot: vi.fn(),
}))
import { uploadSketchSnapshot } from '@/components/station/report/sketch-snapshot'

const bodyMap = {
  id: 1,
  bodyId: 7,
  bodyName: '胃',
  imageUrl: '/profile/base.png',
  updateTime: null,
  tags: [
    { id: 1, bodyId: 7, tagName: '食管下段', tagColor: 'BLUE', coordX: 49.5, coordY: 13.7, sortNo: 1 },
    { id: 2, bodyId: 7, tagName: '胃窦', tagColor: 'GREEN', coordX: 64.5, coordY: 62.1, sortNo: 2 },
  ],
} as BodyMapItem

const orderRow = {
  orderId: 33,
  accessionNo: 'EN26000001',
  status: 'IN_DIAGNOSIS',
  patientUid: 9,
  patientSnapshot: { name: '张三', gender: 1, age: '56岁' },
  examItems: [{ itemId: 5, itemName: '胃镜检查' }],
  emgFlag: 0,
  cancelReason: null,
  createTime: '2026-12-29 10:00:00',
  createBy: null,
  registrarName: null,
  examType: '胃镜',
  examBody: '胃',
  registrationType: 'WALK_IN',
  bookingTime: null,
  roomId: 1,
  roomName: '内镜1室',
  deviceId: 11,
  deviceName: '胃镜1号',
  note: null,
} as never

function instance(images: ReportInstanceView['images'], status: ReportInstanceView['status'] = 'IN_DIAGNOSIS') {
  return {
    id: 90,
    orderId: 33,
    status,
    lockOwnerUid: 1,
    lockAt: null,
    signedBy: status === 'IN_DIAGNOSIS' ? null : 1,
    signedAt: status === 'IN_DIAGNOSIS' ? null : '2026-12-29 10:20:00',
    recordBy: null,
    recordByName: null,
    signedByName: status === 'IN_DIAGNOSIS' ? null : '王医生',
    content: { version: 1, sections: [], findingsText: '所见', impression: '诊断' },
    images,
    captures: [
      { id: 201, url: '/profile/c201.png', mime: 'image/png', fileName: 'c201.png' },
    ],
    criticalValue: null,
  } satisfies ReportInstanceView
}

const taggedImages: ReportInstanceView['images'] = [
  { id: 301, captureFileId: 201, url: '/profile/c201.png', numberNo: 1, lesionTag: { tagName: '食管下段', tagColor: 'BLUE', coordX: 49.5, coordY: 13.7 } },
  { id: 302, captureFileId: 202, url: '/profile/c202.png', numberNo: 2, lesionTag: { tagName: '胃窦', tagColor: 'GREEN', coordX: 64.5, coordY: 62.1 } },
]

function renderReport() {
  return render(
    <MemoryRouter initialEntries={['/endoscopy/report/33']}>
      <ConfigProvider theme={themeConfig}>
        <Routes>
          <Route path="/endoscopy/report/:orderId" element={<EndoReportPage />} />
        </Routes>
      </ConfigProvider>
    </MemoryRouter>,
  )
}

beforeEach(() => {
  vi.clearAllMocks()
  invalidateDictItemsCache()
  useAuthStore.getState().setSession({
    token: 't',
    menus: [],
    perms: ['endo:report:enter', 'endo:report:pathology', 'endo:report:backfill'],
  })
  Object.defineProperty(window, 'innerWidth', { value: 1600, configurable: true })
  vi.mocked(userPrefApi.getUserPref).mockResolvedValue({ key: '', value: null })
  vi.mocked(endoReportApi.enterReport).mockResolvedValue(instance(taggedImages))
  vi.mocked(endoReportApi.listTemplateExpandKeys).mockResolvedValue([])
  vi.mocked(endoReportApi.listReportTemplates).mockResolvedValue([])
  vi.mocked(endoReportApi.listPersonalReportTemplates).mockResolvedValue([])
  vi.mocked(endoReportApi.applyReportTemplate).mockResolvedValue(instance([]).content)
  vi.mocked(endoReportApi.applyPersonalReportTemplate).mockResolvedValue(instance([]).content)
  vi.mocked(endoReportApi.savePersonalReportTemplate).mockResolvedValue(1)
  vi.mocked(endoReportApi.listCaptures).mockResolvedValue(instance(taggedImages).captures)
  vi.mocked(captureRetryDb.listPendingVideos).mockResolvedValue([])
  vi.mocked(endoReportApi.listReportOperations).mockResolvedValue([])
  vi.mocked(endoReportApi.listReportHistory).mockResolvedValue([])
  vi.mocked(endoReportApi.listCompareCandidates).mockResolvedValue({
    records: [], total: 0, size: 20, current: 1, pages: 0,
  } as never)
  vi.mocked(endoReportApi.listRecordDoctorOptions).mockResolvedValue([])
  vi.mocked(endoReportApi.saveDraft).mockResolvedValue({ report: instance(taggedImages), overRangeFlags: [] } as never)
  vi.mocked(endoReportApi.readPathology).mockResolvedValue({ hbsag: 'POSITIVE' })
  vi.mocked(endoReportApi.savePathology).mockResolvedValue({ hbsag: 'POSITIVE' })
  vi.mocked(endoReportApi.backfillPathology).mockResolvedValue({ hbsag: 'POSITIVE' })
  vi.mocked(endoReportApi.pasteImage).mockResolvedValue(instance(taggedImages))
  vi.mocked(endoReportApi.updateImageTag).mockResolvedValue(instance([]))
  vi.mocked(endoReportApi.listScopeDeviceOptions).mockResolvedValue([
    { id: 11, name: '胃镜1号', model: 'EG-2990' },
  ])
  vi.mocked(endoReportApi.setScopeDevice).mockResolvedValue({
    scopeDeviceId: 11,
    scopeDeviceText: '胃镜1号（EG-2990）',
  })
  vi.mocked(endoReportApi.submitReport).mockResolvedValue({ ...instance(taggedImages), status: 'COMPLETED' })
  vi.mocked(endoOrdersApi.pageOrders).mockResolvedValue({ records: [orderRow], total: 1, size: 20, current: 1, pages: 1 } as never)
  vi.mocked(endoOrdersApi.statusCounts).mockResolvedValue({} as never)
  vi.mocked(endoOrdersApi.listStationRooms).mockResolvedValue([])
  vi.mocked(dictsApi.fetchDictItemsMap).mockResolvedValue({
    // the V78 screening vocabularies (the pathology dialog's Segmented options)
    '1036': [
      { code: 103601, value: '阴性' },
      { code: 103602, value: '阳性' },
      { code: 103603, value: '未查' },
    ],
    '1037': [
      { code: 103701, value: '阴性' },
      { code: 103702, value: '阳性' },
      { code: 103703, value: '未做' },
    ],
  })
  vi.mocked(settingBodyMapApi.listBodyMaps).mockResolvedValue([bodyMap])
  vi.mocked(uploadSketchSnapshot).mockResolvedValue({ url: '/profile/sketch.png' })
})

describe('ENDO stage-D workbench faces', () => {
  it('renders sketch dots, chips, and the clinical-positive strip, then uploads before submit', async () => {
    renderReport()
    expect(await screen.findByLabelText('部位示意图')).toBeInTheDocument()
    expect(screen.getByLabelText('食管下段 1')).toBeInTheDocument()
    expect(screen.getByLabelText('胃窦 2')).toBeInTheDocument()
    expect(screen.getByText('乙肝表面抗原 阳性')).toBeInTheDocument()
    expect(screen.getAllByText('食管下段').length).toBeGreaterThan(0)

    fireEvent.click(screen.getByLabelText('完成报告'))
    await waitFor(() => expect(uploadSketchSnapshot).toHaveBeenCalledTimes(1))
    expect(endoReportApi.submitReport).toHaveBeenCalledTimes(1)
    expect(vi.mocked(uploadSketchSnapshot).mock.invocationCallOrder[0])
      .toBeLessThan(vi.mocked(endoReportApi.submitReport).mock.invocationCallOrder[0])
    expect(uploadSketchSnapshot).toHaveBeenCalledWith(
      33,
      '/profile/base.png',
      expect.any(Array),
      expect.any(Function),
    )
  })

  it('pastes with a configured tag and re-selects the pinned image to 不标记', async () => {
    renderReport()
    await screen.findByLabelText('部位示意图')
    const tile = await waitFor(() => {
      const el = document.querySelector('[data-capture-id="201"]')
      expect(el).not.toBeNull()
      return el as HTMLElement
    })
    // the tag entry rides the tile's hover tag button (user ruling 2026-12-30:
    // the double click belongs to the big-image browser)
    fireEvent.click(tile.querySelector('[aria-label="选择标签 c201.png"]') as HTMLElement)
    await waitFor(() => expect(screen.getByRole('listbox', { name: '病灶标签' })).toBeInTheDocument())
    fireEvent.click(screen.getByRole('option', { name: '胃窦' }))
    expect(endoReportApi.pasteImage).toHaveBeenCalledWith(33, 201, {
      tagName: '胃窦',
      tagColor: 'GREEN',
      coordX: 64.5,
      coordY: 62.1,
    })
    fireEvent.click(document.body)
    await userEvent.click(await screen.findByLabelText('改选 食管下段'))
    await waitFor(() => expect(document.body.textContent).toContain('病灶标签'))
    const options = screen.getAllByRole('option', { name: '不标记' })
    fireEvent.click(options[options.length - 1])
    expect(endoReportApi.updateImageTag).toHaveBeenCalledWith(33, 301, null)
  })

  it('keeps the US faces absent with no base map and pastes exactly as before', async () => {
    vi.mocked(endoReportApi.enterReport).mockResolvedValue(instance([]))
    vi.mocked(endoReportApi.pasteImage).mockResolvedValue(instance([]))
    vi.mocked(settingBodyMapApi.listBodyMaps).mockResolvedValue([])
    renderReport()
    await screen.findByLabelText('内镜诊断')
    await waitFor(() => expect(settingBodyMapApi.listBodyMaps).toHaveBeenCalled())
    expect(screen.queryByLabelText('部位示意图')).not.toBeInTheDocument()
    const tile = document.querySelector('[data-capture-id="201"]') as HTMLElement
    expect(tile).not.toBeNull()
    // the swapped grammar (user ruling 2026-12-30): single click pastes — the
    // tile defers it 250ms so the dblclick never mis-pastes on its way to the browser
    fireEvent.click(tile)
    await waitFor(() => expect(endoReportApi.pasteImage).toHaveBeenCalledTimes(1))
    expect(vi.mocked(endoReportApi.pasteImage).mock.calls[0]).toEqual([33, 201])
  })

  it('saves the full pathology envelope during diagnosis', async () => {
    renderReport()
    await screen.findByLabelText('内镜诊断')
    fireEvent.click(screen.getByLabelText('病理信息'))
    await screen.findByText('乙肝表面抗原（HBsAg）')
    fireEvent.click(document.querySelector('.ant-modal-footer .ant-btn-primary') as HTMLElement)
    await waitFor(() => expect(endoReportApi.savePathology).toHaveBeenCalledWith(33, expect.objectContaining({
      hbsag: 'POSITIVE',
    })))
  })

  it('renders no infection mark when the pathology screens are absent', async () => {
    vi.mocked(endoReportApi.readPathology).mockResolvedValue({})
    renderReport()
    await screen.findByLabelText('内镜诊断')
    expect(screen.queryByLabelText('感染筛查阳性')).not.toBeInTheDocument()
    expect(screen.queryByText('乙肝表面抗原 阳性')).not.toBeInTheDocument()
  })

  it('opens the signed backfill envelope, edits only the result section, and saves it', async () => {
    vi.mocked(endoReportApi.enterReport).mockResolvedValue(instance(taggedImages, 'COMPLETED'))
    renderReport()
    await screen.findByLabelText('内镜诊断')
    fireEvent.click(screen.getByLabelText('病理回填'))
    await screen.findByLabelText('病理号')
    expect(document.querySelectorAll('.ant-modal-body .ant-segmented-disabled').length).toBeGreaterThanOrEqual(5)
    const pathologyNo = screen.getByLabelText('病理号') as HTMLInputElement
    const pathoFinding = screen.getByLabelText('病理所见') as HTMLTextAreaElement
    const pathoImpression = screen.getByLabelText('病理诊断') as HTMLTextAreaElement
    expect(pathologyNo.disabled).toBe(false)
    expect(pathoFinding.disabled).toBe(false)
    expect(pathoImpression.disabled).toBe(false)
    fireEvent.change(pathologyNo, { target: { value: 'P2603-0114' } })
    fireEvent.change(pathoFinding, { target: { value: '黏膜慢性炎' } })
    fireEvent.change(pathoImpression, { target: { value: '慢性胃炎' } })
    fireEvent.click(document.querySelector('.ant-modal-footer .ant-btn-primary') as HTMLElement)
    await waitFor(() => expect(endoReportApi.backfillPathology).toHaveBeenCalledWith(33, {
      pathologyNo: 'P2603-0114',
      pathoFinding: '黏膜慢性炎',
      pathoImpression: '慢性胃炎',
    }))
    expect(endoReportApi.savePathology).not.toHaveBeenCalled()
  })

  it('blocks submit and surfaces an error when sketch composition fails', async () => {
    vi.mocked(uploadSketchSnapshot).mockRejectedValue(new Error('底图加载失败'))
    renderReport()
    await screen.findByLabelText('内镜诊断')
    fireEvent.click(screen.getByLabelText('完成报告'))
    expect(await screen.findByText('示意图快照生成失败')).toBeInTheDocument()
    await waitFor(() => expect(uploadSketchSnapshot).toHaveBeenCalledTimes(1))
    expect(endoReportApi.submitReport).not.toHaveBeenCalled()
  })

  it('uses the report-owned scope-device feed and shows the registered default', async () => {
    renderReport()
    await screen.findByLabelText('内镜诊断')
    await waitFor(() => expect(endoReportApi.listScopeDeviceOptions).toHaveBeenCalledWith(33))
    expect(document.body.textContent).toContain('胃镜1号（EG-2990）')
  })

  it('materializes the registered default scope choice on a manual draft save', async () => {
    renderReport()
    await screen.findByLabelText('内镜诊断')
    fireEvent.click(screen.getByLabelText('保存草稿'))
    await waitFor(() => expect(endoReportApi.setScopeDevice).toHaveBeenCalledWith(33, 11))
    await waitFor(() => expect(endoReportApi.saveDraft).toHaveBeenCalled())
    expect(vi.mocked(endoReportApi.setScopeDevice).mock.invocationCallOrder[0])
      .toBeLessThan(vi.mocked(endoReportApi.saveDraft).mock.invocationCallOrder[0])
  })

  it('persists an explicit clear as null', async () => {
    vi.mocked(endoReportApi.setScopeDevice).mockResolvedValue({
      scopeDeviceId: null,
      scopeDeviceText: null,
    })
    renderReport()
    await screen.findByLabelText('内镜诊断')
    const scopeSlot = screen.getAllByText('镜号')
      .map((el) => el.closest('.sig-slot'))
      .find((el): el is HTMLElement => !!el)
    expect(scopeSlot).not.toBeNull()
    const selector = scopeSlot!.querySelector('.ant-select-selector') as HTMLElement
    fireEvent.mouseEnter(selector)
    const clear = scopeSlot!.querySelector('.ant-select-clear') as HTMLElement
    fireEvent.mouseDown(clear)
    fireEvent.click(clear)
    await waitFor(() => expect(endoReportApi.setScopeDevice).toHaveBeenCalledWith(33, null))
  })
})
