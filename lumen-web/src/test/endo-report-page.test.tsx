import { render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { ConfigProvider } from 'antd'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import EndoReportPage from '@/pages/endo/report'
import type { ReportInstanceView } from '@/components/station/report/report-contracts'
import { endoReportWorkbenchConfig } from '@/pages/endo/report/station'
import { ReportCompareDrawer } from '@/components/station/report/ReportCompareDrawer'
import { ReportWorkbenchProvider } from '@/components/station/report/report-runtime'
import * as endoReportApi from '@/api/endo-reports'
import * as endoOrdersApi from '@/api/endo-orders'
import * as userPrefApi from '@/api/user-pref'
import * as dictsApi from '@/api/dicts'
import * as captureRetryDb from '@/utils/capture-retry-db'
import { invalidateDictItemsCache } from '@/utils/dict-items'
import { useAuthStore } from '@/stores/auth'
import { themeConfig } from '@/theme'
import { appRoutes } from '@/router'
import { resolveMenuRoute } from '@/routes/menu-paths'
import type { MenuNode } from '@/api/types'

vi.mock('@/api/endo-reports')
vi.mock('@/api/endo-orders')
vi.mock('@/api/user-pref')
vi.mock('@/api/dicts')
vi.mock('@/utils/capture-retry-db', async (importOriginal) => ({
  ...(await importOriginal<typeof captureRetryDb>()),
  putPendingVideo: vi.fn(),
  listPendingVideos: vi.fn(),
  deletePendingVideo: vi.fn(),
}))

const instance = {
  id: 90,
  orderId: 33,
  status: 'IN_DIAGNOSIS',
  lockOwnerUid: 1,
  lockAt: null,
  signedBy: null,
  signedAt: null,
  content: { version: 1, sections: [{ name: '食道', measures: [] }], findingsText: '', impression: '' },
  images: [],
  captures: [],
  criticalValue: null,
} satisfies ReportInstanceView

function leaf(component: string, path: string): MenuNode {
  return {
    mid: 1,
    title: 'ENDO report',
    upId: 0,
    icon: null,
    path,
    query: null,
    component,
    type: 'C',
    sort: 1,
    visible: true,
    redirect: null,
    app: null,
    breadcrumb: null,
    action: null,
    isCache: true,
    isFrame: true,
    perms: null,
    remark: null,
    children: null,
  }
}

beforeEach(() => {
  vi.clearAllMocks()
  invalidateDictItemsCache()
  useAuthStore.getState().setSession({ token: 't', menus: [], perms: [] })
  Object.defineProperty(window, 'innerWidth', { value: 1600, configurable: true })
  vi.mocked(userPrefApi.getUserPref).mockResolvedValue({ key: '', value: null })
  vi.mocked(endoReportApi.enterReport).mockResolvedValue(instance)
  vi.mocked(endoReportApi.listTemplateExpandKeys).mockResolvedValue([])
  vi.mocked(endoReportApi.listReportTemplates).mockResolvedValue([])
  vi.mocked(endoReportApi.listPersonalReportTemplates).mockResolvedValue([])
  vi.mocked(endoReportApi.applyReportTemplate).mockResolvedValue(instance.content)
  vi.mocked(endoReportApi.applyPersonalReportTemplate).mockResolvedValue(instance.content)
  vi.mocked(endoReportApi.savePersonalReportTemplate).mockResolvedValue(1)
  vi.mocked(endoReportApi.deleteCapture).mockResolvedValue(undefined)
  vi.mocked(endoReportApi.uploadCapture).mockResolvedValue({ id: 1, url: '', mime: '', fileName: '' })
  vi.mocked(endoReportApi.listCaptures).mockResolvedValue([])
  vi.mocked(captureRetryDb.listPendingVideos).mockResolvedValue([])
  vi.mocked(captureRetryDb.putPendingVideo).mockResolvedValue(undefined)
  vi.mocked(captureRetryDb.deletePendingVideo).mockResolvedValue(undefined)
  vi.mocked(endoReportApi.listRecordDoctorOptions).mockResolvedValue([])
  vi.mocked(endoReportApi.saveDraft).mockResolvedValue({ report: instance, overRangeFlags: [] } as never)
  vi.mocked(endoOrdersApi.pageOrders).mockResolvedValue({ records: [], total: 0, size: 20, current: 1, pages: 1 } as never)
  vi.mocked(endoOrdersApi.statusCounts).mockResolvedValue({} as never)
  vi.mocked(endoOrdersApi.listStationRooms).mockResolvedValue([])
  vi.mocked(dictsApi.fetchDictItemsMap).mockResolvedValue({})
})

describe('ENDO report route (endo-report-station-web tasks 2.2-2.3)', () => {
  it('renders the shared workbench through the ENDO config', async () => {
    render(
      <MemoryRouter initialEntries={['/endoscopy/report/33']}>
        <ConfigProvider theme={themeConfig}>
          <Routes>
            <Route path="/endoscopy/report/:orderId" element={<EndoReportPage />} />
          </Routes>
        </ConfigProvider>
      </MemoryRouter>,
    )
    expect(await screen.findByLabelText('内镜所见')).toBeInTheDocument()
    expect(screen.getByLabelText('内镜诊断')).toBeInTheDocument()
    await waitFor(() => expect(endoReportApi.enterReport).toHaveBeenCalledWith(33))
    expect(screen.queryByLabelText('影像学所见')).not.toBeInTheDocument()
  })

  it('carries the ENDO station configuration', () => {
    expect(endoReportWorkbenchConfig.stationCode).toBe('endo')
    expect(endoReportWorkbenchConfig.modality).toBe('ENDO')
    expect(endoReportWorkbenchConfig.permissions.enter).toBe('endo:report:enter')
    expect(endoReportWorkbenchConfig.statusDictId).toBe(1033)
    expect(endoReportWorkbenchConfig.captureRetryDatabaseName).toBe('lumen-endo-capture-retry')
    expect(endoReportWorkbenchConfig.bodyHeadings.finding).toBe('内镜所见')
    expect(endoReportWorkbenchConfig.bodyHeadings.impression).toBe('内镜诊断')
    expect(endoReportWorkbenchConfig.worklistRoute).toBe('/endoscopy/worklist')
    expect(endoReportWorkbenchConfig.reportRoute(33)).toBe('/endoscopy/report/33')
    expect(endoReportWorkbenchConfig.api.report).toBe(endoReportApi)
    expect(endoReportWorkbenchConfig.api.capture).toBe(endoReportApi)
    expect(endoReportWorkbenchConfig.api.template).toBe(endoReportApi)
    expect(endoReportWorkbenchConfig.api.order).toBe(endoOrdersApi)
  })

  it('renders compare prose captions through the ENDO headings', async () => {
    render(
      <ConfigProvider theme={themeConfig}>
        <ReportWorkbenchProvider value={endoReportWorkbenchConfig}>
        <ReportCompareDrawer
          open
          onClose={() => undefined}
          picked={[]}
          editable
          onWriteBack={() => undefined}
          current={{
            accessionNo: 'EN26000001',
            examItemName: '胃镜',
            patientName: '张三',
            gender: 1,
            signedAt: '2026-12-28 10:00:00',
            signedByName: '王医生',
            content: { version: 1, sections: [], findingsText: '当前所见', impression: '当前意见' },
            images: [],
          }}
        />
        </ReportWorkbenchProvider>
      </ConfigProvider>,
    )
    await screen.findByText('检查详情')
    const panel = document.querySelector('[data-compare-panel="current"]')
    expect(panel?.textContent).toContain('内镜所见')
    expect(panel?.textContent).toContain('内镜诊断')
    expect(panel?.textContent).not.toContain('影像学所见')
    expect(panel?.textContent).not.toContain('影像学意见')
  })

  it('registers the report route with no menu entry (the US V63 shape)', () => {
    expect(resolveMenuRoute(leaf('endo/report/index', 'report'))).toBeNull()
    expect(appRoutes).toEqual(
      expect.arrayContaining([
        expect.objectContaining({ path: '/endoscopy/report/:orderId' }),
      ]),
    )
  })
})
