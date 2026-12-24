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
 * row-break marker `{break: true}` (the renderer's
 * sanitizeFlow reads exactly these shapes; anything else degrades to the
 * built-in default flow). 申请科室/检查号/检查项目 are NOT flow fields - they ride
 * the fixed head/tail lines (strip.headLine / strip.tailExamitem).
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
    /** The report-title font size px (clamped 9-32, default 20). */
    titleFontSize?: number;
    /** The report-title font weight (400 normal default / 700 bold). */
    titleWeight?: number;
    hospitalName?: string;
    /** The hospital-name font size px (clamped 9-48, default 11; rides ABOVE the title). */
    hospitalFontSize?: number;
    /** The hospital-name font weight (400 normal / 700 bold, default 700 bold). */
    hospitalWeight?: number;
    /** The hospital-name line's own alignment (default center). */
    hospitalAlign?: PrintAlign;
    /** Hospital logo image source (dataUri or URL; empty = none, header left). */
    logo?: string;
    qr?: boolean;
    /** Caption printed UNDER the QR box + its font size (clamped 6-14, default 9). */
    qrNote?: string;
    qrNoteFontSize?: number;
  };
  /** Per-section visibility switches (all default true when absent) + the prose
   * section headings (empty = the built-in 影像学所见/影像学意见). */
  sections?: {
    strip?: boolean;
    imgs?: boolean;
    measure?: boolean;
    finding?: boolean;
    impression?: boolean;
    crit?: boolean;
    sign?: boolean;
    condensed?: boolean;
    /** 部位标识图 (the impression row's 2-col face; default FALSE - no US source). */
    sketch?: boolean;
    /** The strip's head/tail zone lines (default true when absent). */
    stripHead?: boolean;
    stripTail?: boolean;
    /** The condensed continuation line's 检查项目 cell (default true when absent). */
    condensedExamitem?: boolean;
    findingLabel?: string;
    impressionLabel?: string;
  };
  /** The strip's grid columns (clamped 1-4, default 3), the DRAGGABLE head/tail
   * zone flows, and the grid field flow. */
  strip?: {
    fontSize?: number;
    align?: PrintAlign;
    columns?: number;
    /** The head line above the red rule (default 申请科室+检查号). */
    headFields?: PrintStripFlowEntry[];
    /** The head line's own font size px (clamped 9-24; absent = the strip's fontSize). */
    headFontSize?: number;
    /** The head line's fields per line (clamped 1-4, default 4). */
    headColumns?: number;
    /** The head line's own alignment (absent = the built-in two-end spread). */
    headAlign?: PrintAlign | 'between';
    /** The tail line below the black rule (default 检查项目). */
    tailFields?: PrintStripFlowEntry[];
    /** The tail line's own font size px (clamped 9-24; absent = the strip's fontSize). */
    tailFontSize?: number;
    /** The tail line's fields per line (clamped 1-4, default 4). */
    tailColumns?: number;
    tailAlign?: PrintAlign;
    fields?: PrintStripFlowEntry[];
  };
  /** Uniform image width (capped at 100/perRow by the renderer) + the explicit
   * per-row count (user ruling 2026-12-09: every image ONE size). */
  image?: { singleWidthPct?: number; perRow?: number; align?: PrintAlign };
  measure?: { groupCount?: number };
  /** 部位标识图 column knobs (the impression row's right column). */
  sketch?: { width?: number };
  /** 签名条's selectable field flow ({key, show} entries - the 检查单信息 flow
   * shape; empty/absent = the built-in 报告医生/记录医生/报告时间 trio). */
  sign?: { fields?: PrintStripFlowEntry[] };
  fonts?: {
    imgs?: number;
    measure?: number;
    finding?: number;
    impression?: number;
    sign?: number;
    findingAlign?: PrintAlign;
    impressionAlign?: PrintAlign;
    /** The finding section's min-height px (0 = off, clamped 0-600). */
    findingMinHeight?: number;
    /** The condensed continuation line's font size px (clamped 9-18, default 12). */
    condensed?: number;
  };
  footer?: { note?: string; note2?: string };
}

/** List/detail row (detail reads add the full config; list config is null).
 * V68 single-select: the binding is ONE dict-1024 modality VALUE token
 * (US / CT / …) on the row; null = the 通用 fallback. */
export interface PrintTemplateVO {
  id: number;
  name: string;
  title: string | null;
  /** 启用 0/1. */
  enable: number;
  /** 绑定的检查类型 (dict-1024 modality VALUE; null = 通用). */
  modality: string | null;
  /** Audit pair (创建人 / 创建时间 - the roles-page UID idiom). */
  createBy: number | null;
  createTime: string | null;
  config: PrintTemplateConfig | null;
}

export interface PrintTemplateSaveBody {
  name: string;
  title?: string | null;
  config?: PrintTemplateConfig | null;
  /** 0/1 (default 1 server-side). */
  enable?: number;
  /** 绑定的检查类型 (dict-1024 modality VALUE; null/absent = 通用). */
  modality?: string | null;
}

/** GET /setting/print-templates - the live templates, id order. */
export function listPrintTemplates(): Promise<PrintTemplateVO[]> {
  return apiRequest<PrintTemplateVO[]>('/setting/print-templates', { method: 'GET' });
}

/** GET /setting/print-templates/{id} - row + binding + full config. */
export function getPrintTemplate(id: number): Promise<PrintTemplateVO> {
  return apiRequest<PrintTemplateVO>(`/setting/print-templates/${id}`, { method: 'GET' });
}

/** POST /setting/print-templates - creates; returns the new id. */
export function savePrintTemplate(body: PrintTemplateSaveBody): Promise<number> {
  return apiRequest<number>('/setting/print-templates', { method: 'POST', body });
}

/** PUT /setting/print-templates/{id} - full-replace (name/title/config/enable/modality). */
export function updatePrintTemplate(id: number, body: PrintTemplateSaveBody): Promise<boolean> {
  return apiRequest<boolean>(`/setting/print-templates/${id}`, { method: 'PUT', body });
}

/** DELETE /setting/print-templates/{id} - soft delete (the modality slot frees). */
export function deletePrintTemplate(id: number): Promise<boolean> {
  return apiRequest<boolean>(`/setting/print-templates/${id}`, { method: 'DELETE' });
}

/** GET /setting/print-templates/renderer - the self-contained renderer asset (raw text/html). */
export function rendererAsset(): Promise<string> {
  return apiRawText('/setting/print-templates/renderer');
}
