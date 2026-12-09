import {
  Button,
  DatePicker,
  Input,
  Modal,
  Popover,
  Select,
  Switch,
  Tag,
  Tooltip,
  message,
  theme,
} from 'antd'
import {
  CheckOutlined,
  DownOutlined,
  HolderOutlined,
  LockOutlined,
  SaveOutlined,
  SearchOutlined,
  SettingOutlined,
  StarOutlined,
  UndoOutlined,
  UpOutlined,
} from '@ant-design/icons'
import dayjs, { Dayjs } from 'dayjs'
import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import type { ReactNode } from 'react'
import { useNavigate } from 'react-router-dom'
import { listStationRooms, pageOrders, statusCounts } from '@/api/us-orders'
import type { StationRoomRow, UsOrderStatus, UsOrderView } from '@/api/us-orders'
import type { DictItem } from '@/api/types'
import { ApiError } from '@/api/client'
import { sourceTagHues } from '@/theme'
import {
  createFilter,
  deleteFilter,
  listFilters,
  setDefaultFilter,
} from '@/api/search-filters'
import type { SearchFilterView } from '@/api/search-filters'
import { ConsoleAction, ConsolePage, ConsolePagination } from '@/pages/system/console-shell'
import type { UsReportEnterState } from '@/pages/us/report'
import {
  GENDER_DICT_ID,
  PATIENT_SOURCE_DICT_ID,
  REPORT_STATUS_BRIDGES,
  reportStatusChipIndex,
  reportStatusFallbackLabels,
  reportStatusLabels,
  resolveDictLabel,
  US_REPORT_STATUS_DICT_ID,
  type ReportStatusLabel,
} from '@/utils/dict-items'
import { useDictItems } from '@/hooks/use-dict-items'

/**
 * US 工作站诊断页 (us-worklist-web tasks 3.1-3.3; spec delta `web-us-station`
 * § Worklist Page — the station's second promoted page): the ONE rail card (the
 * registration wide-state surface's mirror — us-worklist-style-sync-web
 * 2026-12-01: the tinted head hosts the dict-1032 report-status chips (us-report-status-dict — the diagnostic 报告状态 vocabulary) + the auto-refresh
 * switch (default ON, the 30s board tick), the white query zone mirrors the
 * registration wide band's CURRENT grammar (the 2026-12-01 rulings,
 * post-us-order-query-extend-2 — this page rides the LIVE idiom, never a snapshot
 * of it): one RCP-style responsive field grid (`repeat(auto-fill, minmax(380px,
 * 1fr))`) where the fields, the extras (behind the restored 更多条件 toggle,
 * collapsed by default) AND the 查询/重置 action cell share the grid (the action
 * cell rides AFTER the extras, the registration DOM order), then the wide
 * `us-otable` (sticky header / pinned-right ops / row hover fill / the stripe
 * grammar) + the shared ConsolePagination foot. The UI authority is
 * docs/prototypes/us-worklist.html
 * AS CORRECTED by the user rulings 2026-11-30: the ops column is ICON-ONLY
 * (`ConsoleAction`, glyph + Tooltip) and every style value mirrors the
 * registration wide-state idiom (this page is the registration idiom's mirror
 * implementation, NOT a shared-component extraction — design D5: the 4000+ line
 * registration page is a frozen surface, small pure logic repeats rather than
 * lifts). us-worklist-style-sync-web (2026-12-01): the table rides the
 * registration wide refinements — the outlined RCP source tag, the row stripe
 * grammar (dict-1032 tag hue bar / CANCELLED hatch + dim), the 急 chip's tooltip and
 * the unified empty-state copy. Every rendered field rides a LIVE wire param —
 * 影像号 stays OFF the
 * band (the 2026-12-01 row ruling) and the report-domain verbs (报告预览/打印、
 * 解锁、呼叫) never render as dead buttons (they re-enter with their proposals;
 * the report PAIR rides the params as a truthful-empty filter, the registration
 * band's semantics).
 *
 * Against the REAL `/api/v1/us/**` backend (no mock layer - ruling 2026-11-05).
 */

/** The US report-status bridge (dict 1032 「超声报告状态」 — the diagnostic
 * surface's 报告状态 label authority, us-report-status-dict seeds V59; the
 * stored/wire status token stays the backend enum name, the dict supplies the
 * chip labels/colors). The chips iterate the RESOLVED labels so the dict sort
 * order owns the chip order; the registration desk keeps ITS dict-1031
 * order-status vocabulary untouched. */
const US_REPORT_STATUS_BRIDGE = REPORT_STATUS_BRIDGES[US_REPORT_STATUS_DICT_ID]
/** The worklist default (拍板 ③ adapted to the 2026-12-02 exam-time ruling +
 * the report-status vocabulary): the diagnostic entry state — TODAY's 检查时间
 * range with EVERY report chip selected (user ruling 2026-12-02: the chips are
 * a checkbox filter, so the board opens with the FULL token union across the
 * bridge — deselecting a chip is the explicit narrowing act; this supersedes
 * the old MERGED 待诊断-only default); the diagnostic day query IS the
 * exam-time anchor COALESCE(booking_time, create_time) (2026-12-02 ruling,
 * superseding the create-time mirror for THIS page while the registration desk
 * keeps create-time — the queue is organized by exam day: today's walk-ins AND
 * today's scheduled pre-registrations), so the 检查时间 pair owns the today
 * default; the 登记时间 pair rides EMPTY in the extras. Wider scopes ride the
 * chips, the extras toggle and the saved queries. */
const DEFAULT_STATUS_FILTER: UsOrderStatus[] = [
  ...Array.from(new Set(US_REPORT_STATUS_BRIDGE.flatMap((entry) => entry.tokens))),
]

/** The saved-search page key (the 我的查询 shared search-filters API). */
const PAGE_KEY = 'us/worklist'
/** The saved-search keys: the band's text + IN-set fields AND the four range
 * pairs. The registration desk excludes the range pairs because its day default
 * rides the EXTERNAL datenav state — this band owns the page's day query (the
 * 2026-12-02 ruling: the 检查时间 pair = the today default), so a saved
 * payload must reproduce the window. `status` stays OUTSIDE the list (the
 * registration precedent): the chips own it, neither the band reset nor a saved
 * apply touches it. */
const SAVED_FILTER_KEYS = [
  'accessionNo',
  'patientName',
  'patientSource',
  'cardNo',
  'examItemName',
  'roomId',
  'reportDoc',
  'hisApplyDoctor',
  'hisApplyDept',
  'createTimeStart',
  'createTimeEnd',
  'applyTimeStart',
  'applyTimeEnd',
  'reportTimeStart',
  'reportTimeEnd',
  'hisApplyTimeStart',
  'hisApplyTimeEnd',
] as const
/** The IN-set keys (us-order-query-extend-2): saved-search values ride ARRAYS;
 * legacy scalar rows normalize on restore (below). */
const MULTI_FILTER_KEYS: ReadonlySet<string> = new Set(['roomId', 'patientSource'])

interface WorklistFilters {
  /** The status IN-set (the chips multi-select; empty = 不过滤). */
  status: UsOrderStatus[]
  /** 检查室 IN-set (multi-select): empty = 全部. */
  roomId: number[]
  /** 检查号 contains. */
  accessionNo: string
  /** 患者姓名 contains (jsonb 快照 name). */
  patientName: string
  /** 就诊卡号 exact (jsonb 快照 cardNo). */
  cardNo: string
  /** 患者来源 IN-set (multi-select): empty = 全部. */
  patientSource: string[]
  /** 检查项目 contains (the extras toggle). */
  examItemName: string
  /** 登记时间 range (bounds create_time) — rides EMPTY by default (the demoted
   * extras pair, 2026-12-02; the operator sets it for the audit-day sweep). */
  createTimeStart: string
  createTimeEnd: string
  /** 检查时间 anchor (COALESCE(booking_time, create_time)) — the band's LEAD
   * pair, the DEFAULT bounds today 00:00:00~23:59:59 (the diagnostic day query
   * IS exam-time, 2026-12-02). */
  applyTimeStart: string
  applyTimeEnd: string
  /** 报告医生 contains filter (the truthful-empty placeholder — any report
   * condition honestly matches 0 rows until the report workflow lands). */
  reportDoc: string
  /** 报告时间 range (the truthful-empty placeholder pair). */
  reportTimeStart: string
  reportTimeEnd: string
  /** 申请时间 range (ext apply_time date-level cast server-side; the `hisApply*`
   * family — `applyTime*` stays the 检查时间 anchor). */
  hisApplyTimeStart: string
  hisApplyTimeEnd: string
  /** 申请医生 contains filter (ext.apply_doctor, HIS free text). */
  hisApplyDoctor: string
  /** 申请科室 contains filter (ext.apply_dept, HIS free text). */
  hisApplyDept: string
}

/** The default query state, re-derived per call (a midnight rollover never
 * serves stale anchors — the registration presets' per-render rule): the
 * 检查时间 pair carries the today default (the diagnostic day query IS
 * exam-time, 2026-12-02); the 登记时间 pair rides empty. */
const defaultFilters = (): WorklistFilters => ({
  status: [...DEFAULT_STATUS_FILTER],
  roomId: [],
  accessionNo: '',
  patientName: '',
  cardNo: '',
  patientSource: [],
  examItemName: '',
  createTimeStart: '',
  createTimeEnd: '',
  applyTimeStart: dayjs().format('YYYY-MM-DD 00:00:00'),
  applyTimeEnd: dayjs().format('YYYY-MM-DD 23:59:59'),
  reportDoc: '',
  reportTimeStart: '',
  reportTimeEnd: '',
  hisApplyTimeStart: '',
  hisApplyTimeEnd: '',
  hisApplyDoctor: '',
  hisApplyDept: '',
})

/** The saved-search JSON value → the typed filter value: IN-set keys carry arrays
 * (a legacy scalar wraps into a one-element array; null/'' degrades to the empty
 * set), the text keys stay strings. (The registration helper's mirror — D5.) */
function savedFilterValue<K extends keyof WorklistFilters>(key: K, raw: unknown): WorklistFilters[K] {
  if (MULTI_FILTER_KEYS.has(key)) {
    if (Array.isArray(raw)) return raw as WorklistFilters[K]
    return (raw != null && raw !== '' ? [raw] : []) as WorklistFilters[K]
  }
  return (typeof raw === 'string' ? raw : '') as WorklistFilters[K]
}

/** The saved-search query → the next filters state: every SAVED_FILTER_KEYS
 * entry normalizes through savedFilterValue. onlyPresent=true keeps absent/empty
 * keys untouched (the mount default's merge semantics), false resets them to the
 * normalized defaults (the explicit apply's full-replace); keys outside the list
 * (status) always stay. (The registration helper's mirror — D5.) */
