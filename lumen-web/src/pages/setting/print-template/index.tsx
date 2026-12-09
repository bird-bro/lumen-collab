import {
  Button,
  Checkbox,
  Drawer,
  Input,
  InputNumber,
  Popconfirm,
  Select,
  Slider,
  Switch,
  Tag,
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
  replacePrintBindings,
  savePrintTemplate,
  setPrintDefault,
  updatePrintTemplate,
} from '@/api/print-template'
import type { PrintStripFlowEntry, PrintTemplateConfig, PrintTemplateVO } from '@/api/print-template'
import { ApiError } from '@/api/client'
import { repTempTree } from '@/api/rep-temp'
import type { RepTempNode } from '@/api/types'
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
 * `web-system-console` § Print Template Settings Page). The management page is
 * KNOBS ONLY (design D3 - no free-form canvas): the list rides the standard
 * console chrome (2026-12-09 user ruling, ex-prototype dashed add block - the
 * ConsoleToolRow carries the 模板名称 keyword filter + ConsoleQueryButton with
 * the trailing ConsoleAddButton 新增模板), the list itself (模板名称 with the
 * binding-count sub-row, 报告标题, 绑定检查类型 tags, 默认 pill, 启用 switch,
 * ops 编辑/绑定/设为默认/删除-danger), the 1080px configurator drawer carries
 * the prototype's groups (基础 → 页眉页脚 → 各区显隐与字号 + 字段流子面板 →
 * 贴图) with the LIVE A4 preview pane driven by the BACKEND renderer asset (GET renderer, cached) fed
 * via postMessage `lumen:print-data` — the page never re-implements pagination;
 * the binding drawer binds 报告模板目录 types full-replace with proactive
 * conflict feedback (the list already carries every template's typeIds) plus
 * the backend's verbatim conflict message, and the default switch rides the
 * atomic endpoint. Empty values render BLANK (没有数据不要显示).
 */

/** The fixed patient-strip field set - mirrors the renderer's FIELD_LABELS. */
const FIELD_LABELS: Record<string, string> = {
  name: '姓名',
  genderAge: '性别年龄',
  imgno: '影像号',
  accno: '检查号',
  room: '检查室',
  device: '设备',
  applydoc: '申请医生',
  diag: '临床诊断',
  examitem: '检查项目',
}

/** The built-in knob defaults - mirrors the V64 seed config (the renderer's
 * defensive defaults agree; the page needs concrete values for its controls). */
const DEFAULT_PAGE = { margins: [15, 15, 15, 18] }
const DEFAULT_HEADER = { title: '超声检查报告单', titleAlign: 'center' as const, hospitalName: '', qr: true }
const DEFAULT_SECTIONS = { strip: true, imgs: true, measure: true, finding: true, impression: true, crit: true, sign: true, condensed: true }
const DEFAULT_STRIP = {
  fontSize: 14,
  align: 'left' as const,
  fields: [
    { key: 'name', show: true },
    { key: 'genderAge', show: true },
    { key: 'imgno', show: true },
    { key: 'accno', show: true },
    { break: true as const },
    { key: 'room', show: true },
    { key: 'device', show: true },
    { key: 'applydoc', show: true },
    { key: 'diag', show: true },
    { break: true as const },
    { key: 'examitem', show: true },
  ] as PrintStripFlowEntry[],
}
const DEFAULT_IMAGE = { singleWidthPct: 60, align: 'center' as const }
const DEFAULT_MEASURE = { groupCount: 2 }
const DEFAULT_FONTS = { imgs: 14, measure: 13, finding: 14, impression: 14, sign: 13, findingAlign: 'left' as const, impressionAlign: 'left' as const }
const DEFAULT_FOOTER = { note: '本报告仅作临床参考' }

const DEFAULT_CONFIG: PrintTemplateConfig = {
  version: 1,
  page: DEFAULT_PAGE,
  header: DEFAULT_HEADER,
  sections: DEFAULT_SECTIONS,
  strip: DEFAULT_STRIP,
  image: DEFAULT_IMAGE,
  measure: DEFAULT_MEASURE,
  fonts: DEFAULT_FONTS,
  footer: DEFAULT_FOOTER,
}

/** The prototype's per-knob font-size ladders (the pipeline clamps 9-24 anyway). */
const FONT_LADDERS = {
  strip: [13, 14, 16],
  imgs: [12, 13, 14],
  measure: [12, 13, 16],
  finding: [13, 14, 16, 18],
  impression: [13, 14, 16, 18],
  sign: [12, 13, 14],
} as const

const ALIGN_OPTIONS = [
  { label: '居左', value: 'left' },
  { label: '居中', value: 'center' },
  { label: '居右', value: 'right' },
]

const GROUP_COUNT_OPTIONS = [
  { label: '1 组', value: 1 },
  { label: '2 组', value: 2 },
  { label: '3 组', value: 3 },
]

/** Tiny inline gray SVG - the sample report's image entries (real data URIs,
 * never the renderer's empty-cell fallback). */
const SAMPLE_IMAGE_URI =
  "data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='320' height='240'%3E%3Crect width='100%25' height='100%25' fill='%23d9d9d9'/%3E%3C/svg%3E"

/** The configurator's sample report - the prototype's demo data (张三, 心腔/肝胆
 * sections, 6 images). The renderer payload shape (print-shell.html contract). */
const SAMPLE_REPORT = {
  patientStrip: {
    name: '张三', gender: '男', age: '45岁', imgno: 'IMG20261208001', accno: 'EXAM20261208001',
    room: 'US-02', device: 'A60', applydoc: '内科 · 李医生', diag: '腹痛待查',
    examitem: '腹部常规（肝胆胰脾肾）',
  },
  content: {
    sections: [
      {
        name: '心腔',
        measures: [
          { name: 'LAD', value: '41', normal: '23-35', unit: 'mm', overRange: true },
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
          { name: '脾厚', value: '28', normal: '20-40', unit: 'mm' },
          { name: '门静脉', value: '16', normal: '<13', unit: 'mm', overRange: true },
        ],
      },
    ],
    findings: '肝形态大小正常，实质回声均匀，胆壁光滑，腔内未见明确结石回声；胰脾形态大小未见明显异常。双肾形态大小正常，皮髓质分界清晰，集合系统未见分离；膀胱壁光滑，腔内未见明确异常回声。门静脉主干内径增宽，肝内胆管未见扩张。',
    impression: '1. 肝胆胰脾肾未见明显异常；2. 门静脉主干内径增宽，建议结合临床随访复查；3. 建议必要时进一步检查。',
  },
  images: Array.from({ length: 6 }, () => ({ dataUri: SAMPLE_IMAGE_URI })),
  critical: '危急值：门静脉主干内径 16mm（＞13mm）—— 已上报临床 2026-12-08 10:12',
  signing: { reportDoctor: '王医生', recordDoctor: '王医生', reportTime: '2026-12-08 10:30' },
  printTime: '11:00',
}

const PREVIEW_SCALE = 0.58

function isBreakEntry(entry: PrintStripFlowEntry): entry is { break: true } {
  return (entry as { break?: boolean }).break === true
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
    strip: { ...DEFAULT_STRIP, ...c.strip, fields: c.strip?.fields?.length ? c.strip.fields : DEFAULT_STRIP.fields },
    image: { ...DEFAULT_IMAGE, ...c.image },
    measure: { ...DEFAULT_MEASURE, ...c.measure },
    fonts: { ...DEFAULT_FONTS, ...c.fonts },
    footer: { ...DEFAULT_FOOTER, ...c.footer },
  }
}

