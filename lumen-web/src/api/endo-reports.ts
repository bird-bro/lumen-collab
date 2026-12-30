/**
 * ENDO report workflow typed clients (endo-report-station-web task 2.1).
 * The report route consumes the REAL `/api/v1/endo/**` backend through the vite
 * proxy; no mock layer. Shapes mirror the US report kernel contract 1:1.
 */
import { apiRequest, apiUpload } from './client';


/** The report-status token family the instance view carries (kernel machine tokens). */
export type ReportStatus =
  | 'REGISTERED'
  | 'IN_EXAM'
  | 'IN_DIAGNOSIS'
  | 'COMPLETED'
  | 'PRINTED';

/** The v2 normal tagged union (rep-temp-normal-range): independent nullable
 * bounds on range, verbatim text otherwise. Mirrors ReportMeasureNormal. */
export interface ReportMeasureNormal {
  kind: string;
  min?: number | null;
  max?: number | null;
  text?: string | null;
}

export interface ReportMeasure {
  code: string;
  label: string;
  unit: string;
  normal: ReportMeasureNormal | null;
  /** The only operator-writable field per measure (unit/normal are template anchors). */
  value: string | null;
}

export interface ReportSection {
  name: string;
  measures: ReportMeasure[];
}

/** The report body document (v1 — the three-block writing surface's data shape:
 * sections ride the applied template, findingsText is the 所见-level free text
 * hosting every prose outside measure rows, impression is the global verdict). */
export interface ReportContent {
  version: number;
  sections: ReportSection[];
  findingsText: string;
  impression: string;
}

export interface ReportOverRangeFlag {
  sectionIndex: number;
  measureIndex: number;
  overRange: boolean;
}

export type LesionTagColor = 'BLUE' | 'GREEN' | 'AMBER';

/** The frontend-composed tag snapshot persisted with the pasted image. */
export interface LesionTagSnapshot {
  tagName: string;
  tagColor: LesionTagColor;
  coordX: number;
  coordY: number;
}

export interface ReportImageItem {
  id: number;
  captureFileId: number;
  url: string;
  numberNo: number;
  /** The pasted-time snapshot; null = 不标记. */
  lesionTag?: LesionTagSnapshot | null;
}

export interface PathologyView {
  pathologyNo?: string | null;
  biopsySite?: string | null;
  pathoFinding?: string | null;
  pathoImpression?: string | null;
  hp?: 'NEGATIVE' | 'POSITIVE' | 'NOT_TESTED' | null;
  hbsag?: 'NEGATIVE' | 'POSITIVE' | 'NOT_CHECKED' | null;
  hcvAb?: 'NEGATIVE' | 'POSITIVE' | 'NOT_CHECKED' | null;
  hivAb?: 'NEGATIVE' | 'POSITIVE' | 'NOT_CHECKED' | null;
  tpAb?: 'NEGATIVE' | 'POSITIVE' | 'NOT_CHECKED' | null;
  backfillBy?: string | null;
  backfillAt?: string | null;
}

export interface PathologySaveBody extends PathologyView {}
export interface PathologyBackfillBody {
  pathologyNo?: string | null;
  pathoFinding?: string | null;
  pathoImpression?: string | null;
}

export interface ReportInstanceView {
  id: number;
  orderId: number;
  status: ReportStatus;
  content: ReportContent;
  lockOwnerUid: number | null;
  lockAt: string | null;
  signedBy: number | null;
  signedAt: string | null;
  /** 记录医生 uid (null = no explicit picker selection before submit). */
  recordBy?: number | null;
  /** 记录医生 display name (backend-resolved, null on a directory degrade). */
  recordByName?: string | null;
  /** 报告医师 display name (backend-resolved, null on a directory degrade). */
  signedByName?: string | null;
  /** The paste list, numberNo ascending (the paper strip and the panel share it). */
  images: ReportImageItem[];
  /** The staging pool (the capture files available for pasting). */
  captures: CaptureFileItem[];
  /** The live closed-loop critical-value event (null = none reported). */
  criticalValue?: ReportCriticalValueView | null;
  /** The frontend-composed sketch archived at 完成/打印 (null = no base map). */
  sketchUrl?: string | null;
  /** 镜号 selection; explicit null = cleared. */
  scopeDeviceId?: number | null;
  /** 镜号 display snapshot in 「设备名（型号）」 form. */
  scopeDeviceText?: string | null;
}

