/**
 * US workstation registration typed clients (us-station-registration-web task 1.1)
 * - the 登记 page's transport against the REAL `/api/v1/us/**` backend (no mock
 * layer, ruling 2026-11-05). SELF-CONTAINED module (types + client in one file) -
 * the `patient.ts` precedent: `./types.ts` currently carries a parallel session's
 * uncommitted work, and coupling two changes' commits through it is worse than a
 * local module (the types MAY migrate for uniformity once that change archives).
 *
 * Contract mirror: `org.birdbro.lumen.us.controller.RegistrationController` +
 * its DTOs (RegistrationCreateRequest / RegistrationOrderView / the resolve
 * passthrough over `PatientLookupResult`), kernel `ExamItemRef` ({itemId,
 * itemName} catalog reference + name snapshot), and `ExamOrderStatus` — the
 * six-state machine (user ruling 2026-11-26): REGISTERED/IN_EXAM/IN_DIAGNOSIS/
 * COMPLETED/PRINTED/CANCELLED (the former BOOKED/BOOKING_CANCELLED arrival
 * vocabulary is removed; registration-order-status-dict).
 */
import { apiRequest } from './client';

export type UsOrderStatus =
  | 'REGISTERED'
  | 'IN_EXAM'
  | 'IN_DIAGNOSIS'
  | 'COMPLETED'
  | 'PRINTED'
  | 'CANCELLED';

/** The entry-category marker (us-prereg-as-registered; user ruling 2026-11-24 预约=
 * 预登记): WALK_IN 现场单 / PRE_REGISTERED 预登记 - a SERVER-stamped business fact,
 * the queue system's discriminator (never inferred from bookingTime null-ness). */
export type UsRegistrationType = 'WALK_IN' | 'PRE_REGISTERED';

/** The kernel ExamItemRef shape: catalog id + the name snapshot taken at order time. */
export interface UsExamItemRef {
  itemId: number;
  itemName: string;
  /** The dict-1024 token riding to the issuer for scoped rule resolution
   * (number-rule-modality-scope) - row-derived from the setting catalog. */
  modality?: string | null;
}

/** The jsonb patient snapshot the kernel carries on the order (display projection). */
export interface UsPatientSnapshot {
  patId?: string | null;
  /** 就诊卡号 (M…): the create body's cardNo stamped into the snapshot jsonb
   * (us-registration-redesign-api design D7's additive key; pre-widening rows
   * read null) — the workbench 就诊卡号 filter queries this key server-side. */
  cardNo?: string | null;
  name?: string | null;
  gender?: number | null;
  phone?: string | null;
  age?: string | null;
  patientSource?: string | null;
  /** 住院号/床位号 (the 2026-12-01 wide-table columns): the kernel PatientSnapshot
   *  jsonb keys — absent on pre-widening rows (the UI em dash). */
  admissionNumber?: string | null;
  bedNumber?: string | null;
  [key: string]: unknown;
}

/** The us_registration_ext extension block (decision #5: 孕检归 us 域). */
export interface UsRegistrationExtBody {
  pregnancyStatus?: string | null;
  gestationalWeeks?: number | null;
  note?: string | null;
  /** The HIS application origin (us-apply-info): the department / doctor / raw
   * `yyyy-MM-dd HH:mm:ss` moment that opened the 检查申请单 - free text, blank
   * allowed. The id anchors are RESERVED contract fields the v1 UI never sends. */
  applyDept?: string | null;
  applyDoctor?: string | null;
  applyTime?: string | null;
  applyDeptId?: string | null;
  applyDoctorId?: string | null;
}

/** The demographics-or-identity create body (the server resolves-or-registers).
 * `bookingTime` (us-registration-redesign-api 拍板 02-B): the pre-registration slot
 * anchor - null/absent = 现场单 (submit registers), a future `yyyy-MM-dd HH:mm:ss`
 * = 预登记 (capacity-validated server-side; the four A0400 refusals surface verbatim). */
export interface UsOrderCreateBody {
  idType?: string | null;
  idNo?: string | null;
  cardNo?: string | null;
  name?: string | null;
  gender?: number | null;
  /** 出生日期 (yyyy-MM-dd; the archive soft-match key - us-registration-birthdate). */
  birthDate?: string | null;
  phone?: string | null;
  age?: string | null;
  patientSource?: string | null;
  admissionNumber?: string | null;
  bedNumber?: string | null;
  height?: number | null;
  weight?: number | null;
  bookingTime?: string | null;
  examItems: UsExamItemRef[];
  emgFlag: number;
  ext?: UsRegistrationExtBody | null;
  /** 检查室 (us-order-exam-room: required at create; the server validates
   * exists/enabled/station-dept and stamps it on BOTH entry branches). */
  roomId: number;
}

