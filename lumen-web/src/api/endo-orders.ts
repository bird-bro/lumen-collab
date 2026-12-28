/**
 * ENDO workstation typed clients. The ENDO pages consume the real
 * `/api/v1/endo/**` transport through the vite proxy; unit tests mock this
 * module at the seam.
 */
import { apiRequest } from './client';

export type EndoOrderStatus =
  | 'REGISTERED'
  | 'IN_EXAM'
  | 'IN_DIAGNOSIS'
  | 'COMPLETED'
  | 'PRINTED'
  | 'CANCELLED';

export type EndoRegistrationType = 'WALK_IN' | 'PRE_REGISTERED';

export interface EndoExamItemRef {
  itemId: number;
  itemName: string;
  modality?: string | null;
}

export interface EndoPatientSnapshot {
  patId?: string | null;
  cardNo?: string | null;
  name?: string | null;
  gender?: number | null;
  phone?: string | null;
  age?: string | null;
  patientSource?: string | null;
  admissionNumber?: string | null;
  bedNumber?: string | null;
  [key: string]: unknown;
}

export interface EndoOrderCreateBody {
  idType?: string | null;
  idNo?: string | null;
  cardNo?: string | null;
  name?: string | null;
  gender?: number | null;
  birthDate?: string | null;
  phone?: string | null;
  age?: string | null;
  patientSource?: string | null;
  admissionNumber?: string | null;
  bedNumber?: string | null;
  height?: number | null;
  weight?: number | null;
  bookingTime?: string | null;
  examItems: EndoExamItemRef[];
  emgFlag: number;
  roomId: number;
}

export interface StationRoomRow {
  id: number;
  name: string;
}

export interface EndoOrderView {
  orderId: number;
  accessionNo: string;
  status: EndoOrderStatus;
  patientUid: number;
  patientSnapshot: EndoPatientSnapshot | null;
  examItems: EndoExamItemRef[];
  emgFlag: number;
  cancelReason: string | null;
  createTime: string;
  createBy: number | null;
  registrarName: string | null;
  examType?: string | null;
  examBody?: string | null;
  registrationType: EndoRegistrationType | null;
  bookingTime: string | null;
  roomId: number | null;
  roomName: string | null;
  deviceId: number | null;
  deviceName: string | null;
  note: string | null;
}

export interface EndoOrderPageQuery {
  status?: EndoOrderStatus[];
  accessionNo?: string | null;
  patientName?: string | null;
  patientId?: string | null;
  patientSource?: string[] | null;
  cardNo?: string | null;
  examItemName?: string | null;
  keyword?: string | null;
  roomId?: number[] | null;
  applyTimeStart?: string | null;
  applyTimeEnd?: string | null;
  createTimeStart?: string | null;
  createTimeEnd?: string | null;
  reportDoc?: string | null;
  reportTimeStart?: string | null;
  reportTimeEnd?: string | null;
}