/** The live critical-value event's HTTP face (backend `ReportCriticalValueView`). */
export interface ReportCriticalValueView {
  id: number;
  /** Doctor-entered finding wording; the historical/print authority. */
  criticalText: string;
  /** REPORTED = persisted but not clinically confirmed; CONFIRMED = closed. */
  status: 'REPORTED' | 'CONFIRMED' | 'CANCELLED';
  reportedBy: number | null;
  reportedAt: string;
  confirmedBy: number | null;
  confirmedAt: string | null;
  cancelledBy: number | null;
  cancelledAt: string | null;
}

export interface ReportDraftResult {
  report: ReportInstanceView;
  overRangeFlags: ReportOverRangeFlag[];
}

export interface ReportHistoryItem {
  reportId: number;
  orderId: number;
  patUid: number;
  patientName: string;
  gender: number | null;
  /** 影像号 (exam_order.patient_snapshot.patId) — the compare card's identity row. */
  patId: string | null;
  examItemName: string | null;
  signedBy: number | null;
  signedByName: string | null;
  signedAt: string | null;
  accessionNo: string | null;
  /** The order's 检查时间 anchor (booking-time-fixed-exam-anchor: never null on
   * exam orders) — the same-name panel's filter anchor and display column. */
  bookingTime: string | null;
}

export interface ReportHistoryDetail {
  reportId: number;
  orderId: number;
  content: ReportContent;
  images: ReportImageItem[];
}

/** One multi-report compare candidate row (us-multi-report-compare-sev). */
export interface ReportCompareCandidate extends ReportHistoryItem {
  status: 'COMPLETED' | 'PRINTED';
}

/** The backend's paged multi-report compare candidate face. */
export interface ReportCompareCandidatePage {
  records: ReportCompareCandidate[];
  total: number;
  size: number;
  current: number;
  pages: number;
}

export interface ReportCompareCandidateQuery {
  [key: string]: string | number | boolean | null | undefined;
  keyword?: string;
  examItemName?: string;
  bookingStart?: string;
  bookingEnd?: string;
  pageNum?: number;
  pageSize?: number;
}

/** The enter response envelope (the controller returns the instance view
 * directly — this alias documents the unwrap point in the page). */
export interface EnterReportResult extends ReportInstanceView {}

/** Enters the report page: acquires the lock, moves the order IN_DIAGNOSIS,
 * initializes the skeleton (the EMPTY content document — sections ride the
 * client-driven template apply, never the enter path). */
export function enterReport(orderId: number): Promise<EnterReportResult> {
  return apiRequest<EnterReportResult>(`/endo/reports/${orderId}/enter`, { method: 'POST' });
}

/** The lock-free instance read at any status (content + paste list numberNo asc
 * + staging pool). */
export function readReport(orderId: number): Promise<ReportInstanceView> {
  return apiRequest<ReportInstanceView>(`/endo/reports/${orderId}`, { method: 'GET' });
}

/** The 5s autosave's PUT: full-content save; the response carries the positional
 * per-measure over-range verdicts (flags only — never a blocker). */
export function saveDraft(orderId: number, content: ReportContent): Promise<ReportDraftResult> {
  return apiRequest<ReportDraftResult>(`/endo/reports/${orderId}/draft`, { method: 'PUT', body: content });
}

/** One report workbench record-doctor picker option (uid only on the wire value). */
export interface RecordDoctorOption {
  uid: number;
  name: string;
}

/** The report workbench's record-doctor options: enabled users from the report-domain
 * read (never the console user-management surface). */
export function listRecordDoctorOptions(): Promise<RecordDoctorOption[]> {
  return apiRequest<RecordDoctorOption[]>('/endo/reports/record-doctor-options', { method: 'GET' });
}

