import type { FormInstance } from 'antd'
import type { ReactNode } from 'react'
import type { CSSProperties } from 'react'
import type { ExamItem, Page } from '@/api/types'

export type StationOrderStatus = string
export type StationRegistrationType = 'WALK_IN' | 'PRE_REGISTERED'

export interface StationExamItemRef {
  itemId: number
  itemName: string
  modality?: string | null
}

export interface StationPatientSnapshot {
  patId?: string | null
  cardNo?: string | null
  name?: string | null
  gender?: number | null
  phone?: string | null
  age?: string | null
  patientSource?: string | null
  admissionNumber?: string | null
  bedNumber?: string | null
  [key: string]: unknown
}

export interface StationRoomRow {
  id: number
  name: string
}

export interface StationOrderView {
  orderId: number
  accessionNo: string
  status: StationOrderStatus
  patientUid: number
  patientSnapshot: StationPatientSnapshot | null
  examItems: StationExamItemRef[]
  emgFlag: number
  cancelReason: string | null
  createTime: string
  createBy: number | null
  registrarName: string | null
  examType?: string | null
  examBody?: string | null
  registrationType: StationRegistrationType | null
  bookingTime: string | null
  roomId: number | null
  roomName: string | null
  deviceId: number | null
  deviceName: string | null
  note: string | null
}

export interface StationOrderPageQuery {
  status?: StationOrderStatus[]
  accessionNo?: string | null
  patientName?: string | null
  patientId?: string | null
  patientSource?: string[] | null
  cardNo?: string | null
  examItemName?: string | null
  keyword?: string | null
  roomId?: number[] | null
  applyTimeStart?: string | null
  applyTimeEnd?: string | null
  createTimeStart?: string | null
  createTimeEnd?: string | null
  reportDoc?: string | null
  reportTimeStart?: string | null
  reportTimeEnd?: string | null
  [key: string]: unknown
}

export interface StationCreateBody {
  idType?: string | null
  idNo?: string | null
  cardNo?: string | null
  name?: string | null
  gender?: number | null
  birthDate?: string | null
  phone?: string | null
  age?: string | null
  patientSource?: string | null
  admissionNumber?: string | null
  bedNumber?: string | null
  height?: number | null
  weight?: number | null
  bookingTime?: string | null
  examItems: StationExamItemRef[]
  emgFlag?: number
  roomId?: number | null
  ext?: Record<string, unknown> | null
  [key: string]: unknown
}

export interface StationAmendBody {
  examItems: StationExamItemRef[]
  roomId?: number | null
  bookingTime?: string | null
  emgFlag?: number
  ext?: Record<string, unknown> | null
  [key: string]: unknown
}

export interface StationPatientIdentity {
  patUid: number
  patId: string
  state?: string | null
  idType?: string | null
  idNo?: string | null
  name?: string | null
  gender?: number | null
  birthDate?: string | null
  phone?: string | null
  cardNo?: string | null
}

export interface StationLookupResult {
  result: 'MATCHED' | 'CANDIDATES' | 'NONE'
  identity: StationPatientIdentity | null
  candidates: StationPatientIdentity[] | null
}

export interface StationSlotOptionView {
  start: string
  end: string
  booked: number
  capacity: number
}

export interface StationSlotOptionsView {
  configured: boolean
  slots: StationSlotOptionView[]
}

export interface StationStatusLabel {
  status: StationOrderStatus
  code: number
  label: string
  hue: string | null
  fromDict: boolean
}

export interface StationReportStatusChip {
  code: number
  fallback: string
  tokens: StationOrderStatus[]
}

export interface StationReportStatusLabel {
  code: number
  label: string
  hue: string | null
  fromDict: boolean
  tokens: StationOrderStatus[]
  fallback?: string
}

export interface StationSearchFilterView {
  id: number
  pageKey: string
  name: string
  query: Record<string, unknown>
  isDefault: boolean
  updateTime: string
}

export interface StationSearchFilterSaveBody {
  pageKey: string
  name: string
  query?: Record<string, unknown>
  isDefault?: boolean
}

