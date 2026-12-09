/**
 * Print-template typed clients (report-print-template batch 5 task 5.1). Paths
 * verbatim from `org.birdbro.lumen.system.setting.controller.PrintTemplateController`
 * (batch 1 landed plain CRUD routes - no /list|/save|/update suffixes). The
 * renderer endpoint serves the design-D1 single-source asset RAW (text/html, no
 * envelope) through `apiRawText`; every other call rides the envelope contract.
 * Contract mirror: `PrintTemplateVO` + `PrintTemplateConfig` (design D3 knob set).
 */
import { apiRawText, apiRequest } from './client';

/** Align vocabulary shared by every alignment knob (left / center / right). */
export type PrintAlign = 'left' | 'center' | 'right';

/**
 * Patient-strip flow entry: a fixed-set field `{key, show}` or an insertable
 * row-break marker `{break: true}` (the renderer's sanitizeFlow reads exactly
 * these two shapes; anything else degrades to the built-in default flow).
 */
export type PrintStripFlowEntry = { key: string; show?: boolean } | { break: true };

/** The structured layout config (`rep_print_template.config` jsonb, design D3). */
export interface PrintTemplateConfig {
  version?: number;
  /** A4 portrait page margins [left, top, right, bottom] in mm (clamped 0-50). */
  page?: { margins?: number[] };
  header?: {
    title?: string;
    titleAlign?: PrintAlign;
    hospitalName?: string;
    qr?: boolean;
  };
  /** Per-section visibility switches (all default true when absent). */
  sections?: {
    strip?: boolean;
    imgs?: boolean;
    measure?: boolean;
    finding?: boolean;
    impression?: boolean;
    crit?: boolean;
    sign?: boolean;
    condensed?: boolean;
  };
  strip?: { fontSize?: number; align?: PrintAlign; fields?: PrintStripFlowEntry[] };
  image?: { singleWidthPct?: number; align?: PrintAlign };
  measure?: { groupCount?: number };
  fonts?: {
    imgs?: number;
    measure?: number;
    finding?: number;
    impression?: number;
    sign?: number;
    findingAlign?: PrintAlign;
    impressionAlign?: PrintAlign;
  };
  footer?: { note?: string };
}

/** List/detail row (detail reads add the full config; list config is null). */
export interface PrintTemplateVO {
  id: number;
  name: string;
  title: string | null;
  /** 默认模板 0/1. */
  isDefault: number;
  /** 启用 0/1. */
  enable: number;
  /** 绑定的检查类型 id 集 (rep_temp 目录行). */
  typeIds: number[] | null;
  config: PrintTemplateConfig | null;
}

export interface PrintTemplateSaveBody {
  name: string;
  title?: string | null;
  config?: PrintTemplateConfig | null;
  /** 0/1 (default 1 server-side). */
  enable?: number;
}

/** GET /setting/print-templates - the live templates with their bound type ids. */
export function listPrintTemplates(): Promise<PrintTemplateVO[]> {
  return apiRequest<PrintTemplateVO[]>('/setting/print-templates', { method: 'GET' });
}

/** GET /setting/print-templates/{id} - row + bindings + full config. */
export function getPrintTemplate(id: number): Promise<PrintTemplateVO> {
  return apiRequest<PrintTemplateVO>(`/setting/print-templates/${id}`, { method: 'GET' });
}

/** POST /setting/print-templates - creates (never default); returns the new id. */
export function savePrintTemplate(body: PrintTemplateSaveBody): Promise<number> {
  return apiRequest<number>('/setting/print-templates', { method: 'POST', body });
}

/** PUT /setting/print-templates/{id} - full-replace (the default flag NOT here). */
export function updatePrintTemplate(id: number, body: PrintTemplateSaveBody): Promise<boolean> {
  return apiRequest<boolean>(`/setting/print-templates/${id}`, { method: 'PUT', body });
}

/** DELETE /setting/print-templates/{id} - soft delete + unbind. */
export function deletePrintTemplate(id: number): Promise<boolean> {
  return apiRequest<boolean>(`/setting/print-templates/${id}`, { method: 'DELETE' });
}

/** PUT /setting/print-templates/{id}/bindings - full-replace of the type id set. */
export function replacePrintBindings(id: number, typeIds: number[]): Promise<boolean> {
  return apiRequest<boolean>(`/setting/print-templates/${id}/bindings`, {
    method: 'PUT',
    body: { typeIds },
  });
}

/** PUT /setting/print-templates/{id}/default - the atomic default switch. */
export function setPrintDefault(id: number): Promise<boolean> {
  return apiRequest<boolean>(`/setting/print-templates/${id}/default`, { method: 'PUT' });
}

/** GET /setting/print-templates/renderer - the self-contained renderer asset (raw text/html). */
export function rendererAsset(): Promise<string> {
  return apiRawText('/setting/print-templates/renderer');
}
