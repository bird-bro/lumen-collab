import { apiRequest } from './client';

/**
 * Patient-archive typed clients (patient-archive-correction-web task 2.1): the
 * four EXISTING `/api/v1/patient/**` endpoints (no new contract — the sev change
 * gates them behind `patient:archive:*`). The archive master row is the wire truth:
 * the card number lives in the identifier rows and stays OFF this surface (the
 * coordination doc's wire-truth ruling 2026-12-02).
 */

/** The archive master row (the page/detail/update wire shape). */
export interface PatientArchive {
  id: number;
  /** 平台患者号 (the issued P-number). */
  patId: string;
  idType?: string | null;
  idNo?: string | null;
  name: string;
  pinyin?: string | null;
  /** 性别 = the dict-1004 item CODE (100401 男 / 100402 女 / 100403 未知 — the
   * data spec's wire token, the worklist snapshot's convention; null/0 rides the
   * 未知 fallback — the placeholder archive's shape). */
  gender?: number | null;
  birthDate?: string | null;
  phone?: string | null;
  nation?: string | null;
  address?: string | null;
  archiveStatus?: string | null;
  /** 合并指向 (non-null = merged history — the page list hides merged rows). */
  mergedInto?: number | null;
  createTime?: string | null;
  updateTime?: string | null;
  [key: string]: unknown;
}

export interface PatientArchivePage {
  records: PatientArchive[];
  total: number;
  size: number;
  current: number;
  pages: number;
}

export interface PatientArchivePageQuery {
  pageNum: number;
  pageSize: number;
  /** 证件号精确过滤. */
  idNo?: string;
  /** 就诊卡号精确过滤 (the identifier EXISTS probe — sev side). */
  cardNo?: string;
  /** 姓名包含过滤. */
  name?: string;
}

/** The demographics correction block (the five editable fields + 证件类型; the
 * pinyin regenerates server-side, the id_no uniqueness re-checks excluding self). */
export interface PatientArchiveUpdateRequest {
  idType?: string;
  idNo?: string;
  name?: string;
  gender?: number;
  birthDate?: string;
  phone?: string;
  nation?: string;
  address?: string;
}

/** GET /patients - the paged live-unmerged archive list (blank filters drop out). */
export function pagePatientArchives(
  query: PatientArchivePageQuery,
): Promise<PatientArchivePage> {
  return apiRequest<PatientArchivePage>('/patient/patients', {
    method: 'GET',
    query: {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      idNo: query.idNo || null,
      cardNo: query.cardNo || null,
      name: query.name || null,
    },
  });
}

/** GET /patients/{id} - the archive detail (merged rows still readable). */
export function getPatientArchive(id: number): Promise<PatientArchive> {
  return apiRequest<PatientArchive>(`/patient/patients/${id}`, { method: 'GET' });
}

/** PUT /patients/{id} - the demographics correction (the update perm). */
export function updatePatientArchive(
  id: number,
  body: PatientArchiveUpdateRequest,
): Promise<PatientArchive> {
  return apiRequest<PatientArchive>(`/patient/patients/${id}`, {
    method: 'PUT',
    body,
  });
}

/** POST /patients/{id}/resolve-or-merge - the merge confirmation (the update perm;
 * idempotent: an already-merged row replays to the existing survivor). */
export function resolveOrMergePatientArchive(
  id: number,
  survivorId: number,
  reason: string,
): Promise<PatientArchive> {
  return apiRequest<PatientArchive>(`/patient/patients/${id}/resolve-or-merge`, {
    method: 'POST',
    body: { survivorId, reason },
  });
}