function applySavedQuery(target: WorklistFilters, query: Record<string, unknown>, onlyPresent: boolean): WorklistFilters {
  const restored: WorklistFilters = { ...target }
  const bridge = restored as unknown as Record<string, unknown>
  for (const key of SAVED_FILTER_KEYS) {
    const value = savedFilterValue(key, query[key])
    if (!onlyPresent || (Array.isArray(value) ? value.length > 0 : value)) bridge[key] = value
  }
  return restored
}

/** The row timestamps format defensively through dayjs (the registration's
 * module-scope bridge — the VO mixes @JsonFormat strings with epoch numbers;
 * null/absent renders BLANK — the no-data-no-display project rule 2026-12-03,
 * never an em-dash filler). */
const formatStamp = (value?: string | number | null, fmt = 'HH:mm') => {
  if (value == null || value === '') return ''
  const d = dayjs(value)
  return d.isValid() ? d.format(fmt) : ''
}

/** The dict tag hue surface through the design-token map — never ad-hoc hex; an
 * unknown/absent tag degrades to the neutral fills. (The registration helper's
 * mirror — D5.) User ruling 2026-12-02 (the RCP look, 字体默认黑): the background
 * carries the hue and the label ink stays the default black everywhere (the pills
 * AND the active filter chips). Round 2 made the fill the SATURATED hue token (the
 * pale `*Bg` tint read as barely tinted); rounds 3+4 settled EVERY hue one step
 * down at the `*BgHover` pastel — the solid fills read too dark under the black
 * label (user: 已登记要调淡一点 → 所有的状态都参考已登记) — with the solid hue
 * token kept as the pair's accent half for the check-glyph/border ink. */
function hueChipColors(hue: string | null | undefined, token: {
  colorPrimaryBgHover: string; colorPrimary: string; colorSuccessBgHover: string; colorSuccess: string;
  colorWarningBgHover: string; colorWarning: string; colorErrorBgHover: string; colorError: string;
  colorFillSecondary: string; colorTextTertiary: string;
}) {
  if (hue === 'blue') return { background: token.colorPrimaryBgHover, color: token.colorPrimary }
  if (hue === 'green') return { background: token.colorSuccessBgHover, color: token.colorSuccess }
  if (hue === 'amber') return { background: token.colorWarningBgHover, color: token.colorWarning }
  if (hue === 'red') return { background: token.colorErrorBgHover, color: token.colorError }
  return { background: token.colorFillSecondary, color: token.colorTextTertiary }
}

/** The worklist columns = the registration WIDE table's mirror (user ruling
 * 2026-12-02: the diagnostic list's columns sync to the registration wide list —
 * same set, same order, same width+minWidth double-pinned floors, the horizontal
 * scrollbar as the release valve). Source of truth = registration's WIDE_COLUMNS
 * (duplicated here per the established mirror convention — D5 — not imported, so
 * the diagnostic page stays independently renderable); the ops column stays OUT
 * of this list (pinned last in the table markup, the registration grammar) and
 * keeps the worklist's own 诊断 verb. The old nine-column set (来源 column +
 * 诊断医生) retires: 来源 rides the patient cell's line 2, 报告医生 holds the
 * report-domain slot. us-worklist-ops-columns (AD-7/AD-8): the type/body pair
 * inserts between 检查时间 and 检查项目 (the backend projection verbatim) and the
 * apply doctor+dept pair merges into ONE two-line column at the row tail. */
const WORKLIST_COLUMNS: { key: string; label: string; head?: React.CSSProperties }[] = [
  { key: 'patient', label: '患者', head: { width: 220, minWidth: 220 } },
  { key: 'status', label: '状态', head: { width: 110, minWidth: 110 } },
  // 影像号 (patId — the card's 影像号 grammar): right after 状态, where the
  // modality-relevant number pairs with the state (the registration order).
  { key: 'patId', label: '影像号', head: { width: 160, minWidth: 160 } },
  { key: 'createTime', label: '登记时间', head: { width: 175, minWidth: 175 } },
  { key: 'examRoom', label: '检查室', head: { width: 130, minWidth: 130 } },
  { key: 'accessionNo', label: '检查号', head: { width: 160, minWidth: 160 } },
  { key: 'examTime', label: '检查时间', head: { width: 175, minWidth: 175 } },
  // the type/body pair (us-worklist-ops-columns AD-8, the backend projection):
  // 检查类型 = the catalog modality token VERBATIM (dict-1024 values ARE the
  // tokens; a US-station page reads a constant US — accepted), 检查部位 = the
  // resolved exam-body display name. examType joins the centered family,
  // examBody the left secondary-ink family.
  { key: 'examType', label: '检查类型', head: { width: 100, minWidth: 100 } },
  { key: 'examBody', label: '检查部位', head: { width: 160, minWidth: 160 } },
  { key: 'items', label: '检查项目', head: { width: 200, minWidth: 200 } },
  // the merged number column: the snapshot's 就诊卡号/住院号/床位号 fold into ONE
  // two-line column (header 就诊卡号/住院号) — the registration grammar.
  { key: 'cardNo', label: '就诊卡号/住院号', head: { width: 200, minWidth: 200 } },
  { key: 'registrar', label: '检查医生', head: { width: 120, minWidth: 120 } },
  // the report pair + 临床诊断 (the registration order: 报告时间 precedes 报告
  // 医生; both hold CONSTANT placeholder cells until the report workflow lands).
  { key: 'reportTime', label: '报告时间', head: { width: 175, minWidth: 175 } },
  { key: 'reportDoc', label: '报告医生', head: { width: 120, minWidth: 120 } },
  { key: 'note', label: '临床诊断', head: { width: 190, minWidth: 190 } },
  // the HIS apply tail: 申请时间 holds its own column and the doctor+dept pair
  // merges into ONE two-line column (us-worklist-ops-columns AD-7 — the
  // 就诊卡号/住院号 merged-column grammar).
  { key: 'applyTime', label: '申请时间', head: { width: 200, minWidth: 200 } },
  { key: 'applyDocDept', label: '申请医生/科室', head: { width: 160, minWidth: 160 } },
]

// ── the column-preference model (the registration D3/D4 model's mirror — the
// 2026-12-02 user ask 诊断页缺少列设置): the localStorage record under
// COLUMNS_KEY is {order, hidden}: `order` = the FULL key permutation — 患者
// pinned at slot 0 (never draggable/hidden) and the ops column absent (pinned
// last in the table) — `hidden` = the hidden subset of the hideable keys.
// Sections AND the table render FROM the order (projection), so a toggled row
// keeps its slot and drag commits a full-key permutation. The v2 key
// (us-worklist-ops-columns AD-8, 2026-12-03): the type/body insert + the apply
// merge re-ruled the default order — v1 records under 'us-worklist.columns.v1'
// carry slots remembered from the RETIRED order (the registration v2-bump
// precedent), and a remembered slot masks the new default. The bump degrades
// those stale records to the defaults — no migration code. Convention: bump per
// default-order re-rule, stable across releases.
const COLUMNS_KEY = 'us-worklist.columns.v2'

type WideColumn = (typeof WORKLIST_COLUMNS)[number]
const COLUMN_LABELS: Record<string, string> = Object.fromEntries(
  WORKLIST_COLUMNS.map((col) => [col.key, col.label] as const),
)
const COLUMN_BY_KEY: Record<string, WideColumn> = Object.fromEntries(
  WORKLIST_COLUMNS.map((col) => [col.key, col] as const),
)
const DEFAULT_ORDER = WORKLIST_COLUMNS.map((col) => col.key)
const HIDEABLE_KEYS = DEFAULT_ORDER.filter((key) => key !== 'patient')

interface ColumnPrefs {
  order: string[]
  hidden: string[]
}

/** The stored permutation → the normalized full-key order: 患者 pins first, the
 *  stored hideable permutation holds, unknown/missing keys repair to the default
 *  slots (the invariant `order` always holds every WORKLIST_COLUMNS key). (The
 *  registration helper's mirror.) */
const normalizeOrder = (stored: string[]): string[] => [
  'patient',
  ...stored.filter((key) => key !== 'patient'),
  ...HIDEABLE_KEYS.filter((key) => !stored.includes(key)),
]

/** The {order, hidden} reader (the registration helper's mirror, D3): the new
 *  shape wins — either half may ride alone, the absent half falls back to its
 *  default. A legacy flat {key: boolean} map migrates FREE: no `order`/`hidden`
 *  array → default order + `hidden` derived from the truthy keys (a 患者 truthy
 *  entry degrades away — patient is never hideable). */
const readColumnPrefs = (): ColumnPrefs => {
  try {
    const raw: unknown = JSON.parse(localStorage.getItem(COLUMNS_KEY) ?? 'null')
    if (raw && typeof raw === 'object' && !Array.isArray(raw)) {
      const rec = raw as Record<string, unknown>
      if (Array.isArray(rec.order) || Array.isArray(rec.hidden)) {
        const order = Array.isArray(rec.order)
          ? [...new Set(rec.order.filter((key): key is string => typeof key === 'string' && DEFAULT_ORDER.includes(key)))]
          : []
        const hiddenKeys = new Set(
          Array.isArray(rec.hidden)
            ? rec.hidden.filter((key): key is string => typeof key === 'string' && HIDEABLE_KEYS.includes(key))
            : [],
        )
        const normalized = normalizeOrder(order)
        return { order: normalized, hidden: normalized.filter((key) => hiddenKeys.has(key)) }
      }
      // the legacy flat map: truthy keys = hidden — a 患者 truthy entry is inert
      // chrome and degrades away
      const legacyKeys = new Set(Object.keys(rec).filter((key) => rec[key] === true))
      const normalized = normalizeOrder([])
      return { order: normalized, hidden: normalized.filter((key) => key !== 'patient' && legacyKeys.has(key)) }
    }
  } catch {
    // a corrupt record degrades to the defaults
  }
  return { order: normalizeOrder([]), hidden: [] }
}

/** The value-keyed dict projection for string-token selects (value = label = the
 * dict text). (The registration helper's mirror — D5.) */
const valueKeyedOptions = (dictItems: DictItem[]) =>
  dictItems
    .filter((item) => item.value)
    .map((item) => ({ value: item.value as string, label: item.value as string }))