/** The station room directory row (us-order-exam-room-web task 1.2): the slim
 * `{id, name}` projection of the station department's enabled rooms. */
export interface StationRoomRow {
  id: number;
  name: string;
}

/**
 * The station's exam-room directory (us-order-exam-room-sev; spec delta us-station
 * "Station Room Directory"): `GET /api/v1/us/rooms` — station-scoped SERVER-SIDE
 * (no org/dep ids ever cross the wire; the session carries none). The backend's
 * degraded band answers the HONEST empty list; the desk stays blocked because the
 * submit rule independently refuses a roomless body.
 */
export async function listStationRooms(): Promise<StationRoomRow[]> {
  return apiRequest<StationRoomRow[]>('/us/rooms', { method: 'GET' });
}

export interface UsOrderView {
  orderId: number;
  accessionNo: string;
  status: UsOrderStatus;
  patientUid: number;
  patientSnapshot: UsPatientSnapshot | null;
  examItems: UsExamItemRef[];
  emgFlag: number;
  cancelReason: string | null;
  createTime: string;
  /** 登记人 = the create operator uid (us-prereg-as-registered: create_by serves
   * BOTH kinds - the 登记 act happens at creation for walk-ins and pre-registrations
   * alike). */
  createBy: number | null;
  /** 检查医生 = the create operator's DISPLAY name (us-order-registrar-column:
   * the page read batch-resolves create_by; an unresolvable uid renders null and
   * the UI em dash). */
  registrarName: string | null;
  /** 检查类型 / 检查部位 (us-order-type-body-projection): the catalog-joined
   * display projection — the modality token (dict-1024 values ARE the tokens,
   * rendered verbatim) and the resolved exam-body display name, aggregated over
   * the order's items with 「、」 (AD-3/AD-4). An unresolvable/empty join renders
   * null → the UI blank cell (no filler). */
  examType?: string | null;
  examBody?: string | null;
  /** The server-stamped entry category (us-prereg-as-registered). */
  registrationType: UsRegistrationType | null;
  /** 预登记时段锚点 (null = 现场单/无预约; 拍板 02-B). */
  bookingTime: string | null;
  /** The exam-room pair (us-order-exam-room): the stored anchor + the read-time
   * name join - a legacy row or a dangling id renders the name null (the UI '—'). */
  roomId: number | null;
  roomName: string | null;
  /** The device snapshot (user ruling 2026-12-08): the room's CURRENT binding
   * frozen onto the order at registration/amend - never a read-time join. */
  deviceId: number | null;
  deviceName: string | null;
  pregnancyStatus: string | null;
  gestationalWeeks: number | null;
  note: string | null;
  /** The HIS application origin flattened from the ext row (us-apply-info; null
   * when the order carries no ext row). The id anchors are reserved. */
  applyNo?: string | null;
  applyDept: string | null;
  applyDoctor: string | null;
  applyTime: string | null;
  applyDeptId: string | null;
  applyDoctorId: string | null;
}

/** The wide-table query (us-registration-redesign-api 拍板 03-B, the RCP∪EIS union;
 * widened by us-order-query-extend-2). `status`/`roomId`/`patientSource` are IN-sets:
 * the client object carries ARRAYS and the serializer joins them comma-style for the
 * wire (the Spring list binder; an EMPTY array = 不过滤 — the serializer drops it).
 * The apply-time range bounds the exam-time anchor COALESCE(booking_time, create_time)
 * (the 检查时间 param names are unchanged); the 登记时间 pair bounds create_time; the
 * report pair is a truthful-empty placeholder (no order carries a report source yet —
 * the report-workflow proposal swaps the predicate, names unchanged); the apply family
 * rides the `hisApply*` names because `applyTime*` stays owned by the 检查时间 anchor
 * (the ext apply_time free text is cast server-side; 申请医生/申请科室 are contains). */
