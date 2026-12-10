import {
  Button,
  Drawer,
  Input,
  InputNumber,
  Popconfirm,
  Select,
  Slider,
  Switch,
  Tag,
  Upload,
  message,
  theme,
} from 'antd'
import { HolderOutlined } from '@ant-design/icons'
import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import type { CSSProperties, DragEvent, ReactNode } from 'react'
import {
  deletePrintTemplate,
  getPrintTemplate,
  listPrintTemplates,
  savePrintTemplate,
  updatePrintTemplate,
} from '@/api/print-template'
import type { PrintStripFlowEntry, PrintTemplateConfig, PrintTemplateVO } from '@/api/print-template'
import { ApiError } from '@/api/client'
import { MODALITY_DICT_ID } from '@/utils/dict-items'
import { useDictItems } from '@/hooks/use-dict-items'
import { usePerm } from '@/utils/perm'
import { cachedPrintRenderer, loadPrintRenderer } from '@/utils/renderer-asset'
import {
  ConsoleAction,
  ConsoleAddButton,
  ConsoleFormHint,
  ConsolePage,
  ConsolePanel,
  ConsoleQueryButton,
  ConsoleStationColumn,
  ConsoleStationTable,
  ConsoleToolRow,
} from '@/pages/system/console-shell'

/**
 * 打印模板 page (report-print-template batch 5 tasks 5.2-5.5; spec delta
 * `web-system-console` § Print Template Settings Page; V65 re-anchor - user
 * ruling 2026-12-09). The management page is KNOBS ONLY (design D3 - no
 * free-form canvas): the list rides the standard console chrome (the
 * ConsoleToolRow carries the 模板名称 keyword filter + ConsoleQueryButton with
 * the trailing ConsoleAddButton 新增模板), the list columns 名称/标题/类型/启用/
 * 创建人 创建时间/ops 编辑/删除-danger (an UNBOUND row's 类型 reads 通用 - it IS
 * the fallback), the 1080px configurator drawer carries the
 * prototype's groups (基础 → 页眉页脚 → 各区显隐与字号 + 字段流子面板 → 贴图)
 * with the LIVE A4 preview pane driven by the BACKEND renderer asset (GET
 * renderer, cached) fed via postMessage `lumen:print-data` — the page never
 * re-implements pagination (the wrapper height tracks the renderer's real page
 * count so continuation pages show); 基础 also carries the 检查类型 binding row
 * (SINGLE-select over the dict-1024 modality VALUE tokens US/CT/… - V68; 保存
 * the full-replace bindings PUT, conflicts surface verbatim and keep the editor
 * open; every template binds - the unbound row IS the 通用 fallback).
 * Empty values render BLANK (没有数据不要显示).
 */

/** The fixed patient-strip field set - mirrors the renderer's FIELD_LABELS. */
const FIELD_LABELS: Record<string, string> = {
  name: '姓名',
  genderAge: '性别年龄',
  imgno: '影像号',
  accno: '检查号',
  cardno: '就诊卡号',
  admissionBed: '住院号/床号',
  refunit: '申请科室',
  dept: '科室',
  reportTime: '报告时间',
  examTime: '检查时间',
  room: '检查室',
  device: '设备',
  applydoc: '申请医生',
  diag: '临床诊断',
  examitem: '检查项目',
}

/** The built-in knob defaults - mirrors the V64 seed config (the renderer's
 * defensive defaults agree; the page needs concrete values for its controls). */
const DEFAULT_PAGE = { margins: [10, 10, 10, 10] }
const DEFAULT_HEADER = { title: '超声检查报告单', titleAlign: 'center' as const, titleFontSize: 20, titleWeight: 400, hospitalName: '', hospitalFontSize: 11, hospitalWeight: 700, hospitalAlign: 'center' as const, logo: '', qr: true, qrNote: '', qrNoteFontSize: 9 }

/** The font-weight select options (常规/加粗 - the hospital name and the title). */
const WEIGHT_OPTIONS = [
  { label: '常规', value: 400 },
  { label: '加粗', value: 700 },
]
const DEFAULT_SECTIONS = { strip: true, imgs: true, measure: true, finding: true, impression: true, crit: true, sign: true, condensed: true, condensedExamitem: true, findingLabel: '', impressionLabel: '' }
const DEFAULT_STRIP = {
  fontSize: 14,
  align: 'left' as const,
  columns: 3,
  headFields: [
    { key: 'refunit', show: true },
    { key: 'accno', show: true },
  ] as PrintStripFlowEntry[],
  tailFields: [
    { key: 'examitem', show: true },
  ] as PrintStripFlowEntry[],
  fields: [
    { key: 'name', show: true },
    { key: 'genderAge', show: true },
    { key: 'imgno', show: true },
    { break: true as const },
    { key: 'room', show: true },
    { key: 'device', show: true },
    { key: 'applydoc', show: true },
    { key: 'diag', show: true },
  ] as PrintStripFlowEntry[],
}
const DEFAULT_IMAGE = { singleWidthPct: 60, perRow: 4, align: 'center' as const }
const DEFAULT_MEASURE = { groupCount: 2 }
const DEFAULT_SIGN_ENTRIES = [
  { key: 'reportDoctor', show: true },
  { key: 'recordDoctor', show: true },
  { key: 'reportTime', show: true },
] as PrintStripFlowEntry[]

/** The 签名条 candidates (mirrors the renderer's SIGN_FIELD_LABELS; the doctor
 * keys render the name AND the signature image together). */
const SIGN_FIELD_LABELS: Record<string, string> = {
  reportDoctor: '报告医生',
  recordDoctor: '记录医生',
  examDoctor: '检查医生',
  auditDoctor: '审核医生',
  reportTime: '报告时间',
  examTime: '检查时间',
  auditTime: '审核时间',
}
const DEFAULT_FONTS = { imgs: 14, measure: 13, finding: 14, impression: 14, sign: 13, findingAlign: 'left' as const, impressionAlign: 'left' as const, findingMinHeight: 0, condensed: 12 }
const DEFAULT_FOOTER = { note: '本报告仅作临床参考', note2: '' }

const DEFAULT_CONFIG: PrintTemplateConfig = {
  version: 1,
  page: DEFAULT_PAGE,
  header: DEFAULT_HEADER,
  sections: DEFAULT_SECTIONS,
  strip: DEFAULT_STRIP,
  image: DEFAULT_IMAGE,
  measure: DEFAULT_MEASURE,
  fonts: DEFAULT_FONTS,
  sign: { fields: DEFAULT_SIGN_ENTRIES },
  footer: DEFAULT_FOOTER,
}

/** The prototype's per-knob font-size ladders (the pipeline clamps 9-24 anyway).
 * The 各区显隐与字号 rows ride ONE 13-20 run (user ruling 2026-12-09); 贴图区 and
 * 续页精简 keep their own narrow ladders. */
const FONT_LADDERS = {
  strip: [13, 14, 15, 16, 17, 18, 19, 20],
  imgs: [12, 13, 14],
  measure: [13, 14, 15, 16, 17, 18, 19, 20],
  finding: [13, 14, 15, 16, 17, 18, 19, 20],
  impression: [13, 14, 15, 16, 17, 18, 19, 20],
  sign: [13, 14, 15, 16, 17, 18, 19, 20],
  condensed: [11, 12, 13, 14, 16],
} as const

