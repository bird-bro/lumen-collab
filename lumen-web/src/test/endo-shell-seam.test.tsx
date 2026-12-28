import { render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { ConfigProvider } from 'antd'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import WorklistStationPage from '@/components/station/worklist-page'
import type { StationApi, StationOrderView, StationReportStatusLabel, StationWorklistConfig } from '@/components/station/station-config'
import { themeConfig } from '@/theme'

// The seam test owns its fake transport so the shell contract is isolated from
// both department clients (unit tests stub only at the API seam).
function orderView(orderId: number): StationOrderView {
  return {
    orderId,
    accessionNo: `TEST${orderId}`,
    status: 'REGISTERED',
    patientUid: 101,
    patientSnapshot: { name: '张三', patId: 'P00000100' },
    examItems: [{ itemId: 1, itemName: '胃镜' }],
    emgFlag: 0,
    cancelReason: null,
    createTime: '2026-12-28 09:00:00',
    createBy: null,
    registrarName: null,
    examType: null,
    examBody: null,
    registrationType: null,
    bookingTime: null,
    roomId: null,
    roomName: null,
    deviceId: null,
    deviceName: null,
    note: null,
  }
}

function fakeApi(): StationApi {
  return {
    pageOrders: vi.fn().mockResolvedValue({
      records: [orderView(11)],
      total: 1,
      size: 20,
      current: 1,
      pages: 1,
    }),
    statusCounts: vi.fn().mockResolvedValue({ REGISTERED: 1 }),
    listStationRooms: vi.fn().mockResolvedValue([]),
    listSlotOptions: vi.fn().mockResolvedValue({ configured: false, slots: [] }),
    resolvePatients: vi.fn(),
    createOrder: vi.fn(),
    amendOrder: vi.fn(),
    cancelOrder: vi.fn(),
    pageExamItems: vi.fn(),
    listFilters: vi.fn().mockResolvedValue([]),
    createFilter: vi.fn(),
    setDefaultFilter: vi.fn(),
    deleteFilter: vi.fn().mockResolvedValue(undefined),
  }
}

function config(reportAvailable?: boolean): StationWorklistConfig {
  return {
    stationCode: 'test',
    modality: 'TEST',
    savedSearchPageKey: 'test-worklist',
    columnPersistenceKey: 'test-worklist.columns.v1',
    wideMediaQuery: '(min-width: 1920px)',
    permissions: { view: 'test:order:list', edit: 'test:order:update' },
    dictIds: [],
    patientSourceDictId: 0,
    genderDictId: 0,
    reportStatusDictId: 0,
    reportStatusBridge: [],
    statusFallbackLabels: () => [],
    statusLabels: async () => [],
    statusChipIndex: (labels: StationReportStatusLabel[]) => new Map(labels.map((label) => ['REGISTERED', label] as const)),
    reportRoute: (row: unknown) => `/test/report/${(row as StationOrderView).orderId}`,
    ...(reportAvailable == null ? {} : { reportAvailable }),
    api: fakeApi(),
  }
}

function renderConfig(reportAvailable?: boolean) {
  return render(
    <MemoryRouter>
      <ConfigProvider theme={themeConfig}>
        <WorklistStationPage config={config(reportAvailable)} />
      </ConfigProvider>
    </MemoryRouter>,
  )
}

beforeEach(() => {
  vi.clearAllMocks()
})

describe('worklist report availability seam', () => {
  it('keeps the ops diagnosis action when the flag is absent', async () => {
    renderConfig()
    await screen.findByText('张三')
    await waitFor(() => {
      expect(screen.getAllByLabelText('诊断')).toHaveLength(1)
    })
  })

  it('removes the ops diagnosis action when the flag is explicitly false', async () => {
    renderConfig(false)
    await screen.findByText('张三')
    await waitFor(() => {
      expect(screen.queryAllByLabelText('诊断')).toHaveLength(0)
    })
  })
})
