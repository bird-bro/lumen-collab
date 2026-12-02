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
  SaveOutlined,
  SearchOutlined,
  StarOutlined,
  UndoOutlined,
  UpOutlined,
} from '@ant-design/icons'
import dayjs, { Dayjs } from 'dayjs'
import { useCallback, useEffect, useMemo, useState } from 'react'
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
import {
  dictItemsById,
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
 * range with the MERGED 待诊断 chip active (its token union REGISTERED + IN_EXAM
 * covers both not-yet-scanned and scanned-not-reported orders — the EIS US
 * worklist semantics); the diagnostic day query IS the exam-time anchor
 * COALESCE(booking_time, create_time) (2026-12-02 ruling, superseding the
 * create-time mirror for THIS page while the registration desk keeps create-time
 * — the queue is organized by exam day: today's walk-ins AND today's scheduled
 * pre-registrations), so the 检查时间 pair owns the today default; the 登记时间
 * pair rides EMPTY in the extras. Wider scopes ride the chips, the extras
 * toggle and the saved queries. */
const DEFAULT_STATUS_FILTER: UsOrderStatus[] = [...US_REPORT_STATUS_BRIDGE[0].tokens]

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
 * null/absent renders the em dash). */
const formatStamp = (value?: string | number | null, fmt = 'HH:mm') => {
  if (value == null || value === '') return '—'
  const d = dayjs(value)
  return d.isValid() ? d.format(fmt) : '—'
}

/** The status pill colors from the DB-configured hue (the dict tag) through
 * the design-token map — never ad-hoc hex; an unknown/absent tag degrades to the
 * neutral fills. (The registration helper's mirror — D5.) */
function hueChipColors(hue: string | null | undefined, token: {
  colorPrimaryBg: string; colorPrimary: string; colorSuccessBg: string; colorSuccess: string;
  colorWarningBg: string; colorWarning: string; colorErrorBg: string; colorError: string;
  colorFillSecondary: string; colorTextTertiary: string;
}) {
  if (hue === 'blue') return { background: token.colorPrimaryBg, color: token.colorPrimary }
  if (hue === 'green') return { background: token.colorSuccessBg, color: token.colorSuccess }
  if (hue === 'amber') return { background: token.colorWarningBg, color: token.colorWarning }
  if (hue === 'red') return { background: token.colorErrorBg, color: token.colorError }
  return { background: token.colorFillSecondary, color: token.colorTextTertiary }
}

/** The nine fixed worklist columns (design D6 — no column-set popover in v1; the
 * registration's drag reorder reuses here through a future proposal if asked).
 * The ops column stays OUT of this list (pinned last in the table markup, the
 * registration grammar). */