const ALIGN_OPTIONS = [
  { label: '居左', value: 'left' },
  { label: '居中', value: 'center' },
  { label: '居右', value: 'right' },
]

/** The head zone line's alignment adds 两端 (the built-in spread of
 * 申请科室|检查号 - the renderer's absent-knob default). */
const HEAD_ALIGN_OPTIONS = [...ALIGN_OPTIONS, { label: '两端', value: 'between' }]

const GROUP_COUNT_OPTIONS = [
  { label: '1 组', value: 1 },
  { label: '2 组', value: 2 },
  { label: '3 组', value: 3 },
]

/** The QR caption's font-size ladder (the pipeline clamps 6-14 anyway). */
const QR_NOTE_SIZES = [7, 8, 9, 10, 11, 12]

/** The hospital-name's font-size ladder (the pipeline clamps 9-48 anyway). */
const HOSPITAL_SIZES = [11, 13, 16, 18, 20, 24, 28, 32, 40, 48]

/** The report-title's font-size ladder (the pipeline clamps 9-32 anyway). */
const TITLE_SIZES = [16, 18, 20, 22, 24, 28]

/** The hospital-logo upload cap (base64 rides the config jsonb + its GIN index). */
const LOGO_MAX_BYTES = 1024 * 1024

/** Tiny inline gray SVG - the sample report's image entries (real data URIs,
 * never the renderer's empty-cell fallback). */
const SAMPLE_IMAGE_URI =
  "data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='320' height='240'%3E%3Crect width='100%25' height='100%25' fill='%23d9d9d9'/%3E%3C/svg%3E"

/** The configurator's sample findings: deliberately LONG so the preview always
 * paginates into TWO pages - the 续页 style (condensed header + 精简行) has to be
 * visible while tuning (user ruling 2026-12-09). */
const SAMPLE_FINDINGS =
  '肝形态大小正常，实质回声均匀，胆壁光滑，腔内未见明确结石回声。'
  + '肝脏实质回声均匀，未见明确占位性病变，肝内胆管未见扩张。'.repeat(24)
  + '双肾形态大小正常，皮髓质分界清晰，集合系统未见分离，膀胱充盈可，壁光滑，腔内未见明确异常回声。'

/** The configurator's sample report - the prototype's demo data (张三, 心腔/肝胆
 * sections, 6 images). The renderer payload shape (print-shell.html contract). */
const SAMPLE_REPORT = {
  patientStrip: {
    name: '张三', gender: '男', age: '45岁', imgno: 'IMG20261208001', accno: 'EXAM20261208001',
    refunit: '内科', cardno: 'CK20260001', admissionNumber: 'ZY20260012', bedNumber: '床3',
    dept: '超声科', reportTime: '2026-12-08 10:30:00', examTime: '2026-12-08 09:40:00',
    room: 'US-02', device: 'A60', applydoc: '李医生', diag: '腹痛待查',
    examitem: '腹部常规（肝胆胰脾肾）',
  },
  content: {
    sections: [
      {
        name: '心腔',
        measures: [
          { name: 'LAD', value: '41', normal: '23-35', unit: 'mm', overRange: true, direction: 'high' },
          { name: 'RAD', value: '18', normal: '12-24', unit: 'mm' },
          { name: 'IVS', value: '9', normal: '7-11', unit: 'mm' },
          { name: 'LVPW', value: '9', normal: '7-11', unit: 'mm' },
          { name: 'EF', value: '62', normal: '50-70', unit: '%' },
          { name: 'FS', value: '31', normal: '25-45', unit: '%' },
        ],
      },
      {
        name: '肝胆',
        measures: [
          { name: '肝右叶', value: '112', normal: '100-130', unit: 'mm' },
          { name: '肝左叶', value: '58', normal: '40-70', unit: 'mm' },
          { name: '胆囊', value: '64', normal: '<90', unit: 'mm' },
          { name: '脾厚', value: '18', normal: '20-40', unit: 'mm', overRange: true, direction: 'low' },
          { name: '门静脉', value: '16', normal: '<13', unit: 'mm', overRange: true, direction: 'high' },
        ],
      },
    ],
    findings: SAMPLE_FINDINGS,
    impression: '1. 肝胆胰脾肾未见明显异常；2. 门静脉主干内径增宽，建议结合临床随访复查；3. 建议必要时进一步检查。',
  },
  images: Array.from({ length: 6 }, () => ({ dataUri: SAMPLE_IMAGE_URI })),
  sketch: { dataUri: SAMPLE_IMAGE_URI },
  critical: '危急值：门静脉主干内径 16mm（＞13mm）—— 已上报临床 2026-12-08 10:12',
  /* the sample mirrors the payload's KEY SHAPE; the cells the real payload
     leaves null until their domain lands (检查医生/审核医生/审核时间) ride demo
     values here ONLY so the configurator can preview their rendering */
  signing: {
    reportDoctor: '王医生', reportDoctorSig: SAMPLE_IMAGE_URI, recordDoctor: '王医生',
    examDoctor: '陈医生', examDoctorSig: SAMPLE_IMAGE_URI, auditDoctor: '周医生',
    reportTime: '2026-12-08 10:30:00', examTime: '2026-12-08 09:40:00',
    auditTime: '2026-12-08 11:02:00',
  },
  /* the real payload's Date fields serialize with seconds (lumen-us global
     jackson yyyy-MM-dd HH:mm:ss) - the sample mirrors that shape */
  printTime: '2026-12-08 11:00:00',
}

const PREVIEW_SCALE = 0.58

function isBreakEntry(entry: PrintStripFlowEntry): entry is { break: true } {
  return (entry as { break?: boolean }).break === true
}

/** Stored flows predate later fixed-set additions and may carry RETIRED keys
 * (accno/refunit/examitem moved to the fixed head/tail lines): unknown field
 * keys drop out, missing known keys ride the end as HIDDEN entries - never
 * auto-show (an untouched template's print output must not change). */
function withMissingStripFields(fields: PrintStripFlowEntry[], claimed: Set<string>): PrintStripFlowEntry[] {
  const known = (e: PrintStripFlowEntry) => !('key' in e) || e.key in FIELD_LABELS
  const cleaned = fields.filter(known)
  const present = new Set(cleaned.map((e) => ('key' in e ? e.key : '')))
  const missing = Object.keys(FIELD_LABELS).filter((k) => !present.has(k) && !claimed.has(k))
  return missing.length ? [...cleaned, ...missing.map((k) => ({ key: k, show: false }))] : cleaned
}

/** A zone flow falls back to its default when absent/emptied; unknown keys drop. */
function withZoneFields(list: PrintStripFlowEntry[] | undefined, def: PrintStripFlowEntry[]): PrintStripFlowEntry[] {
  const cleaned = (list ?? []).filter((e) => !('key' in e) || e.key in FIELD_LABELS)
  return cleaned.length ? cleaned : def
}

/** The sign zone always shows ALL candidates - entries missing from the stored
 * flow ride the end as show:false dashed chips (the strip grid's hidden-entry
 * grammar), so every candidate is reachable by its chip switch. */