/** Persists the selected record doctor immediately; returns the refreshed instance
 * with backend-resolved record/report doctor names. */
export function updateRecordDoctor(orderId: number, recordBy: number): Promise<ReportInstanceView> {
  return apiRequest<ReportInstanceView>(`/endo/reports/${orderId}/record-doctor`, {
    method: 'PUT',
    body: { recordBy },
  });
}

/** Reports the doctor-entered critical description; pending events may be replaced. */
export function reportCriticalValue(orderId: number, criticalText: string): Promise<ReportInstanceView> {
  return apiRequest<ReportInstanceView>(`/endo/reports/${orderId}/critical-value`, {
    method: 'POST',
    body: { criticalText },
  });
}

/** Confirms the live REPORTED critical-value event. */
export function confirmCriticalValue(orderId: number): Promise<ReportInstanceView> {
  return apiRequest<ReportInstanceView>(`/endo/reports/${orderId}/critical-value/confirm`, {
    method: 'POST',
  });
}

/** Revokes the live REPORTED/CONFIRMED critical-value event. */
export function cancelCriticalValue(orderId: number): Promise<ReportInstanceView> {
  return apiRequest<ReportInstanceView>(`/endo/reports/${orderId}/critical-value/cancel`, {
    method: 'POST',
  });
}

/** 提交即签: the lock owner signs (报告医师 = submitter, 诊断时间 = submit moment). */
export function submitReport(orderId: number): Promise<ReportInstanceView> {
  return apiRequest<ReportInstanceView>(`/endo/reports/${orderId}/submit`, { method: 'POST' });
}

/** Abandons: releases the lock back to 待诊断; instance/pool/images survive. */
export function abandonReport(orderId: number): Promise<ReportInstanceView> {
  return apiRequest<ReportInstanceView>(`/endo/reports/${orderId}/abandon`, { method: 'POST' });
}

export interface ReportImagePasteBody {
  captureFileId: number;
  /** Omitted = 不标记. */
  lesionTag?: LesionTagSnapshot | null;
}

/** Pastes a staging file into the report (idempotent per staging file —
 * the server's pair unique index + the FOR UPDATE row lock make repeated
 * double-clicks one row). Returns the whole instance view (the image list
 * renumbers hole-free server-side). */
export function pasteImage(
  orderId: number,
  captureFileId: number,
  lesionTag?: LesionTagSnapshot | null,
): Promise<ReportInstanceView> {
  return apiRequest<ReportInstanceView>(`/endo/reports/${orderId}/images`, {
    method: 'POST',
    body: { captureFileId, lesionTag },
  })
}

/** Re-selects (or clears) one pasted image's lesion-tag snapshot. */
export function updateImageTag(
  orderId: number,
  imageId: number,
  lesionTag: LesionTagSnapshot | null,
): Promise<ReportInstanceView> {
  return apiRequest<ReportInstanceView>(`/endo/reports/${orderId}/images/${imageId}/tag`, {
    method: 'PUT',
    body: { lesionTag },
  })
}

/** Unpins a report image; the staging file stays available for re-paste
 * (cascade deletes only happen when the staging file itself is removed).
 * Returns the whole instance view. */
export function unpinImage(orderId: number, imageId: number): Promise<ReportInstanceView> {
  return apiRequest<ReportInstanceView>(`/endo/reports/${orderId}/images/${imageId}`, { method: 'DELETE' })
}

/** Persists the drag-reordered image sequence (the paper strip and the
 * panel share this one list — numberNo recomputes 1..N server-side).
 * Returns the whole instance view. */
export function reorderImages(orderId: number, imageIds: number[]): Promise<ReportInstanceView> {
  return apiRequest<ReportInstanceView>(`/endo/reports/${orderId}/images/order`, {
    method: 'PUT',
    body: imageIds,
  })
}

/** The history-compare read: patUid = this patient's COMPLETED reports, name =
 * same-name OTHER patients' COMPLETED reports — newest first. bookingStart/
 * bookingEnd (`yyyy-MM-dd`, inclusive) optionally bound the rows to the
 * 检查时间 window (the 同名 manual query — when present, restrict, mode-agnostic). */