export default function UsWorklistPage() {
  const { token } = theme.useToken()
  const navigate = useNavigate()
  const [messageApi, contextHolder] = message.useMessage()

  // us-wide-band-collapse-web: the band's extras layer (检查时间 → 申请科室)
  // collapses by default — the restored D2 伸展 (2026-12-01 ruling supersedes the
  // 2026-11-30 always-visible single row)
  const [extrasOpen, setExtrasOpen] = useState(false)
  // The status labels + colors (dict-1032 报告状态 through the session resolver):
  // the state SEEDS with the bridge fallback so the chips render before the wire
  // lands and survive a dict failure (the registration's display-vocabulary
  // deviation — never blocks, never blanks).
  const [statusLabels, setStatusLabels] = useState<ReportStatusLabel[]>(
    reportStatusFallbackLabels(US_REPORT_STATUS_DICT_ID),
  )
  // the dict-driven vocabularies: 性别 1004 (the patient cell's 性别 label) and
  // 患者来源 1023 (the 患者来源 multi-select) — ID-ANCHORED (dict-lookup-by-id
  // ruling); a failed batch degrades to an empty set, never blocking the page.
  const dicts = useDictItems([GENDER_DICT_ID, PATIENT_SOURCE_DICT_ID], messageApi)
  const genderItems = dicts[GENDER_DICT_ID]
  const patientSourceItems = dicts[PATIENT_SOURCE_DICT_ID]
  // the exam-room directory (the 检查室 multi-select's data source; the load
  // runs ONCE on mount, a 403 degrades to the honest empty options + the
  // notFoundContent flip — the field itself stays live, never a dead input)
  const [stationRooms, setStationRooms] = useState<StationRoomRow[]>([])
  const [roomsFailed, setRoomsFailed] = useState(false)

  const [filters, setFilters] = useState<WorklistFilters>(defaultFilters)
  const [counts, setCounts] = useState<Record<UsOrderStatus, number> | null>(null)
  const [rows, setRows] = useState<UsOrderView[]>([])
  const [total, setTotal] = useState(0)
  const [pageNum, setPageNum] = useState(1)
  const [pageSize] = useState(20)
  const [loading, setLoading] = useState(false)
  // the column preferences (the registration batch-3 model's mirror — the
  // 2026-12-02 user ask 诊断页缺少列设置): the {order, hidden} record rides
  // localStorage under the page's own key
  const [columnPrefs, setColumnPrefs] = useState<ColumnPrefs>(readColumnPrefs)

  // the 我的查询 state (the registration batch-4 popover idiom): the saved list +
  // the save dialog; the mount prefetch also applies the default saved filter
  // (present keys only — the today defaults survive an absent key)
  const [savedFilters, setSavedFilters] = useState<SearchFilterView[]>([])
  const [myQueriesOpen, setMyQueriesOpen] = useState(false)
  const [saveDialogOpen, setSaveDialogOpen] = useState(false)
  const [saveName, setSaveName] = useState('')
  // the 申请单 modal state (us-worklist-ops-columns-web W2 — the RCP
  // openApplication mirror): the row under inspection, null = closed — the
  // READ-ONLY fact sheet renders from the row alone (design D3)
  const [applyModalRow, setApplyModalRow] = useState<UsOrderView | null>(null)
  // the auto-refresh defaults ON (us-worklist-style-sync-web 2026-12-01 — the
  // registration board pick's mirror): the list should stay live without anyone
  // remembering to flip the switch — the 30s interval re-runs the current page +
  // the status counts (off = explicit opt-out)
  const [autoRefresh, setAutoRefresh] = useState(true)

  // ── the status helpers (the CHIP model — us-report-status-dict D3: the page
  // state carries the TOKEN union, the chip owns the selection granularity) ──
  // The token→chip index for ROW rendering: each machine token resolves to its
  // covering chip (the merged 待诊断 chip answers for BOTH REGISTERED and
  // IN_EXAM — the row stripe/hue/label read through it).
  const chipIndex = useMemo(() => reportStatusChipIndex(statusLabels), [statusLabels])
  // A chip is active iff its WHOLE token set is present (the state is always a
  // union of whole chip token-sets — the toggle is the only writer).
  const chipActive = (chip: ReportStatusLabel) =>
    chip.tokens.length > 0 && chip.tokens.every((item) => filters.status.includes(item))
  // The per-chip meter: the SUM of the member-token counts (待诊断 = REGISTERED
  // + IN_EXAM) — the statusCounts endpoint keeps its per-token shape, the
  // aggregation is frontend-only (the coordination merged-chip contract).
  const chipCount = (chip: ReportStatusLabel) =>
    chip.tokens.reduce((sum, item) => sum + (counts?.[item] ?? 0), 0)
  const toggleChip = (chip: ReportStatusLabel) => {
    setFilters((prev) => ({
      ...prev,
      status: chipActive(chip)
        ? prev.status.filter((item) => !chip.tokens.includes(item))
        : [...prev.status, ...chip.tokens.filter((item) => !prev.status.includes(item))],
    }))
  }
  const statusHue = (status: UsOrderStatus) => chipIndex.get(status)?.hue ?? null
  const statusLabel = (status: UsOrderStatus) => chipIndex.get(status)?.label ?? status

  // the pregnancy suffix (the registration helper's mirror — the identity line
  // owns it: 孕周 rides the patient cell's line 2 after the age)
  const rowPregnancy = (row: UsOrderView) =>
    row.pregnancyStatus
      ? `${row.pregnancyStatus}${row.gestationalWeeks ? `${row.gestationalWeeks}周` : ''}`
      : null

  // ── the shared wide-table styles (the registration idiom's mirror) ─────────
  // us-worklist-style-sync-web: the split bandSurface cards retired — the page
  // renders ONE rail card (the registration wide-state surface), its card chrome
  // rides inline on the card div.
  const line = token.colorBorderSecondary
  // the chips = the prototype's .schip pill + the checkbox glyph (user ruling
  // 2026-11-26) + the roomy monospace count; the hue tints the selected state.
  const schipStyle = (active: boolean, hue: string | null) => {
    const pair = hueChipColors(hue, token)
    return {
      display: 'inline-flex', alignItems: 'center', gap: 6, height: 28, padding: '0 10px',
      borderRadius: 999, cursor: 'pointer', userSelect: 'none' as const,
      // 16px pill ink (2026-12-04 user ruling — the 18px token scale read large)
      fontSize: 16,
      lineHeight: 1.2, whiteSpace: 'nowrap' as const,
      border: `1px solid ${active ? pair.color : token.colorBorder}`,
      background: active ? pair.background : token.colorBgContainer,
      // round 2 (user ruling 2026-12-02): the active fill is the SATURATED hue —
      // the label ink stays the default black (the count suffix inherits it)
      color: active ? token.colorText : token.colorTextSecondary,
    }
  }
  const chipCheckStyle = (active: boolean, hue: string | null) => {
    const pair = hueChipColors(hue, token)
    return {
      width: 14, height: 14, flex: '0 0 auto', borderRadius: 3,
      display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
      border: `1px solid ${active ? pair.color : token.colorBorder}`,
      background: active ? pair.color : token.colorBgContainer,
      color: token.colorBgContainer, fontSize: 10, lineHeight: 1,
    }
  }
  // the band's field chrome (D2): the label span + the nowrap label+control
  // wrapper (the prototype's .lb/.qf). User ruling 2026-11-30: labels ride
  // token.fontSize so the band's labels and the table headers match exactly;
  // the uniform-grid chrome pins the label at a 4-char width (4em — em tracks
  // the token) so every control starts at the same offset; each field span is a
  // grid item of the auto-fill band grid — a viewport-driven wrap snaps to
  // column edges (never the ragged flex flow).
  const qLabelStyle: React.CSSProperties = { flex: 'none', width: '4em', fontSize: token.fontSize, color: token.colorTextSecondary, whiteSpace: 'nowrap' }
  const qFieldStyle: React.CSSProperties = { display: 'flex', alignItems: 'center', gap: 6, minWidth: 0 }
  const thStyle: React.CSSProperties = {
    textAlign: 'left', fontWeight: 500, color: token.colorTextSecondary,
    fontSize: token.fontSize,
    background: token.colorFillQuaternary, borderBottom: `1px solid ${line}`, padding: '6px 8px', whiteSpace: 'nowrap',
  }
  const tdStyle: React.CSSProperties = {
    borderBottom: `1px solid ${token.colorFillSecondary}`, padding: '9px 8px', verticalAlign: 'middle',
  }
  // the sticky wide-head cells ride an OPAQUE composite backdrop — the bare
  // colorFillQuaternary is translucent and scrolled rows bleed through a pinned
  // cell (the registration's fix round 1).
  const stickyHeadStyle: React.CSSProperties = {
    position: 'sticky', top: 0, zIndex: 2,
    backgroundImage: `linear-gradient(${token.colorFillQuaternary}, ${token.colorFillQuaternary})`,
    backgroundColor: token.colorBgContainer,
  }
  // the pinned ops BODY cells: the row's own solid background family + the left
  // shadow divider (the registration batch-7 D8 idiom).
  const stickyBodyStyle: React.CSSProperties = {
    position: 'sticky', right: 0,
    backgroundImage: `linear-gradient(${token.colorBgContainer}, ${token.colorBgContainer})`,
    backgroundColor: token.colorBgContainer,
  }
  const opsPinShadow = `-1px 0 0 ${line}`

  // the pinned patient column (the registration RCP double-pin ruling's mirror —
  // the 2026-12-02 column sync): the head cell rides sticky top+LEFT with z3 (it
  // lifts over the sibling sticky-top th's); the body cells mirror
  // stickyBodyStyle — the solid row background under the gradient overlay + the
  // right divider. No zIndex on the body cell: with both pins at z auto the
  // DOM-later ops cell wins the overlap collision — actions never hide.
  const patientPinShadow = `1px 0 0 ${line}`
  const patientHeadStyle: React.CSSProperties = { left: 0, zIndex: 3, boxShadow: patientPinShadow }
  const stickyFirstBodyStyle: React.CSSProperties = {
    position: 'sticky', left: 0,
    backgroundImage: `linear-gradient(${token.colorBgContainer}, ${token.colorBgContainer})`,
    backgroundColor: token.colorBgContainer,
    boxShadow: patientPinShadow,
  }

  // the patient-source tag (the registration pick's mirror, byte-faithful to its
  // current grammar — the 2026-12-02 column sync): an OUTLINED tag — colored text
  // with the matching currentcolor border, transparent fill. The font does NOT
  // shrink (the registration ruling "来源字体不要变小"); the optional size keeps
  // each surface's own scale. The BOX carries the room: height 24 + 8px side
  // padding + 48px floor ("边框压到文字" fix). Hues = the ruled LOW-SATURATION cool
  // trio (`sourceTagHues`, the sanctioned hex home); 急诊 keeps the alarm token
  // red. Unmapped sources fall back to plain tertiary text.
  const SOURCE_TAG_HUE: Record<string, string> = {
    ...sourceTagHues,
    急诊: token.colorError,
  }
  const sourceTag = (source: string | null | undefined, size?: number) => {
    if (!source) return null
    const hue = SOURCE_TAG_HUE[source]
    if (!hue) return <span style={{ color: token.colorTextTertiary }}>{source}</span>
    return (
      <span
        style={{
          display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
          flex: 'none', minWidth: 48, height: 24, padding: '0 8px',
          lineHeight: '24px', ...(size ? { fontSize: size } : {}),
          color: hue, border: `1px solid ${hue}`, borderRadius: 4,
        }}
      >
        {source}
      </span>
    )
  }

  // the wide-table row stripe (the registration wide idiom's mirror, D7 — synced
  // to the 2026-12-02 column pass): the dict-tag hue map + the CANCELLED diagonal
  // hatch + the PRE_REGISTERED gray dash (card stripe parity — the wide rows scan
  // like the cards). The dash marks the FUTURE booking only (the registration
  // 2026-12-02 future-ness ruling, mirrored): once the exam day arrives (booking
  // date ≤ today) the prereg row reads its status hue like any live order.
  const rowStripe = (row: UsOrderView) =>
    row.status === 'CANCELLED'
      ? `repeating-linear-gradient(45deg, ${token.colorTextQuaternary} 0 3px, transparent 3px 6px)`
      : (row.registrationType === 'PRE_REGISTERED' && dayjs(row.bookingTime).isAfter(dayjs(), 'day'))
        ? `repeating-linear-gradient(180deg, ${token.colorTextQuaternary} 0 6px, transparent 6px 10px)`
        : ({ blue: token.colorPrimary, green: token.colorSuccess, amber: token.colorWarning, red: token.colorError } as Record<string, string>)[statusHue(row.status) ?? ''] ?? 'transparent'

  // the wide-table status pill (the registration wideStatusChip's mirror — the
  // dict-1032 tag hue through the same token map): the RCP pill grammar — roomy
  // side padding, line-height 1, weight 400. User ruling 2026-12-02 (the RCP
  // status-tag look, 字体默认黑/背景色改变): the hue carries on the BACKGROUND —
  // the label keeps the default black ink; round 6 adds the solid-hue hairline
  // (the selected filter chip's border grammar).
  const statusChip = (row: UsOrderView) => {
    const pair = hueChipColors(statusHue(row.status), token)
    return (
      <span
        data-status-hue={statusHue(row.status)}
        style={{
          display: 'inline-block', padding: '6px 12px',
          lineHeight: 1, borderRadius: 999, whiteSpace: 'nowrap', fontWeight: 400,
          textAlign: 'center', fontSize: 16,
          border: `1px solid ${pair.color}`,
          background: pair.background,
          color: token.colorText,
        }}
      >
        {statusLabel(row.status)}
      </span>
    )
  }

  // ── the column-preference ops (the registration batch-3 model's mirror — the
  // 2026-12-02 user ask 诊断页缺少列设置) ──────────────────────────────────────
  const persistColumns = (next: ColumnPrefs) => {
    setColumnPrefs(next)
    localStorage.setItem(COLUMNS_KEY, JSON.stringify(next))
  }
  // a toggle moves the row between the sections AND hides/shows the column live;
  // the order keeps every key's slot so a returning key re-enters where it was
  const toggleColumn = (key: string) => {
    if (!HIDEABLE_KEYS.includes(key)) return
    persistColumns({
      order: columnPrefs.order,
      hidden: columnPrefs.hidden.includes(key)
        ? columnPrefs.hidden.filter((hidden) => hidden !== key)
        : [...columnPrefs.hidden, key],
    })
  }
  const resetColumns = () => persistColumns({ order: [...DEFAULT_ORDER], hidden: [] })
  // the HTML5 DnD contract (the registration D4 prototype script, proven in
  // jsdom): dragstart records the key; dragover live-moves the row before/after
  // the target by the pointer half (getBoundingClientRect); dragend reads the
  // shown-section DOM order and commits the full-key permutation (the hidden
  // tail keeps its stored slots). No drag library.
  const dragKeyRef = useRef<string | null>(null)
  const shownListRef = useRef<HTMLDivElement | null>(null)
  const onColumnDragStart = (key: string) => (event: React.DragEvent<HTMLDivElement>) => {
    dragKeyRef.current = key
    event.dataTransfer?.setData('text/plain', key)
  }
  const onColumnDragOver = (key: string) => (event: React.DragEvent<HTMLDivElement>) => {
    event.preventDefault()
    const dragKey = dragKeyRef.current
    if (!dragKey || dragKey === key) return
    const rect = event.currentTarget.getBoundingClientRect()
    const after = event.clientY - rect.top > rect.height / 2
    const dragged = shownListRef.current?.querySelector(`[data-col="${dragKey}"]`) ?? null
    if (dragged && event.currentTarget.parentNode) {
      event.currentTarget.parentNode.insertBefore(dragged, after ? event.currentTarget.nextSibling : event.currentTarget)
    }
  }
  const onColumnDragEnd = () => {
    const dragKey = dragKeyRef.current
    dragKeyRef.current = null
    if (!dragKey) return
    const shownKeys = Array.from(shownListRef.current?.querySelectorAll('[data-col]') ?? [])
      .map((el) => el.getAttribute('data-col'))
      .filter((key): key is string => key !== null)
    persistColumns({
      order: normalizeOrder([...shownKeys, ...columnPrefs.order.filter((key) => !shownKeys.includes(key))]),
      hidden: columnPrefs.hidden,
    })
  }
  // the popover row: handle (Holder / the 患者 lock) + label + visibility switch;
  // the fixed 患者 row is not draggable and its switch rides disabled-checked
  const renderColumnRow = (key: string) => {
    const fixed = key === 'patient'
    const shown = !columnPrefs.hidden.includes(key)
    return (
      <div
        key={key}
        data-col={key}
        draggable={!fixed && shown}
        onDragStart={shown && !fixed ? onColumnDragStart(key) : undefined}
        onDragOver={shown && !fixed ? onColumnDragOver(key) : undefined}
        onDragEnd={shown && !fixed ? onColumnDragEnd : undefined}
        style={{
          display: 'flex',
          alignItems: 'center',
          gap: 8,
          padding: '3px 6px',
          borderRadius: token.borderRadius,
        }}
      >
        {fixed ? (
          <LockOutlined style={{ color: token.colorTextTertiary, flex: 'none' }} />
        ) : (
          <HolderOutlined style={{ color: token.colorTextTertiary, cursor: shown ? 'grab' : undefined, flex: 'none' }} />
        )}
        <span style={{ flex: 1, fontSize: 16 }}>{COLUMN_LABELS[key]}</span>
        <Switch
          size="small"
          aria-label={COLUMN_LABELS[key]}
          checked={shown}
          disabled={fixed}
          onChange={() => toggleColumn(key)}
        />
      </div>
    )
  }

  // the visible column list (the registration batch-3 grammar's mirror — the
  // 2026-12-02 final ruling 把列都加上 supersedes the same-day data-empty
  // suppression trial: the worklist renders the FULL 18-column set exactly like
  // the registration wide list, the placeholder pair and the unfilled HIS/doctor
  // columns riding their blank cells): the stored order minus the manually
  // hidden set, mapped to the column defs — 患者 rides order's slot 0
  // (normalizeOrder pins it), the ops column stays the pinned last <th> in the
  // table markup
  const wideCols = columnPrefs.order
    .filter((key) => !columnPrefs.hidden.includes(key))
    .map((key) => COLUMN_BY_KEY[key])
    .filter((col): col is WideColumn => col !== undefined)

  // the per-key cell base style — the registration wideCellStyle's mirror (the
  // 2026-12-02 column sync rides it key-for-key)
  const wideCellStyle = (key: string): React.CSSProperties => {
    switch (key) {
      case 'items':
      case 'registrar':
      case 'reportDoc':
      case 'reportTime':
      // 检查部位 rides the left secondary-ink family (us-worklist-ops-columns
      // AD-8 — the old apply pair's family)
      case 'examBody':
        return { ...tdStyle, color: token.colorTextSecondary }
      // the centered stamp family (the registration ruling set: 影像号/检查号/
      // 申请时间居中 then the default-font unification): center + nowrap —
      // 检查类型 joins it (AD-8, the RCP modality-column mirror)
      case 'examRoom':
      case 'examTime':
      case 'createTime':
      case 'accessionNo':
      case 'patId':
      case 'applyTime':
      case 'examType':
        return { ...tdStyle, textAlign: 'center', whiteSpace: 'nowrap', color: token.colorTextSecondary }
      case 'status':
        return { ...tdStyle, textAlign: 'center' }
      // the merged columns (the number pair + the AD-7 doctor/dept pair): the
      // td keeps the nowrap secondary-ink family; line 2 reads the PATIENT
      // line-2 grammar (16px tertiary)
      case 'cardNo':
      case 'applyDocDept':
        return { ...tdStyle, whiteSpace: 'nowrap', color: token.colorTextSecondary }
      case 'note':
        // the cap rides the column width — the ellipsis clips only the
        // pathological diagnosis, never the viewport
        return { ...tdStyle, color: token.colorTextTertiary, maxWidth: 172, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }
      default:
        return tdStyle
    }
  }

  // the per-key cell content — the registration wideCellContent's mirror (the
  // 2026-12-02 column sync rides it cell-for-cell): the two-line patient cell,
  // the items hover tooltip, the merged number column, the placeholder report
  // pair, the type/body pair + the merged apply column
  const wideCellContent = (row: UsOrderView, key: string): ReactNode => {
    const snap = row.patientSnapshot
    switch (key) {
      case 'patient': {
        // the RCP UserInfoColumn shape (the registration ruling, mirrored):
        // line 1 = 姓名 ALONE at the name scale (18px / weight 500 / ellipsis —
        // ellipsis — the full name rides the title) with the 急 red mark after it
        // (16px / 500 — the BOTH-marks grammar); line 2 = 来源 tag + 性别·年龄
        // (16px / 500 default ink — never gray) + the pregnancy cyan suffix. A
        // 占位 snapshot (name null) renders the dimmed 无名氏 + the dashed tag.
        const genderAge = [
          snap?.gender != null ? resolveDictLabel(genderItems, snap.gender) : '',
          snap?.age ?? '',
        ].filter(Boolean).join(' · ')
        const pregnancy = rowPregnancy(row)
        const placeholder = snap?.name == null
        return (
          <>
            <div style={{ display: 'flex', alignItems: 'center', gap: 5, minWidth: 0 }}>
              <span
                style={{
                  fontSize: 18, fontWeight: 500, ...(placeholder ? { color: token.colorTextTertiary } : {}),
                  overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap',
                }}
                title={snap?.name ?? '无名氏'}
              >
                {snap?.name ?? '无名氏'}
              </span>
              {placeholder && (
                <span style={{ fontSize: 12, padding: '0 6px', lineHeight: '18px', borderRadius: 3, border: `1px dashed ${token.colorBorder}`, color: token.colorTextTertiary, background: token.colorBgContainer }}>
                  占位
                </span>
              )}
              {row.emgFlag === 1 && (
                <span style={{ flex: 'none', marginLeft: 8, fontSize: 16, fontWeight: 500, color: token.colorError, whiteSpace: 'nowrap' }}>急</span>
              )}
            </div>
            {(snap?.patientSource || genderAge || pregnancy) && (
              <div style={{ display: 'flex', alignItems: 'center', gap: 5, marginTop: 2 }}>
                {sourceTag(snap?.patientSource, 16)}
                {genderAge && <span style={{ fontSize: 16, fontWeight: 500, color: token.colorText, whiteSpace: 'nowrap' }}>{genderAge}</span>}
                {pregnancy && <span style={{ flex: 'none', fontSize: 16, color: token.colorInfo, whiteSpace: 'nowrap' }}> · {pregnancy}</span>}
              </div>
            )}
          </>
        )
      }
      case 'items': {
        // the registration grammar: the column-width cap + the AntD hover Tooltip
        // listing EVERY item one per line (the native title retires — no
        // double-bubble)
        const itemNames = (row.examItems ?? []).map((item) => item.itemName)
        return (
          <Tooltip
            title={itemNames.length ? (
              <div>{itemNames.map((name, i) => <div key={i}>{name}</div>)}</div>
            ) : undefined}
          >
            <span style={{ display: 'inline-block', maxWidth: 182, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
              {itemNames.join('、')}
            </span>
          </Tooltip>
        )
      }
      case 'examRoom':
        // the cap rides the column width (112 in the 130 column); an absent room
        // renders BLANK (the registration no-filler grammar)
        return (
          <span style={{ display: 'inline-block', maxWidth: 112, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }} title={row.roomName ?? undefined}>
            {row.roomName ?? ''}
          </span>
        )
      case 'status':
        return statusChip(row)
      case 'accessionNo':
        return row.accessionNo
      // the merged number column: line 1 = the 就诊卡号; line 2 = 住院号/床号 —
      // the / separator, a bare bed value gains the 床 suffix, and the line reads
      // the PATIENT line-2 grammar (16px tertiary). An absent line renders NOTHING
      // — the no-em-dash-filler ruling.
      case 'cardNo': {
        const bed = snap?.bedNumber
          ? (snap.bedNumber.endsWith('床') ? snap.bedNumber : `${snap.bedNumber}床`)
          : ''
        const bedLine = [snap?.admissionNumber, bed]
          .filter((v): v is string => !!v)
          .join('/')
        return (
          <>
            {snap?.cardNo ? <div>{snap.cardNo}</div> : null}
            {bedLine ? <div style={{ fontSize: 16, color: token.colorTextTertiary, marginTop: 2 }}>{bedLine}</div> : null}
          </>
        )
      }
      case 'patId':
        return snap?.patId ?? ''
      case 'examTime':
        // the anchor — bookingTime when set else createTime (the card's read)
        return formatStamp(row.bookingTime || row.createTime, 'YYYY-MM-DD HH:mm')
      // the type/body pair (us-worklist-ops-columns AD-8): the backend's
      // catalog-joined aggregates VERBATIM — the frontend never re-joins the
      // catalog; a null projection renders BLANK (no em-dash filler), the raw
      // token renders as-is
      case 'examType':
        // the RCP `.modality-tag` mirror (user ruling 2026-12-03: 检查类型参照rcp
        // 带样式): the primary hue at 30% alpha + weight 600 at 26px (user ruling
        // 2026-12-07: 检查类型字号加大); the token renders as-is, blank when
        // null (the no-filler grammar)
        return row.examType ? (
          <span data-modality-tag style={{ fontSize: 26, fontWeight: 600, color: token.colorPrimary, opacity: 0.3 }}>
            {row.examType}
          </span>
        ) : ''
      case 'examBody':
        // the items grammar mirrored (user ruling 2026-12-03: 和检查项目一样——过长
        // 省略 + 悬停提示全文): the column-width cap + the AntD Tooltip; blank when
        // null (the no-filler grammar)
        return (
          <Tooltip title={row.examBody ?? undefined}>
            <span style={{ display: 'inline-block', maxWidth: 142, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
              {row.examBody ?? ''}
            </span>
          </Tooltip>
        )
      case 'registrar':
        // user ruling 2026-12-03: 检查医生 ≠ 登记操作人 — the registrarName wire
        // field (us-order-registrar-column) stays but the UI STOPS consuming it:
        // the exam-performer domain lands the real source, the cell renders BLANK
        // until then (the column keeps its slot in the mirror)
        return ''
      // the merged apply column (AD-7 — the cardNo cell's two-line grammar):
      // L1 = the doctor (default ink, ellipsis + title), L2 = the department
      // (16px tertiary); either line renders NOTHING when its value is absent
      case 'applyDocDept':
        return (
          <>
            {row.applyDoctor ? (
              <div style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }} title={row.applyDoctor}>
                {row.applyDoctor}
              </div>
            ) : null}
            {row.applyDept ? <div style={{ fontSize: 16, color: token.colorTextTertiary, marginTop: 2 }}>{row.applyDept}</div> : null}
          </>
        )
      case 'applyTime':
        return row.applyTime ?? ''
      case 'reportDoc':
      case 'reportTime':
        // CONSTANT placeholders — no wire field until the report workflow
        // proposal lands their source (blank cells — no em-dash filler)
        return ''
      case 'createTime':
        // 登记时间 = the audit create_time stamp
        return formatStamp(row.createTime, 'YYYY-MM-DD HH:mm')
      case 'note':
        // the title affordance: the ellipsized diagnosis stays reachable; absent
        // renders BLANK — the no-data-no-display project rule 2026-12-03
        return <span title={row.note ?? undefined}>{row.note ?? ''}</span>
      default:
        return null
    }
  }

  // ── the query-band wiring (the registration D1 idiom's mirror) ─────────────
  // the band pickers derive from the SAME filter fields the query reads — no
  // parallel range state can drift (重置 restores the defaults).
  // D1's preset group (prototype §贰③): re-derived per render so a midnight
  // rollover never serves stale anchors.
  const rangePresets: { label: string; value: [Dayjs, Dayjs] }[] = [
    { label: '今天', value: [dayjs(), dayjs()] },
    { label: '昨天', value: [dayjs().subtract(1, 'day'), dayjs().subtract(1, 'day')] },
    { label: '近7天', value: [dayjs().subtract(6, 'day'), dayjs()] },
    { label: '近30天', value: [dayjs().subtract(29, 'day'), dayjs()] },
  ]
  // the 检查时间 anchor range (the band's LEAD, 2026-12-02): the backend anchors
  // COALESCE(booking_time, create_time) behind the SAME applyTimeStart/End
  // params — the frontend completes the full-day bounds and never sends the
  // predicate. The diagnostic day query IS exam-time, so the pair OWNS the
  // today default; the presets stay for the manual sweep.
  // The range pairs complete the SAME full-day bounds, parameterized over the
  // filter keys — the lead 检查时间 pair's today default LIVES in the filters
  // state (the band owns the page's day query — no external datenav to fall
  // back to); the demoted 登记时间 pair rides EMPTY (a user-clear is an honest
  // 不过滤 and 重置 restores the default bounds).
  const onFilterRangeChange =
    (startKey: 'applyTimeStart' | 'createTimeStart' | 'reportTimeStart' | 'hisApplyTimeStart', endKey: 'applyTimeEnd' | 'createTimeEnd' | 'reportTimeEnd' | 'hisApplyTimeEnd') =>
    (values: [Dayjs | null, Dayjs | null] | null) => {
      const start = values?.[0]
      const end = values?.[1]
      if (start && end) {
        setFilters((prev) => ({
          ...prev,
          [startKey]: start.format('YYYY-MM-DD 00:00:00'),
          [endKey]: end.format('YYYY-MM-DD 23:59:59'),
        }))
      } else {
        setFilters((prev) => ({ ...prev, [startKey]: '', [endKey]: '' }))
      }
    }
  // the pickers derive from the SAME filter fields (the D1 no-drift rule); the
  // 检查时间 lead DISPLAYS its today default straight from the state.
  const filterRangeValue = (start: string, end: string): [Dayjs, Dayjs] | null =>
    start && end ? [dayjs(start), dayjs(end)] : null
  const applyTimeRangeValue = filterRangeValue(filters.applyTimeStart, filters.applyTimeEnd)
  const createTimeRangeValue = filterRangeValue(filters.createTimeStart, filters.createTimeEnd)
  const reportTimeRangeValue = filterRangeValue(filters.reportTimeStart, filters.reportTimeEnd)
  const hisApplyTimeRangeValue = filterRangeValue(filters.hisApplyTimeStart, filters.hisApplyTimeEnd)

  // ── the wire (pageOrders + statusCounts ride the SAME filter state) ────────
  const load = useCallback(
    async (page: { pageNum: number; pageSize: number }) => {
      setLoading(true)
      try {
        const result = await pageOrders({
          pageNum: page.pageNum,
          pageSize: page.pageSize,
          status: filters.status,
          roomId: filters.roomId,
          accessionNo: filters.accessionNo,
          patientName: filters.patientName,
          patientSource: filters.patientSource,
          cardNo: filters.cardNo,
          examItemName: filters.examItemName,
          // the IN-set arrays ride raw — the serializer drops an empty set (不过滤)
          // 2026-12-02 ruling: the 检查时间 pair (the band's lead, default today)
          // bounds the exam-time anchor; the 登记时间 pair rides raw (empty = 不过滤)
          createTimeStart: filters.createTimeStart,
          createTimeEnd: filters.createTimeEnd,
          applyTimeStart: filters.applyTimeStart,
          applyTimeEnd: filters.applyTimeEnd,
          reportDoc: filters.reportDoc,
          reportTimeStart: filters.reportTimeStart,
          reportTimeEnd: filters.reportTimeEnd,
          hisApplyTimeStart: filters.hisApplyTimeStart,
          hisApplyTimeEnd: filters.hisApplyTimeEnd,
          hisApplyDoctor: filters.hisApplyDoctor,
          hisApplyDept: filters.hisApplyDept,
        })
        setRows(result.records)
        setTotal(result.total)
      } catch (error) {
        messageApi.error(error instanceof ApiError ? error.msg : '诊断加载失败')
      } finally {
        setLoading(false)
      }
    },
    [filters, messageApi],
  )

  const loadCounts = useCallback(async () => {
    try {
      // the meter parity: the SAME composed conditions the page query sends (no
      // status filter — the meter IS per-status), so the chips narrow identically
      // with the list (the registration loadCounts idiom).
      setCounts(await statusCounts({
        roomId: filters.roomId,
        accessionNo: filters.accessionNo,
        patientName: filters.patientName,
        patientSource: filters.patientSource,
        cardNo: filters.cardNo,
        examItemName: filters.examItemName,
        createTimeStart: filters.createTimeStart,
        createTimeEnd: filters.createTimeEnd,
        applyTimeStart: filters.applyTimeStart,
        applyTimeEnd: filters.applyTimeEnd,
        reportDoc: filters.reportDoc,
        reportTimeStart: filters.reportTimeStart,
        reportTimeEnd: filters.reportTimeEnd,
        hisApplyTimeStart: filters.hisApplyTimeStart,
        hisApplyTimeEnd: filters.hisApplyTimeEnd,
        hisApplyDoctor: filters.hisApplyDoctor,
        hisApplyDept: filters.hisApplyDept,
      }))
    } catch {
      setCounts(null)
    }
  }, [filters])

  useEffect(() => {
    void load({ pageNum, pageSize })
    void loadCounts()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [pageNum, pageSize, filters])

  const refreshAll = useCallback(() => {
    void load({ pageNum, pageSize })
    void loadCounts()
  }, [load, loadCounts])

  // the auto-refresh board tick (the registration interval's mirror — verbatim
  // semantics): 30s re-runs the current page + the meter when the switch is ON
  useEffect(() => {
    if (!autoRefresh) return
    const timer = setInterval(() => {
      void load({ pageNum, pageSize })
      void loadCounts()
    }, 30_000)
    return () => clearInterval(timer)
  }, [autoRefresh, load, loadCounts, pageNum, pageSize])

  // the exam-room directory load: ONCE on mount; failure = empty options + the
  // notFoundContent flip (the field stays live — a 403 must never dead-input the
  // band, the registration rooms-effect precedent).
  useEffect(() => {
    let cancelled = false
    void (async () => {
      try {
        const rooms = await listStationRooms()
        if (cancelled) return
        setStationRooms(Array.isArray(rooms) ? rooms : [])
        setRoomsFailed(false)
      } catch {
        if (cancelled) return
        setStationRooms([])
        setRoomsFailed(true)
        messageApi.error('检查室目录加载失败')
      }
    })()
    return () => {
      cancelled = true
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  // the status vocabulary (dict 1032 报告状态): a failed batch keeps the bridge
  // fallback meter - the page's one error toast already fired from the hook.
  useEffect(() => {
    let alive = true
    reportStatusLabels(US_REPORT_STATUS_DICT_ID)
      .then((labels) => {
        if (alive) setStatusLabels(labels)
      })
      .catch(() => {
        if (alive) setStatusLabels(reportStatusFallbackLabels(US_REPORT_STATUS_DICT_ID))
      })
    return () => {
      alive = false
    }
  }, [])

  // the saved searches (拍板 07-A): the mount prefetch applies the default filter
  // (present keys only — the today defaults survive an absent key)
  useEffect(() => {
    let alive = true
    void (async () => {
      try {
        const list = await listFilters(PAGE_KEY)
        if (!alive) return
        setSavedFilters(list)
        const myDefault = list.find((item) => item.isDefault)
        if (myDefault?.query) {
          setFilters((prev) => applySavedQuery(prev, myDefault.query, true))
        }
      } catch {
        if (alive) setSavedFilters([])
      }
    })()
    return () => {
      alive = false
    }
  }, [])

  // the band reset restores the DEFAULT query state (the today 检查时间 bounds +
  // the empty fields, the registration band-reset's full key list); the chips
  // own the status IN-set — a reset never touches them (the registration
  // precedent: the chip row sits OUTSIDE the reset field list).
  const resetFilters = () => {
    setFilters((prev) => ({ ...defaultFilters(), status: prev.status }))
  }

  const saveCurrentSearch = async () => {
    const name = saveName.trim()
    if (!name) {
      messageApi.warning('请填写筛选项名称')
      return
    }
    try {
      // the IN-set keys persist their ARRAYS natively (the search-filters jsonb
      // passes through verbatim); an empty set skips; the range pairs persist so
      // the payload reproduces the band window
      const query: Record<string, unknown> = {}
      for (const key of SAVED_FILTER_KEYS) {
        const value = filters[key]
        if (Array.isArray(value) ? value.length > 0 : value) query[key] = value
      }
      await createFilter({ pageKey: PAGE_KEY, name, query })
      messageApi.success('已保存')
      setSaveDialogOpen(false)
      setSaveName('')
      setSavedFilters(await listFilters(PAGE_KEY))
    } catch (error) {
      messageApi.error(error instanceof ApiError ? error.msg : '保存失败')
    }
  }

  const applySavedSearch = (filter: SearchFilterView) => {
    // the full-replace apply: every listed key resets to the normalized value —
    // legacy scalar rows ride the same helper
    setFilters((prev) => applySavedQuery(prev, filter.query, false))
    setMyQueriesOpen(false)
  }

  const markDefaultSearch = async (filter: SearchFilterView) => {
    try {
      await setDefaultFilter(filter.id)
      setSavedFilters(await listFilters(PAGE_KEY))
    } catch (error) {
      messageApi.error(error instanceof ApiError ? error.msg : '默认设置失败')
    }
  }

  const removeSavedSearch = async (filter: SearchFilterView) => {
    try {
      await deleteFilter(filter.id)
      setSavedFilters(await listFilters(PAGE_KEY))
    } catch (error) {
      messageApi.error(error instanceof ApiError ? error.msg : '删除失败')
    }
  }

  // the chips render: the FIVE report-status chips (dict-1032, the resolved
  // labels in dict sort order) with the multi-select toggle + the per-chip
  // meter sums (待诊断 = the merged chip's member-token count sum — the
  // coordination merged-chip contract).
  const chipsRow = (
    <span
      role="group"
      aria-label="状态筛选"
      style={{ display: 'flex', alignItems: 'center', gap: 6, flexWrap: 'wrap', flex: 1, minWidth: 0 }}
    >
      {statusLabels.map((chip) => {
        const active = chipActive(chip)
        const hue = chip.hue
        const label = chip.label
        return (
          <span
            key={chip.code}
            role="button"
            aria-pressed={active}
            data-status-hue={hue}
            aria-label={`${label} ${chipCount(chip)}`}
            style={{ ...schipStyle(active, hue) }}
            onClick={() => toggleChip(chip)}
          >
            <span aria-hidden style={{ ...chipCheckStyle(active, hue) }}>
              {active && <CheckOutlined />}
            </span>
            {label}
            <span style={{ fontFamily: 'monospace', fontSize: 13, paddingLeft: 1 }}>
              {chipCount(chip)}
            </span>
          </span>
        )
      })}
    </span>
  )

  return (
    <ConsolePage>
      {contextHolder}
      {/* us-worklist-style-sync-web 2026-12-01: the ONE rail card (the registration
          wide-state surface's mirror) — the tinted head (chips + the auto-refresh
          switch), the white query zone, the table area and the shared pager foot
          stack inside ONE card with hairline dividers; no split bands, no
          ConsolePage gaps between sections. data-rail-card anchors the structure
          assertions (the registration grammar). */}
      <div
        data-rail-card
        style={{
          background: token.colorBgContainer,
          border: `1px solid ${line}`,
          borderRadius: 10,
          boxShadow: token.boxShadowSecondary,
          flex: 1, minHeight: 0, overflow: 'hidden',
          display: 'flex', flexDirection: 'column',
        }}
      >
        {/* the tinted rail head: the dict-1032 report-status chips (the multi-select
            IN-filter + the /orders/status-counts meter) with the auto-refresh
            switch riding right (the registration wide railHead idiom; the switch
            defaults ON — the board stays live without a flip) */}
        <div style={{ display: 'flex', alignItems: 'center', gap: 8, flexWrap: 'wrap', padding: '10px 10px', borderBottom: `1px solid ${line}`, background: token.colorFillQuaternary }}>
          {chipsRow}
          {/* flex none + nowrap (the 2026-12-02 squeeze ruling's mirror): the CJK
              label's min-content is ONE character — a narrow line would wrap it
              自动刷/新; the cluster never shrinks, the chips row owns the wrap */}
          <span style={{ display: 'inline-flex', alignItems: 'center', gap: 5, color: token.colorTextTertiary, marginLeft: 12, fontSize: 16, flex: 'none', whiteSpace: 'nowrap' }}>
            自动刷新
            <Switch id="us-worklist-autorefresh" aria-label="自动刷新" size="small" checked={autoRefresh} onChange={setAutoRefresh} />
          </span>
        </div>

        {/* the query zone: the white band section of the rail card, ONE RCP-style
            responsive field grid (the registration band's CURRENT grammar, the RCP
            plus-search pattern: fields, extras AND the action cell share ONE
            auto-fill grid — the 查询/重置/我的查询/更多条件 cell rides the grid
            flow AFTER the extras (the registration DOM order), so there is no
            reserved side column and no blank area below the buttons). Cells are
            generous and uniform: minmax(380px, 1fr) keeps every cell ≥ 380px at
            ANY viewport; a viewport-driven wrap snaps to the column edges.
            DEFAULT view = the six key fields (检查时间 · 检查室 · 检查号 · 患者姓名
            · 就诊卡号 · 患者来源 — the diagnostic day query LEADS, 2026-12-02) +
            the action cell; the extras (登记时间 · 检查项目 → 申请时间) ride behind
            the restored 更多条件 toggle, collapsed by default. The 检查时间 pair
            owns the today default (the day query IS exam-time — 2026-12-02 ruling;
            the registration desk keeps its create-time default); the demoted
            登记时间 pair rides empty until set. 影像号 stays OFF the band (the
            2026-12-01 row ruling). Every
            rendered field rides a live wire param — never a dead input; no
            placeholder hints on the query inputs (user ruling 2026-11-30): the
            label names the field already. */}
        <div style={{ padding: '9px 10px', borderBottom: `1px solid ${line}`, background: token.colorBgContainer }}>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(380px, 1fr))', columnGap: 12, rowGap: 8 }}>
            <span style={qFieldStyle}>
              {/* the 检查时间 range (the band's LEAD per the 2026-12-02 exam-time
                  ruling AND the owner of the today default: the diagnostic day
                  query IS exam-time — COALESCE(booking_time, create_time) catches
                  today's walk-ins AND today's scheduled pre-registrations; a
                  user-clear is an honest 不过滤, 重置 restores the default bounds;
                  the demoted 登记时间 pair rides empty in the extras) */}
              <span style={qLabelStyle}>检查时间</span>
              <DatePicker.RangePicker
                aria-label="检查时间条件"
                size="small"
                allowClear
                // the lead pair carries the SAME preset group as every range pair
                presets={rangePresets}
                style={{ flex: 1, minWidth: 0 }}
                value={applyTimeRangeValue}
                onChange={onFilterRangeChange('applyTimeStart', 'applyTimeEnd')}
              />
            </span>
            <span style={qFieldStyle}>
              <span style={qLabelStyle}>检查室</span>
              {/* the IN-set multi-select (us-order-query-extend-2): the onChange
                  commits the ARRAY — empty = 不过滤 (the serializer drops it) */}
              <Select
                aria-label="检查室条件"
                style={{ flex: 1, minWidth: 0 }}
                size="small"
                allowClear
                placeholder="全部"
                mode="multiple"
                value={filters.roomId}
                options={stationRooms.map((r) => ({ value: r.id, label: r.name }))}
                notFoundContent={roomsFailed ? '检查室目录加载失败' : undefined}
                onChange={(value) => setFilters((p) => ({ ...p, roomId: value }))}
              />
            </span>
            <span style={qFieldStyle}>
              <span style={qLabelStyle}>检查号</span>
              <Input aria-label="检查号条件" style={{ flex: 1, minWidth: 0, fontFamily: 'monospace' }} size="small" value={filters.accessionNo} onChange={(e) => setFilters((p) => ({ ...p, accessionNo: e.target.value }))} allowClear />
            </span>
            <span style={qFieldStyle}>
              <span style={qLabelStyle}>患者姓名</span>
              <Input aria-label="患者姓名条件" style={{ flex: 1, minWidth: 0 }} size="small" value={filters.patientName} onChange={(e) => setFilters((p) => ({ ...p, patientName: e.target.value }))} allowClear />
            </span>
            <span style={qFieldStyle}>
              <span style={qLabelStyle}>就诊卡号</span>
              <Input aria-label="就诊卡号条件" style={{ flex: 1, minWidth: 0, fontFamily: 'monospace' }} size="small" value={filters.cardNo} onChange={(e) => setFilters((p) => ({ ...p, cardNo: e.target.value }))} allowClear />
            </span>
            <span style={qFieldStyle}>
              {/* 患者来源 (the 2026-12-01 relabel from 来源, the registration band's
                  row ruling) — the IN-set multi-select commits the ARRAY */}
              <span style={qLabelStyle}>患者来源</span>
              <Select
                aria-label="患者来源条件"
                style={{ flex: 1, minWidth: 0 }}
                size="small"
                allowClear
                placeholder="全部"
                mode="multiple"
                value={filters.patientSource}
                options={valueKeyedOptions(patientSourceItems)}
                onChange={(value) => setFilters((p) => ({ ...p, patientSource: value }))}
              />
            </span>
            {extrasOpen && (
              <>
                {/* the extras ride the SAME grid (fixed order holds within the
                    layer; values live in the filters state, so a fold/unfold
                    round-trip never loses an entry) — the registration band's
                    relative extras order: the demoted 登记时间 pair at the head,
                    检查项目 in registration's slot right after the time pair
                    (2026-12-02 sync; the worklist-only tail placement retired) */}
                <span style={qFieldStyle}>
                  {/* the 登记时间 range — the demoted pair (2026-12-02): the audit
                      create_time sweep rides the extras head EMPTY by default;
                      the presets stay */}
                  <span style={qLabelStyle}>登记时间</span>
                  <DatePicker.RangePicker
                    aria-label="登记时间条件"
                    size="small"
                    allowClear
                    presets={rangePresets}
                    style={{ flex: 1, minWidth: 0 }}
                    value={createTimeRangeValue}
                    onChange={onFilterRangeChange('createTimeStart', 'createTimeEnd')}
                  />
                </span>
                <span style={qFieldStyle}>
                  <span style={qLabelStyle}>检查项目</span>
                  <Input aria-label="项目名称条件" style={{ flex: 1, minWidth: 0 }} size="small" value={filters.examItemName} onChange={(e) => setFilters((p) => ({ ...p, examItemName: e.target.value }))} allowClear />
                </span>
                {/* the report pair rides the params as plain filters — the backend
                    truthfully answers 0 rows until the report workflow lands.
                    2026-12-02 order tweak (both station pages): the time picker
                    LEADS each cluster (报告时间 → 报告医生; the 申请 trio follows
                    the same 时间-first rule) */}
                <span style={qFieldStyle}>
                  <span style={qLabelStyle}>报告时间</span>
                  <DatePicker.RangePicker
                    aria-label="报告时间条件"
                    size="small"
                    allowClear
                    // the preset group rides EVERY range pair (2026-12-02 sync)
                    presets={rangePresets}
                    style={{ flex: 1, minWidth: 0 }}
                    value={reportTimeRangeValue}
                    onChange={onFilterRangeChange('reportTimeStart', 'reportTimeEnd')}
                  />
                </span>
                <span style={qFieldStyle}>
                  <span style={qLabelStyle}>报告医生</span>
                  <Input aria-label="报告医生条件" style={{ flex: 1, minWidth: 0 }} size="small" value={filters.reportDoc} onChange={(e) => setFilters((p) => ({ ...p, reportDoc: e.target.value }))} allowClear />
                </span>
                <span style={qFieldStyle}>
                  <span style={qLabelStyle}>申请时间</span>
                  <DatePicker.RangePicker
                    aria-label="申请时间条件"
                    size="small"
                    allowClear
                    // the preset group rides EVERY range pair (2026-12-02 sync)
                    presets={rangePresets}
                    style={{ flex: 1, minWidth: 0 }}
                    value={hisApplyTimeRangeValue}
                    onChange={onFilterRangeChange('hisApplyTimeStart', 'hisApplyTimeEnd')}
                  />
                </span>
                <span style={qFieldStyle}>
                  <span style={qLabelStyle}>申请医生</span>
                  <Input aria-label="申请医生条件" style={{ flex: 1, minWidth: 0 }} size="small" value={filters.hisApplyDoctor} onChange={(e) => setFilters((p) => ({ ...p, hisApplyDoctor: e.target.value }))} allowClear />
                </span>
                <span style={qFieldStyle}>
                  <span style={qLabelStyle}>申请科室</span>
                  <Input aria-label="申请科室条件" style={{ flex: 1, minWidth: 0 }} size="small" value={filters.hisApplyDept} onChange={(e) => setFilters((p) => ({ ...p, hisApplyDept: e.target.value }))} allowClear />
                </span>
              </>
            )}
            {/* the action cell rides the grid flow (the RCP plus-search pattern):
                the 查询/重置/我的查询/更多条件 cluster rides the grid flow AFTER
                the extras (the registration DOM order) — the collapsed default
                puts it in the next free cell after the six fields, the expanded
                state puts it last; either way no reserved side column and no
                blank area below the buttons */}
            <div style={{ display: 'flex', alignItems: 'center', gap: 8, whiteSpace: 'nowrap' }}>
              <Button type="primary" aria-label="查询" size="small" icon={<SearchOutlined />} onClick={refreshAll}>查询</Button>
              <Button aria-label="重置条件" size="small" icon={<UndoOutlined />} onClick={resetFilters}>重置</Button>
              {/* 我的查询 (the registration batch-4 popover idiom): the star-iconed
                  trigger rides the action cell (the current band's placement) and
                  opens the saved list (apply / 设默认 / 删除 rows + the save entry
                  riding the footer) over the shared search-filters API with
                  PAGE_KEY us/worklist. */}
              <Popover
                trigger="click"
                placement="bottomLeft"
                open={myQueriesOpen}
                onOpenChange={(open) => {
                  setMyQueriesOpen(open)
                  if (open) {
                    void (async () => {
                      try {
                        setSavedFilters(await listFilters(PAGE_KEY))
                      } catch {
                        setSavedFilters([])
                      }
                    })()
                  }
                }}
                content={
                  <div className="myq-pop" style={{ width: 250 }}>
                    {savedFilters.length === 0 && (
                      <div style={{ color: token.colorTextTertiary, padding: '12px 0' }}>暂无保存的查询</div>
                    )}
                    {savedFilters.map((filter) => (
                      <div
                        key={filter.id}
                        style={{
                          display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 4,
                          padding: '6px 8px', borderRadius: 6, borderBottom: `1px solid ${token.colorFillSecondary}`,
                        }}
                      >
                        <span
                          role="button"
                          tabIndex={0}
                          style={{ cursor: 'pointer', flex: 1, minWidth: 0, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}
                          onClick={() => applySavedSearch(filter)}
                          onKeyDown={(event) => event.key === 'Enter' && applySavedSearch(filter)}
                        >
                          {filter.name}
                        </span>
                        {filter.isDefault && <Tag color="orange" style={{ flex: 'none', marginInlineEnd: 0 }}>默认</Tag>}
                        <span style={{ display: 'inline-flex', gap: 4, flex: 'none' }}>
                          {!filter.isDefault && (
                            <Button size="small" type="text" style={{ color: token.colorTextTertiary }} onClick={() => void markDefaultSearch(filter)}>
                              设默认
                            </Button>
                          )}
                          <Button size="small" type="text" danger onClick={() => void removeSavedSearch(filter)}>
                            删除
                          </Button>
                        </span>
                      </div>
                    ))}
                    <div style={{ borderTop: `1px solid ${line}`, marginTop: 4, paddingTop: 6, color: token.colorPrimary }}>
                      <span role="button" tabIndex={0} style={{ cursor: 'pointer' }} onClick={() => { setMyQueriesOpen(false); setSaveDialogOpen(true) }}>
                        <SaveOutlined /> 保存当前条件
                      </span>
                    </div>
                  </div>
                }
              >
                <Button aria-label="我的查询" size="small" icon={<StarOutlined />}>
                  我的查询
                  <DownOutlined style={{ fontSize: 10, color: token.colorTextTertiary }} />
                </Button>
              </Popover>
              {/* us-wide-band-collapse-web: the restored D2 toggle — the icon chip
                  (text + a real @ant-design/icons chevron), never the ▴ ▾ glyph
                  text (the 2026-11-27 glyph retirement) */}
              <span
                role="button"
                aria-label="更多条件"
                style={{ color: token.colorPrimary, cursor: 'pointer', whiteSpace: 'nowrap', userSelect: 'none', display: 'inline-flex', alignItems: 'center', gap: 2 }}
                onClick={() => setExtrasOpen((prev) => !prev)}
              >
                {extrasOpen ? <>收起更多 <UpOutlined style={{ fontSize: 10 }} /></> : <>更多条件 <DownOutlined style={{ fontSize: 10 }} /></>}
              </span>
            </div>
          </div>
        </div>

        {/* the table area: sticky header, the pinned-right ops column, the
            injected row hover fill; the body scrolls INSIDE the rail card (the
            workstation viewport-lock convention — the page owns no document
            scrollbar). The ops column mirrors the RCP diagnose grammar's
            common-operator-wrap (us-worklist-ops-columns-web W2, user ruling
            2026-12-02): TWO visible icon actions (诊断 = pure navigation to the
            workbench placeholder — design D3: no list mutation, no lock change;
            影像 = the honest hint) + the 更多 popover hosting the collapsed
            申请单 (the read-only fact sheet) + 下载影像 (the hint). The
            report-domain verbs (报告预览/打印、解锁、呼叫) NEVER render —
            their domains are not built (the spec's dead-button prohibition). */}
        <div style={{ flex: 1, minHeight: 0, overflowX: 'auto', overflowY: 'auto' }}>
          <style>{`.us-otable > tbody > tr:hover > td { background: ${token.colorPrimaryBg}; }\n.us-otable > tbody > tr:hover > td[data-col="patient"] { background: ${token.colorPrimaryBg} !important; }\n.us-otable > tbody > tr:hover > td[data-col="ops"] { background: ${token.colorPrimaryBg} !important; }`}</style>
          {/* the fixed-layout lock (the registration grammar): fixed layout +
              max-content makes every column EXACTLY its specified width — the
              wrapper scrolls, and the min-width 100% keeps the short-table
              fill-stretch */}
          <table className="us-otable" style={{ width: 'max-content', minWidth: '100%', tableLayout: 'fixed', borderCollapse: 'collapse' }}>
            <thead>
              <tr>
                {wideCols.map((col) => (
                  <th
                    key={col.key}
                    data-col={col.key}
                    style={{
                      ...thStyle,
                      // user ruling 2026-11-30: the wide list's headers center
                      textAlign: 'center',
                      ...stickyHeadStyle,
                      // the RCP double pin (the registration mirror): the patient
                      // head pins LEFT above the sibling sticky-top th's
                      ...(col.key === 'patient' ? patientHeadStyle : {}),
                      ...(col.head ?? {}),
                    }}
                  >
                    {col.label}
                  </th>
                ))}
                <th data-col="ops" style={{ ...thStyle, textAlign: 'center', ...stickyHeadStyle, right: 0, boxShadow: opsPinShadow, width: 140, minWidth: 140 }}>
                  {/* the column settings (the registration's RCP TableHeader
                      isomorph's mirror — the 2026-12-02 user ask 诊断页缺少列设置):
                      the gear rides the label, the popover projects the two
                      sections from the order */}
                  <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 6 }}>
                    操作
                    <Popover
                      trigger="click"
                      placement="bottomRight"
                      content={
                        <div className="clist" style={{ width: 248 }}>
                          <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
                            <span style={{ fontWeight: 600 }}>表头设置</span>
                            <Button
                              type="text"
                              size="small"
                              style={{ padding: 0, color: token.colorTextTertiary }}
                              icon={<UndoOutlined />}
                              onClick={resetColumns}
                            >
                              重置
                            </Button>
                          </div>
                          <div className="clist-sec" style={{ margin: '10px 0 4px', fontSize: 13, color: token.colorTextTertiary }}>
                            显示（拖拽排序）
                          </div>
                          <div
                            className="clist-list"
                            data-section="shown"
                            ref={shownListRef}
                            onDrop={(event) => event.preventDefault()}
                          >
                            {columnPrefs.order
                              .filter((key) => !columnPrefs.hidden.includes(key))
                              .map((key) => renderColumnRow(key))}
                          </div>
                          <div className="clist-sec" style={{ margin: '10px 0 4px', fontSize: 13, color: token.colorTextTertiary }}>
                            隐藏
                          </div>
                          <div className="clist-list" data-section="hidden">
                            {columnPrefs.order
                              .filter((key) => columnPrefs.hidden.includes(key))
                              .map((key) => renderColumnRow(key))}
                          </div>
                        </div>
                      }
                    >
                      <Button
                        aria-label="列设置"
                        type="text"
                        size="small"
                        style={{ padding: 0, color: token.colorTextTertiary }}
                        icon={<SettingOutlined />}
                      />
                    </Popover>
                  </div>
                </th>
              </tr>
            </thead>
            <tbody>
              {rows.map((row) => {
                // the stripe grammar rides the registration wide row (the mirror
                // idiom): CANCELLED hatches + dims — it exits the visual field
                // instead of alarming
                const cancelled = row.status === 'CANCELLED'
                return (
                  <tr
                    key={row.orderId}
                    data-stripe={cancelled ? 'hatch' : statusHue(row.status) ?? 'none'}
                    style={{ opacity: cancelled ? 0.55 : undefined }}
                  >
                    {wideCols.map((col, idx) => (
                      <td
                        key={col.key}
                        data-col={col.key}
                        style={{
                          ...wideCellStyle(col.key),
                          // the pinned patient body cell (idx 0) rides
                          // stickyFirstBodyStyle (the registration mirror) —
                          // sticky stays positioned, so the stripe span still
                          // anchors; the 6px stripe pushes the left padding up
                          // with it (6px stripe + the roomier 10px gap = 16px)
                          ...(idx === 0 ? { ...stickyFirstBodyStyle, paddingLeft: 16 } : {}),
                        }}
                      >
                        {/* the 6px state stripe rides the first cell (the
                            registration wide grammar — hatch for CANCELLED;
                            the 2026-12-02 ask: 状态线粗一些 3 → 6) */}
                        {idx === 0 && (
                          <span aria-hidden data-stripe style={{ position: 'absolute', left: 0, top: 0, bottom: 0, width: 6, background: rowStripe(row) }} />
                        )}
                        {wideCellContent(row, col.key)}
                      </td>
                    ))}
                    <td data-col="ops" style={{ ...tdStyle, ...stickyBodyStyle, boxShadow: opsPinShadow }}>
                      {/* the RCP common-operator-wrap trio (us-worklist-ops-columns-web
                          W2): 诊断 rides the RCP `report` glyph (user ruling
                          2026-12-07: the ops row swaps to the RCP iconfont glyphs
                          verbatim; second-pass same day — uniform 22px, gap 10,
                          ops 140; 更多 keeps the antd ellipsis like RCP's element
                          More at the row's uniform ink — the third-pass ruling
                          re-inked it from the standalone black);
                          影像 hints (the
                          影像集成 proposal's honest placeholder); the 更多 popover
                          stacks 申请单 (the read-only fact-sheet modal) + 下载影像
                          (the hint) — the RCP order, 申请单 first. Every action
                          keeps its tooltip'd ConsoleAction chrome. */}
                      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 10 }}>
                        <ConsoleAction
                          label="诊断"
                          icon="report"
                          onClick={() => navigate('/us/report/' + row.orderId, {
                            // the carry (user ruling 2026-12-07): the row + the
                            // rail-expressible conditions ride history state —
                            // the workbench renders the strip from the row and
                            // re-opens the queue under the diagnostic list's
                            // conditions, positioned to the entered card
                            state: {
                              row,
                              query: {
                                status: filters.status,
                                roomId: filters.roomId,
                                examStart: filters.applyTimeStart,
                                examEnd: filters.applyTimeEnd,
                                keyword: [filters.patientName, filters.accessionNo, filters.cardNo]
                                  .find((v) => v.trim())?.trim() ?? '',
                              },
                            } satisfies UsReportEnterState,
                          })}
                        />
                        <ConsoleAction
                          label="影像"
                          icon="image"
                          onClick={() => messageApi.info('影像调阅将在影像集成提案落地后开放')}
                        />
                        <Popover trigger="click" placement="bottomRight" content={
                          <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 10 }}>
                            <ConsoleAction
                              label="申请单"
                              icon="applyForm"
                              onClick={() => setApplyModalRow(row)}
                            />
                            <ConsoleAction
                              label="下载影像"
                              icon="download"
                              onClick={() => messageApi.info('影像下载将在影像集成提案落地后开放')}
                            />
                          </div>
                        }>
                          <ConsoleAction label="更多" icon="more" iconStyle={{ fontSize: 22 }} onClick={() => {}} />
                        </Popover>
                      </div>
                    </td>
                  </tr>
                )
              })}
              {rows.length === 0 && !loading && (
                <tr><td colSpan={wideCols.length + 1} style={{ padding: 16, color: token.colorTextTertiary, textAlign: 'center' }}>暂无诊断单</td></tr>
              )}
            </tbody>
          </table>
        </div>

        {/* the rail foot: the shared pager — 共 N 条 + the antd pager, the
            registration foot idiom (renders nothing at 0 单) */}
        <ConsolePagination
          total={total}
          current={pageNum}
          pageSize={pageSize}
          showSizeChanger={false}
          onChange={(next) => setPageNum(next)}
        />
      </div>

      {/* the save-search modal (the 我的查询 popover's footer entry) */}
      <Modal
        title="保存当前条件"
        open={saveDialogOpen}
        onOk={() => void saveCurrentSearch()}
        onCancel={() => setSaveDialogOpen(false)}
        okText="确定"
        cancelText="返回"
      >
        <Input
          aria-label="筛选项名称"
          placeholder="筛选项名称"
          value={saveName}
          onChange={(event) => setSaveName(event.target.value)}
        />
      </Modal>

      {/* the 申请单 modal (us-worklist-ops-columns-web W2 — the 更多 popover's
          申请单 action): the READ-ONLY fact sheet for the row under inspection */}
      <WorklistApplyModal
        row={applyModalRow}
        genderItems={genderItems}
        onClose={() => setApplyModalRow(null)}
      />
    </ConsolePage>
  )
}

