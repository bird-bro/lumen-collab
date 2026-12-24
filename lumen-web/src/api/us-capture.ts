/**
 * US capture staging-pool typed clients (us-report-workflow-web task 2.3)
 * - the 采图临时池's transport against the REAL `/api/v1/us/captures` backend.
 * Contract mirror: `org.birdbro.lumen.us.controller.UsCaptureController` +
 * `CaptureFileItem`. The pool is the 免锁旁路: NO endpoint touches the report
 * lock (pre-capture works from the queue before any enter).
 */
import { apiRequest, apiUpload } from './client';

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
  return apiUpload<CaptureFileItem>(`/us/captures?orderId=${orderId}${retryQuery}`, file);
}

export function listCaptures(orderId: number): Promise<CaptureFileItem[]> {
  return apiRequest<CaptureFileItem[]>('/us/captures', { method: 'GET', query: { orderId } });
}

/** Deletes a staging file; a pasted image riding it cascades server-side (the
 * remaining images renumber hole-free). */
export function deleteCapture(id: number): Promise<void> {
  return apiRequest<void>(`/us/captures/${id}`, { method: 'DELETE' });
}
