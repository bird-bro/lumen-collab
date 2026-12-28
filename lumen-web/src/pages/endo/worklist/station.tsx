import {
  ENDO_REPORT_STATUS_DICT_ID,
  GENDER_DICT_ID,
  PATIENT_SOURCE_DICT_ID,
  REPORT_STATUS_BRIDGES,
  reportStatusFallbackLabels,
  reportStatusLabels,
} from '@/utils/dict-items'
import { listStationRooms, pageOrders, statusCounts } from '@/api/endo-orders'
import type { EndoOrderView } from '@/api/endo-orders'
import {
  createFilter,
  deleteFilter,
  listFilters,
  setDefaultFilter,
} from '@/api/search-filters'
import type { StationApi, StationReportStatusLabel, StationWorklistConfig } from '@/components/station/station-config'
import WorklistStationPage from '@/components/station/worklist-page'

const api = {
  createFilter,
  deleteFilter,
  listFilters,
  listStationRooms,
  pageOrders,
  setDefaultFilter,
  statusCounts,
} as unknown as StationApi

const statusChipIndex = (labels: StationReportStatusLabel[]): Map<string, StationReportStatusLabel> =>
  new Map(labels.flatMap((label) => label.tokens.map((token) => [token, label] as const)))

const endoWorklistConfig: StationWorklistConfig = {
  stationCode: 'endo',
  modality: 'ENDO',
  savedSearchPageKey: 'endo-worklist',
  columnPersistenceKey: 'endo-worklist.columns.v1',
  wideMediaQuery: '(min-width: 1920px)',
  permissions: { view: 'endo:order:list', edit: 'endo:order:update' },
  dictIds: [GENDER_DICT_ID, PATIENT_SOURCE_DICT_ID],
  patientSourceDictId: PATIENT_SOURCE_DICT_ID,
  genderDictId: GENDER_DICT_ID,
  reportStatusDictId: ENDO_REPORT_STATUS_DICT_ID,
  reportStatusBridge: REPORT_STATUS_BRIDGES[ENDO_REPORT_STATUS_DICT_ID],
  statusFallbackLabels: () => reportStatusFallbackLabels(ENDO_REPORT_STATUS_DICT_ID),
  statusLabels: () => reportStatusLabels(ENDO_REPORT_STATUS_DICT_ID),
  statusChipIndex,
  reportRoute: (row) => `/endoscopy/report/${(row as EndoOrderView).orderId}`,
  reportEnterState: (row, filters) => ({
    row,
    query: {
      status: (filters as { status?: string[] }).status ?? [],
      roomId: (filters as { roomId?: number[] }).roomId ?? [],
      examStart: (filters as { applyTimeStart?: string }).applyTimeStart ?? '',
      examEnd: (filters as { applyTimeEnd?: string }).applyTimeEnd ?? '',
      keyword: [
        (filters as { patientName?: string }).patientName,
        (filters as { accessionNo?: string }).accessionNo,
        (filters as { cardNo?: string }).cardNo,
      ].find((value) => value?.trim())?.trim() ?? '',
    },
  }),
  reportAvailable: false,
  api,
}

export default function EndoWorklistPage() {
  return <WorklistStationPage config={endoWorklistConfig} />
}

export type { EndoOrderView }