function withMissingSignFields(fields?: PrintStripFlowEntry[]): PrintStripFlowEntry[] {
  const stored = fields?.length ? fields : DEFAULT_SIGN_ENTRIES
  const present = new Set(stored.map((e) => ('key' in e ? e.key : '')))
  const missing = Object.keys(SIGN_FIELD_LABELS).filter((k) => !present.has(k))
  return [...stored, ...missing.map((k) => ({ key: k, show: false }))]
}

/** Fills missing knobs from the defaults so every control renders a concrete
 * value (the renderer degrades per-knob too; unknown top-level keys survive). */
function withDefaults(config: PrintTemplateConfig | null): PrintTemplateConfig {
  const c = config ?? {}
  return {
    ...DEFAULT_CONFIG,
    ...c,
    page: { ...DEFAULT_PAGE, ...c.page },
    header: { ...DEFAULT_HEADER, ...c.header },
    sections: { ...DEFAULT_SECTIONS, ...c.sections },
    strip: (() => {
      const head = withZoneFields(c.strip?.headFields, DEFAULT_STRIP.headFields)
      const tail = withZoneFields(c.strip?.tailFields, DEFAULT_STRIP.tailFields)
      const claimed = new Set([...head, ...tail].map((e) => ('key' in e ? e.key : '')))
      const grid = withMissingStripFields(
        (c.strip?.fields?.length ? c.strip.fields : DEFAULT_STRIP.fields).filter((e) => !('key' in e) || !claimed.has(e.key)),
        claimed,
      )
      return { ...DEFAULT_STRIP, ...c.strip, headFields: head, tailFields: tail, fields: grid }
    })(),
    image: { ...DEFAULT_IMAGE, ...c.image },
    measure: { ...DEFAULT_MEASURE, ...c.measure },
    fonts: { ...DEFAULT_FONTS, ...c.fonts },
    sign: { fields: c.sign?.fields?.length ? c.sign.fields : DEFAULT_SIGN_ENTRIES },
    footer: { ...DEFAULT_FOOTER, ...c.footer },
  }
}

function GroupCap({ token, children }: { token: ReturnType<typeof theme.useToken>['token']; children: ReactNode }) {
  return (
    <div style={{ display: 'flex', alignItems: 'center', gap: 6, fontSize: token.fontSizeSM, fontWeight: 600, padding: '8px 0 2px' }}>
      <span style={{ width: 3, height: 12, background: token.colorPrimary, borderRadius: 2 }} />
      {children}
    </div>
  )
}

function FRow({
  token, label, top, children,
}: {
  token: ReturnType<typeof theme.useToken>['token']
  label: string
  top?: boolean
  children: ReactNode
}) {
  if (top) {
    return (
      <div style={{ borderBottom: `1px solid ${token.colorSplit}`, padding: '6px 0 10px' }}>
        <span style={{ fontSize: token.fontSize, color: token.colorTextSecondary }}>{label}</span>
        <div style={{ marginTop: 6, minWidth: 0 }}>{children}</div>
      </div>
    )
  }
  return (
    <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', minHeight: 38, gap: 12, borderBottom: `1px solid ${token.colorSplit}` }}>
      <span style={{ fontSize: token.fontSize, color: token.colorTextSecondary, flexShrink: 0 }}>{label}</span>
      <span style={{ display: 'flex', alignItems: 'center', gap: 8, minWidth: 0 }}>{children}</span>
    </div>
  )
}

/**
 * The 检查单信息 field-flow sub-panel (prototype JS verbatim semantics): drag
 * reordering via the container's dragstart/drop (DataTransfer is jsdom-hostile
 * to nothing here - handlers read the closest [data-flow-i]), mini switches for
 * per-field visibility, hover ⏎ inserts a break after the chip, break bars
 * click-remove.
 */
type FlowZone = 'head' | 'grid' | 'tail' | 'sign'

const ZONE_ARIA: Record<FlowZone, string> = { head: '头部字段行', grid: '字段与换行', tail: '尾部字段行', sign: '签名条字段' }
const ZONE_CAPTION: Record<FlowZone, string> = {
  head: '头部字段行',
  grid: '检查单信息',
  tail: '尾部字段行',
  sign: '签名条字段',
}

/** The strip's THREE drag zones (+ the 签名条's selectable-field zone riding the
 * same chip grammar): the head line (above the red rule), the grid (between the
 * rules - the only zone with ⏎ breaks), the tail line (below the black rule),
 * and the sign flow. Chips drag freely ACROSS zones (drop on a zone box =
 * append, drop on a chip = position) and reorder within their zone. */