export function listReportHistory(query: {
  patUid?: number;
  name?: string;
  bookingStart?: string;
  bookingEnd?: string;
}): Promise<ReportHistoryItem[]> {
  return apiRequest<ReportHistoryItem[]>('/endo/reports/history', { method: 'GET', query });
}

/** The picked history report's detail (content + images, lock-free). */
export function readReportHistoryDetail(reportId: number): Promise<ReportHistoryDetail> {
  return apiRequest<ReportHistoryDetail>(`/endo/reports/history/${reportId}`, { method: 'GET' });
}

/** The multi-report compare candidate search (signed reports across patients/orders). */
export function listCompareCandidates(
  query: ReportCompareCandidateQuery,
): Promise<ReportCompareCandidatePage> {
  return apiRequest<ReportCompareCandidatePage>('/endo/reports/compare/candidates', {
    method: 'GET',
    query,
  });
}

/** The picked multi-report compare detail (COMPLETED/PRINTED, lock-free). */
export function readReportCompareDetail(reportId: number): Promise<ReportHistoryDetail> {
  return apiRequest<ReportHistoryDetail>(`/endo/reports/compare/${reportId}`, { method: 'GET' });
}

/** One structured before/after field diff carried on an operation log entry. */
export interface OperationFieldChange {
  field: string;
  before: string | null;
  after: string | null;
}

/** One row on the order's full-lifecycle operation timeline (user ruling 2026-12-08:
 * the 操作记录 modal - 登记/修改/取消/进入/草稿/贴图/签署/重开/放弃/采集 all leave
 * rows; the operator display name resolves server-side). */
export interface OrderOperationItem {
  id: number;
  action: string;
  detail: string | null;
  changes?: OperationFieldChange[] | null;
  operatorName: string | null;
  operateTime: string;
}

/** Reads the order's operation timeline (operate_time desc - the log is append-only). */
export function listReportOperations(orderId: number): Promise<OrderOperationItem[]> {
  return apiRequest<OrderOperationItem[]>(`/endo/reports/${orderId}/operations`, { method: 'GET' });
}

/** The EXPLICIT signed recall (user ruling 2026-12-08: the 修改报告 verb - a
 * COMPLETED/PRINTED report re-opens into IN_DIAGNOSIS for correction, the caller
 * holds the lock, the REOPEN row lands on the operation log). Refuses on any other
 * stage with the verbatim message. */
export function reopenReport(orderId: number): Promise<ReportInstanceView> {
  return apiRequest<ReportInstanceView>(`/endo/reports/${orderId}/reopen`, { method: 'POST' });
}

/**
 * The print surface (report-print-template batch 6 task 6.1; contract mirror
 * `EndoReportController` print routes + `ReportPrintView`/`ReportPrintReport`).
 * The print view reads the resolved template + the full report data with NO
 * side effects; the print action records the log row and flips COMPLETED →
 * PRINTED (a reprint appends its row, status unchanged). The payload shapes are
 * the RENDERER's own contract verbatim - the page forwards them untouched.
 */

/** The resolved print template on the wire (mirrors `PrintTemplateResolved`;
 * config rides verbatim - the renderer consumes an opaque knob object). */
export interface ReportPrintTemplateResolved {
  id: number;
  name: string;
  title: string | null;
  enable: number;
  config: Record<string, unknown> | null;
}

/** One measure row of the renderer's fixed four-column group. */
export interface ReportPrintMeasure {
  name: string;
  value: string | null;
  normal: string | null;
  unit: string | null;
  overRange: boolean;
}

/** The renderer's report payload (backend `ReportPrintReport` - field KEYS are
 * the renderer's own contract: findings/imgno/..., never the entity names). */
export interface ReportPrintPayload {
  patientStrip: Record<string, unknown> | null;
  content: {
    sections: { name: string; measures: ReportPrintMeasure[] }[];
    findings: string | null;
    impression: string | null;
  };
  images: { numberNo: number; captureFileId: number | null; url: string | null; dataUri: string | null }[];
  signing: Record<string, unknown> | null;
  critical: string | null;
  printTime: string | null;
}