export interface UsOrderPageQuery {
  status?: UsOrderStatus[];
  accessionNo?: string | null;
  patientName?: string | null;
  patientId?: string | null;
  /** 来源 IN-set (us-order-query-extend-2): the multi-select's array joins
   * comma-style on the wire; empty = 全部. */
  patientSource?: string[] | null;
  cardNo?: string | null;
  examItemName?: string | null;
  /** The rail quick-search (user ruling 2026-11-26): ONE text box OR-matching
   * name / accession (检查号-影像号 family) / snapshot patId/cardNo server-side. */
  keyword?: string | null;
  /** 检查室 IN-set (us-order-query-extend 拍板 04-A widened to the multi-select
   * set): the room ids join comma-style on the wire; empty = 全部. */
  roomId?: number[] | null;
  applyTimeStart?: string | null;
  applyTimeEnd?: string | null;
  /** 登记时间 range (us-order-query-extend-2 D5): bounds create_time. */
  createTimeStart?: string | null;
  createTimeEnd?: string | null;
  /** 报告医生 contains filter (the truthful-empty placeholder — any report
   * condition honestly matches 0 rows until the report workflow lands). */
  reportDoc?: string | null;
  /** 报告时间 range (the truthful-empty placeholder pair). */
  reportTimeStart?: string | null;
  reportTimeEnd?: string | null;
  /** 申请时间 range (ext apply_time date-level cast server-side; the `hisApply*`
   * family — `applyTime*` stays the 检查时间 anchor). */
  hisApplyTimeStart?: string | null;
  hisApplyTimeEnd?: string | null;
  /** 申请医生 contains filter (ext.apply_doctor, HIS free text). */
  hisApplyDoctor?: string | null;
  /** 申请科室 contains filter (ext.apply_dept, HIS free text). */
  hisApplyDept?: string | null;
}

/** The resolve passthrough outcome (patient decision #2 chain, no side effect). */
export interface UsPatientIdentity {
  patUid: number;
  patId: string;
  state?: string | null;
  idType?: string | null;
  idNo?: string | null;
  name?: string | null;
  gender?: number | null;
  birthDate?: string | null;
  phone?: string | null;
  cardNo?: string | null;
}

export interface UsLookupResult {
  result: 'MATCHED' | 'CANDIDATES' | 'NONE';
  identity: UsPatientIdentity | null;
  candidates: UsPatientIdentity[] | null;
}

/** One granularity slot of the booking picker's day grid (us-booking-slot-picker):
 * the HH:mm bounds, the live not-cancelled occupancy, and the config's per-slot capacity. */
export interface SlotOptionView {
  start: string;
  end: string;
  booked: number;
  capacity: number;
}

/** The slot-options read (us-booking-slot-picker-sev): configured=false = no live
 * config for the modality (the picker disables; walk-ins unaffected). */
export interface SlotOptionsView {
  configured: boolean;
  slots: SlotOptionView[];
}

/** GET /us/orders/slot-options - the booking picker's day grid (the slot dialog's
 * 满员标灰 render; the 2026-11-24 trigger+dialog redesign - the read contract is
 * form-agnostic): the config's windows floored onto the granularity grid with the
 * create path's occupancy predicate. */
export function listSlotOptions(date: string, modality: string): Promise<SlotOptionsView> {
  return apiRequest<SlotOptionsView>('/us/orders/slot-options', {
    method: 'GET',
    query: { date, modality },
  });
}

/** The lookup query: the demographics keys the chain walks (id_no → card_no → soft). */
export interface UsLookupQuery {
  idType?: string | null;
  idNo?: string | null;
  cardNo?: string | null;
  name?: string | null;
  gender?: number | null;
  phone?: string | null;
}

export interface UsOrderPage {
  records: UsOrderView[];
  total: number;
  size: number;
  current: number;
  pages: number;
}

export function resolvePatients(query: UsLookupQuery): Promise<UsLookupResult> {
  return apiRequest<UsLookupResult>('/us/patients/resolve', { method: 'POST', body: query });
}

export function createOrder(
  body: UsOrderCreateBody,
): Promise<{
  orderId: number;
  accessionNo: string;
  status: UsOrderStatus;
  registrationType: UsRegistrationType;
  bookingTime: string | null;
}> {
  return apiRequest<{
    orderId: number;
    accessionNo: string;
    status: UsOrderStatus;
    registrationType: UsRegistrationType;
    bookingTime: string | null;
  }>('/us/orders', { method: 'POST', body });
}

export function pageOrders(
  query: { pageNum: number; pageSize: number } & UsOrderPageQuery,
): Promise<UsOrderPage> {
  return apiRequest<UsOrderPage>('/us/orders', { query: serializeOrderQuery(query) });
}

/** The status-chip meter (EIS ReportStatusCheckbox semantics): the SAME filter set
 * minus status, zero-filled across all six states server-side. */