function FieldFlowPanel({
  token, zones, onChange, labels = FIELD_LABELS, zonesOrder = ['head', 'grid', 'tail'],
}: {
  token: ReturnType<typeof theme.useToken>['token']
  zones: Record<FlowZone, PrintStripFlowEntry[]>
  onChange: (zone: FlowZone, next: PrintStripFlowEntry[]) => void
  /** The chips' key→label vocabulary (defaults to the strip's set; the sign
   * zone rides its own candidate labels). */
  labels?: Record<string, string>
  /** Which zones render, in order (the sign row renders only its own box). */
  zonesOrder?: FlowZone[]
}) {
  const drag = useRef<{ zone: FlowZone; index: number } | null>(null)

  const toggleField = (zone: FlowZone, i: number) => {
    const entry = zones[zone][i]
    if (isBreakEntry(entry)) return
    onChange(zone, zones[zone].map((x, xi) => (xi === i ? { key: entry.key, show: !(entry.show !== false) } : x)))
  }
  const addBreak = (i: number) => {
    const next = [...zones.grid]
    next.splice(i + 1, 0, { break: true })
    onChange('grid', next)
  }
  const removeBreak = (i: number) => onChange('grid', zones.grid.filter((_, xi) => xi !== i))
  const onDragStart = (e: DragEvent) => {
    const chip = (e.target as HTMLElement).closest('[data-flow-i]') as HTMLElement | null
    const zoneEl = (e.target as HTMLElement).closest('[data-zone]') as HTMLElement | null
    if (!chip || !zoneEl) return
    drag.current = { zone: zoneEl.dataset.zone as FlowZone, index: Number(chip.dataset.flowI) }
    e.dataTransfer?.setData('text/plain', String(drag.current.index))
  }
  const zoneProps = (zone: FlowZone) => ({
    'data-zone': zone,
    onDragStart,
    onDragOver: (e: DragEvent) => e.preventDefault(),
    onDrop: (e: DragEvent) => {
      e.preventDefault()
      const d = drag.current
      if (!d) return
      const chip = (e.target as HTMLElement).closest('[data-flow-i]') as HTMLElement | null
      if (d.zone === zone) {
        if (!chip) { drag.current = null; return }
        const target = Number(chip.dataset.flowI)
        if (target !== d.index) {
          const next = [...zones[zone]]
          const [moved] = next.splice(d.index, 1)
          next.splice(target, 0, moved)
          onChange(zone, next)
        }
      } else {
        // cross-zone move: before the hovered chip, or appended to the zone
        const entries = [...zones[d.zone]]
        const [moved] = entries.splice(d.index, 1)
        const list = [...zones[zone]]
        if (chip) list.splice(Number(chip.dataset.flowI), 0, moved)
        else list.push(moved)
        onChange(d.zone, entries)
        onChange(zone, list)
      }
      drag.current = null
    },
    onDragEnd: () => { drag.current = null },
  })

  const chipStyle = (visible: boolean): CSSProperties => ({
    display: 'flex', alignItems: 'center', gap: 5,
    background: visible ? token.colorBgContainer : 'transparent',
    border: `1px ${visible ? 'solid' : 'dashed'} ${token.colorBorder}`,
    borderRadius: token.borderRadiusSM, padding: '4px 9px',
    ...(visible ? {} : { opacity: 0.45 }),
  })

  const chip = (entry: PrintStripFlowEntry, i: number, zone: FlowZone): ReactNode => {
    if (isBreakEntry(entry)) {
      return (
        <div
          key={`br-${i}`}
          role="button"
          aria-label="移除换行"
          onClick={() => removeBreak(i)}
          style={{ flexBasis: '100%', display: 'flex', alignItems: 'center', gap: 8, height: 20, cursor: 'pointer', color: token.colorTextTertiary, fontSize: token.fontSizeSM, userSelect: 'none' }}
        >
          <span style={{ flex: 1, borderTop: `1px dashed ${token.colorPrimaryBorder}` }} />
          ⏎ 换行（点击移除）
          <span style={{ flex: 1, borderTop: `1px dashed ${token.colorPrimaryBorder}` }} />
        </div>
      )
    }
    const label = labels[entry.key] ?? entry.key
    return (
      <span key={`${entry.key}-${i}`} className="ptf-item" data-flow-i={i} draggable style={chipStyle(entry.show !== false)}>
        <HolderOutlined style={{ color: token.colorTextQuaternary, cursor: 'grab', flexShrink: 0 }} />
        <span style={{ fontSize: token.fontSizeSM }}>{label}</span>
        <Switch size="small" aria-label={`显示${label}`} checked={entry.show !== false} onChange={() => toggleField(zone, i)} />
        {zone === 'grid' && (
          <>
            <span
              className="ptf-mv"
              role="button"
              aria-label="换行"
              onClick={() => addBreak(i)}
              style={{ color: token.colorTextQuaternary, cursor: 'pointer', fontSize: token.fontSizeSM, width: 16, textAlign: 'center', flexShrink: 0, userSelect: 'none' }}
            >
              ⏎
            </span>
          </>
        )}
      </span>
    )
  }

  const zoneBoxStyle: CSSProperties = {
    border: `1px solid ${token.colorBorder}`, borderRadius: token.borderRadius,
    padding: '8px 10px', background: token.colorFillQuaternary,
  }

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 6, flex: 1, minWidth: 0 }}>
      {/* hover-only ⏎ affordance needs a stylesheet - inline styles cannot :hover */}
      <style>{'.ptf-item .ptf-mv{opacity:0}.ptf-item:hover .ptf-mv{opacity:1}'}</style>
      {zonesOrder.map((zone) => (
        <div key={zone} {...zoneProps(zone)} aria-label={ZONE_ARIA[zone]} style={zoneBoxStyle}>
          <div style={{ fontSize: token.fontSizeSM, color: token.colorTextTertiary, marginBottom: 4 }}>{ZONE_CAPTION[zone]}</div>
          {/* content-sized chips pack tight in a wrapped row; break bars span full width */}
          <div style={{ display: 'flex', flexWrap: 'wrap', alignItems: 'center', gap: 6 }}>
            {zones[zone].map((entry, i) => chip(entry, i, zone))}
          </div>
        </div>
      ))}
    </div>
  )
}