/** Dirs-only prune (the rep-temp tree carries writing-template leaves the
 * binding catalog never shows). */
function pruneToDirectories(nodes: RepTempNode[]): RepTempNode[] {
  return nodes
    .filter((node) => node.flag === 0)
    .map((node) => ({ ...node, children: pruneToDirectories(node.children) }))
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
  return (
    <div style={{ display: 'flex', alignItems: top ? 'flex-start' : 'center', justifyContent: 'space-between', minHeight: 38, gap: 12, borderBottom: `1px solid ${token.colorSplit}` }}>
      <span style={{ fontSize: token.fontSize, color: token.colorTextSecondary, flexShrink: 0, ...(top ? { paddingTop: 6 } : {}) }}>{label}</span>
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
function FieldFlowPanel({
  token, fields, onChange,
}: {
  token: ReturnType<typeof theme.useToken>['token']
  fields: PrintStripFlowEntry[]
  onChange: (next: PrintStripFlowEntry[]) => void
}) {
  const dragIndex = useRef<number | null>(null)

  const toggleField = (i: number) => {
    const entry = fields[i]
    if (isBreakEntry(entry)) return
    onChange(fields.map((x, xi) => (xi === i ? { ...entry, show: !(entry.show !== false) } : x)))
  }
  const addBreak = (i: number) => {
    const next = [...fields]
    next.splice(i + 1, 0, { break: true })
    onChange(next)
  }
  const removeBreak = (i: number) => onChange(fields.filter((_, xi) => xi !== i))
  const onDragStart = (e: DragEvent) => {
    const el = (e.target as HTMLElement).closest('[data-flow-i]') as HTMLElement | null
    if (!el) return
    dragIndex.current = Number(el.dataset.flowI)
    e.dataTransfer?.setData('text/plain', String(dragIndex.current))
  }
  const onDrop = (e: DragEvent) => {
    const el = (e.target as HTMLElement).closest('[data-flow-i]') as HTMLElement | null
    if (!el || dragIndex.current == null) return
    const target = Number(el.dataset.flowI)
    const from = dragIndex.current
    if (target !== from) {
      const next = [...fields]
      const [moved] = next.splice(from, 1)
      next.splice(target, 0, moved)
      onChange(next)
    }
    dragIndex.current = null
    e.preventDefault()
  }

  const chipStyle = (visible: boolean): CSSProperties => ({
    display: 'flex', alignItems: 'center', gap: 5, minWidth: 0,
    background: visible ? token.colorBgContainer : 'transparent',
    border: `1px ${visible ? 'solid' : 'dashed'} ${token.colorBorder}`,
    borderRadius: token.borderRadiusSM, padding: '4px 9px',
    ...(visible ? {} : { opacity: 0.45 }),
  })

  return (
    <div
      aria-label="字段与换行"
      style={{ flex: 1, minWidth: 0, border: `1px solid ${token.colorBorder}`, borderRadius: token.borderRadius, padding: '9px 10px', background: token.colorFillQuaternary }}
      onDragStart={onDragStart}
      onDragOver={(e) => e.preventDefault()}
      onDrop={onDrop}
      onDragEnd={() => (dragIndex.current = null)}
    >
      {/* hover-only ⏎ affordance needs a stylesheet - inline styles cannot :hover */}
      <style>{'.ptf-item .ptf-mv{opacity:0}.ptf-item:hover .ptf-mv{opacity:1}'}</style>
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(128px, 1fr))', gap: 6 }}>
        {fields.map((entry, i) => {
          if (isBreakEntry(entry)) {
            return (
              <div
                key={`br-${i}`}
                role="button"
                aria-label="移除换行"
                onClick={() => removeBreak(i)}
                style={{ gridColumn: '1/-1', display: 'flex', alignItems: 'center', gap: 8, height: 20, cursor: 'pointer', color: token.colorTextTertiary, fontSize: token.fontSizeSM, userSelect: 'none' }}
              >
                <span style={{ flex: 1, borderTop: `1px dashed ${token.colorPrimaryBorder}` }} />
                ⏎ 换行（点击移除）
                <span style={{ flex: 1, borderTop: `1px dashed ${token.colorPrimaryBorder}` }} />
              </div>
            )
          }
          const label = FIELD_LABELS[entry.key] ?? entry.key
          return (
            <span key={`${entry.key}-${i}`} className="ptf-item" data-flow-i={i} draggable style={chipStyle(entry.show !== false)}>
              <HolderOutlined style={{ color: token.colorTextQuaternary, cursor: 'grab', flexShrink: 0 }} />
              <span style={{ flex: 1, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap', fontSize: token.fontSizeSM }}>{label}</span>
              <Switch size="small" aria-label={`显示${label}`} checked={entry.show !== false} onChange={() => toggleField(i)} />
              <span
                className="ptf-mv"
                role="button"
                aria-label="换行"
                onClick={() => addBreak(i)}
                style={{ color: token.colorTextQuaternary, cursor: 'pointer', fontSize: token.fontSizeSM, width: 16, textAlign: 'center', flexShrink: 0, userSelect: 'none' }}
              >
                ⏎
              </span>
            </span>
          )
        })}
      </div>
    </div>
  )
}

interface DirGroup {
  modality: string
  nodes: RepTempNode[]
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
  const [cfgSaving, setCfgSaving] = useState(false)

  const [bindDrawerOpen, setBindDrawerOpen] = useState(false)
  const [bindTarget, setBindTarget] = useState<PrintTemplateVO | null>(null)
  const [bindChecked, setBindChecked] = useState<Set<number>>(new Set())
  const [bindSaving, setBindSaving] = useState(false)
  const [bindError, setBindError] = useState<string | null>(null)

  const [rendererHtml, setRendererHtml] = useState<string | null>(cachedPrintRenderer())
  const frameRef = useRef<HTMLIFrameElement | null>(null)
  const postTimer = useRef<number | null>(null)

  const modalityOpts = useDictItems([MODALITY_DICT_ID], messageApi)[MODALITY_DICT_ID]
  const [dirGroups, setDirGroups] = useState<DirGroup[]>([])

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

  // The 检查类型 catalog is the rep-temp DIRECTORY tree (design D4 anchor):
  // one 公共-scope tree per modality - the same data resolves the list's
  // bound-type tag names and feeds the binding drawer (personal dirs a binding
  // made elsewhere carries stay id-only tags).
  useEffect(() => {
    const modalities = modalityOpts.map((opt) => opt.value).filter((v): v is string => v != null && v !== '')
    if (modalities.length === 0) return
    let alive = true
    void Promise.allSettled(modalities.map((m) => repTempTree(m, 1))).then((results) => {
      if (!alive) return
      if (results.some((r) => r.status === 'rejected')) messageApi.error('检查类型目录加载失败')
      const trees = results.map((r) => (r.status === 'fulfilled' ? r.value : []))
      setDirGroups(
        modalities.map((modality, i) => ({
          modality,
          nodes: pruneToDirectories(trees[i] ?? []),
        })),
      )
    })
    return () => {
      alive = false
    }
  }, [modalityOpts, messageApi])

  const dirName = useCallback(
    (id: number): string | null => {
      for (const group of dirGroups) {
        const stack = [...group.nodes]
        while (stack.length > 0) {
          const node = stack.pop() as RepTempNode
          if (node.id === id) return node.name
          stack.push(...node.children)
        }
      }
      return null
    },
    [dirGroups],
  )

  // ===================== configurator drawer =====================

  const openConfigAdd = () => {
    setEditing(null)
    setCfgName('')
    setCfgEnable(true)
    setCfg(withDefaults(null))
    setCfgDrawerOpen(true)
  }

  const openConfigEdit = async (row: PrintTemplateVO) => {
    try {
      const detail = await getPrintTemplate(row.id)
      setEditing(detail)
      setCfgName(detail.name)
      setCfgEnable(detail.enable === 1)
      setCfg(withDefaults(detail.config))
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
      const body = { name: cfgName.trim(), title: cfg.header?.title ?? null, config: cfg, enable: cfgEnable ? 1 : 0 }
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
    frameRef.current?.contentWindow?.postMessage({ type: 'lumen:print-data', config: payload, report: SAMPLE_REPORT }, '*')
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

  const doSetDefault = async (row: PrintTemplateVO) => {
    try {
      await setPrintDefault(row.id)
      messageApi.success('已设为默认')
      await reload()
    } catch (error) {
      messageApi.error(error instanceof ApiError ? error.msg : '设置默认失败')
    }
  }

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

  // ===================== binding drawer =====================

  const openBindDrawer = (row: PrintTemplateVO) => {
    setBindTarget(row)
    setBindChecked(new Set(row.typeIds ?? []))
    setBindError(null)
    setBindDrawerOpen(true)
  }

  const toggleBind = (id: number, checked: boolean) =>
    setBindChecked((prev) => {
      const next = new Set(prev)
      if (checked) next.add(id)
      else next.delete(id)
      return next
    })

  // Proactive conflict feedback: the list carries every template's typeIds, so
  // a checked type already held by ANOTHER template banners before the save is
  // even attempted (the prototype's ⚠ line).
  const bindConflicts = useMemo(() => {
    if (!bindTarget) return []
    const out: { name: string; holder: string }[] = []
    for (const id of bindChecked) {
      const holder = rows.find((t) => t.id !== bindTarget.id && (t.typeIds ?? []).includes(id))
      if (holder) out.push({ name: dirName(id) ?? `检查类型 ${id}`, holder: holder.name })
    }
    return out
  }, [bindChecked, bindTarget, rows, dirName])

  const saveBindings = async () => {
    if (!bindTarget) return
    setBindSaving(true)
    setBindError(null)
    try {
      await replacePrintBindings(bindTarget.id, [...bindChecked])
      messageApi.success('绑定已保存')
      setBindDrawerOpen(false)
      await reload()
    } catch (error) {
      // A backend conflict (A0400) surfaces verbatim INSIDE the drawer - the
      // editor stays open for correction.
      if (error instanceof ApiError) setBindError(error.msg)
      else messageApi.error('保存失败')
    } finally {
      setBindSaving(false)
    }
  }

  const renderDirNode = (node: RepTempNode, depth: number): ReactNode => (
    <div key={node.id}>
      <label style={{ display: 'flex', alignItems: 'center', gap: 6, padding: `4px 6px 4px ${6 + depth * 18}px`, borderRadius: token.borderRadiusSM, cursor: 'pointer' }}>
        <Checkbox aria-label={node.name} checked={bindChecked.has(node.id)} onChange={(e) => toggleBind(node.id, e.target.checked)} />
        <span>{node.name}</span>
      </label>
      {node.children.map((child) => renderDirNode(child, depth + 1))}
    </div>
  )

  // ===================== list columns =====================

  const runQuery = () => setNameFilter(nameDraft)
  const visibleRows = useMemo(
    () =>
      nameFilter
        ? rows.filter((row) => row.name.includes(nameFilter) || (row.title ?? '').includes(nameFilter))
        : rows,
    [rows, nameFilter],
  )

  const renderBindTags = (row: PrintTemplateVO) => {
    const ids = row.typeIds ?? []
    if (ids.length === 0) return ''
    const tagStyle = { marginInlineEnd: 0 } as CSSProperties
    return (
      <span style={{ display: 'flex', gap: 4, flexWrap: 'wrap' }}>
        {ids.slice(0, 2).map((id) => (
          <Tag key={id} style={tagStyle}>{dirName(id) ?? `类型 ${id}`}</Tag>
        ))}
        {ids.length > 2 && <Tag style={tagStyle}>+{ids.length - 2}</Tag>}
      </span>
    )
  }

  const columns: ConsoleStationColumn<PrintTemplateVO>[] = [
    {
      key: 'name',
      title: '模板名称',
      width: 220,
      render: (row) => (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 2, minWidth: 0 }}>
          <span style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{row.name}</span>
          <span style={{ fontSize: token.fontSizeSM, lineHeight: '18px', color: token.colorTextTertiary }}>
            {(row.typeIds ?? []).length > 0 ? `${(row.typeIds ?? []).length} 类型绑定` : '未绑定类型（回落默认模板）'}
          </span>
        </div>
      ),
    },
    { key: 'title', title: '报告标题', width: 180, ink: 'secondary', render: (row) => row.title ?? '' },
    { key: 'binds', title: '绑定检查类型', width: 220, nowrap: false, render: renderBindTags },
    { key: 'default', title: '默认', width: 80, align: 'center', render: (row) => (row.isDefault === 1 ? <Tag color="blue">默认</Tag> : '') },
    {
      key: 'enable',
      title: '启用',
      width: 80,
      align: 'center',
      render: (row) => (
        <Switch size="small" aria-label={`启用${row.name}`} checked={row.enable === 1} disabled={!canUpdate} onChange={(checked) => void toggleEnable(row, checked)} />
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
            width: 160,
            render: (row) => (
              <>
                {canUpdate && <ConsoleAction label="编辑" onClick={() => void openConfigEdit(row)} />}
                {canBind && <ConsoleAction label="绑定" icon="assign" onClick={() => openBindDrawer(row)} />}
                {canUpdate && row.isDefault !== 1 && (
                  <ConsoleAction label="设为默认" icon="star" onClick={() => void doSetDefault(row)} />
                )}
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
          renderer-driven A4 preview right; 关钮右上, ConsoleFormHint 钉底. */}
      <Drawer
        title={editing ? `配置打印模板 · ${editing.name}` : '配置打印模板 · 新增'}
        width={1080}
        open={cfgDrawerOpen}
        onClose={() => setCfgDrawerOpen(false)}
        closable={{ placement: 'end' }}
        maskClosable={false}
        destroyOnClose
        footer={
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
            <span style={{ fontSize: token.fontSizeSM, color: token.colorTextTertiary }}>预览数据为示例报告（张三 · 6 张贴图 · 危急值已上报）</span>
            <div style={{ display: 'flex', gap: 8 }}>
              <Button onClick={() => setCfgDrawerOpen(false)}>取消</Button>
              <Button type="primary" loading={cfgSaving} onClick={() => void saveConfig()}>
                保存
              </Button>
            </div>
          </div>
        }
        styles={{ body: { display: 'flex', flexDirection: 'column', padding: 0 } }}
      >
        <div style={{ flex: 1, minHeight: 0, display: 'flex' }}>
          <div style={{ flex: 1.1, minWidth: 0, overflowY: 'auto', padding: '6px 22px 16px', borderRight: `1px solid ${token.colorSplit}` }}>
            <GroupCap token={token}>基础</GroupCap>
            <FRow token={token} label="模板名称">
              <Input aria-label="模板名称" style={{ width: 230 }} maxLength={128} value={cfgName} onChange={(e) => setCfgName(e.target.value)} />
            </FRow>
            <FRow token={token} label="报告标题文本">
              <Input
                aria-label="报告标题文本"
                style={{ width: 150 }}
                maxLength={128}
                value={cfg.header?.title ?? ''}
                onChange={(e) => patch('header', { title: e.target.value })}
              />
              <Select
                aria-label="报告标题对齐"
                style={{ width: 88 }}
                value={cfg.header?.titleAlign ?? 'center'}
                onChange={(value) => patch('header', { titleAlign: value })}
                options={ALIGN_OPTIONS}
              />
            </FRow>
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
            <FRow token={token} label="启用">
              <Switch aria-label="启用" checked={cfgEnable} onChange={setCfgEnable} />
            </FRow>

            <GroupCap token={token}>页眉页脚</GroupCap>
            <FRow token={token} label="医院名称">
              <Input aria-label="医院名称" style={{ width: 230 }} maxLength={128} value={cfg.header?.hospitalName ?? ''} onChange={(e) => patch('header', { hospitalName: e.target.value })} />
            </FRow>
            <FRow token={token} label="二维码">
              <Switch aria-label="二维码" checked={cfg.header?.qr !== false} onChange={(checked) => patch('header', { qr: checked })} />
            </FRow>
            <FRow token={token} label="续页精简行">
              <Switch aria-label="续页精简行" checked={cfg.sections?.condensed !== false} onChange={(checked) => patch('sections', { condensed: checked })} />
            </FRow>
            <FRow token={token} label="页脚备注">
              <Input aria-label="页脚备注" style={{ width: 180 }} maxLength={128} value={cfg.footer?.note ?? ''} onChange={(e) => patch('footer', { note: e.target.value })} />
            </FRow>

            <GroupCap token={token}>各区显隐与字号</GroupCap>
            <FRow token={token} label="检查单信息">
              <Switch aria-label="检查单信息" checked={cfg.sections?.strip !== false} onChange={(checked) => patch('sections', { strip: checked })} />
              <Select
                aria-label="检查单信息字号"
                style={{ width: 76 }}
                value={cfg.strip?.fontSize ?? 14}
                onChange={(value) => patch('strip', { fontSize: value })}
                options={FONT_LADDERS.strip.map((n) => ({ label: `${n}px`, value: n }))}
              />
              <Select aria-label="检查单信息对齐" style={{ width: 76 }} value={cfg.strip?.align ?? 'left'} onChange={(value) => patch('strip', { align: value })} options={ALIGN_OPTIONS} />
            </FRow>
            <FRow token={token} label="字段与换行" top>
              <FieldFlowPanel token={token} fields={cfg.strip?.fields ?? []} onChange={(fields) => patch('strip', { fields })} />
            </FRow>
            <FRow token={token} label="贴图区">
              <Switch aria-label="贴图区" checked={cfg.sections?.imgs !== false} onChange={(checked) => patch('sections', { imgs: checked })} />
              <Select
                aria-label="贴图区字号"
                style={{ width: 76 }}
                value={cfg.fonts?.imgs ?? 14}
                onChange={(value) => patch('fonts', { imgs: value })}
                options={FONT_LADDERS.imgs.map((n) => ({ label: `${n}px`, value: n }))}
              />
              <Select aria-label="贴图区对齐" style={{ width: 76 }} value={cfg.image?.align ?? 'center'} onChange={(value) => patch('image', { align: value })} options={ALIGN_OPTIONS} />
            </FRow>
            <FRow token={token} label="测量节表">
              <Switch aria-label="测量节表" checked={cfg.sections?.measure !== false} onChange={(checked) => patch('sections', { measure: checked })} />
              <Select
                aria-label="测量节表字号"
                style={{ width: 76 }}
                value={cfg.fonts?.measure ?? 13}
                onChange={(value) => patch('fonts', { measure: value })}
                options={FONT_LADDERS.measure.map((n) => ({ label: `${n}px`, value: n }))}
              />
              <Select aria-label="测量组数" style={{ width: 76 }} value={cfg.measure?.groupCount ?? 2} onChange={(value) => patch('measure', { groupCount: value })} options={GROUP_COUNT_OPTIONS} />
            </FRow>
            <FRow token={token} label="影像学所见">
              <Switch aria-label="影像学所见" checked={cfg.sections?.finding !== false} onChange={(checked) => patch('sections', { finding: checked })} />
              <Select
                aria-label="影像学所见字号"
                style={{ width: 76 }}
                value={cfg.fonts?.finding ?? 14}
                onChange={(value) => patch('fonts', { finding: value })}
                options={FONT_LADDERS.finding.map((n) => ({ label: `${n}px`, value: n }))}
              />
              <Select aria-label="影像学所见对齐" style={{ width: 76 }} value={cfg.fonts?.findingAlign ?? 'left'} onChange={(value) => patch('fonts', { findingAlign: value })} options={ALIGN_OPTIONS} />
            </FRow>
            <FRow token={token} label="影像学意见">
              <Switch aria-label="影像学意见" checked={cfg.sections?.impression !== false} onChange={(checked) => patch('sections', { impression: checked })} />
              <Select
                aria-label="影像学意见字号"
                style={{ width: 76 }}
                value={cfg.fonts?.impression ?? 14}
                onChange={(value) => patch('fonts', { impression: value })}
                options={FONT_LADDERS.impression.map((n) => ({ label: `${n}px`, value: n }))}
              />
              <Select aria-label="影像学意见对齐" style={{ width: 76 }} value={cfg.fonts?.impressionAlign ?? 'left'} onChange={(value) => patch('fonts', { impressionAlign: value })} options={ALIGN_OPTIONS} />
            </FRow>
            <FRow token={token} label="危急值标记行">
              <Switch aria-label="危急值标记行" checked={cfg.sections?.crit !== false} onChange={(checked) => patch('sections', { crit: checked })} />
            </FRow>
            <FRow token={token} label="签名条">
              <Switch aria-label="签名条" checked={cfg.sections?.sign !== false} onChange={(checked) => patch('sections', { sign: checked })} />
              <Select
                aria-label="签名条字号"
                style={{ width: 76 }}
                value={cfg.fonts?.sign ?? 13}
                onChange={(value) => patch('fonts', { sign: value })}
                options={FONT_LADDERS.sign.map((n) => ({ label: `${n}px`, value: n }))}
              />
            </FRow>

            <GroupCap token={token}>贴图</GroupCap>
            <FRow token={token} label="单图宽度">
              <Slider
                aria-label="单图宽度"
                min={40}
                max={100}
                style={{ width: 180, margin: '0 8px 0 0' }}
                value={cfg.image?.singleWidthPct ?? 60}
                onChange={(value) => patch('image', { singleWidthPct: value })}
              />
              <span style={{ fontSize: token.fontSizeSM, color: token.colorTextTertiary }}>{cfg.image?.singleWidthPct ?? 60}%</span>
            </FRow>

            {/* 钉底 fixed-skeleton hint (user ruling: the ConsoleFormHint band) */}
            <ConsoleFormHint>
              固定骨架说明：版式骨架由打印管线固定（页眉 → 检查单信息 → 贴图 → 测量节表 → 所见 → 意见 → 签名/页脚），本页只配置各区的显隐、字号与少量布局参数——不做自由拖拽定位，保证多页分页正确；贴图每行最多 4 张、按数量自适应平均分。打印字号由本模板决定，与医生个人的编辑区字号偏好互不影响。
            </ConsoleFormHint>
          </div>

          <div style={{ flex: 1, minWidth: 0, overflowY: 'auto', padding: 16, background: token.colorBgLayout }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 }}>
              <span style={{ fontSize: token.fontSizeSM, fontWeight: 600 }}>实时预览</span>
              <span style={{ fontSize: token.fontSizeSM, color: token.colorTextTertiary }}>A4 纵向 · 多页分页模拟 · 修改即时同步</span>
            </div>
            {rendererHtml && (
              <div style={{ display: 'flex', justifyContent: 'center' }}>
                <div style={{ width: Math.round(794 * PREVIEW_SCALE), height: Math.round(1123 * PREVIEW_SCALE) * 2, overflowY: 'auto' }}>
                  <iframe
                    ref={frameRef}
                    title="打印预览"
                    srcDoc={rendererHtml}
                    onLoad={() => postPreview(cfg)}
                    style={{
                      width: 794,
                      height: 1123 * 3,
                      border: 'none',
                      background: token.colorBgContainer,
                      transform: `scale(${PREVIEW_SCALE})`,
                      transformOrigin: 'top center',
                    }}
                  />
                </div>
              </div>
            )}
          </div>
        </div>
      </Drawer>

      {/* 绑定抽屉: the rep-temp directory catalog (checkbox list) + 已绑定 chips +
          conflict banners; save = the full-replace bindings PUT. */}
      <Drawer
        title={`绑定检查类型 · ${bindTarget?.name ?? ''}`}
        width={1080}
        open={bindDrawerOpen}
        onClose={() => setBindDrawerOpen(false)}
        closable={{ placement: 'end' }}
        maskClosable={false}
        destroyOnClose
        footer={
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
            <span style={{ fontSize: token.fontSizeSM, color: token.colorTextTertiary }}>报告按其书写模板所在类型解析打印模板；自由书写的报告与未绑定类型回落默认模板</span>
            <div style={{ display: 'flex', gap: 8 }}>
              <Button onClick={() => setBindDrawerOpen(false)}>取消</Button>
              <Button type="primary" loading={bindSaving} onClick={() => void saveBindings()}>
                保存绑定
              </Button>
            </div>
          </div>
        }
        styles={{ body: { padding: 16, overflowY: 'auto' } }}
      >
        <div style={{ display: 'flex', gap: 16, alignItems: 'stretch', minHeight: 0 }}>
          <div aria-label="检查类型目录" style={{ flex: 1.2, minWidth: 0, border: `1px solid ${token.colorBorder}`, borderRadius: token.borderRadius, padding: 8, overflowY: 'auto' }}>
            <div style={{ fontSize: token.fontSizeSM, color: token.colorTextTertiary, padding: '4px 6px 8px' }}>
              检查类型（报告模板目录；勾选即绑定，保存为<b>全替换</b>）
            </div>
            {dirGroups.map((group) => (
              <div key={group.modality}>
                <div style={{ fontSize: token.fontSizeSM, color: token.colorTextSecondary, padding: '6px 6px 2px', fontWeight: 600 }}>{group.modality}</div>
                {group.nodes.length === 0 && <div style={{ fontSize: token.fontSizeSM, color: token.colorTextTertiary, padding: '2px 6px 8px' }}>暂无目录</div>}
                {group.nodes.map((node) => renderDirNode(node, 0))}
              </div>
            ))}
            {dirGroups.length === 0 && <div style={{ fontSize: token.fontSizeSM, color: token.colorTextTertiary, padding: 8 }}>暂无检查类型目录</div>}
          </div>
          <div aria-label="已绑定类型" style={{ flex: 1, minWidth: 0, border: `1px solid ${token.colorBorder}`, borderRadius: token.borderRadius, padding: 10 }}>
            <div style={{ fontSize: token.fontSizeSM, color: token.colorTextTertiary, padding: '4px 6px 8px' }}>已绑定（{bindChecked.size} 类型）</div>
            <div>
              {[...bindChecked].map((id) => (
                <Tag key={id} closable onClose={() => toggleBind(id, false)} style={{ marginBottom: 6 }}>
                  {dirName(id) ?? `类型 ${id}`}
                </Tag>
              ))}
            </div>
            {bindConflicts.map((conflict) => (
              <ConsoleFormHint key={conflict.name} tone="error">
                {conflict.name} 已绑定至「{conflict.holder}」——若保留勾选，保存将被拒绝
              </ConsoleFormHint>
            ))}
            {bindError && <ConsoleFormHint tone="error">{bindError}</ConsoleFormHint>}
          </div>
        </div>
      </Drawer>
    </ConsolePage>
  )
}