export interface ReportPrintView {
  orderId: number;
  reportId: number;
  /** The (post-action) instance status - COMPLETED/PRINTED. */
  status: string;
  repTempId: number | null;
  template: ReportPrintTemplateResolved | null;
  report: ReportPrintPayload;
}

/** The newest print-log row (the print-history read; its archive face is dormant). */
export interface ReportPrintLogLatest {
  pdfUrl: string | null;
  archiveStatus: string | null;
  printTime: string | null;
}

/** The newest PDF-version row's face, ANY archive status (pdf-archive-latest-pending;
 * the toolbar download's read): PENDING/FAILED newest rows carry a null pdfUrl - an
 * older ARCHIVED version's url is never substituted. */
export interface ReportPdfVersionLatest {
  version: number;
  archiveStatus: string;
  pdfUrl: string | null;
  generatedTime: string;
}

/** The print view read (no log row, no status change). */
export function printView(orderId: number): Promise<ReportPrintView> {
  return apiRequest<ReportPrintView>(`/endo/reports/${orderId}/print-view`, { method: 'GET' });
}

/** The print action (signed reports only: first print flips COMPLETED → PRINTED). */
export function print(orderId: number): Promise<ReportPrintView> {
  return apiRequest<ReportPrintView>(`/endo/reports/${orderId}/print`, { method: 'POST' });
}

/** The newest print-log row (the print-history read; null = no print yet). */
export function latestPrintLog(orderId: number): Promise<ReportPrintLogLatest | null> {
  return apiRequest<ReportPrintLogLatest | null>(`/endo/reports/${orderId}/print-log/latest`, { method: 'GET' });
}

/** The newest PDF-version row, any archive status (null = no version rows - the
 * download hides; PENDING = render in flight, the dialog polls until it settles). */
export function pdfArchiveLatest(orderId: number): Promise<ReportPdfVersionLatest | null> {
  return apiRequest<ReportPdfVersionLatest | null>(`/endo/reports/${orderId}/pdf-archive/latest`, { method: 'GET' });
}


/* Stage-D special-content writes. */

/** Saves the frontend-composed sketch snapshot and stores its URL on the report. */
export function saveSketchSnapshot(orderId: number, file: File): Promise<{ url: string }> {
  return apiUpload<{ url: string }>(`/endo/reports/${orderId}/sketch-snapshot`, file);
}

export interface ScopeDeviceResult {
  scopeDeviceId: number | null;
  scopeDeviceText: string | null;
}

/** One picker feed row from the report-owned ENDO device options read. */
export interface ScopeDeviceOptionItem {
  id: number;
  name: string;
  model: string | null;
}

/** The picker feed is report-owned and endo-perm-gated (no system device ride-along). */
export function listScopeDeviceOptions(orderId: number): Promise<ScopeDeviceOptionItem[]> {
  return apiRequest<ScopeDeviceOptionItem[]>(`/endo/reports/${orderId}/scope-device/options`, {
    method: 'GET',
  });
}

/** Sets or clears this report's 镜号; the registered order device is untouched. */
export function setScopeDevice(
  orderId: number,
  deviceId: number | null,
): Promise<ScopeDeviceResult> {
  return apiRequest<ScopeDeviceResult>(`/endo/reports/${orderId}/scope-device`, {
    method: 'PUT',
    body: { deviceId },
  });
}

/** Reads the report's pathology/infection extension face (all fields nullable). */
export function readPathology(orderId: number): Promise<PathologyView> {
  return apiRequest<PathologyView>(`/endo/reports/${orderId}/pathology`, { method: 'GET' });
}

/** Saves the full pathology face during 诊断中. */
export function savePathology(
  orderId: number,
  body: PathologySaveBody,
): Promise<PathologyView> {
  return apiRequest<PathologyView>(`/endo/reports/${orderId}/pathology`, {
    method: 'PUT',
    body,
  });
}

/** Post-sign backfill: the result section only. */
export function backfillPathology(
  orderId: number,
  body: PathologyBackfillBody,
): Promise<PathologyView> {
  return apiRequest<PathologyView>(`/endo/reports/${orderId}/pathology/backfill`, {
    method: 'PUT',
    body,
  });
}