export default function PrintTemplatePage() {
  const { token } = theme.useToken()
  const hasPerm = usePerm()
  const [messageApi, contextHolder] = message.useMessage()

  const canUpdate = hasPerm('setting:printTemp:update')
  const canSave = hasPerm('setting:printTemp:save')
  const canBind = hasPerm('setting:printTemp:bind')
  const canDelete = hasPerm('setting:printTemp:delete')

  const [rows, setRows] = useState<PrintTemplateVO[]>([])
  const [loading, setLoading] = useState(false)
  // The tool-row keyword filter (the house list idiom - draft commits on
  // 查询/Enter): client-side prune over the loaded rows (the list endpoint
  // carries no filter param), matching the template name OR the report title.
  const [nameDraft, setNameDraft] = useState('')
  const [nameFilter, setNameFilter] = useState('')

  const [cfgDrawerOpen, setCfgDrawerOpen] = useState(false)
  const [editing, setEditing] = useState<PrintTemplateVO | null>(null)
  const [cfgName, setCfgName] = useState('')
  const [cfgEnable, setCfgEnable] = useState(true)
  const [cfg, setCfg] = useState<PrintTemplateConfig>(DEFAULT_CONFIG)
  const [cfgModality, setCfgModality] = useState<string | null>(null)
  const [cfgSaving, setCfgSaving] = useState(false)

  const [rendererHtml, setRendererHtml] = useState<string | null>(cachedPrintRenderer())
  const [previewH, setPreviewH] = useState(1123)
  const frameRef = useRef<HTMLIFrameElement | null>(null)
  const postTimer = useRef<number | null>(null)

  const modalityOpts = useDictItems([MODALITY_DICT_ID], messageApi)[MODALITY_DICT_ID]

  const reload = useCallback(async () => {
    setLoading(true)
    try {
      setRows(await listPrintTemplates())
    } catch (error) {
      messageApi.error(error instanceof ApiError ? error.msg : '打印模板列表加载失败')
    } finally {
      setLoading(false)
    }
  }, [messageApi])

  useEffect(() => {
    void reload()
  }, [reload])

  // The 检查类型 options are the dict-1024 modality VALUE tokens (US / CT / …,
  // the ExamItemRef.modality shape the resolution anchors on - V65 re-anchor).
  const typeOptions = useMemo(
    () =>
      modalityOpts
        .filter((opt) => opt.value != null && opt.value !== '')
        .map((opt) => ({ label: opt.value as string, value: opt.value as string })),
    [modalityOpts],
  )

  // ===================== configurator drawer =====================

  const openConfigAdd = () => {
    setEditing(null)
    setCfgName('')
    setCfgEnable(true)
    setCfg(withDefaults(null))
    setCfgModality(null)
    setCfgDrawerOpen(true)
  }

  const openConfigEdit = async (row: PrintTemplateVO) => {
    try {
      const detail = await getPrintTemplate(row.id)
      setEditing(detail)
      setCfgName(detail.name)
      setCfgEnable(detail.enable === 1)
      setCfg(withDefaults(detail.config))
      setCfgModality(detail.modality ?? row.modality ?? null)
      setCfgDrawerOpen(true)
    } catch (error) {
      messageApi.error(error instanceof ApiError ? error.msg : '打印模板详情加载失败')
    }
  }

  const patch = (section: keyof PrintTemplateConfig, value: unknown) =>
    setCfg((prev) => ({ ...prev, [section]: { ...(prev[section] as object), ...(value as object) } }))

  const patchMargin = (index: number, value: number | null) =>
    setCfg((prev) => {
      const margins = [...(prev.page?.margins ?? DEFAULT_PAGE.margins)]
      margins[index] = value ?? 0
      return { ...prev, page: { ...prev.page, margins } }
    })

  const saveConfig = async () => {
    if (!cfgName.trim()) {
      messageApi.error('模板名称不能为空')
      return
    }
    setCfgSaving(true)
    try {
      // V68 single-select: the modality rides the save/update body; a backend
      // conflict (another live template holds the type) surfaces verbatim.
      const body = { name: cfgName.trim(), title: cfg.header?.title ?? null, config: cfg, enable: cfgEnable ? 1 : 0, modality: cfgModality }
      if (editing) {
        await updatePrintTemplate(editing.id, body)
        messageApi.success('修改成功')
      } else {
        await savePrintTemplate(body)
        messageApi.success('添加成功')
      }
      setCfgDrawerOpen(false)
      await reload()
    } catch (error) {
      messageApi.error(error instanceof ApiError ? error.msg : '保存失败')
    } finally {
      setCfgSaving(false)
    }
  }

  // The renderer asset loads once (the shared session cache) when the drawer
  // first opens.
  useEffect(() => {
    if (!cfgDrawerOpen || rendererHtml) return
    void loadPrintRenderer()
      .then(setRendererHtml)
      .catch((error: unknown) => messageApi.error(error instanceof ApiError ? error.msg : '打印渲染器加载失败'))
  }, [cfgDrawerOpen, rendererHtml, messageApi])

  const postPreview = useCallback((payload: PrintTemplateConfig) => {
    const frame = frameRef.current
    // Preview-only sheet chrome (paper border + gaps so pagination READS as
    // pages): injected into the same-origin iframe head once - the print/PDF
    // path renders the SAME document WITHOUT this stylesheet.
    const doc = frame?.contentDocument
    if (doc && !doc.getElementById('lumen-preview-chrome')) {
      const style = doc.createElement('style')
      style.id = 'lumen-preview-chrome'
      style.textContent =
        '.pp-page{border:1px solid ' + token.colorBorder
        + ';box-shadow:' + token.boxShadowSecondary + ';margin-bottom:12px!important}'
        + '.pp-page:last-child{margin-bottom:0!important}'
      doc.head?.appendChild(style)
    }
    frame?.contentWindow?.postMessage({ type: 'lumen:print-data', config: payload, report: SAMPLE_REPORT }, '*')
    // The renderer paginates synchronously; re-measure so the wrapper matches
    // the real page count (a fixed height clips the continuation pages).
    window.setTimeout(() => {
      const doc2 = frameRef.current?.contentDocument
      const h = Math.max(doc2?.documentElement?.scrollHeight ?? 0, doc2?.body?.scrollHeight ?? 0)
      if (h > 0) setPreviewH(h)
    }, 60)
  }, [])

  // Debounced re-post on every knob change (~150ms; the renderer re-paginates).
  useEffect(() => {
    if (!cfgDrawerOpen) return
    if (postTimer.current !== null) window.clearTimeout(postTimer.current)
    postTimer.current = window.setTimeout(() => postPreview(cfg), 150)
    return () => {
      if (postTimer.current !== null) window.clearTimeout(postTimer.current)
    }
  }, [cfg, cfgDrawerOpen, postPreview])

  // ===================== list-side actions =====================

  // 启用 rides the full-replace update - the list row carries no config, so the
  // detail is read first (the update request replaces config verbatim).
  const toggleEnable = async (row: PrintTemplateVO, checked: boolean) => {
    try {
      const detail = await getPrintTemplate(row.id)
      await updatePrintTemplate(row.id, { name: detail.name, title: detail.title, config: detail.config, enable: checked ? 1 : 0 })
      await reload()
    } catch (error) {
      messageApi.error(error instanceof ApiError ? error.msg : '修改失败')
    }
  }

  const removeTemplate = async (row: PrintTemplateVO) => {
    try {
      await deletePrintTemplate(row.id)
      messageApi.success('删除成功')
      await reload()
    } catch (error) {
      messageApi.error(error instanceof ApiError ? error.msg : '删除失败')
    }
  }

  // Proactive conflict feedback (rows carry every template's binding): a
  // selected modality already held by ANOTHER template banners before the save
  // is even attempted (the V68 one-template-per-modality rule).
  const typeConflicts = useCallback(
    (selected: string | null, selfId: number | null): string[] => {
      if (!selected) return []
      const holder = rows.find((t) => t.id !== selfId && t.modality === selected)
      return holder
        ? [`检查类型 ${selected} 已绑定至「${holder.name}」——若保留选择，保存将被拒绝`]
        : []
    },
    [rows],
  )

  // ===================== list columns =====================

  const runQuery = () => setNameFilter(nameDraft)
  // The uniform image width rides the per-row share: the slider's ceiling adapts
  // so the knob never sits in a dead zone (the renderer caps at 100/perRow anyway).
  const imgRowMax = Math.max(10, Math.floor(100 / (cfg.image?.perRow ?? 4)))
  const imgW = Math.min(cfg.image?.singleWidthPct ?? 60, imgRowMax)
  const visibleRows = useMemo(
    () =>
      nameFilter
        ? rows.filter((row) => row.name.includes(nameFilter) || (row.title ?? '').includes(nameFilter))
        : rows,
    [rows, nameFilter],
  )

  // The 类型 cell: an UNBOUND row reads 通用 (it IS the fallback for every
  // unbound modality); bound rows carry their modality tag.
  const renderTypes = (row: PrintTemplateVO) =>
    row.modality ? <Tag color="blue">{row.modality}</Tag> : <Tag color="blue">通用</Tag>

  const columns: ConsoleStationColumn<PrintTemplateVO>[] = [
    { key: 'name', title: '名称', width: 200, render: (row) => row.name },
    { key: 'title', title: '标题', width: 180, ink: 'secondary', render: (row) => row.title ?? '' },
    { key: 'types', title: '类型', width: 160, nowrap: false, align: 'center', render: renderTypes },
    {
      key: 'enable',
      title: '启用',
      width: 80,
      align: 'center',
      render: (row) => (
        <Switch size="small" aria-label={`启用${row.name}`} checked={row.enable === 1} disabled={!canUpdate} onChange={(checked) => void toggleEnable(row, checked)} />
      ),
    },
    {
      // The audit cell stacks UID / time (the roles-page idiom; 没有数据不要
      // 显示 - a null creator renders NO first line).
      key: 'audit',
      title: '创建人 / 创建时间',
      width: 170,
      render: (row) => (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 2, minWidth: 0 }}>
          {row.createBy !== null && row.createBy !== undefined && (
            <span style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
              {`UID ${row.createBy}`}
            </span>
          )}
          <span
            style={{
              fontSize: token.fontSizeSM,
              lineHeight: '18px',
              color: token.colorTextTertiary,
              fontVariantNumeric: 'tabular-nums',
            }}
          >
            {row.createTime ?? ''}
          </span>
        </div>
      ),
    },
  ]

  return (
    <ConsolePage>
      {contextHolder}
      <ConsolePanel>
        <ConsoleToolRow
          trailing={canSave && <ConsoleAddButton label="新增模板" onClick={openConfigAdd} />}
        >
          <Input
            allowClear
            style={{ width: 220 }}
            placeholder="模板名称"
            aria-label="模板名称模糊查询"
            value={nameDraft}
            onChange={(event) => setNameDraft(event.target.value)}
            onPressEnter={runQuery}
          />
          <ConsoleQueryButton onClick={runQuery} />
        </ConsoleToolRow>
        <ConsoleStationTable<PrintTemplateVO>
          rowKey={(row) => row.id}
          loading={loading}
          columns={columns}
          dataSource={visibleRows}
          onRefresh={() => void reload()}
          actions={{
            width: 140,
            render: (row) => (
              <>
                {canUpdate && <ConsoleAction label="编辑" onClick={() => void openConfigEdit(row)} />}
                {canDelete && (
                  <Popconfirm title={`确定删除打印模板“${row.name}”？`} onConfirm={() => void removeTemplate(row)}>
                    <ConsoleAction label="删除" icon="remove" danger onClick={() => undefined} />
                  </Popconfirm>
                )}
              </>
            ),
          }}
        />
      </ConsolePanel>

      {/* 配置抽屉 (1080px): the prototype's two-pane body - knobs left, the live
          renderer-driven A4 preview right; 关钮右上. */}
      <Drawer
        title={editing ? `编辑模板 · ${editing.name}` : '新建模板'}
        width={1080}
        open={cfgDrawerOpen}
        onClose={() => setCfgDrawerOpen(false)}
        closable={{ placement: 'end' }}
        maskClosable={false}
        destroyOnClose
        footer={
          <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
            <Button onClick={() => setCfgDrawerOpen(false)}>取消</Button>
            <Button type="primary" loading={cfgSaving} onClick={() => void saveConfig()}>
              保存
            </Button>
          </div>
        }
        styles={{ body: { display: 'flex', flexDirection: 'column', padding: 0 } }}
      >
        <div style={{ flex: 1, minHeight: 0, display: 'flex' }}>
          <div style={{ flex: 1.1, minWidth: 0, overflowY: 'auto', padding: '6px 22px 16px', borderRight: `1px solid ${token.colorSplit}` }}>
            <GroupCap token={token}>基础</GroupCap>
            <div style={{ borderBottom: `1px solid ${token.colorSplit}` }}>
              <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', minHeight: 38, gap: 12 }}>
                <span style={{ fontSize: token.fontSize, color: token.colorTextSecondary, flexShrink: 0 }}>模板名称</span>
                <Input aria-label="模板名称" style={{ width: 300 }} maxLength={128} value={cfgName} onChange={(e) => setCfgName(e.target.value)} />
              </div>
              <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', minHeight: 38, gap: 12 }}>
                <span style={{ fontSize: token.fontSize, color: token.colorTextSecondary }}>启用</span>
                <Switch aria-label="启用" checked={cfgEnable} onChange={setCfgEnable} />
              </div>
            </div>
            <FRow token={token} label="检查类型">
              <Select
                aria-label="检查类型绑定"
                allowClear
                placeholder="选择检查类型（空 = 通用兜底）"
                style={{ width: 300 }}
                value={cfgModality}
                disabled={!canBind}
                onChange={(value) => setCfgModality(value ?? null)}
                options={typeOptions}
              />
            </FRow>
            {typeConflicts(cfgModality, editing?.id ?? null).map((text) => (
              <ConsoleFormHint key={text} tone="error">
                {text}
              </ConsoleFormHint>
            ))}
            <FRow token={token} label="页边距 mm">
              {(['页边距左', '页边距上', '页边距右', '页边距下'] as const).map((label, i) => (
                <InputNumber
                  key={label}
                  aria-label={label}
                  min={0}
                  max={50}
                  precision={0}
                  style={{ width: 60 }}
                  value={(cfg.page?.margins ?? DEFAULT_PAGE.margins)[i]}
                  onChange={(value) => patchMargin(i, value)}
                />
              ))}
            </FRow>
            <FRow token={token} label="续页精简行">
              <Select
                aria-label="续页精简行字号"
                style={{ width: 88 }}
                value={cfg.fonts?.condensed ?? 12}
                onChange={(value) => patch('fonts', { condensed: value })}
                options={FONT_LADDERS.condensed.map((n) => ({ label: `${n}px`, value: n }))}
              />
              <Switch aria-label="续页精简行" checked={cfg.sections?.condensed !== false} onChange={(checked) => patch('sections', { condensed: checked })} />
              <span style={{ fontSize: token.fontSizeSM, color: token.colorTextTertiary }}>检查项目</span>
              <Switch aria-label="显示检查项目" checked={cfg.sections?.condensedExamitem !== false} onChange={(checked) => patch('sections', { condensedExamitem: checked })} />
            </FRow>

            <GroupCap token={token}>页眉页脚</GroupCap>
            <div style={{ borderBottom: `1px solid ${token.colorSplit}` }}>
              <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', minHeight: 38, gap: 12 }}>
                <span style={{ fontSize: token.fontSize, color: token.colorTextSecondary, flexShrink: 0 }}>医院名称</span>
                <Input aria-label="医院名称" style={{ width: 300 }} maxLength={128} value={cfg.header?.hospitalName ?? ''} onChange={(e) => patch('header', { hospitalName: e.target.value })} />
              </div>
              <div style={{ display: 'flex', gap: 8, width: 300, marginLeft: 'auto', padding: '4px 0 10px' }}>
                <Select
                  aria-label="医院名称字号"
                  style={{ flex: 1 }}
                  value={cfg.header?.hospitalFontSize ?? 11}
                  onChange={(value) => patch('header', { hospitalFontSize: value })}
                  options={HOSPITAL_SIZES.map((n) => ({ label: `${n}px`, value: n }))}
                />
                <Select
                  aria-label="医院名称粗细"
                  style={{ flex: 1 }}
                  value={cfg.header?.hospitalWeight === 400 ? 400 : 700}
                  onChange={(value) => patch('header', { hospitalWeight: value })}
                  options={WEIGHT_OPTIONS}
                />
                <Select
                  aria-label="医院名称对齐"
                  style={{ flex: 1 }}
                  value={cfg.header?.hospitalAlign ?? 'center'}
                  onChange={(value) => patch('header', { hospitalAlign: value })}
                  options={ALIGN_OPTIONS}
                />
              </div>
            </div>
            <FRow token={token} label="医院logo">
              <Upload
                accept="image/*"
                showUploadList={false}
                beforeUpload={(file) => {
                  if (file.size > LOGO_MAX_BYTES) {
                    messageApi.error('logo 图片需小于 1MB')
                    return false
                  }
                  const reader = new FileReader()
                  reader.onload = () => patch('header', { logo: String(reader.result) })
                  reader.readAsDataURL(file)
                  return false
                }}
              >
                <Button aria-label="上传医院logo">上传 logo</Button>
              </Upload>
              {cfg.header?.logo && (
                <span style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
                  <img src={cfg.header.logo} alt="医院logo" style={{ maxHeight: 28, maxWidth: 90, objectFit: 'contain' }} />
                  <a role="button" aria-label="移除医院logo" onClick={() => patch('header', { logo: '' })}>移除</a>
                </span>
              )}
            </FRow>
            <div style={{ borderBottom: `1px solid ${token.colorSplit}` }}>
              <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', minHeight: 38, gap: 12 }}>
                <span style={{ fontSize: token.fontSize, color: token.colorTextSecondary, flexShrink: 0 }}>报告标题</span>
                <Input
                  aria-label="报告标题"
                  style={{ width: 300 }}
                  maxLength={128}
                  value={cfg.header?.title ?? ''}
                  onChange={(e) => patch('header', { title: e.target.value })}
                />
              </div>
              <div style={{ display: 'flex', gap: 8, width: 300, marginLeft: 'auto', padding: '4px 0 10px' }}>
                <Select
                  aria-label="报告标题字号"
                  style={{ flex: 1 }}
                  value={cfg.header?.titleFontSize ?? 20}
                  onChange={(value) => patch('header', { titleFontSize: value })}
                  options={TITLE_SIZES.map((n) => ({ label: `${n}px`, value: n }))}
                />
                <Select
                  aria-label="报告标题粗细"
                  style={{ flex: 1 }}
                  value={cfg.header?.titleWeight === 700 ? 700 : 400}
                  onChange={(value) => patch('header', { titleWeight: value })}
                  options={WEIGHT_OPTIONS}
                />
                <Select
                  aria-label="报告标题对齐"
                  style={{ flex: 1 }}
                  value={cfg.header?.titleAlign ?? 'center'}
                  onChange={(value) => patch('header', { titleAlign: value })}
                  options={ALIGN_OPTIONS}
                />
              </div>
            </div>
            <FRow token={token} label="二维码">
              <Input
                aria-label="二维码备注"
                style={{ width: 150 }}
                maxLength={64}
                placeholder="备注文字"
                value={cfg.header?.qrNote ?? ''}
                onChange={(e) => patch('header', { qrNote: e.target.value })}
              />
              <Select
                aria-label="二维码备注字号"
                style={{ width: 88 }}
                value={cfg.header?.qrNoteFontSize ?? 9}
                onChange={(value) => patch('header', { qrNoteFontSize: value })}
                options={QR_NOTE_SIZES.map((n) => ({ label: `${n}px`, value: n }))}
              />
              <Switch aria-label="二维码" checked={cfg.header?.qr !== false} onChange={(checked) => patch('header', { qr: checked })} />
            </FRow>
            <FRow token={token} label="页脚备注">
              <Input aria-label="页脚备注" style={{ width: 300 }} maxLength={128} value={cfg.footer?.note ?? ''} onChange={(e) => patch('footer', { note: e.target.value })} />
            </FRow>
            <FRow token={token} label="页脚第二行">
              <Input aria-label="页脚第二行" style={{ width: 300 }} maxLength={128} placeholder="页脚下方居中行" value={cfg.footer?.note2 ?? ''} onChange={(e) => patch('footer', { note2: e.target.value })} />
            </FRow>

            <GroupCap token={token}>贴图</GroupCap>
            <FRow token={token} label="贴图区">
              <Select
                aria-label="贴图区字号"
                style={{ width: 88 }}
                value={cfg.fonts?.imgs ?? 14}
                onChange={(value) => patch('fonts', { imgs: value })}
                options={FONT_LADDERS.imgs.map((n) => ({ label: `${n}px`, value: n }))}
              />
              <Select
                aria-label="每行图片数"
                style={{ width: 88 }}
                value={cfg.image?.perRow ?? 4}
                onChange={(value) => patch('image', { perRow: value, singleWidthPct: Math.min(cfg.image?.singleWidthPct ?? 60, Math.max(10, Math.floor(100 / value))) })}
                options={[1, 2, 3, 4].map((n) => ({ label: `${n} 张`, value: n }))}
              />
              <Select aria-label="贴图区对齐" style={{ width: 88 }} value={cfg.image?.align ?? 'center'} onChange={(value) => patch('image', { align: value })} options={ALIGN_OPTIONS} />
              <Switch aria-label="贴图区" checked={cfg.sections?.imgs !== false} onChange={(checked) => patch('sections', { imgs: checked })} />
            </FRow>
            <FRow token={token} label="单图宽度">
              <Slider
                aria-label="单图宽度"
                min={10}
                max={imgRowMax}
                style={{ width: 180, margin: '0 8px 0 0' }}
                value={imgW}
                onChange={(value) => patch('image', { singleWidthPct: value })}
              />
              <span style={{ fontSize: token.fontSizeSM, color: token.colorTextTertiary }}>{imgW}%</span>
            </FRow>

            <GroupCap token={token}>各区显隐与字号</GroupCap>
            <FRow token={token} label="头部字段行">
              <Select
                aria-label="头部字段行字号"
                style={{ width: 88 }}
                value={cfg.strip?.headFontSize ?? cfg.strip?.fontSize ?? 14}
                onChange={(value) => patch('strip', { headFontSize: value })}
                options={FONT_LADDERS.strip.map((n) => ({ label: `${n}px`, value: n }))}
              />
              <Select
                aria-label="头部字段行列数"
                style={{ width: 88 }}
                value={cfg.strip?.headColumns ?? 4}
                onChange={(value) => patch('strip', { headColumns: value })}
                options={[1, 2, 3, 4].map((n) => ({ label: `${n} 列`, value: n }))}
              />
              <Select aria-label="头部字段行对齐" style={{ width: 88 }} value={cfg.strip?.headAlign ?? 'between'} onChange={(value) => patch('strip', { headAlign: value })} options={HEAD_ALIGN_OPTIONS} />
              <Switch aria-label="头部字段行" checked={cfg.sections?.stripHead !== false} onChange={(checked) => patch('sections', { stripHead: checked })} />
            </FRow>
            <FRow token={token} label="检查单信息">
              <Select
                aria-label="检查单信息字号"
                style={{ width: 88 }}
                value={cfg.strip?.fontSize ?? 14}
                onChange={(value) => patch('strip', { fontSize: value })}
                options={FONT_LADDERS.strip.map((n) => ({ label: `${n}px`, value: n }))}
              />
              <Select
                aria-label="检查单信息列数"
                style={{ width: 88 }}
                value={cfg.strip?.columns ?? 3}
                onChange={(value) => patch('strip', { columns: value })}
                options={[1, 2, 3, 4].map((n) => ({ label: `${n} 列`, value: n }))}
              />
              <Select aria-label="检查单信息对齐" style={{ width: 88 }} value={cfg.strip?.align ?? 'left'} onChange={(value) => patch('strip', { align: value })} options={ALIGN_OPTIONS} />
              <Switch aria-label="检查单信息" checked={cfg.sections?.strip !== false} onChange={(checked) => patch('sections', { strip: checked })} />
            </FRow>
            <FRow token={token} label="尾部字段行">
              <Select
                aria-label="尾部字段行字号"
                style={{ width: 88 }}
                value={cfg.strip?.tailFontSize ?? cfg.strip?.fontSize ?? 14}
                onChange={(value) => patch('strip', { tailFontSize: value })}
                options={FONT_LADDERS.strip.map((n) => ({ label: `${n}px`, value: n }))}
              />
              <Select
                aria-label="尾部字段行列数"
                style={{ width: 88 }}
                value={cfg.strip?.tailColumns ?? 4}
                onChange={(value) => patch('strip', { tailColumns: value })}
                options={[1, 2, 3, 4].map((n) => ({ label: `${n} 列`, value: n }))}
              />
              <Select aria-label="尾部字段行对齐" style={{ width: 88 }} value={cfg.strip?.tailAlign ?? 'left'} onChange={(value) => patch('strip', { tailAlign: value })} options={ALIGN_OPTIONS} />
              <Switch aria-label="尾部字段行" checked={cfg.sections?.stripTail !== false} onChange={(checked) => patch('sections', { stripTail: checked })} />
            </FRow>
            <FRow token={token} label="字段与换行" top>
              <FieldFlowPanel
                token={token}
                zones={{
                  head: cfg.strip?.headFields ?? DEFAULT_STRIP.headFields,
                  /* stored flows predate the divider feature's removal - {line:true}
                     entries drop here (the renderer drops them too) */
                  grid: (cfg.strip?.fields ?? []).filter((e) => (e as { line?: boolean }).line !== true),
                  tail: cfg.strip?.tailFields ?? DEFAULT_STRIP.tailFields,
                  sign: [],
                }}
                onChange={(zone, next) => patch('strip', zone === 'grid' ? { fields: next } : zone === 'head' ? { headFields: next } : { tailFields: next })}
              />
            </FRow>
            <FRow token={token} label="节标签">
              <Input
                aria-label="所见标签"
                style={{ width: 130 }}
                maxLength={16}
                placeholder="影像学所见"
                value={cfg.sections?.findingLabel ?? ''}
                onChange={(e) => patch('sections', { findingLabel: e.target.value })}
              />
              <Input
                aria-label="意见标签"
                style={{ width: 130 }}
                maxLength={16}
                placeholder="影像学意见"
                value={cfg.sections?.impressionLabel ?? ''}
                onChange={(e) => patch('sections', { impressionLabel: e.target.value })}
              />
            </FRow>
            <FRow token={token} label="测量节表">
              <Select
                aria-label="测量节表字号"
                style={{ width: 88 }}
                value={cfg.fonts?.measure ?? 13}
                onChange={(value) => patch('fonts', { measure: value })}
                options={FONT_LADDERS.measure.map((n) => ({ label: `${n}px`, value: n }))}
              />
              <Select aria-label="测量组数" style={{ width: 88 }} value={cfg.measure?.groupCount ?? 2} onChange={(value) => patch('measure', { groupCount: value })} options={GROUP_COUNT_OPTIONS} />
              <Switch aria-label="测量节表" checked={cfg.sections?.measure !== false} onChange={(checked) => patch('sections', { measure: checked })} />
            </FRow>
            <FRow token={token} label="影像学所见">
              <InputNumber
                aria-label="所见最小高度"
                min={0}
                max={600}
                precision={0}
                style={{ width: 64 }}
                value={cfg.fonts?.findingMinHeight ?? 0}
                onChange={(value) => patch('fonts', { findingMinHeight: value ?? 0 })}
              />
              <Select
                aria-label="影像学所见字号"
                style={{ width: 88 }}
                value={cfg.fonts?.finding ?? 14}
                onChange={(value) => patch('fonts', { finding: value })}
                options={FONT_LADDERS.finding.map((n) => ({ label: `${n}px`, value: n }))}
              />
              <Select aria-label="影像学所见对齐" style={{ width: 88 }} value={cfg.fonts?.findingAlign ?? 'left'} onChange={(value) => patch('fonts', { findingAlign: value })} options={ALIGN_OPTIONS} />
              <Switch aria-label="影像学所见" checked={cfg.sections?.finding !== false} onChange={(checked) => patch('sections', { finding: checked })} />
            </FRow>
            <FRow token={token} label="影像学意见">
              <Select
                aria-label="影像学意见字号"
                style={{ width: 88 }}
                value={cfg.fonts?.impression ?? 14}
                onChange={(value) => patch('fonts', { impression: value })}
                options={FONT_LADDERS.impression.map((n) => ({ label: `${n}px`, value: n }))}
              />
              <Select aria-label="影像学意见对齐" style={{ width: 88 }} value={cfg.fonts?.impressionAlign ?? 'left'} onChange={(value) => patch('fonts', { impressionAlign: value })} options={ALIGN_OPTIONS} />
              <Switch aria-label="影像学意见" checked={cfg.sections?.impression !== false} onChange={(checked) => patch('sections', { impression: checked })} />
            </FRow>
            <FRow token={token} label="部位标识图">
              <Slider
                aria-label="部位图宽度"
                min={10}
                max={60}
                style={{ width: 180, margin: '0 8px 0 0' }}
                value={cfg.sketch?.width ?? 35}
                onChange={(value) => patch('sketch', { width: value })}
              />
              <span style={{ fontSize: token.fontSizeSM, color: token.colorTextTertiary }}>{cfg.sketch?.width ?? 35}%</span>
              <Switch aria-label="部位标识图" checked={cfg.sections?.sketch === true} onChange={(checked) => patch('sections', { sketch: checked })} />
            </FRow>
            <FRow token={token} label="危急值标记行">
              <Switch aria-label="危急值标记行" checked={cfg.sections?.crit !== false} onChange={(checked) => patch('sections', { crit: checked })} />
            </FRow>
            {/* the uniform FRow grammar: label + knobs share ONE right-aligned
                line, the chips panel spans the full-width line below */}
            <div style={{ borderBottom: `1px solid ${token.colorSplit}`, padding: '6px 0 10px' }}>
              <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', minHeight: 38, gap: 12 }}>
                <span style={{ fontSize: token.fontSize, color: token.colorTextSecondary, flexShrink: 0 }}>签名条</span>
                <span style={{ display: 'flex', alignItems: 'center', gap: 8, minWidth: 0 }}>
                  <Select
                    aria-label="签名条字号"
                    style={{ width: 88 }}
                    value={cfg.fonts?.sign ?? 13}
                    onChange={(value) => patch('fonts', { sign: value })}
                    options={FONT_LADDERS.sign.map((n) => ({ label: `${n}px`, value: n }))}
                  />
                  <Switch aria-label="签名条" checked={cfg.sections?.sign !== false} onChange={(checked) => patch('sections', { sign: checked })} />
                </span>
              </div>
              <div style={{ marginTop: 6, minWidth: 0 }}>
                <FieldFlowPanel
                  token={token}
                  labels={SIGN_FIELD_LABELS}
                  zonesOrder={['sign']}
                  zones={{
                    head: [],
                    grid: [],
                    tail: [],
                    sign: withMissingSignFields(cfg.sign?.fields),
                  }}
                  onChange={(_, next) => patch('sign', { fields: next })}
                />
              </div>
            </div>
          </div>

          <div style={{ flex: 1, minWidth: 0, overflowY: 'auto', padding: 16, background: token.colorBgLayout }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 }}>
              <span style={{ fontSize: token.fontSizeSM, fontWeight: 600 }}>实时预览</span>
            </div>
            {rendererHtml && (
              <div style={{ display: 'flex', justifyContent: 'center' }}>
                {/* zoom wrapper: the scaled stage carries the LAYOUT size so the
                    scroll extent equals the visual size (no phantom space, no
                    right-edge clipping) */}
                <div style={{ width: 794 * PREVIEW_SCALE, height: previewH * PREVIEW_SCALE, overflow: 'hidden' }}>
                  <div style={{ width: 794, transform: `scale(${PREVIEW_SCALE})`, transformOrigin: 'top left' }}>
                    <iframe
                      ref={frameRef}
                      title="打印预览"
                      srcDoc={rendererHtml}
                      onLoad={() => postPreview(cfg)}
                      style={{
                        width: 794,
                        height: previewH,
                        border: 'none',
                        display: 'block',
                        background: token.colorBgContainer,
                      }}
                    />
                  </div>
                </div>
              </div>
            )}
          </div>
        </div>
      </Drawer>
    </ConsolePage>
  )
}