const WORKLIST_COLUMNS: { key: string; label: string; head?: React.CSSProperties }[] = [
  { key: 'patient', label: '患者信息', head: { minWidth: 150 } },
  { key: 'items', label: '检查项目', head: { minWidth: 120 } },
  { key: 'accessionNo', label: '检查号', head: { minWidth: 110 } },
  { key: 'examRoom', label: '检查室', head: { minWidth: 90 } },
  { key: 'source', label: '来源', head: { minWidth: 70 } },
  { key: 'createTime', label: '登记时间', head: { minWidth: 118 } },
  { key: 'diagDoc', label: '诊断医生', head: { minWidth: 70 } },
  { key: 'status', label: '状态', head: { minWidth: 78 } },
]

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
  // 患者来源 1023 (the 患者来源 multi-select) — ID-ANCHORED per the
  // dict-lookup-by-id ruling 2026-11-19; a failed fetch degrades to an empty set
  // + one error message, never blocking the page.
  const [genderItems, setGenderItems] = useState<DictItem[]>([])
  const [patientSourceItems, setPatientSourceItems] = useState<DictItem[]>([])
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

  // the 我的查询 state (the registration batch-4 popover idiom): the saved list +
  // the save dialog; the mount prefetch also applies the default saved filter
  // (present keys only — the today defaults survive an absent key)
  const [savedFilters, setSavedFilters] = useState<SearchFilterView[]>([])
  const [myQueriesOpen, setMyQueriesOpen] = useState(false)
  const [saveDialogOpen, setSaveDialogOpen] = useState(false)
  const [saveName, setSaveName] = useState('')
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

  const rowItemsText = (row: UsOrderView) => (row.examItems ?? []).map((item) => item.itemName).join('、')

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
      fontSize: token.fontSize,
      lineHeight: 1.2, whiteSpace: 'nowrap' as const,
      border: `1px solid ${active ? pair.color : token.colorBorder}`,
      background: active ? pair.background : token.colorBgContainer,
      color: active ? pair.color : token.colorTextSecondary,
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

  const emgChip = (
    <span role="img" aria-label="急诊" style={{ flex: 'none', padding: '0 6px', lineHeight: '20px', borderRadius: 3, background: token.colorErrorBg, color: token.colorError, fontWeight: 600, fontSize: 14 }}>
      急
    </span>
  )
  // the patient-source tag (us-worklist-style-sync-web 2026-12-01 — the registration
  // pick's mirror: the RCP UserInfoColumn `.common-tag` port): an OUTLINED tag —
  // colored text with the matching currentcolor border, transparent fill, 20px tall.
  // The font does NOT shrink (the registration ruling "来源字体不要变小") — the wide
  // table inherits its own scale. Hues = the registration pick's ruled LOW-SATURATION
  // cool trio (`sourceTagHues` lives in src/theme/tokens.ts, the sanctioned hex
  // home; us-worklist-exam-time-default-web 2026-12-02 syncs this mirror off the
  // retired RCP dict hues it landed with); 急诊 keeps the alarm token red. Unmapped
  // sources fall back to plain tertiary text.
  const SOURCE_TAG_HUE: Record<string, string> = {
    ...sourceTagHues,
    急诊: token.colorError,
  }
  const sourceTag = (source: string | null | undefined) => {
    if (!source) return null
    const hue = SOURCE_TAG_HUE[source]
    if (!hue) return <span style={{ color: token.colorTextTertiary }}>{source}</span>
    return (
      <span
        style={{
          display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
          flex: 'none', minWidth: 40, height: 20, padding: '0 4px',
          lineHeight: '20px',
          color: hue, border: `1px solid ${hue}`, borderRadius: 4,
        }}
      >
        {source}
      </span>
    )
  }

  // the wide-table row stripe (us-worklist-style-sync-web 2026-12-01 — the
  // registration wide idiom's mirror, D7): the dict-tag hue map + the CANCELLED
  // diagonal hatch (the card stripe grammar; the status chip alone carries the
  // state ink otherwise).
  const rowStripe = (row: UsOrderView) =>
    row.status === 'CANCELLED'
      ? `repeating-linear-gradient(45deg, ${token.colorTextQuaternary} 0 3px, transparent 3px 6px)`
      : ({ blue: token.colorPrimary, green: token.colorSuccess, amber: token.colorWarning, red: token.colorError } as Record<string, string>)[statusHue(row.status) ?? ''] ?? 'transparent'

  const statusChip = (row: UsOrderView) => (
    <span
      data-status-hue={statusHue(row.status)}
      style={{
        display: 'inline-flex', alignItems: 'center', height: 22, padding: '0 8px',
        borderRadius: 999, whiteSpace: 'nowrap', fontWeight: 500,
        ...hueChipColors(statusHue(row.status), token),
      }}
    >
      {statusLabel(row.status)}
    </span>
  )

  // the per-key cell base style keyed by column (the registration D3 grammar)
  const wideCellStyle = (key: string): React.CSSProperties => {
    switch (key) {
      case 'items':
      case 'diagDoc':
        return { ...tdStyle, color: token.colorTextSecondary }
      // the 2026-12-02 registration mirror sync: 检查室/状态/登记时间/检查号
      // join the centered family on the DEFAULT font (the mono ledger grammar
      // retired there — the worklist table stamps follow; the query inputs keep
      // their mono, out of the table-cell scope)
      case 'examRoom':
      case 'status':
      case 'createTime':
      case 'accessionNo':
        return { ...tdStyle, textAlign: 'center', whiteSpace: 'nowrap', color: token.colorTextSecondary }
      default:
        return tdStyle
    }
  }

  // the per-key cell content: the two-line patient cell (the established
  // wide-table anatomy), the capped text cells, the audit timestamp
  const wideCellContent = (row: UsOrderView, key: string): ReactNode => {
    const snap = row.patientSnapshot
    switch (key) {
      case 'patient': {
        // line 1 = 姓名 + 性别·年龄; a 占位 snapshot (name null) renders the
        // dimmed 无名氏 + the dashed tag. line 2 = 就诊卡号·来源 (mono tertiary)
        // + the 急 red chip when the live emergency flag rides the row.
        const genderAge = [
          snap?.gender != null ? resolveDictLabel(genderItems, snap.gender) : '',
          snap?.age ?? '',
        ].filter(Boolean).join(' · ')
        const placeholder = snap?.name == null
        const line2 = (
          <div style={{ display: 'flex', alignItems: 'center', gap: 5, color: token.colorTextTertiary, marginTop: 2 }}>
            {snap?.cardNo ? <span>{snap.cardNo}</span> : null}
            {sourceTag(snap?.patientSource)}
            {row.emgFlag === 1 && <Tooltip title="急诊">{emgChip}</Tooltip>}
          </div>
        )
        return (
          <>
            <div style={{ display: 'flex', alignItems: 'center', gap: 5 }}>
              <span style={{ fontWeight: 600, ...(placeholder ? { color: token.colorTextTertiary } : {}) }}>
                {snap?.name ?? '无名氏'}
              </span>
              {placeholder && (
                <span style={{ fontSize: 12, padding: '0 6px', lineHeight: '18px', borderRadius: 3, border: `1px dashed ${token.colorBorder}`, color: token.colorTextTertiary, background: token.colorBgContainer }}>
                  占位
                </span>
              )}
              {genderAge && <span style={{ color: token.colorTextTertiary }}>{genderAge}</span>}
            </div>
            {line2}
          </>
        )
      }
      case 'items':
        return (
          <span
            style={{ display: 'inline-block', maxWidth: 150, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}
            title={rowItemsText(row) || undefined}
          >
            {rowItemsText(row) || '—'}
          </span>
        )
      case 'examRoom':
        return (
          <span style={{ display: 'inline-block', maxWidth: 88, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }} title={row.roomName ?? undefined}>
            {row.roomName ?? '—'}
          </span>
        )
      case 'source':
        // the snapshot's 来源 rides tertiary text; an absent source renders the
        // em dash (never a blank cell)
        return snap?.patientSource ? sourceTag(snap.patientSource) : '—'
      case 'accessionNo':
        return row.accessionNo
      case 'createTime':
        // 登记时间 = the audit create_time stamp
        return formatStamp(row.createTime, 'YYYY-MM-DD HH:mm')
      case 'diagDoc':
        // 恒 '—' — the report domain is NOT BUILT yet: no order carries a report
        // doctor, so this column renders the REAL empty state (never fabricated
        // data). The report-kernel proposal swaps this cell's source; the column
        // structure stays.
        return '—'
      case 'status':
        return statusChip(row)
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

  // the status vocabulary (dict 1032 报告状态, id-anchored): a failed fetch keeps
  // the bridge fallback meter + one error message (never blocks the page).
  useEffect(() => {
    let alive = true
    void reportStatusLabels(US_REPORT_STATUS_DICT_ID)
      .then((labels) => {
        if (alive) setStatusLabels(labels)
      })
      .catch((error: unknown) => {
        if (!alive) return
        messageApi.error(error instanceof ApiError ? error.msg : '状态字典加载失败')
      })
    return () => {
      alive = false
    }
  }, [messageApi])

  // the gender + patient-source vocabularies (1004 / 1023, id-anchored)
  useEffect(() => {
    let alive = true
    void dictItemsById(GENDER_DICT_ID)
      .then((items) => {
        if (alive) setGenderItems(items)
      })
      .catch((error: unknown) => {
        if (alive) messageApi.error(error instanceof ApiError ? error.msg : '性别字典加载失败')
      })
    void dictItemsById(PATIENT_SOURCE_DICT_ID)
      .then((items) => {
        if (alive) setPatientSourceItems(items)
      })
      .catch((error: unknown) => {
        if (alive) messageApi.error(error instanceof ApiError ? error.msg : '患者来源字典加载失败')
      })
    return () => {
      alive = false
    }
  }, [messageApi])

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
            scrollbar). The ops column renders ONE icon-only action: 诊断 = pure
            navigation to the workbench placeholder (design D3: no list mutation,
            no lock change — the exam-start/lock semantics belong to the report
            kernel). The report-domain verbs (报告预览/打印、解锁、呼叫) NEVER
            render — their domains are not built (the spec's dead-button
            prohibition). */}
        <div style={{ flex: 1, minHeight: 0, overflowX: 'auto', overflowY: 'auto' }}>
          <style>{`.us-otable > tbody > tr:hover > td { background: ${token.colorPrimaryBg}; }\n.us-otable > tbody > tr:hover > td[data-col="ops"] { background: ${token.colorPrimaryBg} !important; }`}</style>
          <table className="us-otable" style={{ width: '100%', borderCollapse: 'collapse' }}>
            <thead>
              <tr>
                {WORKLIST_COLUMNS.map((col) => (
                  <th
                    key={col.key}
                    data-col={col.key}
                    style={{
                      ...thStyle,
                      // user ruling 2026-11-30: the wide list's headers center
                      textAlign: 'center',
                      ...stickyHeadStyle,
                      ...(col.head ?? {}),
                    }}
                  >
                    {col.label}
                  </th>
                ))}
                <th data-col="ops" style={{ ...thStyle, textAlign: 'center', ...stickyHeadStyle, right: 0, boxShadow: opsPinShadow, minWidth: 76 }}>
                  操作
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
                    {WORKLIST_COLUMNS.map((col, idx) => (
                      <td
                        key={col.key}
                        data-col={col.key}
                        style={{
                          ...wideCellStyle(col.key),
                          // the 2026-12-02 mirror: the 6px stripe pushes the
                          // first cell's left padding to 16 (the registration
                          // 6px + 10px-gap pair)
                          ...(idx === 0 ? { position: 'relative' as const, paddingLeft: 16 } : {}),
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
                      <ConsoleAction
                        label="诊断"
                        icon="enter"
                        onClick={() => navigate('/us/diagnosis?orderId=' + row.orderId)}
                      />
                    </td>
                  </tr>
                )
              })}
              {rows.length === 0 && !loading && (
                <tr><td colSpan={WORKLIST_COLUMNS.length + 1} style={{ padding: 16, color: token.colorTextTertiary, textAlign: 'center' }}>暂无诊断单</td></tr>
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
    </ConsolePage>
  )
}