export function statusCounts(query: UsOrderPageQuery): Promise<Record<UsOrderStatus, number>> {
  const { pageNum: _p, pageSize: _s, ...filters } = query as typeof query & {
    pageNum?: number;
    pageSize?: number;
  };
  return apiRequest<Record<UsOrderStatus, number>>('/us/orders/status-counts', {
    query: serializeOrderQuery(filters),
  });
}

/** The query serializer: the IN-set arrays (status/roomId/patientSource) join into
 * the comma-separated IN strings (the client's query record carries no arrays - the
 * Spring list binder reads the joined value; an EMPTY array drops the key = 不过滤),
 * blanks drop out. Exported for the test seam (us-order-query-extend-2). */
export function serializeOrderQuery(
  query: { pageNum?: number; pageSize?: number } & UsOrderPageQuery,
): Record<string, string | number | boolean> {
  const params: Record<string, string | number | boolean> = {};
  if (query.pageNum != null) params.pageNum = query.pageNum;
  if (query.pageSize != null) params.pageSize = query.pageSize;
  if (query.status?.length) params.status = query.status.join(',');
  if (query.roomId?.length) params.roomId = query.roomId.join(',');
  if (query.patientSource?.length) params.patientSource = query.patientSource.join(',');
  const texts: Array<[string, string | null | undefined]> = [
    ['accessionNo', query.accessionNo],
    ['patientName', query.patientName],
    ['patientId', query.patientId],
    ['cardNo', query.cardNo],
    ['examItemName', query.examItemName],
    // the rail quick-search (user ruling 2026-11-26) — the review-batch-2 fix: the
    // page passes keyword into BOTH pageOrders and statusCounts; a missing entry
    // here silently dropped it, dead-filtering the quick-search since 9ca86f4
    ['keyword', query.keyword],
    ['applyTimeStart', query.applyTimeStart],
    ['applyTimeEnd', query.applyTimeEnd],
    ['createTimeStart', query.createTimeStart],
    ['createTimeEnd', query.createTimeEnd],
    ['reportDoc', query.reportDoc],
    ['reportTimeStart', query.reportTimeStart],
    ['reportTimeEnd', query.reportTimeEnd],
    ['hisApplyTimeStart', query.hisApplyTimeStart],
    ['hisApplyTimeEnd', query.hisApplyTimeEnd],
    ['hisApplyDoctor', query.hisApplyDoctor],
    ['hisApplyDept', query.hisApplyDept],
  ];
  for (const [key, value] of texts) {
    const trimmed = value?.trim();
    if (trimmed) params[key] = trimmed;
  }
  return params;
}

export function registerOrder(id: number): Promise<boolean> {
  return apiRequest<boolean>(`/us/orders/${id}/register`, { method: 'POST', body: {} });
}

export function cancelOrder(id: number, reason: string): Promise<boolean> {
  return apiRequest<boolean>(`/us/orders/${id}/cancel`, { method: 'POST', body: { reason } });
}

/**
 * The registration-order amendment body (us-order-edit-sev design D3): the create
 * body MINUS the patient identity block — items (refs + modality tokens), roomId
 * (required), bookingTime (nullable: null = 清约转现场, the server re-derives the
 * category), emgFlag, and the ext block which rides IN FULL (never omitted — the
 * server's null-block default is no-op, never a clear). NO resolve/demographics
 * keys exist on the type: the missing fields ARE the contract (identity corrections
 * ride the patient domain; the archive-correction entry is a UI affordance only).
 */
export interface UsOrderAmendBody {
  examItems: UsExamItemRef[];
  roomId: number;
  bookingTime?: string | null;
  emgFlag: number;
  ext?: UsRegistrationExtBody | null;
  /** The patient-snapshot PATCH (2026-12-08: the report workbench's 信息修改写回 —
   * the EIS ModifyInfoDialog shape; field-level, NULL fields ignored server-side). */
  patientSnapshot?: Partial<UsPatientSnapshot> | null;
}

/** PUT /us/orders/{id} (us-order-edit-sev, perm `us:order:update`): returns the
 * refreshed view row — the re-derived `registrationType` and current facts all
 * current. Backend refusals (仅已登记/诊断中状态可修改 / the slot family / 检查室…) surface
 * as `ApiError` with the verbatim Chinese message. */
export function amendOrder(id: number, body: UsOrderAmendBody): Promise<UsOrderView> {
  return apiRequest<UsOrderView>(`/us/orders/${id}`, { method: 'PUT', body });
}
