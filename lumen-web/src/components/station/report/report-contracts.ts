/**
 * Department-neutral contracts shared by the station report workbench.
 * The wire shapes mirror the kernel report view; department route modules adapt
 * their typed clients to these interfaces.
 */
import type {
  LesionTagSnapshot,
  PathologyBackfillBody,
  PathologyView,
} from '@/api/endo-reports'

export type { LesionTagSnapshot }

export type ReportOrderStatus =
  | 'REGISTERED'
  | 'IN_EXAM'
  | 'IN_DIAGNOSIS'
  | 'COMPLETED'
  | 'PRINTED'
  | 'CANCELLED'

export interface ReportExamItemRef {
  itemId: number
  itemName: string
  modality?: string | null
}

export interface ReportPatientSnapshot {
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

export interface ReportOrderView {
  orderId: number
  accessionNo: string
  status: ReportOrderStatus
  patientUid: number
  patientSnapshot: ReportPatientSnapshot | null
  examItems: ReportExamItemRef[]
  emgFlag: number
  cancelReason: string | null
  createTime: string
  createBy: number | null
  registrarName: string | null
  examType?: string | null
  examBody?: string | null
  registrationType: 'WALK_IN' | 'PRE_REGISTERED' | null
  bookingTime: string | null
  roomId: number | null
  roomName: string | null
  deviceId: number | null
  deviceName: string | null
  note: string | null
  applyNo?: string | null
  applyDept?: string | null
  applyDoctor?: string | null
  applyTime?: string | null
  applyDeptId?: string | null
  applyDoctorId?: string | null
  [key: string]: unknown
}

export type ReportStatus = Exclude<ReportOrderStatus, 'CANCELLED'>

export interface ReportMeasureNormal {
  kind: string
  min?: number | null
  max?: number | null
  text?: string | null
}

export interface ReportMeasure {
  code: string
  label: string
  unit: string
  normal: ReportMeasureNormal | null
  value: string | null
}

export interface ReportSection {
  name: string
  measures: ReportMeasure[]
}

export interface ReportContent {
  version: number
  sections: ReportSection[]
  findingsText: string
  impression: string
}

export interface ReportOverRangeFlag {
  sectionIndex: number
  measureIndex: number
  overRange: boolean
}

export interface ReportImageItem {
  id: number
  captureFileId: number
  url: string
  numberNo: number
  lesionTag?: LesionTagSnapshot | null
}

export interface CaptureFileItem {
  id: number
  url: string
  mime: string
  fileName: string
  uploadId?: string
}

export interface ReportCriticalValueView {
  id: number
  criticalText: string
  status: 'REPORTED' | 'CONFIRMED' | 'CANCELLED'
  reportedBy: number | null
  reportedAt: string
  confirmedBy: number | null
  confirmedAt: string | null
  cancelledBy: number | null
  cancelledAt: string | null
}

export interface ReportInstanceView {
  id: number
  orderId: number
  status: Exclude<ReportOrderStatus, 'CANCELLED'>
  content: ReportContent
  lockOwnerUid: number | null
  lockAt: string | null
  signedBy: number | null
  signedAt: string | null
  recordBy?: number | null
  recordByName?: string | null
  signedByName?: string | null
  images: ReportImageItem[]
  captures: CaptureFileItem[]
  criticalValue?: ReportCriticalValueView | null
  sketchUrl?: string | null
  scopeDeviceId?: number | null
  scopeDeviceText?: string | null
}

export interface ReportDraftResult {
  report: ReportInstanceView
  overRangeFlags: ReportOverRangeFlag[]
}

export interface RecordDoctorOption {
  uid: number
  name: string
}

export interface ReportHistoryItem {
  reportId: number
  orderId: number
  patUid: number
  patientName: string
  gender: number | null
  patId: string | null
  examItemName: string | null
  signedBy: number | null
  signedByName: string | null
  signedAt: string | null
  accessionNo: string | null
  bookingTime: string | null
}

export interface ReportHistoryDetail {
  reportId: number
  orderId: number
  content: ReportContent
  images: ReportImageItem[]
}

export interface ReportCompareCandidate extends ReportHistoryItem {
  status: 'COMPLETED' | 'PRINTED'
}

export interface ReportCompareCandidatePage {
  records: ReportCompareCandidate[]
  total: number
  size: number
  current: number
  pages: number
}

export interface ReportCompareCandidateQuery {
  [key: string]: string | number | boolean | null | undefined
  keyword?: string
  examItemName?: string
  bookingStart?: string
  bookingEnd?: string
  pageNum?: number
  pageSize?: number
}

export interface OperationFieldChange {
  field: string
  before: string | null
  after: string | null
}

export interface OrderOperationItem {
  id: number
  action: string
  detail: string | null
  changes?: OperationFieldChange[] | null
  operatorName: string | null
  operateTime: string
}

export interface ReportPrintTemplateResolved {
  id: number
  name: string
  title: string | null
  enable: number
  config: Record<string, unknown> | null
}

export interface ReportPrintMeasure {
  name: string
  value: string | null
  normal: string | null
  unit: string | null
  overRange: boolean
}

export interface ReportPrintPayload {
  patientStrip: Record<string, unknown> | null
  content: {
    sections: { name: string; measures: ReportPrintMeasure[] }[]
    findings: string | null
    impression: string | null
  }
  images: { numberNo: number; captureFileId: number | null; url: string | null; dataUri: string | null }[]
  signing: Record<string, unknown> | null
  critical: string | null
  printTime: string | null
}

export interface ReportPrintView {
  orderId: number
  reportId: number
  status: string
  repTempId: number | null
  template: {
    id: number
    name: string
    title: string | null
    enable: number
    config: Record<string, unknown> | null
  } | null
  report: ReportPrintPayload
}

export interface ReportPdfVersionLatest {
  version: number
  archiveStatus: string
  pdfUrl: string | null
  generatedTime: string
}

export interface ReportTemplateNode {
  id: number
  name: string
  flag: number
  upId: number | null
  sectionCount: number | null
  children: ReportTemplateNode[] | null
}

export interface PersonalTemplateSection {
  name: string
  measures?: {
    code?: string | null
    label: string
    unit?: string | null
    normal?: ReportMeasureNormal | null
  }[] | null
}

export interface SavePersonalReportTemplateBody {
  modality: string
  name: string
  upId?: number | null
  finding?: string | null
  impression?: string | null
  sections?: PersonalTemplateSection[] | null
}

export interface ReportSpecialContentExtension {
  /** One config fetch per report; returns the selected body's map or null. */
  loadBodyMap(orderId: number, examBody: string | null): Promise<BodyMapConfig | null>
  /** The ENDO-type device feed for the 镜号 picker. */
  loadScopeDevices(orderId: number): Promise<ScopeDeviceOption[]>
  /** Button-level gating; functions stay outside the reactive perm hook. */
  pathology?: {
    canEdit(): boolean
    canBackfill(): boolean
  }
}

export interface BodyMapConfig {
  bodyId: number
  bodyName: string
  imageUrl: string
  updateTime?: string | null
  tags: LesionTagItem[]
}

export type LesionTagItem = {
  id: number
  tagName: string
  tagColor: 'BLUE' | 'GREEN' | 'AMBER'
  coordX: number
  coordY: number
  sortNo: number
}

export interface ScopeDeviceOption {
  id: number
  label: string
}

export interface ReportCaptureApi {
  uploadCapture(orderId: number, file: File, uploadId?: string): Promise<CaptureFileItem>
  listCaptures(orderId: number): Promise<CaptureFileItem[]>
  deleteCapture(id: number): Promise<void>
}

export interface ReportApi {
  enterReport(orderId: number): Promise<ReportInstanceView>
  readReport(orderId: number): Promise<ReportInstanceView>
  saveDraft(orderId: number, content: ReportContent): Promise<ReportDraftResult>
  listRecordDoctorOptions(): Promise<RecordDoctorOption[]>
  updateRecordDoctor(orderId: number, recordBy: number): Promise<ReportInstanceView>
  reportCriticalValue(orderId: number, criticalText: string): Promise<ReportInstanceView>
  confirmCriticalValue(orderId: number): Promise<ReportInstanceView>
  cancelCriticalValue(orderId: number): Promise<ReportInstanceView>
  submitReport(orderId: number): Promise<ReportInstanceView>
  abandonReport(orderId: number): Promise<ReportInstanceView>
  pasteImage(orderId: number, captureFileId: number, lesionTag?: LesionTagSnapshot | null): Promise<ReportInstanceView>
  updateImageTag?(orderId: number, imageId: number, lesionTag: LesionTagSnapshot | null): Promise<ReportInstanceView>
  saveSketchSnapshot?(orderId: number, file: File): Promise<{ url: string }>
  setScopeDevice?(orderId: number, deviceId: number | null): Promise<{ scopeDeviceId: number | null; scopeDeviceText: string | null }>
  readPathology?(orderId: number): Promise<PathologyView>
  savePathology?(orderId: number, body: PathologyView): Promise<PathologyView>
  backfillPathology?(orderId: number, body: PathologyBackfillBody): Promise<PathologyView>
  unpinImage(orderId: number, imageId: number): Promise<ReportInstanceView>
  reorderImages(orderId: number, imageIds: number[]): Promise<ReportInstanceView>
  listReportHistory(query: { patUid?: number; name?: string; bookingStart?: string; bookingEnd?: string }): Promise<ReportHistoryItem[]>
  readReportHistoryDetail(reportId: number): Promise<ReportHistoryDetail>
  listCompareCandidates(query: ReportCompareCandidateQuery): Promise<ReportCompareCandidatePage>
  readReportCompareDetail(reportId: number): Promise<ReportHistoryDetail>
  listReportOperations(orderId: number): Promise<OrderOperationItem[]>
  reopenReport(orderId: number): Promise<ReportInstanceView>
  printView(orderId: number): Promise<ReportPrintView>
  print(orderId: number): Promise<ReportPrintView>
  pdfArchiveLatest(orderId: number): Promise<ReportPdfVersionLatest | null>
}

export interface ReportTemplateApi {
  listReportTemplates(modality: string): Promise<ReportTemplateNode[]>
  listTemplateExpandKeys(orderId: number, modality: string): Promise<number[]>
  applyReportTemplate(id: number): Promise<ReportContent>
  listPersonalReportTemplates(modality: string): Promise<ReportTemplateNode[]>
  applyPersonalReportTemplate(id: number): Promise<ReportContent>
  savePersonalReportTemplate(body: SavePersonalReportTemplateBody): Promise<number>
}

export interface ReportOrderApi {
  pageOrders(query: { roomId?: number[] | null; keyword?: string | null; applyTimeStart?: string | null; applyTimeEnd?: string | null; [key: string]: unknown }): Promise<{ records: ReportOrderView[] }>
  statusCounts(query: { roomId?: number[] | null; keyword?: string | null; applyTimeStart?: string | null; applyTimeEnd?: string | null; [key: string]: unknown }): Promise<Partial<Record<ReportOrderStatus, number>>>
  listStationRooms(): Promise<{ id: number; name: string }[]>
  amendOrder(orderId: number, body: Record<string, unknown>): Promise<ReportOrderView>
}

export type ReportStatusChip = {
  code: number
  fallback: string
  tokens: ReportOrderStatus[]
}

export type ReportStatusLabel = {
  code: number
  label: string
  hue: string | null
  fromDict: boolean
  tokens: ReportOrderStatus[]
}

export type ReportStatusResolver = {
  fallbackLabels: () => ReportStatusLabel[]
  labels: () => Promise<ReportStatusLabel[]>
  chipIndex: (labels: ReportStatusLabel[]) => Map<ReportOrderStatus, ReportStatusLabel>
}

export interface ReportWorkbenchPermissions {
  enter: string
  draft: string
  submit: string
  abandon: string
  capture: string
  paste: string
  order: string
  history: string
}

export interface ReportWorkbenchExtension {
  /** Builds only the department-owned ext fields for the 修改信息 write-back. */
  amendExtension(
    row: ReportOrderView,
    values: { applyDept?: string | null; applyDoctor?: string | null },
  ): Record<string, unknown> | null
}

export interface ReportWorkbenchConfig {
  stationCode: string
  modality: string
  storagePrefix: string
  captureStreamKey: string
  captureRetryDatabaseName?: string
  permissions: ReportWorkbenchPermissions
  statusDictId: number
  statusBridge: ReportStatusChip[]
  statusResolver: ReportStatusResolver
  bodyHeadings: { finding: string; impression: string }
  worklistRoute: string
  reportRoute: (orderId: number) => string
  extension: ReportWorkbenchExtension & {
    specialContent?: ReportSpecialContentExtension
  }
  api: {
    report: ReportApi
    capture: ReportCaptureApi
    template: ReportTemplateApi
    order: ReportOrderApi
  }
}

export interface CompareWritePair {
  findingsText: string | null
  impression: string | null
}

export interface CompareWriteSource {
  accessionNo: string | null
  examItemName: string | null
}
