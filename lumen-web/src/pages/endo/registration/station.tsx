import {
  GENDER_DICT_ID,
  GENDER_FEMALE_CODE,
  ID_TYPE_DICT_ID,
  PATIENT_SOURCE_DICT_ID,
  US_ORDER_STATUS_BRIDGE,
  usOrderStatusFallbackLabels,
  usOrderStatusLabels,
} from '@/utils/dict-items'
import {
  amendOrder,
  cancelOrder,
  createOrder,
  listSlotOptions,
  listStationRooms,
  pageOrders,
  resolvePatients,
  statusCounts,
} from '@/api/endo-orders'
import type { EndoOrderCreateBody, EndoOrderView } from '@/api/endo-orders'
import { pageExamItems } from '@/api/exam-item'
import {
  createFilter,
  deleteFilter,
  listFilters,
  setDefaultFilter,
} from '@/api/search-filters'
import type { StationApi, StationRegistrationConfig } from '@/components/station/station-config'
import RegistrationStationPage, { diffYmd } from '@/components/station/registration-page'

export { diffYmd }
export const RAIL_WIDE_MEDIA_QUERY = '(min-width: 1920px)'

const api = {
  amendOrder,
  cancelOrder,
  createFilter,
  createOrder,
  deleteFilter,
  listFilters,
  listSlotOptions,
  listStationRooms,
  pageExamItems,
  pageOrders,
  resolvePatients,
  setDefaultFilter,
  statusCounts,
} as unknown as StationApi

const endoRegistrationConfig: StationRegistrationConfig = {
  stationCode: 'endo',
  modality: 'ENDO',
  savedSearchPageKey: 'endo-registration',
  columnPersistenceKey: 'endo-registration.columns.v1',
  lastRoomPersistenceKey: 'endo-last-room',
  wideMediaQuery: RAIL_WIDE_MEDIA_QUERY,
  permissions: {
    create: 'endo:order:create',
    edit: 'endo:order:update',
    cancel: 'endo:order:cancel',
    view: 'endo:order:list',
  },
  statusBridge: US_ORDER_STATUS_BRIDGE,
  dictIds: [GENDER_DICT_ID, ID_TYPE_DICT_ID, PATIENT_SOURCE_DICT_ID],
  genderFemaleCode: GENDER_FEMALE_CODE,
  patientSourceDictId: PATIENT_SOURCE_DICT_ID,
  genderDictId: GENDER_DICT_ID,
  idTypeDictId: ID_TYPE_DICT_ID,
  // No ENDO extension exists in stage B; this valid already-loaded catalog id satisfies the shared contract.
  extensionDictId: PATIENT_SOURCE_DICT_ID,
  statusHead: ['REGISTERED', 'IN_EXAM', 'IN_DIAGNOSIS', 'COMPLETED', 'PRINTED', 'CANCELLED'],
  liveStates: ['REGISTERED', 'IN_EXAM', 'IN_DIAGNOSIS'],
  statusFallbackLabels: usOrderStatusFallbackLabels,
  statusLabels: usOrderStatusLabels,
  api,
}

export default function EndoRegistrationPage() {
  return <RegistrationStationPage config={endoRegistrationConfig} />
}

export type { EndoOrderCreateBody, EndoOrderView }