export interface EndoPatientIdentity {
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

export interface EndoLookupResult {
  result: 'MATCHED' | 'CANDIDATES' | 'NONE';
  identity: EndoPatientIdentity | null;
  candidates: EndoPatientIdentity[] | null;
}

export interface EndoLookupQuery {
  idType?: string | null;
  idNo?: string | null;
  cardNo?: string | null;
  name?: string | null;
  gender?: number | null;
  phone?: string | null;
}

export interface SlotOptionView {
  start: string;
  end: string;
  booked: number;
  capacity: number;
}

export interface SlotOptionsView {
  configured: boolean;
  slots: SlotOptionView[];
}

export interface SlotWindow {
  start: string;
  end: string;
}

export interface SlotConfigView {
  id: number;
  modality: string;
  granularityMinutes: number;
  slotCapacity: number;
  openWindows: SlotWindow[] | null;
}

export interface SlotConfigBody {
  modality: string;
  granularityMinutes: number;
  slotCapacity: number;
  openWindows: SlotWindow[];
}

export interface EndoOrderPage {
  records: EndoOrderView[];
  total: number;
  size: number;
  current: number;
  pages: number;
}

export function listSlotOptions(date: string, modality: string): Promise<SlotOptionsView> {
  return apiRequest<SlotOptionsView>('/endo/orders/slot-options', {
    method: 'GET',
    query: { date, modality },
  });
}

export function resolvePatients(query: EndoLookupQuery): Promise<EndoLookupResult> {
  return apiRequest<EndoLookupResult>('/endo/patients/resolve', { method: 'POST', body: query });
}

export function createOrder(
  body: EndoOrderCreateBody,
): Promise<{
  orderId: number;
  accessionNo: string;
  status: EndoOrderStatus;
  registrationType: EndoRegistrationType;
  bookingTime: string | null;
}> {
  return apiRequest<{
    orderId: number;
    accessionNo: string;
    status: EndoOrderStatus;
    registrationType: EndoRegistrationType;
    bookingTime: string | null;
  }>('/endo/orders', { method: 'POST', body });
}

export function pageOrders(
  query: { pageNum: number; pageSize: number } & EndoOrderPageQuery,
): Promise<EndoOrderPage> {
  return apiRequest<EndoOrderPage>('/endo/orders', { query: serializeOrderQuery(query) });
}

export function statusCounts(query: EndoOrderPageQuery): Promise<Record<EndoOrderStatus, number>> {
  const { pageNum: _p, pageSize: _s, ...filters } = query as typeof query & {
    pageNum?: number;
    pageSize?: number;
  };
  return apiRequest<Record<EndoOrderStatus, number>>('/endo/orders/status-counts', {
    query: serializeOrderQuery(filters),
  });
}

export function serializeOrderQuery(
  query: { pageNum?: number; pageSize?: number } & EndoOrderPageQuery,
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
    ['keyword', query.keyword],
    ['applyTimeStart', query.applyTimeStart],
    ['applyTimeEnd', query.applyTimeEnd],
    ['createTimeStart', query.createTimeStart],
    ['createTimeEnd', query.createTimeEnd],
    ['reportDoc', query.reportDoc],
    ['reportTimeStart', query.reportTimeStart],
    ['reportTimeEnd', query.reportTimeEnd],
  ];
  for (const [key, value] of texts) {
    const trimmed = value?.trim();
    if (trimmed) params[key] = trimmed;
  }
  return params;
}

export async function listStationRooms(): Promise<StationRoomRow[]> {
  return apiRequest<StationRoomRow[]>('/endo/rooms', { method: 'GET' });
}

export function cancelOrder(id: number, reason: string): Promise<boolean> {
  return apiRequest<boolean>(`/endo/orders/${id}/cancel`, { method: 'POST', body: { reason } });
}

export interface EndoOrderAmendBody {
  examItems: EndoExamItemRef[];
  roomId: number;
  bookingTime?: string | null;
  emgFlag: number;
  patientSnapshot?: Partial<EndoPatientSnapshot> | null;
}

export function amendOrder(id: number, body: EndoOrderAmendBody): Promise<EndoOrderView> {
  return apiRequest<EndoOrderView>(`/endo/orders/${id}`, { method: 'PUT', body });
}

export function listSlotConfigs(): Promise<SlotConfigView[]> {
  return apiRequest<SlotConfigView[]>('/endo/slot-configs');
}

export function createSlotConfig(body: SlotConfigBody): Promise<SlotConfigView> {
  return apiRequest<SlotConfigView>('/endo/slot-configs', { method: 'POST', body });
}

export function updateSlotConfig(id: number, body: SlotConfigBody): Promise<SlotConfigView> {
  return apiRequest<SlotConfigView>(`/endo/slot-configs/${id}`, { method: 'PUT', body });
}

export function deleteSlotConfig(id: number): Promise<void> {
  return apiRequest<void>(`/endo/slot-configs/${id}`, { method: 'DELETE' });
}