export interface StationApi {
  pageOrders(query: StationOrderPageQuery): Promise<Page<StationOrderView>>
  statusCounts(query: StationOrderPageQuery): Promise<Record<StationOrderStatus, number>>
  listStationRooms(): Promise<StationRoomRow[]>
  listSlotOptions(date: string, modality: string): Promise<StationSlotOptionsView>
  resolvePatients(query: Record<string, unknown>): Promise<StationLookupResult>
  createOrder(body: StationCreateBody): Promise<StationOrderView>
  amendOrder(id: number, body: StationAmendBody): Promise<StationOrderView>
  cancelOrder(id: number, reason: string): Promise<boolean>
  pageExamItems(query: { pageNum?: number; pageSize?: number; modality?: string; keyword?: string }): Promise<Page<ExamItem>>
  listFilters(pageKey?: string): Promise<StationSearchFilterView[]>
  createFilter(body: StationSearchFilterSaveBody): Promise<StationSearchFilterView>
  setDefaultFilter(id: number): Promise<StationSearchFilterView>
  deleteFilter(id: number): Promise<void>
}

export interface StationOrderColumn {
  key: string
  label: string
  head?: CSSProperties
}

export interface StationExtensionQueryProps {
  values: Record<string, string>
  setValues: (values: Record<string, string>) => void
}

export interface StationExtensionFormProps {
  form: FormInstance<Record<string, any>>
  patientGender?: number | null
}

export interface StationWorklistExtension {
  applyModalRows?: (order: unknown) => { label: string; value: string }[]
  columns?: StationOrderColumn[]
  orderCellValue?: (order: unknown, key: string) => ReactNode | string | number | null
  orderCellStyle?: (key: string) => React.CSSProperties
  savedFilterKeys?: string[]
  renderQueryFields?: (props: StationExtensionQueryProps) => ReactNode | null
}

export interface StationRegistrationExtension {
  columns?: StationOrderColumn[]
  orderCellValue?: (order: unknown, key: string) => ReactNode | string | number | null
  renderOrderLine?: (order: unknown) => ReactNode | null
  savedFilterKeys?: string[]
  renderQueryFields?: (props: StationExtensionQueryProps) => ReactNode | null
  renderCreateFields?: (props: StationExtensionFormProps) => ReactNode | null
  renderCreateTailFields?: (props: StationExtensionFormProps) => ReactNode | null
  createPayload?: (form: FormInstance<Record<string, any>>) => Record<string, unknown> | null
  renderAmendFields?: (props: StationExtensionFormProps) => ReactNode | null
  renderAmendTailFields?: (props: StationExtensionFormProps) => ReactNode | null
  amendPayload?: (form: FormInstance<Record<string, any>>) => Record<string, unknown> | null
  prefill?: (order: unknown) => Record<string, unknown>
}

export interface StationRegistrationConfig {
  stationCode: string
  modality: string
  savedSearchPageKey: string
  columnPersistenceKey: string
  lastRoomPersistenceKey: string
  wideMediaQuery: string
  permissions: { create: string; edit: string; cancel: string; view: string }
  statusBridge: Record<StationOrderStatus, { code: number; fallback: string }>
  dictIds: number[]
  genderFemaleCode: number
  patientSourceDictId: number
  genderDictId: number
  idTypeDictId: number
  extensionDictId: number
  statusHead: StationOrderStatus[]
  liveStates: StationOrderStatus[]
  statusFallbackLabels: () => StationStatusLabel[]
  statusLabels: () => Promise<StationStatusLabel[]>
  api: StationApi
  extension?: StationRegistrationExtension
}

export interface StationWorklistConfig {
  stationCode: string
  modality: string
  savedSearchPageKey: string
  columnPersistenceKey: string
  wideMediaQuery: string
  permissions: { view: string; edit: string }
  dictIds: number[]
  patientSourceDictId: number
  genderDictId: number
  reportStatusDictId: number
  reportStatusBridge: StationReportStatusChip[]
  statusFallbackLabels: () => StationReportStatusLabel[]
  statusLabels: () => Promise<StationReportStatusLabel[]>
  statusChipIndex: (labels: StationReportStatusLabel[]) => Map<StationOrderStatus, StationReportStatusLabel>
  reportRoute: (order: unknown) => string
  reportEnterState?: (order: unknown, context: unknown) => unknown
  /** Default true; stage-B ENDO passes false. */
  reportAvailable?: boolean
  extension?: StationWorklistExtension
  api: StationApi
}
