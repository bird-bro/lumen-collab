import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { ConfigProvider } from 'antd'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import EndoRegistrationPage, {
  diffYmd,
  RAIL_WIDE_MEDIA_QUERY,
} from '@/pages/endo/registration'
import EndoWorklistPage from '@/pages/endo/worklist'
import * as endoOrdersApi from '@/api/endo-orders'
import type { EndoOrderStatus, EndoOrderView } from '@/api/endo-orders'
import * as examItemApi from '@/api/exam-item'
import * as searchFiltersApi from '@/api/search-filters'
import * as dictsApi from '@/api/dicts'
import { invalidateDictItemsCache } from '@/utils/dict-items'
import { themeConfig } from '@/theme'
import { appRoutes } from '@/router'
import { resolveMenuRoute } from '@/routes/menu-paths'
import type { MenuNode } from '@/api/types'

// Route wrapper tests mount against the department transport seam only; no page
// data is fabricated at runtime.
vi.mock('@/api/endo-orders')
vi.mock('@/api/exam-item', async (importOriginal) => ({
  ...(await importOriginal<typeof examItemApi>()),
  pageExamItems: vi.fn(),
}))
vi.mock('@/api/search-filters')
vi.mock('@/api/dicts')

function orderView(partial: Partial<EndoOrderView> & { orderId: number }): EndoOrderView {
  return {
    accessionNo: 'EN26000001',
    status: 'REGISTERED',
    patientUid: 101,
    patientSnapshot: { name: '张三', patId: 'P00000100', gender: 1, phone: '13800000001' },
    examItems: [{ itemId: 1, itemName: '胃镜' }],
    emgFlag: 0,
    cancelReason: null,
    createTime: '2026-12-28 09:00:00',
    createBy: null,
    registrarName: null,
    registrationType: null,
    bookingTime: null,
    roomId: null,
    deviceId: null,
    deviceName: null,
    roomName: null,
    note: null,
    examType: null,
    examBody: null,
    ...partial,
  }
}

function pageFixture(records: EndoOrderView[]) {
  return { records, total: records.length, size: 20, current: 1, pages: 1 }
}

const ZERO_COUNTS: Record<EndoOrderStatus, number> = {
  REGISTERED: 0,
  IN_EXAM: 0,
  IN_DIAGNOSIS: 0,
  COMPLETED: 0,
  PRINTED: 0,
  CANCELLED: 0,
}

function renderPage(node: React.ReactNode) {
  return render(
    <MemoryRouter initialEntries={['/endoscopy/worklist']}>
      <ConfigProvider theme={themeConfig}>{node}</ConfigProvider>
    </MemoryRouter>,
  )
}

function leaf(component: string, path: string): MenuNode {
  return {
    mid: 1,
    title: 'ENDO page',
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
  vi.mocked(endoOrdersApi.listStationRooms).mockResolvedValue([{ id: 1, name: '内镜1室' }])
  vi.mocked(endoOrdersApi.listSlotOptions).mockResolvedValue({ configured: false, slots: [] })
  vi.mocked(endoOrdersApi.statusCounts).mockResolvedValue(ZERO_COUNTS)
  vi.mocked(examItemApi.pageExamItems).mockResolvedValue({
    records: [{ id: 1, exam: '胃镜', modality: 'ENDO', isCommon: false, bodyName: '胃', code: null, externalCode: null, bodyId: 1, price: null, rate: null, tag: null, scoreRep: null, scoreAud: null, sort: null, enable: 1, remark: '' }],
    total: 1,
    size: 20,
    current: 1,
    pages: 1,
  })
  vi.mocked(searchFiltersApi.listFilters).mockResolvedValue([])
  vi.mocked(dictsApi.fetchDictItemsMap).mockResolvedValue({})
})

describe('ENDO station route wrappers + menu wiring', () => {
  it('exposes the same test-anchored registration exports as the US wrapper', () => {
    expect(RAIL_WIDE_MEDIA_QUERY).toBe('(min-width: 1920px)')
    expect(typeof diffYmd).toBe('function')
  })

  it('maps the seeded ENDO component keys to the ruled routes', () => {
    expect(resolveMenuRoute(leaf('endo/registration/index', 'registration')))
      .toBe('/endoscopy/registration')
    expect(resolveMenuRoute(leaf('endo/worklist/index', 'worklist')))
      .toBe('/endoscopy/worklist')
  })

  it('registers both ENDO page routes under the authenticated layout', () => {
    const layout = appRoutes.find((route) => route.path === '/')
    const paths = layout?.children?.map((child) => child.path)
    expect(paths).toContain('endoscopy/registration')
    expect(paths).toContain('endoscopy/worklist')
  })

  it('renders the registration wrapper through the ENDO API seam', async () => {
    vi.mocked(endoOrdersApi.pageOrders).mockResolvedValue(
      pageFixture([orderView({ orderId: 11 })]) as never,
    )
    renderPage(<EndoRegistrationPage />)
    expect(await screen.findByText('张三')).toBeInTheDocument()
    expect(vi.mocked(endoOrdersApi.pageOrders)).toHaveBeenCalled()
  })

  it('renders the worklist wrapper and navigates 诊断 to the report route', async () => {
    const user = userEvent.setup()
    vi.mocked(endoOrdersApi.pageOrders).mockResolvedValue(
      pageFixture([
        orderView({ orderId: 21, roomName: '内镜1室', examType: 'ENDO', examBody: '胃' }),
      ]) as never,
    )
    renderPage(
      <Routes>
        <Route path="/endoscopy/worklist" element={<EndoWorklistPage />} />
        <Route path="/endoscopy/report/:orderId" element={<div data-testid="endo-report-route" />} />
      </Routes>,
    )
    expect(await screen.findByText('张三')).toBeInTheDocument()
    await user.click(screen.getByLabelText('诊断'))
    expect(await screen.findByTestId('endo-report-route')).toBeInTheDocument()
  })
})
