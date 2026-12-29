/**
 * Body base-map and lesion-tag typed clients (stage D settings page).
 * Shapes mirror the system setting controllers; no mock layer.
 */
import { apiMultipartRequest, apiRequest } from './client';

export type LesionTagColor = 'BLUE' | 'GREEN' | 'AMBER';

export interface LesionTagItem {
  id: number;
  bodyId: number;
  tagName: string;
  tagColor: LesionTagColor;
  coordX: number;
  coordY: number;
  sortNo: number;
  updateTime?: string | null;
}

export interface BodyMapItem {
  id: number;
  bodyId: number;
  bodyName: string;
  /** null when the map row is removed but live tags remain. */
  imageUrl: string | null;
  updateTime?: string | null;
  tags: LesionTagItem[];
}

export interface LesionTagSaveBody {
  bodyId: number;
  tagName: string;
  tagColor: LesionTagColor;
  coordX: number;
  coordY: number;
  sortNo: number;
}

export function listBodyMaps(modality: string): Promise<BodyMapItem[]> {
  return apiRequest<BodyMapItem[]>('/setting/body-maps/list', {
    method: 'GET',
    query: { modality },
  });
}

export function listLesionTags(bodyId: number): Promise<LesionTagItem[]> {
  return apiRequest<LesionTagItem[]>('/setting/lesion-tags/list', {
    method: 'GET',
    query: { bodyId },
  });
}

export function createLesionTag(body: LesionTagSaveBody): Promise<LesionTagItem> {
  return apiRequest<LesionTagItem>('/setting/lesion-tags', { method: 'POST', body });
}

export function updateLesionTag(id: number, body: LesionTagSaveBody): Promise<LesionTagItem> {
  return apiRequest<LesionTagItem>(`/setting/lesion-tags/${id}`, { method: 'PUT', body });
}

export function deleteLesionTag(id: number): Promise<boolean> {
  return apiRequest<boolean>(`/setting/lesion-tags/${id}`, { method: 'DELETE' });
}

export function upsertBodyMap(bodyId: number, file: File): Promise<boolean> {
  return apiMultipartRequest<boolean>(`/setting/body-maps/${bodyId}`, file, 'file', 'PUT');
}

/** Removes only the live base-map row; configured lesion tags remain. */
export function removeBodyMap(bodyId: number): Promise<boolean> {
  return apiRequest<boolean>(`/setting/body-maps/${bodyId}`, { method: 'DELETE' });
}
