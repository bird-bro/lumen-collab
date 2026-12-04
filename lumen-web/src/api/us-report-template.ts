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

/** Applies a template: the REPORT v1 skeleton (section + measure anchors
 * verbatim, values EMPTY, the template's fixed finding/impression pair riding
 * findingsText/impression per rep-temp-content-v3) — the client merges into
 * its content after user confirmation; an unavailable template fails closed. */
export function applyReportTemplate(id: number): Promise<ReportContent> {
  return apiRequest<ReportContent>(`/us/report-templates/${id}/content`, { method: 'GET' });
}
