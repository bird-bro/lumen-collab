/**
 * US report-template aggregation typed clients (us-report-workflow-web task 2.3)
 * - the writing surface's template tree + apply transport, aggregated from the
 * lumen-system exam-setting template domain (the US service's Feign read; the
 * client owns the confirm-before-overwrite dialog, the server never mutates).
 * Contract mirror: `org.birdbro.lumen.us.controller.UsReportTemplateController` +
 * `ReportTemplateNode` + kernel `ReportContent`.
 */
import { apiRequest } from './client';
import type { ReportContent } from './us-report';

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
  return apiRequest<ReportTemplateNode[]>('/us/report-templates', { method: 'GET', query: { modality } });
}

/** The public folders the workbench's tree should open for one exam order (the
 * backend's body-anchor hit chain — us-template-body-expand). Empty = no anchor
 * or a degraded read; the client falls back to its own default expansion. */
export function listTemplateExpandKeys(orderId: number, modality: string): Promise<number[]> {
  return apiRequest<number[]>('/us/report-templates/expand-keys', {
    method: 'GET',
    query: { orderId, modality },
  });
}

/** Applies a template: the REPORT v1 skeleton (section + measure anchors
 * verbatim, values EMPTY, the template's fixed finding/impression pair riding
 * findingsText/impression per rep-temp-content-v3) — the client merges into
 * its content after user confirmation; an unavailable template fails closed. */
export function applyReportTemplate(id: number): Promise<ReportContent> {
  return apiRequest<ReportContent>(`/us/report-templates/${id}/content`, { method: 'GET' });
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
  return apiRequest<ReportTemplateNode[]>('/us/report-templates/personal/tree', {
    method: 'GET',
    query: { modality },
  });
}

/** Applies an owned personal template; prose rows answer the empty report skeleton. */
export function applyPersonalReportTemplate(id: number): Promise<ReportContent> {
  return apiRequest<ReportContent>(`/us/report-templates/personal/${id}/content`, {
    method: 'GET',
  });
}

/** Saves one private template leaf owned by the session operator. */
export function savePersonalReportTemplate(
  body: SavePersonalReportTemplateBody,
): Promise<number> {
  return apiRequest<number>('/us/report-templates/personal', { method: 'POST', body });
}