/** The 申请单 modal (us-worklist-ops-columns-web W2 — design D3, one consumer:
 * the worklist row's 申请单 action). The RCP openApplication mirror as a fact
 * sheet: the READ-ONLY display built ONLY from the row (a fact display, NOT a
 * form — the 回显 ruling bans disabled inputs) in the house 16px fact idiom
 * (label tertiary small, value default ink 16px) as a simple two-column stack.
 * Absent values render BLANK — the cell stamp's em-dash filler never enters a
 * fact sheet (the no-filler grammar). Footer = close-ONLY. */
function WorklistApplyModal({ row, genderItems, onClose }: {
  row: UsOrderView | null
  genderItems: DictItem[]
  onClose: () => void
}) {
  const { token } = theme.useToken()
  // the fact-sheet stamp: the cell formatStamp's dash retires here — an
  // absent/invalid value renders BLANK (the no-filler ruling)
  const stamp = (value?: string | number | null) => {
    if (value == null || value === '') return ''
    const d = dayjs(value)
    return d.isValid() ? d.format('YYYY-MM-DD HH:mm') : ''
  }
  const snap = row?.patientSnapshot
  // the patient cell's 性别·年龄 read (the same join the patient line 2 rides)
  const genderAge = [
    snap?.gender != null ? resolveDictLabel(genderItems, snap.gender) : '',
    snap?.age ?? '',
  ].filter(Boolean).join(' · ')
  const facts: { label: string; value: string }[] = [
    { label: '患者姓名', value: snap?.name ?? '' },
    { label: '性别·年龄', value: genderAge },
    { label: '就诊卡号', value: snap?.cardNo ?? '' },
    { label: '检查号', value: row?.accessionNo ?? '' },
    { label: '检查项目', value: (row?.examItems ?? []).map((item) => item.itemName).join('、') },
    { label: '检查室', value: row?.roomName ?? '' },
    // the anchor: bookingTime when set else createTime (the examTime cell's read)
    { label: '检查时间', value: stamp(row ? row.bookingTime || row.createTime : null) },
    { label: '临床诊断', value: row?.note ?? '' },
    { label: '申请科室', value: row?.applyDept ?? '' },
    { label: '申请医生', value: row?.applyDoctor ?? '' },
    { label: '申请时间', value: stamp(row?.applyTime) },
  ]
  return (
    <Modal
      title="检查申请单"
      open={!!row}
      onCancel={onClose}
      width={520}
      footer={<Button onClick={onClose}>关闭</Button>}
    >
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(2, minmax(0, 1fr))', columnGap: 24, rowGap: 14, paddingTop: 4 }}>
        {facts.map((fact) => (
          <div key={fact.label}>
            <div style={{ fontSize: 12, color: token.colorTextTertiary }}>{fact.label}</div>
            <div style={{ fontSize: 16, color: token.colorText, overflowWrap: 'anywhere' }}>{fact.value}</div>
          </div>
        ))}
      </div>
    </Modal>
  )
}