/* Capture staging pool. */
export interface CaptureFileItem {
  id: number;
  url: string;
  mime: string;
  fileName: string;
  /** the retry key for recorded WebM; omitted for ordinary image uploads */
  uploadId?: string;
}

/** Uploads one PNG/JPG frame or manual file into the order's staging pool
 * (the floating-window grab and the manual upload share the one endpoint). */
export function uploadCapture(orderId: number, file: File, uploadId?: string): Promise<CaptureFileItem> {
  const retryQuery = uploadId ? `&uploadId=${encodeURIComponent(uploadId)}` : '';
  return apiUpload<CaptureFileItem>(`/endo/captures?orderId=${orderId}${retryQuery}`, file);
}

export function listCaptures(orderId: number): Promise<CaptureFileItem[]> {
  return apiRequest<CaptureFileItem[]>('/endo/captures', { method: 'GET', query: { orderId } });
}

/** Deletes a staging file; a pasted image riding it cascades server-side (the
 * remaining images renumber hole-free). */
export function deleteCapture(id: number): Promise<void> {
  return apiRequest<void>(`/endo/captures/${id}`, { method: 'DELETE' });
}


/* Report-template aggregation. */
export interface ReportTemplateNode {
  id: number;
  name: string;
  /** flag 0 folder / 1 leaf (the rep-template domain's own discriminator). */
  flag: number;
  upId: number | null;
  sectionCount: number | null;
  children: ReportTemplateNode[] | null;
}

export function listReportTemplates(modality: string): Promise<ReportTemplateNode[]> {
  return apiRequest<ReportTemplateNode[]>('/endo/report-templates', { method: 'GET', query: { modality } });
}

/** The public folders the workbench's tree should open for one exam order (the
 * backend's body-anchor hit chain — us-template-body-expand). Empty = no anchor
 * or a degraded read; the client falls back to its own default expansion. */
export function listTemplateExpandKeys(orderId: number, modality: string): Promise<number[]> {
  return apiRequest<number[]>('/endo/report-templates/expand-keys', {
    method: 'GET',
    query: { orderId, modality },
  });
}

/** Applies a template: the REPORT v1 skeleton (section + measure anchors
 * verbatim, values EMPTY, the template's fixed finding/impression pair riding
 * findingsText/impression per rep-temp-content-v3) — the client merges into
 * its content after user confirmation; an unavailable template fails closed. */
export function applyReportTemplate(id: number): Promise<ReportContent> {
  return apiRequest<ReportContent>(`/endo/report-templates/${id}/content`, { method: 'GET' });
}

/** One saveable section of a personal template (anchors only, no measure value). */
export interface PersonalTemplateSection {
  name: string;
  measures?: {
    code?: string | null;
    label: string;
    unit?: string | null;
    normal?: {
      kind: string;
      min?: number | null;
      max?: number | null;
      text?: string | null;
    } | null;
  }[] | null;
}

/** The report workbench's save-template request body (private leaf only). */
export interface SavePersonalReportTemplateBody {
  modality: string;
  name: string;
  upId?: number | null;
  finding?: string | null;
  impression?: string | null;
  sections?: PersonalTemplateSection[] | null;
}

/** Lists only the calling operator's own personal US templates. */
export function listPersonalReportTemplates(modality: string): Promise<ReportTemplateNode[]> {
  return apiRequest<ReportTemplateNode[]>('/endo/report-templates/personal/tree', {
    method: 'GET',
    query: { modality },
  });
}

/** Applies an owned personal template; prose rows answer the empty report skeleton. */
export function applyPersonalReportTemplate(id: number): Promise<ReportContent> {
  return apiRequest<ReportContent>(`/endo/report-templates/personal/${id}/content`, {
    method: 'GET',
  });
}

/** Saves one private template leaf owned by the session operator. */
export function savePersonalReportTemplate(
  body: SavePersonalReportTemplateBody,
): Promise<number> {
  return apiRequest<number>('/endo/report-templates/personal', { method: 'POST', body });
}

