import {
  AutoComplete,
  Button,
  Checkbox,
  Col,
  DatePicker,
  Dropdown,
  Form,
  Input,
  InputNumber,
  Modal,
  Popover,
  Radio,
  Row,
  Select,
  Switch,
  Tag,
  Tooltip,
  Drawer,
  message,
  theme,
} from 'antd'
import { BarcodeOutlined, CalendarOutlined, CheckOutlined, ClockCircleOutlined, DeleteOutlined, DoubleLeftOutlined, DoubleRightOutlined, DownOutlined, EditOutlined, EnvironmentOutlined, HolderOutlined, LeftOutlined, LockOutlined, PlusOutlined, ReloadOutlined, RightOutlined, SaveOutlined, SearchOutlined, SettingOutlined, StarOutlined, UndoOutlined, UpOutlined } from '@ant-design/icons'
// @remixicon/react = the missing-glyph backup (antd-icons-primary ruling): the
// medical-imaging scan glyph the antd set lacks.
import { RiBodyScanLine } from '@remixicon/react'
import dayjs, { Dayjs } from 'dayjs'
import { Fragment, useCallback, useEffect, useRef, useState } from 'react'
import type { ReactNode } from 'react'
import { useNavigate } from 'react-router-dom'
import type { MessageInstance } from 'antd/es/message/interface'
import {
  amendOrder,
  cancelOrder,
  createOrder,
  listSlotOptions,
  listStationRooms,
  pageOrders,
  resolvePatients,
  statusCounts,
} from '@/api/us-orders'
import type {
  SlotOptionView,
  SlotOptionsView,
  StationRoomRow,
  UsExamItemRef,
  UsOrderCreateBody,
  UsOrderPageQuery,
  UsOrderStatus,
  UsOrderView,
  UsPatientIdentity,
} from '@/api/us-orders'
import { pageExamItems } from '@/api/exam-item'
import type { DictItem, ExamItem } from '@/api/types'
import { ApiError } from '@/api/client'
import { sourceTagHues } from '@/theme'
import { usePerm } from '@/utils/perm'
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
  GENDER_FEMALE_CODE,
  ID_TYPE_DICT_ID,
  PATIENT_SOURCE_DICT_ID,
  usOrderStatusFallbackLabels,
  usOrderStatusLabels,
  type UsOrderStatusLabel,
  PREGNANCY_STATUS_DICT_ID,
  resolveDictLabel,
} from '@/utils/dict-items'

/**
 * US 工作站两态工作台 (us-registration-redesign; 拍板 01-B/02-B; the UI AUTHORITY is
 * docs/prototypes/us-registration-redesign.html - this render mirrors its 壹 section
 * composition: the 392px rail card carries BOTH states (compact = the datenav + the
 * chips + the per-order card flow + the rail-foot; wide = the rail flexes full-width,
 * the compact table yields to the xtable and the rail-xhead query rows, the datenav
 * hides), the edge round button on the card's right edge toggles, and the bench card
 * carries the resolve bar (键型 seg + 查询 + matched chip) + the three fgrid sections
 * (vertical section spines, label 88px right, 3 cols; the 急诊 switch lives in the
 * 检查类型 field - user ruling 2026-11-25) + the bench-foot (重置/提交登记).
 * Against the REAL `/api/v1/us/**` backend (no mock layer - ruling 2026-11-05).
 */
/** The rail-head chip row = the SIX machine statuses (registration-order-status-dict,
 * user ruling 2026-11-26): labels AND colors resolve from dict catalog 1031 through
 * the session resolver - the hard-coded STATUS_LABELS map is retired with the
 * removed BOOKED/BOOKING_CANCELLED vocabulary (the chips serve BOTH states' filter). */
const RAIL_HEAD_STATUSES: UsOrderStatus[] = ['REGISTERED', 'IN_EXAM', 'IN_DIAGNOSIS', 'COMPLETED', 'PRINTED', 'CANCELLED']
// user ruling 2026-12-02: the desk opens with EVERY status chip selected — the
// chips are a checkbox filter and the board shows the whole day (the old
// us-prereg-as-registered 已登记-only default is superseded; deselecting a chip
// is the explicit narrowing act)
const DEFAULT_STATUS_FILTER: UsOrderStatus[] = [...RAIL_HEAD_STATUSES]
// the machine's cancelable set (the six-state edges: CANCELLED fires from the three
// live states; COMPLETED/PRINTED/CANCELLED rows render stateless)
const LIVE_STATES: UsOrderStatus[] = ['REGISTERED', 'IN_EXAM', 'IN_DIAGNOSIS']
// ── the chip-bounded rail width (us-rail-chip-bounded-width, user ruling 2026-11-30) ──
// The six status chips' wrap behavior is the compact rail's width governor: the
// FLOOR is the 3-per-row × 2-rows width (~392 at 3-digit counts → 400), the CEILING
// on ≥1920px viewports is the six-chips-one-line width (~768 → 780; the bench keeps
// the reclaimed width), and narrower viewports keep the legacy 480 cap. The query
// string is EXPORTED — the tests stub matchMedia against the same token.
export const RAIL_WIDE_MEDIA_QUERY = '(min-width: 1920px)'
const RAIL_MIN_WIDTH = 400
const RAIL_MAX_WIDTH_WIDE = 780
const RAIL_MAX_WIDTH_DEFAULT = 480
const PREGNANCY_DISABLE_VALUES = ['未孕', '未知']
const WEEKDAYS = ['日', '一', '二', '三', '四', '五', '六']

/** The wide table's keyed columns (us-registration-wide-web D3 + the batch-7 D8
 *  amendment): every column carries a key and both the header row and the body
 *  cells render FROM this list, so batch 3's drag reorder slots straight in. The
 *  landed 急诊/孕检 columns are retired (急诊 rides the patient cell's line 2 after
 *  the source; 孕检 rides the items cell's cyan suffix). The order follows the EIS
 *  layout and every data column carries a FIXED comfortable width
 *  (us-wide-table-fixed-widths-web, user ruling 2026-12-01: width+minWidth TOGETHER —
 *  the columns never compress to fit; when their sum exceeds the viewport the table
 *  overflows and the horizontal scrollbar is the release valve — MORE FIELDS ARE
 *  COMING). 检查项目/检查室/临床诊断 still cap pathological content via the cell
 *  ellipsis (title rides along). 患者 pins first (never hidden — no guard) at the
 *  FIXED 180 (2026-12-01 ruling: the RCP pinned-info column, never squeezed by
 *  sibling content nor stretched by spare space) and the ops column pins last
 *  (sticky right — never in this list). */
const WIDE_COLUMNS: { key: string; label: string; head?: React.CSSProperties }[] = [
  // the column order (user ruling 2026-12-01, through the 2026-12-02 asks +
  // us-worklist-ops-columns AD-7/AD-8): 影像号 rides right after 状态, the
  // state block (登记时间/检查室) follows, then the exam chronology 检查号 →
  // 检查时间 → 检查类型 → 检查部位 → 检查项目 → 就诊卡号/住院号 → 检查医生, the
  // report pair (报告时间 THEN 报告医生), 临床诊断, and the row tail keeps
  // 申请时间 before the merged 申请医生/科室 column (the doctor+dept pair folds
  // into ONE two-line column — AD-7). Stored column permutations survive: the
  // {order, hidden} prefs are keyed, not positional.
  // the 2026-12-02 width pass (user ask: 时间列别折行、每列都可以增大一些): the
  // theme renders 16px text — the mono stamps need ~154px content alone, so the
  // time family takes 175+ and EVERY column rides up with it (the fixed-layout
  // lock keeps them exact; the horizontal scrollbar stays the release valve).
  { key: 'patient', label: '患者', head: { width: 220, minWidth: 220 } },
  { key: 'status', label: '状态', head: { width: 110, minWidth: 110 } },
  // 影像号 (patId — the card's 影像号 grammar; 2026-12-02 third pass: right
  // after 状态, where the modality-relevant number pairs with the state).
  { key: 'patId', label: '影像号', head: { width: 160, minWidth: 160 } },
  { key: 'createTime', label: '登记时间', head: { width: 175, minWidth: 175 } },
  { key: 'examRoom', label: '检查室', head: { width: 130, minWidth: 130 } },
  { key: 'accessionNo', label: '检查号', head: { width: 160, minWidth: 160 } },
  // 检查时间 (2026-12-02 ask: right after 检查号 — the exam chronology reads
  // room → number → time).
  { key: 'examTime', label: '检查时间', head: { width: 175, minWidth: 175 } },
  // the type/body pair (us-worklist-ops-columns AD-8, the backend projection
  // us-order-type-body-projection): 检查类型 = the catalog modality token
  // VERBATIM (dict-1024 values ARE the tokens; a US-station page reads a
  // constant US — accepted), 检查部位 = the resolved exam-body display name.
  // examType joins the centered family, examBody the left secondary-ink
  // family; the null projection renders blank (the no-filler rule).
  { key: 'examType', label: '检查类型', head: { width: 100, minWidth: 100 } },
  { key: 'examBody', label: '检查部位', head: { width: 160, minWidth: 160 } },
  // 检查项目 (2026-12-02 user ask: 列宽要大一点 — 220 → 280): the item lists
  // read wider and the hover tooltip carries the pathological overflow.
  { key: 'items', label: '检查项目', head: { width: 200, minWidth: 200 } },
  // the merged number column (2026-12-02 third pass: right after 检查项目): the
  // snapshot's 就诊卡号/住院号/床位号 fold into ONE two-line column (header
  // 就诊卡号/住院号; cell line 1 = cardNo mono, line 2 = admissionNumber/bed
  // with the 床 suffix in the PATIENT line-2 grammar — 16px tertiary, not mono;
  // an absent line renders nothing — the no-em-dash-filler ruling) at the FIXED
  // 200 (2026-12-02 follow-up: 240 → 220 → 200). The key stays cardNo so a
  // stored column permutation migrates free: the stale
  // admissionNumber/bedNumber keys filter out of normalizeOrder and cardNo
  // keeps its slot.
  { key: 'cardNo', label: '就诊卡号/住院号', head: { width: 200, minWidth: 200 } },
  { key: 'registrar', label: '检查医生', head: { width: 120, minWidth: 120 } },
  // the report pair + 临床诊断 (2026-12-02 order ruling: 报告时间 precedes 报告
  // 医生; the pair holds its CONSTANT placeholder cells until the report
  // workflow proposal lands their source).
  { key: 'reportTime', label: '报告时间', head: { width: 175, minWidth: 175 } },
  { key: 'reportDoc', label: '报告医生', head: { width: 120, minWidth: 120 } },
  { key: 'note', label: '临床诊断', head: { width: 190, minWidth: 190 } },
  // the HIS apply tail (user ask 2026-12-01; us-apply-info wire fields):
  // 申请时间 holds its own column and the doctor+dept pair merges into ONE
  // two-line column (us-worklist-ops-columns AD-7 — the 就诊卡号/住院号
  // merged-column grammar) to end the row.
  { key: 'applyTime', label: '申请时间', head: { width: 200, minWidth: 200 } },
  { key: 'applyDocDept', label: '申请医生/科室', head: { width: 160, minWidth: 160 } },
]

/** The exact elapsed years/months/days between two dates (us-registration-birthdate-web
 *  design D2, the EIS CheckInfo conversion semantics): full years first, then months,
 *  then days. Exported for the fixed-oracle unit tests (the page-level tests pin the
 *  wiring; these pin the conversion math). */
export const diffYmd = (from: Dayjs, to: Dayjs): [number, number, number] => {
  let years = to.diff(from, 'year')
  let cursor = from.add(years, 'year')
  if (cursor.isAfter(to)) { years -= 1; cursor = from.add(years, 'year') }
  let months = to.diff(cursor, 'month')
  let cursor2 = cursor.add(months, 'month')
  if (cursor2.isAfter(to)) { months -= 1; cursor2 = cursor.add(months, 'month') }
  // the Feb-29 anniversary asymmetry: dayjs's clamped year-add can leave exactly 12
  // months on the remainder (2000-02-29 on 2028-02-28) - relabel it into the years
  // slot so the age string stays well-formed (months never leave [0, 11])
  if (months >= 12) { years += 1; months = 0 }
  return [years, months, to.diff(cursor2, 'day')]
}

/** The picked-row stub for an amendment prefill whose catalog row has vanished
 * (us-order-edit-web design D5): the ref's facts carry the row; the catalog-only
 * fields (body/price) render their empty twins until a re-pick restores them. */
const examItemFromRef = (ref: UsExamItemRef): ExamItem => ({
  id: ref.itemId,
  modality: ref.modality ?? 'US',
  exam: ref.itemName,
  code: null,
  externalCode: null,
  bodyId: 0,
  price: null,
  rate: null,
  tag: null,
  scoreRep: null,
  scoreAud: null,
  isCommon: false,
  sort: null,
  enable: 1,
  remark: null,
})

/** The locked value chip (us-order-edit-web design D4): the read-only snapshot
 * projection renders as plain ink on a recessed fill — a fact chip, NOT a
 * disabled control (user ruling 2026-11-30: disabled greys the ink past
 * readability, blocks copy/selection of cardNo/phone, and fakes an editable
 * affordance; token-driven fill stays dark-theme safe). Uniform 16px echo. */
const roValueStyle = (token: ReturnType<typeof theme.useToken>['token']): React.CSSProperties => ({
  fontSize: 16,
  overflow: 'hidden',
  textOverflow: 'ellipsis',
  whiteSpace: 'nowrap',
  display: 'inline-block',
  maxWidth: '100%',
  padding: '1px 8px',
  borderRadius: 4,
  background: token.colorFillQuaternary,
})

/** The row timestamps format defensively through dayjs (batch 8: hoisted to
 *  module scope — the shared edit surface renders the banner stamp too): the
 *  VO's Date fields serialize per-field — @JsonFormat strings ("yyyy-MM-dd
 *  HH:mm:ss") where annotated, epoch millis numbers where not — so a stray
 *  number must never crash the page again (the createTime .slice crash,
 *  2026-11-26; the backend annotation now pins the string form, this bridges
 *  any older deployment). Null/absent renders BLANK — the no-data-no-display
 *  project rule 2026-12-03 (never an em-dash filler). */
const formatStamp = (value?: string | number | null, fmt = 'HH:mm') => {
  if (value == null || value === '') return ''
  const d = dayjs(value)
  return d.isValid() ? d.format(fmt) : ''
}

/** Birth date -> the age form fields; zero-leading 岁/月 parts render empty.
 *  null leaves the fields untouched (the matched-identity backfill no-ops when
 *  the archive carries no birth date). */
const ageFieldsFromBirth = (date: Dayjs | null): Partial<RegistrationFormValues> => {
  if (!date) return {}
  const [years, months, days] = diffYmd(date, dayjs())
  return {
    ageYears: years > 0 ? String(years) : '',
    ageMonths: months > 0 ? String(months) : '',
    ageDays: String(days),
  }
}

interface RegistrationFormValues {
  name?: string | null
  gender?: number | null
  birthDate?: Dayjs | null
  ageYears?: string | null
  ageMonths?: string | null
  ageDays?: string | null
  idType?: string | null
  idNo?: string | null
  cardNo?: string | null
  phone?: string | null
  patientSource?: string | null
  height?: number | null
  weight?: number | null
  admissionNumber?: string | null
  bedNumber?: string | null
  emgFlag?: boolean
  pregnancyStatus?: string | null
  gestationalWeeks?: number | null
  note?: string | null
  applyDept?: string | null
  applyDoctor?: string | null
  applyTime?: string | null
}

interface WorkbenchFilters {
  status: UsOrderStatus[]
  accessionNo: string
  patientName: string
  patientId: string
  /** 来源 IN-set (us-order-query-extend-2): the multi-select's array; empty = 全部. */
  patientSource: string[]
  cardNo: string
  examItemName: string
  /** 检查室 IN-set (us-order-query-extend 拍板 04-A, multi-select): empty = 全部. */
  roomId: number[]
  applyTimeStart: string
  applyTimeEnd: string
  /** 登记时间 range (us-order-query-extend-2): bounds create_time; '' = 不过滤. */
  createTimeStart: string
  createTimeEnd: string
  /** 报告医生 contains filter (the truthful-empty placeholder pair's text half). */
  reportDoc: string
  /** 报告时间 range (the truthful-empty placeholder — backend honestly answers 0). */
  reportTimeStart: string
  reportTimeEnd: string
  /** 申请时间 range (the hisApply* family — applyTime* stays the 检查时间 anchor). */
  hisApplyTimeStart: string
  hisApplyTimeEnd: string
  /** 申请医生 contains filter (ext.apply_doctor, HIS free text). */
  hisApplyDoctor: string
  /** 申请科室 contains filter (ext.apply_dept, HIS free text). */
  hisApplyDept: string
}

const PAGE_KEY = 'us-registration'
// v3 (us-worklist-ops-columns AD-8, 2026-12-03): the type/body insert + the
// apply merge re-ruled the default order — v2 records under
// 'us-registration.columns.v2' carry slots remembered from the RETIRED order,
// and a remembered slot masks the new default (the v2 bump precedent, the user
// saw the moved column stay put). The key bump degrades those stale records to
// the defaults — the re-ruled order shows on plain refresh, no manual 重置, no
// migration code. Convention: bump per default-order re-rule; keep the key
// stable across releases (real users' arrangements survive upgrades).
const COLUMNS_KEY = 'us-registration.columns.v3'
const SAVED_FILTER_KEYS = [
  'accessionNo',
  'patientName',
  'patientId',
  'patientSource',
  'cardNo',
  'examItemName',
  'roomId',
  // the us-order-query-extend-2 TEXT keys persist like the other text keys (review
  // batch 2 ruling); the four RANGE pairs stay excluded per the applyTime* precedent
  'reportDoc',
  'hisApplyDoctor',
  'hisApplyDept',
] as const
/** The IN-set keys (us-order-query-extend-2): saved-search values ride ARRAYS;
 * legacy scalar rows normalize on restore (below). */
const MULTI_FILTER_KEYS: ReadonlySet<string> = new Set(['roomId', 'patientSource'])

/** The saved-search JSON value → the typed filter value: IN-set keys carry arrays
 * (a legacy scalar wraps into a one-element array; null/'' degrades to the empty
 * set), the text keys stay strings. */
function savedFilterValue<K extends keyof WorkbenchFilters>(key: K, raw: unknown): WorkbenchFilters[K] {
  if (MULTI_FILTER_KEYS.has(key)) {
    if (Array.isArray(raw)) return raw as WorkbenchFilters[K]
    return (raw != null && raw !== '' ? [raw] : []) as WorkbenchFilters[K]
  }
  return (typeof raw === 'string' ? raw : '') as WorkbenchFilters[K]
}

/** The saved-search query → the next filters state (us-order-query-extend-2): every
 * SAVED_FILTER_KEYS entry normalizes through savedFilterValue. onlyPresent=true
 * keeps absent/empty keys untouched (the mount default's merge semantics), false
 * resets them to the normalized defaults (the explicit apply's full-replace); keys
 * outside the list (status) always stay. The Record write bridges TS's
 * union-key limitation (the per-key type is enforced by savedFilterValue). */
function applySavedQuery(target: WorkbenchFilters, query: Record<string, unknown>, onlyPresent: boolean): WorkbenchFilters {
  const restored: WorkbenchFilters = { ...target }
  const bridge = restored as unknown as Record<string, unknown>
  for (const key of SAVED_FILTER_KEYS) {
    const value = savedFilterValue(key, query[key])
    if (!onlyPresent || (Array.isArray(value) ? value.length > 0 : value)) bridge[key] = value
  }
  return restored
}

// ── the column-preference model (us-registration-wide-web D3, 拍板 07-A) ────────
// The localStorage record under COLUMNS_KEY is {order, hidden}: `order` = the
// FULL key permutation — 患者 pinned at slot 0 (never draggable/hidden) and the
// ops column absent (pinned last in the table) — `hidden` = the hidden subset of
// the hideable keys. Sections AND the table render FROM the order (projection),
// so a toggled row keeps its slot and drag commits a full-key permutation.
type WideColumn = (typeof WIDE_COLUMNS)[number]
const COLUMN_LABELS: Record<string, string> = Object.fromEntries(
  WIDE_COLUMNS.map((col) => [col.key, col.label] as const),
)
const COLUMN_BY_KEY: Record<string, WideColumn> = Object.fromEntries(
  WIDE_COLUMNS.map((col) => [col.key, col] as const),
)
const DEFAULT_ORDER = WIDE_COLUMNS.map((col) => col.key)
const HIDEABLE_KEYS = DEFAULT_ORDER.filter((key) => key !== 'patient')

interface ColumnPrefs {
  order: string[]
  hidden: string[]
}

/** The stored permutation → the normalized full-key order: 患者 pins first, the
 *  stored hideable permutation holds, unknown/missing keys repair to the default
 *  slots (the invariant `order` always holds every WIDE_COLUMNS key). */
const normalizeOrder = (stored: string[]): string[] => [
  'patient',
  ...stored.filter((key) => key !== 'patient'),
  ...HIDEABLE_KEYS.filter((key) => !stored.includes(key)),
]

/** The {order, hidden} reader (D3, backward-compatible): the new shape wins —
 *  either half may ride alone, the absent half falls back to its default. The
 *  landed flat {key: boolean} map migrates FREE: no `order`/`hidden` array →
 *  default order + `hidden` derived from the truthy keys (a stale 孕检/急诊 key
 *  and a 患者 truthy entry degrade away — patient is never hideable). */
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
      // chrome (the landed render OR'd the patient column) and degrades away
      const legacyKeys = new Set(Object.keys(rec).filter((key) => rec[key] === true))
      const normalized = normalizeOrder([])
      return { order: normalized, hidden: normalized.filter((key) => key !== 'patient' && legacyKeys.has(key)) }
    }
  } catch {
    // a corrupt record degrades to the defaults
  }
  return { order: normalizeOrder([]), hidden: [] }
}

/** The dict-1031 hue surface through the design-token map (registration-order-status-dict
 * design D3 - never ad-hoc hex); an unknown/absent tag degrades to the neutral fills.
 * User ruling 2026-12-02 (the RCP look, 字体默认黑): the background carries the hue
 * and the label ink stays the default black everywhere (the pills AND the active
 * filter chips). Round 2 made the fill the SATURATED hue token (the pale `*Bg`
 * tint read as barely tinted); rounds 3+4 settled EVERY hue one step down at the
 * `*BgHover` pastel — the solid fills read too dark under the black label (user:
 * 已登记要调淡一点 → 所有的状态都参考已登记) — with the solid hue token kept as the
 * pair's accent half for the check-glyph/border ink. */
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

export default function UsRegistrationPage() {
  const hasPerm = usePerm()
  const { token } = theme.useToken()
  const [messageApi, contextHolder] = message.useMessage()

  const [mode, setMode] = useState<'compact' | 'wide'>('compact')
  // us-wide-band-collapse-web: the wide band's second layer (来源 → 申请科室)
  // collapses by default — the restored D2 伸展 (2026-12-01 ruling supersedes the
  // 2026-11-30 always-visible single row)
  const [extrasOpen, setExtrasOpen] = useState(false)
  // the wide-viewport cap (us-rail-chip-bounded-width D2): the initializer reads the
  // media query once; the effect subscribes `change` so a window dragged across
  // monitors flips the cap live (no reload)
  const [wideViewport, setWideViewport] = useState(() => window.matchMedia(RAIL_WIDE_MEDIA_QUERY).matches)
  useEffect(() => {
    const mql = window.matchMedia(RAIL_WIDE_MEDIA_QUERY)
    const onChange = (event: MediaQueryListEvent) => setWideViewport(event.matches)
    mql.addEventListener('change', onChange)
    return () => mql.removeEventListener('change', onChange)
  }, [])
  const [rows, setRows] = useState<UsOrderView[]>([])
  const [total, setTotal] = useState(0)
  const [pageNum, setPageNum] = useState(1)
  const [pageSize] = useState(20)
  const [loading, setLoading] = useState(false)
  const [counts, setCounts] = useState<Record<UsOrderStatus, number> | null>(null)
  const [activeDate, setActiveDate] = useState(dayjs())
  // the auto-refresh defaults ON (user pick 2026-12-01): the registration desk's
  // board should stay live without anyone remembering to flip the switch — the
  // 30s interval re-runs the current page + the status counts (off = explicit opt-out)
  const [autoRefresh, setAutoRefresh] = useState(true)
  // the card items-line expand state (user ruling 2026-11-26): ONE line by default,
  // the chevron expands to the full list on CLICK — no hover tooltips (they jitter)
  const [expandedItems, setExpandedItems] = useState<Record<number, boolean>>({})
  const [cancelTarget, setCancelTarget] = useState<UsOrderView | null>(null)
  const [cancelReason, setCancelReason] = useState('')
  // the edit state (us-order-edit-web design D1): the workbench form IS the editor —
  // the loaded order rides here; null = create mode. The patient identity is NEVER
  // editable (ruling 4 — the locked section 1 + the archive-correction entry).
  const [editingOrder, setEditingOrder] = useState<UsOrderView | null>(null)
  // the wide-state edit drawer (batch 8, D9): true = the drawer hosts the edit
  // (opened from the wide ops column); false = the compact bench hosts it in place
  const [editDrawerOpen, setEditDrawerOpen] = useState(false)
  const [lookupField, setLookupField] = useState<'idNo' | 'cardNo' | 'phone'>('cardNo')
  const [lookupValue, setLookupValue] = useState('')
  const [matchedPatId, setMatchedPatId] = useState<string | null>(null)
  const [candidates, setCandidates] = useState<UsPatientIdentity[] | null>(null)
  const [candidateChecked, setCandidateChecked] = useState<number | null>(null)
  const [saving, setSaving] = useState(false)
  const [items, setItems] = useState<ExamItem[]>([])
  const [genderItems, setGenderItems] = useState<DictItem[]>([])
  const [idTypeItems, setIdTypeItems] = useState<DictItem[]>([])
  const [patientSourceItems, setPatientSourceItems] = useState<DictItem[]>([])
  const [pregnancyItems, setPregnancyItems] = useState<DictItem[]>([])
  // The status labels + colors (dict-1031 through the session resolver): the state
  // SEEDS with the bridge fallback so the meter renders before the wire lands and
  // survives a dict failure (the coordination doc's display-vocabulary deviation).
  const [statusLabels, setStatusLabels] = useState<UsOrderStatusLabel[]>(usOrderStatusFallbackLabels())
  const [slotOptions, setSlotOptions] = useState<SlotOptionsView | null>(null)
  const [slotOptionsDate, setSlotOptionsDate] = useState<string | null>(null)
  // The booking pair + the slot dialog states (us-booking-slot-picker 2026-11-24
  // redesign): the dialog opens on TOMORROW (D+1 - today = walk-in in place).
  const [booking, setBooking] = useState<{ date: Dayjs; slot: string; end: string } | null>(null)
  const [slotDlgOpen, setSlotDlgOpen] = useState(false)
  const [dlgDate, setDlgDate] = useState<Dayjs>(() => dayjs().add(1, 'day'))
  const [dlgSlot, setDlgSlot] = useState<string | null>(null)
  const [calMonth, setCalMonth] = useState<Dayjs>(() => dayjs().add(1, 'day').startOf('month'))
  // the exam-room state (us-order-exam-room-web task 2.2): the directory rows +
  // the picked anchor + the directory failure band (the notFoundContent flip).
  // The default rides the workstation's last choice (localStorage `us-last-room`,
  // shared with the booking dialog's picker) when it still exists in the directory.
  const [stationRooms, setStationRooms] = useState<StationRoomRow[]>([])
  const [roomId, setRoomId] = useState<number | null>(null)
  const [roomsFailed, setRoomsFailed] = useState(false)
  // Day-level remaining badges for the ALWAYS-VISIBLE month calendar, aggregated
  // CLIENT-SIDE over the per-date read (user ruling 2026-11-24 mid-apply; a
  // dedicated day-level range endpoint stays a future optimization).
  const [dayBadges, setDayBadges] = useState<Record<string, number>>({})
  const [picked, setPicked] = useState<ExamItem[]>([])
  const [itemDialogOpen, setItemDialogOpen] = useState(false)
  const [itemSearch, setItemSearch] = useState('')
  // The picker dialog's 检查部位 condition (2026-11-24): a client-side slice of
  // the loaded catalog - distinct body names, no server round trip.
  const [dialogBody, setDialogBody] = useState<string | null>(null)
  // The 急诊 flag lives on the resolve bar (outside the Form, user move
  // 2026-11-25) - React state, not a form field; submit + reset carry it.
  const [emg, setEmg] = useState(false)
  // The header seek (方案 C 2026-11-24): the section-level typeahead state; plus
  // the busy flag of the picked-table refresh glyph (it re-runs the catalog load).
  const [seekKw, setSeekKw] = useState('')
  const [itemsBusy, setItemsBusy] = useState(false)
  const [form] = Form.useForm<RegistrationFormValues>()
  const gender = Form.useWatch('gender', form)
  const idType = Form.useWatch('idType', form)
  const pregnancyStatus = Form.useWatch('pregnancyStatus', form)
  const [filters, setFilters] = useState<WorkbenchFilters>({
    status: DEFAULT_STATUS_FILTER,
    accessionNo: '',
    patientName: '',
    patientId: '',
    patientSource: [],
    cardNo: '',
    examItemName: '',
    roomId: [],
    applyTimeStart: '',
    applyTimeEnd: '',
    createTimeStart: '',
    createTimeEnd: '',
    reportDoc: '',
    reportTimeStart: '',
    reportTimeEnd: '',
    hisApplyTimeStart: '',
    hisApplyTimeEnd: '',
    hisApplyDoctor: '',
    hisApplyDept: '',
  })
  // the rail quick-search (us rail-search, user ruling 2026-11-26): ONE box OR-
  // matching name/accession/patId/cardNo server-side; debounced so typing does not
  // fire a wire call per keystroke
  const [railSearch, setRailSearch] = useState('')
  const [railSearchDebounced, setRailSearchDebounced] = useState('')
  const [savedFilters, setSavedFilters] = useState<SearchFilterView[]>([])
  const [saveDialogOpen, setSaveDialogOpen] = useState(false)
  const [saveName, setSaveName] = useState('')
  // the 我的查询 popover open state (us-registration-wide-web batch 4, D5): replaces
  // the landed searchListOpen Modal flag (the Modal-list retired for the popover)
  const [myQueriesOpen, setMyQueriesOpen] = useState(false)
  // the column prefs (us-registration-wide-web batch 3, D3): the {order, hidden}
  // record rehydrates through the backward-compatible reader (legacy flat map
  // migrates free — default order + derived hidden)
  const [columnPrefs, setColumnPrefs] = useState<ColumnPrefs>(readColumnPrefs)

  // 2026-12-01 ruling: the day query IS the create-time query — the shared date
  // (the datenav day / the wide band's default) bounds 登记时间, never 检查时间
  const dateRange = useCallback(
    (date: dayjs.Dayjs): Pick<UsOrderPageQuery, 'createTimeStart' | 'createTimeEnd'> => ({
      createTimeStart: date.format('YYYY-MM-DD 00:00:00'),
      createTimeEnd: date.format('YYYY-MM-DD 23:59:59'),
    }),
    [],
  )

  // us-registration-wide-web D1: the wide pickers derive from the SAME filter
  // fields the query reads — no parallel range state can drift (the datenav shift
  // + 重置 clear the fields). 2026-12-01 ruling: the 检查时间 anchor rides EMPTY
  // until the operator sets it (no shared-date fallback) — the empty picker shows
  // exactly that; the 登记时间 pair owns the shared-date default below.
  const applyRangeValue: [Dayjs, Dayjs] | null =
    filters.applyTimeStart && filters.applyTimeEnd
      ? [dayjs(filters.applyTimeStart), dayjs(filters.applyTimeEnd)]
      : null
  // D1's preset group (prototype §贰③): re-derived per render so a midnight
  // rollover never serves stale anchors.
  const rangePresets: { label: string; value: [Dayjs, Dayjs] }[] = [
    { label: '今天', value: [dayjs(), dayjs()] },
    { label: '昨天', value: [dayjs().subtract(1, 'day'), dayjs().subtract(1, 'day')] },
    { label: '近7天', value: [dayjs().subtract(6, 'day'), dayjs()] },
    { label: '近30天', value: [dayjs().subtract(29, 'day'), dayjs()] },
  ]
  // D1: the range completes FULL-DAY bounds into the landed applyTimeStart/End
  // filter fields (the param names never change; the backend anchors
  // COALESCE(booking_time, create_time) server-side per us-order-query-extend —
  // the frontend never sends the predicate). A cleared value falls back to the
  // shared-date default bounds (the landed `|| dateDefaults` read).
  const onApplyRangeChange = (values: [Dayjs | null, Dayjs | null] | null) => {
    const start = values?.[0]
    const end = values?.[1]
    if (start && end) {
      setFilters((prev) => ({
        ...prev,
        applyTimeStart: start.format('YYYY-MM-DD 00:00:00'),
        applyTimeEnd: end.format('YYYY-MM-DD 23:59:59'),
      }))
    } else {
      setFilters((prev) => ({ ...prev, applyTimeStart: '', applyTimeEnd: '' }))
    }
  }

  // us-order-query-extend-2 D7: the three NON-anchor range pairs (登记时间/报告时间/
  // 申请时间) complete the SAME full-day bounds, parameterized over the filter keys —
  // but carry NO default (empty filters = 不过滤; only the 检查时间 anchor falls back
  // to the shared date, whose handler above stays byte-identical).
  const onFilterRangeChange =
    (startKey: 'createTimeStart' | 'reportTimeStart' | 'hisApplyTimeStart', endKey: 'createTimeEnd' | 'reportTimeEnd' | 'hisApplyTimeEnd') =>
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
  // the non-anchor pickers derive from the SAME filter fields (the D1 no-drift rule)
  // but an empty pair renders an EMPTY picker — no shared-date fallback, EXCEPT the
  // 登记时间 pair which owns the shared-date default (2026-12-01 ruling: the day
  // query is create-time — the datenav day / the default today bounds 登记时间)
  const filterRangeValue = (start: string, end: string): [Dayjs, Dayjs] | null =>
    start && end ? [dayjs(start), dayjs(end)] : null
  const createTimeRangeValue: [Dayjs, Dayjs] =
    filters.createTimeStart && filters.createTimeEnd
      ? [dayjs(filters.createTimeStart), dayjs(filters.createTimeEnd)]
      : [activeDate, activeDate]
  const reportTimeRangeValue = filterRangeValue(filters.reportTimeStart, filters.reportTimeEnd)
  const hisApplyTimeRangeValue = filterRangeValue(filters.hisApplyTimeStart, filters.hisApplyTimeEnd)

  const load = useCallback(
    async (page: { pageNum: number; pageSize: number }) => {
      setLoading(true)
      try {
        const dateDefaults = dateRange(activeDate)
        const result = await pageOrders({
          pageNum: page.pageNum,
          pageSize: page.pageSize,
          status: filters.status,
          accessionNo: filters.accessionNo,
          patientName: filters.patientName,
          patientId: filters.patientId,
          patientSource: filters.patientSource,
          cardNo: filters.cardNo,
          examItemName: filters.examItemName,
          // the IN-set arrays ride raw — the serializer drops an empty set (不过滤)
          roomId: filters.roomId,
          keyword: railSearchDebounced.trim() || undefined,
          // 2026-12-01 ruling: the shared-date default bounds 登记时间 (create time)
          // — the anchor pair rides raw (empty = 不过滤; the serializer drops it)
          applyTimeStart: filters.applyTimeStart,
          applyTimeEnd: filters.applyTimeEnd,
          createTimeStart: filters.createTimeStart || dateDefaults.createTimeStart,
          createTimeEnd: filters.createTimeEnd || dateDefaults.createTimeEnd,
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
        messageApi.error(error instanceof ApiError ? error.msg : '登记单列表加载失败')
      } finally {
        setLoading(false)
      }
    },
    [filters, activeDate, dateRange, railSearchDebounced, messageApi],
  )

  const loadCounts = useCallback(async () => {
    try {
      // the meter parity (task 1.4 + us-order-query-extend-2 D9): the SAME composed
      // conditions the page query sends — the five snapshot/jsonb keys + the roomId/
      // patientSource IN-sets + the new 报告/申请 keys + the effective 登记时间 range
      // (the 2026-12-01 ruling: the shared-date default bounds create time; the
      // anchor pair rides raw, empty = 不过滤) — so the chips narrow identically with
      // the list. The keyword behavior is kept; no status filter rides (the meter
      // IS per-status).
      const dateDefaults = dateRange(activeDate)
      setCounts(await statusCounts({
        accessionNo: filters.accessionNo,
        patientName: filters.patientName,
        patientId: filters.patientId,
        patientSource: filters.patientSource,
        cardNo: filters.cardNo,
        examItemName: filters.examItemName,
        roomId: filters.roomId,
        keyword: railSearchDebounced.trim() || undefined,
        applyTimeStart: filters.applyTimeStart,
        applyTimeEnd: filters.applyTimeEnd,
        createTimeStart: filters.createTimeStart || dateDefaults.createTimeStart,
        createTimeEnd: filters.createTimeEnd || dateDefaults.createTimeEnd,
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
  }, [activeDate, dateRange, railSearchDebounced, filters])

  useEffect(() => {
    void load({ pageNum, pageSize })
    void loadCounts()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [pageNum, pageSize, filters, activeDate, railSearchDebounced])

  // the station room directory load (us-order-exam-room-web design D1): ONCE on
  // mount; failure = empty list + the failure band (the required rule blocks the
  // desk independently - the two failures compose honestly)
  useEffect(() => {
    let cancelled = false
    void (async () => {
      try {
        const rooms = await listStationRooms()
        if (cancelled) return
        const rows = Array.isArray(rooms) ? rooms : []
        setStationRooms(rows)
        setRoomsFailed(false)
        // the last choice pre-selects ONLY when it still exists in the directory
        // (a stale/deleted room id silently drops - the required rule applies)
        const remembered = Number(localStorage.getItem('us-last-room'))
        if (Number.isFinite(remembered) && rows.some((r) => r.id === remembered)) {
          setRoomId(remembered)
        }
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

  useEffect(() => {
    if (!autoRefresh) return
    const timer = setInterval(() => {
      void load({ pageNum, pageSize })
      void loadCounts()
    }, 30_000)
    return () => clearInterval(timer)
  }, [autoRefresh, load, loadCounts, pageNum, pageSize])

  useEffect(() => {
    const timer = setTimeout(() => setRailSearchDebounced(railSearch), 400)
    return () => clearTimeout(timer)
  }, [railSearch])

  const refreshAll = useCallback(() => {
    void load({ pageNum, pageSize })
    void loadCounts()
  }, [load, loadCounts])

  // the saved searches (拍板 07-A)
  useEffect(() => {
    let alive = true
    void (async () => {
      try {
        const list = await listFilters(PAGE_KEY)
        if (!alive) return
        setSavedFilters(list)
        const myDefault = list.find((item) => item.isDefault)
        if (myDefault?.query) {
          // the same non-empty merge as before: present values only (arrays present
          // when non-empty), legacy scalars normalize via the shared helper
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

  // ── the column-preference ops (us-registration-wide-web batch 3, D3/D4) ──────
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
  // the HTML5 DnD contract (D4 = the prototype's script, proven in jsdom):
  // dragstart records the key; dragover live-moves the row before/after the
  // target by the pointer half (getBoundingClientRect); dragend reads the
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

  const saveCurrentSearch = async () => {
    const name = saveName.trim()
    if (!name) {
      messageApi.warning('请填写筛选项名称')
      return
    }
    try {
      // us-order-query-extend-2 (D8): the IN-set keys persist their ARRAYS natively
      // (the search-filters jsonb passes through verbatim); an empty set skips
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
    // legacy scalar rows ride the same helper (roomId: 2 → [2], '门诊' → ['门诊'])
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

  // ---------------- the resolution flow (键型 seg, the three outcomes) ---------

  const fillFromIdentity = (identity: UsPatientIdentity) => {
    // the archive's birth date backfills only when parseable and not in the future
    // (disabledDate governs the panel, not programmatic values) - anything else
    // no-ops, so a bad archive row can never poison the create body (review 2026-11-25)
    const parsed = identity.birthDate ? dayjs(identity.birthDate) : null
    const birth = parsed && parsed.isValid() && !parsed.isAfter(dayjs(), 'day') ? parsed : null
    form.setFieldsValue({
      idType: identity.idType ?? null,
      idNo: identity.idNo ?? null,
      cardNo: identity.cardNo ?? null,
      name: identity.name ?? null,
      gender: identity.gender ?? null,
      phone: identity.phone ?? null,
      birthDate: birth,
      ...ageFieldsFromBirth(birth),
    })
    setMatchedPatId(identity.patId ?? null)
  }

  const runLookup = async () => {
    const key = lookupValue.trim()
    if (!key) {
      messageApi.warning('请输入解析键值')
      return
    }
    const query = lookupField === 'idNo' ? { idNo: key } : lookupField === 'cardNo' ? { cardNo: key } : { phone: key }
    try {
      const result = await resolvePatients(query)
      if (result.result === 'MATCHED' && result.identity) {
        fillFromIdentity(result.identity)
        messageApi.success(`已匹配档案 ${result.identity.patId ?? ''}`)
      } else if (result.result === 'CANDIDATES' && result.candidates?.length) {
        setCandidates(result.candidates)
        setCandidateChecked(result.candidates[0]?.patUid ?? null)
      } else {
        form.resetFields()
        setMatchedPatId(null)
        messageApi.info('未匹配到档案，请建档登记')
      }
    } catch (error) {
      messageApi.error(error instanceof ApiError ? error.msg : '患者解析失败')
    }
  }

  // ---------------- the items (common chips + the add dialog) ------------------

  // The exam-item catalog load (方案 C 2026-11-24): extracted so the picked
  // table's ops-header refresh glyph re-runs it (the family onRefresh chrome);
  // a failed fetch degrades to an empty catalog, never blocking the workbench.
  const refreshItems = useCallback(async () => {
    setItemsBusy(true)
    try {
      const page = await pageExamItems({ pageNum: 1, pageSize: 200, modality: 'US' } as never)
      setItems(page.records)
    } catch {
      setItems([])
    } finally {
      setItemsBusy(false)
    }
  }, [])
  useEffect(() => {
    void refreshItems()
  }, [refreshItems])

  // The dict-driven vocabularies (性别 1004 / 证件类型 1006, ID-ANCHORED per the
  // dict-lookup-by-id ruling 2026-11-19; session-cached via dictItemsById). A
  // failed fetch degrades to an empty option set + one error message, never
  // blocking the workbench (the users-console precedent).
  // The status vocabulary (dict 1031, id-anchored): labels + DB-configured colors
  // through the session resolver; a failed fetch keeps the bridge fallback meter +
  // one error message (never blocks the desk).
  useEffect(() => {
    let alive = true
    void usOrderStatusLabels()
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

  useEffect(() => {
    let alive = true
    void dictItemsById(GENDER_DICT_ID)
      .then((dictItems) => {
        if (alive) setGenderItems(dictItems)
      })
      .catch((error: unknown) => {
        if (alive) messageApi.error(error instanceof ApiError ? error.msg : '性别字典加载失败')
      })
    void dictItemsById(ID_TYPE_DICT_ID)
      .then((dictItems) => {
        if (alive) setIdTypeItems(dictItems)
      })
      .catch((error: unknown) => {
        if (alive) messageApi.error(error instanceof ApiError ? error.msg : '证件类型字典加载失败')
      })
    void dictItemsById(PATIENT_SOURCE_DICT_ID)
      .then((dictItems) => {
        if (alive) setPatientSourceItems(dictItems)
      })
      .catch((error: unknown) => {
        if (alive) messageApi.error(error instanceof ApiError ? error.msg : '患者来源字典加载失败')
      })
    void dictItemsById(PREGNANCY_STATUS_DICT_ID)
      .then((dictItems) => {
        if (alive) setPregnancyItems(dictItems)
      })
      .catch((error: unknown) => {
        if (alive) messageApi.error(error instanceof ApiError ? error.msg : '妊娠状态字典加载失败')
      })
    return () => {
      alive = false
    }
  }, [])

  // The booking slot dialog's day grid (us-booking-slot-picker; the 2026-11-24
  // trigger+dialog redesign, UI authority docs/prototypes/us-booking-slot-dialog.html).
  // The dialog opens on TOMORROW (D+1 - today = register in place = walk-in) and the
  // same default fetch seeds the trigger's configured state. A failed fetch degrades
  // to a disabled trigger + one message (never blocks walk-ins).
  const dlgDateKey = dlgDate.format('YYYY-MM-DD')
  useEffect(() => {
    let alive = true
    void listSlotOptions(dlgDateKey, 'US')
      .then((options) => {
        if (!alive) return
        setSlotOptions(options)
        setSlotOptionsDate(dlgDateKey)
      })
      .catch((error: unknown) => {
        if (!alive) return
        setSlotOptions(null)
        setSlotOptionsDate(null)
        messageApi.error(error instanceof ApiError ? error.msg : '预约时段加载失败')
      })
    return () => {
      alive = false
    }
  }, [dlgDateKey])
  const slotConfigured = slotOptions?.configured === true
  // The dialog grid binds to the FETCHED date (a new day never shows stale data).
  const dlgSlots = slotOptions && slotOptionsDate === dlgDateKey ? slotOptions.slots : null
  const dlgGroups = dlgSlots
    ? [
        { label: '上午', info: false, list: dlgSlots.filter((slot) => slot.start < '12:00') },
        { label: '下午', info: true, list: dlgSlots.filter((slot) => slot.start >= '12:00') },
      ].filter((group) => group.list.length > 0)
    : null
  const tomorrow = dayjs().add(1, 'day')

  const openSlotDialog = () => {
    const base = booking?.date ?? tomorrow
    setDlgDate(base)
    setDlgSlot(booking?.slot ?? null)
    setCalMonth(base.startOf('month'))
    setSlotDlgOpen(true)
  }

  // The badge prefetch: the displayed month's future days fan out over the
  // per-date read in parallel; a rejected/unconfigured day simply carries no
  // badge (the selected day's own fetch still surfaces errors).
  const calMonthKey = calMonth.format('YYYY-MM')
  useEffect(() => {
    if (!slotDlgOpen) return
    let alive = true
    const start = dayjs().add(1, 'day')
    const from = start.isAfter(calMonth.startOf('month'), 'day') ? start : calMonth.startOf('month')
    const keys: string[] = []
    for (let day = from; !day.isAfter(calMonth.endOf('month'), 'day'); day = day.add(1, 'day')) {
      keys.push(day.format('YYYY-MM-DD'))
    }
    void Promise.all(
      keys.map((key) =>
        listSlotOptions(key, 'US')
          .then((options) => [key, options] as const)
          .catch(() => [key, null] as const),
      ),
    ).then((results) => {
      if (!alive) return
      setDayBadges((prev) => {
        const next = { ...prev }
        for (const [key, options] of results) {
          if (options?.configured) {
            const totals = options.slots.reduce(
              (acc, slot) => ({ cap: acc.cap + slot.capacity, booked: acc.booked + slot.booked }),
              { cap: 0, booked: 0 },
            )
            next[key] = totals.cap - totals.booked
          } else {
            delete next[key]
          }
        }
        return next
      })
    })
    return () => {
      alive = false
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [slotDlgOpen, calMonthKey])

  const confirmSlotDialog = () => {
    if (!dlgSlot) return
    const slot = (slotOptions?.slots ?? []).find((item) => item.start === dlgSlot)
    setBooking({ date: dlgDate, slot: dlgSlot, end: slot?.end ?? dlgSlot })
    setSlotDlgOpen(false)
  }

  // One slot card: range + the segmented capacity meter (1 cell = 1 号; capacity
  // > 10 degrades to a progress bar) + the remaining count. Full slots render
  // grayed/disabled (满员标灰), the last-remaining slot gets the warning tint.
  const renderSlotCard = (slot: SlotOptionView) => {
    const full = slot.booked >= slot.capacity
    const left = slot.capacity - slot.booked
    const selected = dlgSlot === slot.start
    const meter =
      slot.capacity > 10 ? (
        <div style={{ height: 8, borderRadius: 4, background: token.colorFillSecondary, overflow: 'hidden' }}>
          <div style={{ width: `${(slot.booked / slot.capacity) * 100}%`, height: '100%', background: full ? token.colorTextQuaternary : token.colorPrimaryBorder }} />
        </div>
      ) : (
        <div style={{ display: 'flex', gap: 3, maxWidth: 120 }}>
          {Array.from({ length: slot.capacity }, (_, i) => (
            <span
              key={i}
              style={{
                flex: '1 1 0', minWidth: 0, height: 8, borderRadius: 2, border: `1px solid ${token.colorBorder}`,
                background: i < slot.booked ? (full ? token.colorFillSecondary : token.colorPrimaryBorder) : token.colorBgContainer,
              }}
            />
          ))}
        </div>
      )
    return (
      <div
        key={slot.start}
        role="button"
        tabIndex={0}
        aria-disabled={full || undefined}
        aria-label={full ? `预约时段 ${slot.start}–${slot.end}，已满` : `预约时段 ${slot.start}–${slot.end}，剩余 ${left} 号`}
        onClick={() => {
          if (!full) setDlgSlot((prev) => (prev === slot.start ? null : slot.start))
        }}
        onKeyDown={(event) => {
          if (!full && (event.key === 'Enter' || event.key === ' ')) {
            event.preventDefault()
            setDlgSlot((prev) => (prev === slot.start ? null : slot.start))
          }
        }}
        style={{
          position: 'relative', borderRadius: 8, padding: '10px 12px 9px', userSelect: 'none', minWidth: 0,
          border: `1px solid ${selected ? token.colorPrimary : token.colorBorder}`,
          background: selected ? token.colorPrimaryBg : full ? token.colorFillQuaternary : token.colorBgContainer,
          boxShadow: selected ? `inset 0 0 0 1px ${token.colorPrimary}` : undefined,
          cursor: full ? 'not-allowed' : 'pointer',
        }}
      >
        {selected && (
          <span style={{ position: 'absolute', top: -7, right: -6, width: 19, height: 19, borderRadius: '50%', background: token.colorPrimary, color: token.colorBgContainer, fontSize: 12, lineHeight: '19px', textAlign: 'center' }}>✓</span>
        )}
        <div style={{ fontSize: 18, fontWeight: 600, fontFamily: 'monospace', color: selected ? token.colorPrimary : token.colorText, whiteSpace: 'nowrap' }}>
          {slot.start}
          <span style={{ fontWeight: 400, fontSize: 15, color: token.colorTextTertiary }}>–{slot.end}</span>
        </div>
        <div style={{ marginTop: 6 }}>{meter}</div>
        <div style={{ marginTop: 5, fontSize: 15.5, fontFamily: 'monospace', fontWeight: !full && left === 1 ? 700 : 400, color: full ? token.colorTextTertiary : left === 1 ? token.colorWarning : token.colorTextSecondary }}>
          {full ? '已满' : `${left}/${slot.capacity}`}
        </div>
      </div>
    )
  }

  // The 患者来源/证件类型 selects default to the FIRST dict option (user ruling
  // 2026-11-24); the workbench 重置 reapplies the same defaults.
  useEffect(() => {
    const firstSource = patientSourceItems.find((item) => item.value)?.value ?? null
    if (firstSource != null && form.getFieldValue('patientSource') == null) {
      form.setFieldsValue({ patientSource: firstSource })
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [patientSourceItems])
  useEffect(() => {
    const firstIdType = idTypeItems.find((item) => item.value)?.value ?? null
    if (firstIdType != null && form.getFieldValue('idType') == null) {
      form.setFieldsValue({ idType: firstIdType })
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [idTypeItems])

  const commonItems = items.filter((item) => item.isCommon)
  const dialogItems = items.filter((item) => {
    const keyword = itemSearch.trim()
    const kwOk = !keyword || (item.exam ?? '').includes(keyword) || (item.code ?? '').includes(keyword)
    const bodyOk = !dialogBody || (item.bodyName ?? '') === dialogBody
    return kwOk && bodyOk
  })
  const bodyOptions = [...new Set(items.map((item) => item.bodyName).filter((b): b is string => !!b))]
  const isPicked = (id: number) => picked.some((item) => item.id === id)
  const togglePick = (item: ExamItem) => {
    setPicked((prev) =>
      isPicked(item.id) ? prev.filter((picked_) => picked_.id !== item.id) : [...prev, item],
    )
  }
  const removePick = (id: number) => setPicked((prev) => prev.filter((item) => item.id !== id))
  const pickedTotal = picked.reduce((sum, item) => sum + (item.price ?? 0), 0)

  // The header seek (方案 C 2026-11-24): fuzzy name/code match over the loaded
  // catalog, top 6; Enter/click adds directly - the dialog stays for browsing.
  // Picked options disable with the 已在单内 suffix; matched substrings bold.
  // The fixed unit suffix (the EIS hw-unit pattern, user ruling 2026-11-25):
  // the unit rides INSIDE the control - 岁/月/天 and cm/kg stay always visible.
  const unitSuffix = (t: string) => (
    <span style={{ color: token.colorTextTertiary, fontSize: 12 }}>{t}</span>
  )
  const seekKwTrim = seekKw.trim()
  const markMatch = (text: string): ReactNode => {
    if (!seekKwTrim || !(text ?? '').includes(seekKwTrim)) return text
    return text.split(seekKwTrim).map((seg, i) => (
      <Fragment key={i}>
        {i > 0 && <b>{seekKwTrim}</b>}
        {seg}
      </Fragment>
    ))
  }
  const seekOptions = seekKwTrim
    ? items
        .filter(
          (item) =>
            (item.exam ?? '').includes(seekKwTrim) ||
            (item.code ?? '').toLowerCase().includes(seekKwTrim.toLowerCase()),
        )
        .slice(0, 6)
        .map((item) => ({
          value: String(item.id),
          disabled: isPicked(item.id),
          label: (
            <span style={{ display: 'flex', alignItems: 'center', gap: 10, fontSize: 14, minWidth: 300 }}>
              <span style={{ color: token.colorTextTertiary, fontFamily: 'monospace', fontSize: 12 }}>{item.code}</span>
              <span>{markMatch(item.exam)}</span>
              <span style={{ color: token.colorTextTertiary, fontSize: 12, marginLeft: 'auto' }}>{item.bodyName ?? '—'}</span>
              {isPicked(item.id) && <span style={{ color: token.colorPrimary, fontSize: 11 }}>已在单内</span>}
            </span>
          ),
        }))
    : []

  // ---------------- the submit (提交即登记, 拍板 02-B) --------------------------

  const resetWorkbench = () => {
    form.resetFields()
    setPicked([])
    setMatchedPatId(null)
    setLookupValue('')
    setBooking(null)
    setEmg(false)
    form.setFieldsValue({
      patientSource: patientSourceItems.find((item) => item.value)?.value ?? null,
      idType: idTypeItems.find((item) => item.value)?.value ?? null,
    })
  }

  // ── the edit state (us-order-edit-web design D1-D5; batch 8 D9) ─────────────
  // Entering edit NO LONGER touches the create form's states (D9 isolation) —
  // the prefill moved into the shared RegistrationEditForm, which owns its own
  // Form instance, picked, roomId, booking and emg. The identity is reported in
  // the edit banner and the patient block stays LOCKED (ruling 4: identity
  // corrections ride the patient domain; the order PUT never writes it).
  // The wide state's 修改 opens the edit DRAWER (openEditDrawer) and the mode
  // NEVER flips; the compact card keeps the in-place bench edit.
  const openEdit = (row: UsOrderView) => {
    setEditingOrder(row)
  }

  // the wide entry (batch 8, 拍板 2026-11-30 RCP 同款): the 1200px drawer hosts
  // the SAME shared edit surface — no mode flip
  const openEditDrawer = (row: UsOrderView) => {
    setEditingOrder(row)
    setEditDrawerOpen(true)
  }

  const exitEdit = () => {
    setEditingOrder(null)
    setEditDrawerOpen(false)
  }

  // the amendment success (batch 8): the landed post-save flow — exit the edit
  // state and refresh the list (the row then carries the re-derived category
  // and the current facts); serves BOTH hosts through the shared surface
  const finishEdit = () => {
    exitEdit()
    refreshAll()
  }

  const save = async () => {
    try {
      const values = await form.validateFields()
      if (picked.length === 0) {
        messageApi.warning('请选择检查项目')
        return
      }
      // the exam-room gate (us-order-exam-room-web task 2.2): 检查室必选 - the
      // CLIENT-SIDE refusal fires before anything posts (the server re-validates
      // and its refusal surfaces verbatim like every other one)
      if (roomId == null) {
        messageApi.error('检查室不能为空')
        return
      }
      setSaving(true)
      const ageParts: string[] = []
      if (values.ageYears) ageParts.push(`${values.ageYears}岁`)
      if (values.ageMonths) ageParts.push(`${values.ageMonths}月`)
      if (values.ageDays) ageParts.push(`${values.ageDays}天`)
      const bookingDate = booking ? booking.date.format('YYYY-MM-DD') : ''
      const bookingSlot = booking?.slot ?? ''
      const body: UsOrderCreateBody = {
        idType: values.idType ?? null,
        idNo: values.idNo ?? null,
        cardNo: values.cardNo ?? null,
        name: values.name?.trim() ? values.name.trim() : null,
        gender: values.gender ?? null,
        birthDate: values.birthDate ? values.birthDate.format('YYYY-MM-DD') : null,
        phone: values.phone ?? null,
        age: ageParts.length ? ageParts.join('') : null,
        patientSource: values.patientSource ?? null,
        admissionNumber: values.admissionNumber ?? null,
        bedNumber: values.bedNumber ?? null,
        height: values.height ?? null,
        weight: values.weight ?? null,
        bookingTime:
          bookingDate && bookingSlot
            ? `${bookingDate} ${bookingSlot}:00`
            : null,
        examItems: picked.map((item) => ({
          itemId: item.id,
          itemName: item.exam,
          modality: item.modality ?? null,
        })),
        emgFlag: emg ? 1 : 0,
        // the exam-room anchor (us-order-exam-room): rides BOTH entry kinds - the
        // booking dialog's room lands here through the same state on submit
        roomId,
        ext: {
          pregnancyStatus: values.pregnancyStatus ?? null,
          gestationalWeeks: values.gestationalWeeks ?? null,
          note: values.note ?? null,
          // the HIS application origin (us-apply-info) - blank submits as null
          applyDept: (values.applyDept ?? '').trim() || null,
          applyDoctor: (values.applyDoctor ?? '').trim() || null,
          applyTime: (values.applyTime ?? '').trim() || null,
        },
      }
      const created = await createOrder(body)
      // the last-choice memory (us-order-exam-room-web design D2): written on EVERY
      // successful submit - the next fresh form pre-selects it (both pickers share it)
      localStorage.setItem('us-last-room', String(roomId))
      // 预约=预登记 (user ruling 2026-11-24): every create lands REGISTERED - the
      // single success message (the category rides registrationType, not the status)
      messageApi.success(`登记成功，检查号 ${created.accessionNo}`)
      resetWorkbench()
      refreshAll()
    } catch (error) {
      if (error instanceof ApiError) {
        messageApi.error(error.msg)
      } else if (error && typeof error === 'object' && 'errorFields' in error) {
        // the noStyle fields still mark their controls; surface the first refusal
        const first = (error as { errorFields?: Array<{ errors?: string[] }> }).errorFields?.[0]?.errors?.[0]
        messageApi.warning(first ?? '请完善必填项')
      } else {
        messageApi.error('保存失败')
      }
    } finally {
      setSaving(false)
    }
  }

  const submitCancel = async () => {
    if (!cancelTarget) return
    const reason = cancelReason.trim()
    if (!reason) {
      messageApi.warning('请填写取消原因')
      return
    }
    try {
      await cancelOrder(cancelTarget.orderId, reason)
      messageApi.success('已取消')
      setCancelTarget(null)
      setCancelReason('')
      refreshAll()
    } catch (error) {
      messageApi.error(error instanceof ApiError ? error.msg : '取消失败')
    }
  }

  const toggleStatus = (status: UsOrderStatus) => {
    setFilters((prev) => ({
      ...prev,
      status: prev.status.includes(status)
        ? prev.status.filter((item) => item !== status)
        : [...prev.status, status],
    }))
  }

  // the datenav shift (2026-12-01 narrow-rail date-range query): a single-day
  // fallback steps the shared date; an explicit 登记时间 range slides WHOLE — both
  // bounds move day-by-day so the span rides with ‹ ›. The anchor pair clears either way.
  const shiftDate = (days: number) => {
    setFilters((prev) => ({
      ...prev,
      ...(prev.createTimeStart && prev.createTimeEnd
        ? {
            createTimeStart: dayjs(prev.createTimeStart).add(days, 'day').format('YYYY-MM-DD 00:00:00'),
            createTimeEnd: dayjs(prev.createTimeEnd).add(days, 'day').format('YYYY-MM-DD 23:59:59'),
          }
        : {}),
      applyTimeStart: '',
      applyTimeEnd: '',
    }))
    if (!(filters.createTimeStart && filters.createTimeEnd)) setActiveDate((p) => p.add(days, 'day'))
  }

  const rowItemsText = (row: UsOrderView) => (row.examItems ?? []).map((item) => item.itemName).join('、')
  const rowPregnancy = (row: UsOrderView) =>
    row.pregnancyStatus
      ? `${row.pregnancyStatus}${row.gestationalWeeks ? `${row.gestationalWeeks}周` : ''}`
      : null
  // ---------------- the shared prototype styles (via the antd tokens) ----------

  const line = token.colorBorderSecondary
  const headBg = token.colorFillQuaternary
  const railHeadStyle: React.CSSProperties = {
    display: 'flex', alignItems: 'center', gap: 8,
    // 2026-12-02 ruling (no rail-width increase): the COMPACT head is NOWRAP —
    // the 30px 工作台切换 circle never wraps off line 1 on a narrow rail; the
    // datenav picker yields the room instead (width 280 floor → minWidth 0).
    // The wide head keeps its wrap (the chips row legitimately flows).
    flexWrap: mode === 'compact' ? 'nowrap' : 'wrap',
    padding: '10px 10px', borderBottom: `1px solid ${line}`, background: headBg,
  }
  // the prototype's .rail-chips block (us-diagnosis-workbench): chips + quick-search
  // on WHITE below the tinted datenav band, each block carrying its own divider -
  // the query area and the list never share one band
  const railChipsStyle: React.CSSProperties = {
    display: 'flex', alignItems: 'center', gap: 6, flexWrap: 'wrap',
    padding: '7px 10px', borderBottom: `1px solid ${line}`,
    background: token.colorBgContainer,
  }
  // The status chip = checkbox + label + count (user ruling 2026-11-26: the plain
  // pill's color-only selection was not intuitive enough - the check glyph makes it
  // explicit; the body-size text + breathing room keep 3-digit counts legible). The
  // hue still tints the selected state through the design-token map.
  // The status chip = the prototype's .schip pill (us-diagnosis-workbench rail-chips)
  // + the checkbox glyph (user ruling 2026-11-26: color-only selection was not
  // intuitive) + the body-floor 14px text with a roomy monospace count (3-digit
  // counts must breathe); the hue tints the selected state through the token map.
  const schipStyle = (active: boolean, hue: string | null) => {
    const pair = hueChipColors(hue, token)
    return {
    display: 'inline-flex', alignItems: 'center', gap: 6, height: 28, padding: '0 10px',
    borderRadius: 999, cursor: 'pointer', userSelect: 'none' as const,
    // 18px = token.fontSize (user ruling 2026-11-30): the chip labels sit on the
    // same ink scale as the query labels and the table headers
    fontSize: token.fontSize,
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
  const inputStyle: React.CSSProperties = {}
  // the wide query band's field chrome (D2): the label span + the nowrap
  // label+control wrapper (the prototype's .lb/.qf). User ruling 2026-11-30:
  // the prototype's 12.5px read too small, 16px still read small next to the
  // table header — labels ride token.fontSize (18, the console antd-Table
  // header scale) and the wide th pins the SAME token so they match exactly
  // (the raw <th> otherwise inherits the browser's default, which drifts
  // with the user's browser font settings)
  // the wide band's uniform-grid chrome (user ask 2026-12-01): the label pinned at
  // a 4-char width (4em — em tracks token.fontSize, the 18px theme token: a 56px
  // pin squeezed the 4-char labels) so every control starts at the same offset;
  // each field span is a grid item of the auto-fill band grid — a viewport-driven
  // wrap snaps to column edges (never the ragged flex flow)
  const qLabelStyle: React.CSSProperties = { flex: 'none', width: '4em', fontSize: token.fontSize, color: token.colorTextSecondary, whiteSpace: 'nowrap' }
  const qFieldStyle: React.CSSProperties = { display: 'flex', alignItems: 'center', gap: 6, minWidth: 0 }
  const thStyle: React.CSSProperties = {
    textAlign: 'left', fontWeight: 500, color: token.colorTextSecondary,
    // pinned to token.fontSize (user ruling 2026-11-30): the query labels ride
    // the same token so the band's labels and the table headers always match
    // (the raw <th> otherwise inherits the browser's default font scale)
    fontSize: token.fontSize,
    background: token.colorFillQuaternary, borderBottom: `1px solid ${line}`, padding: '6px 8px', whiteSpace: 'nowrap',
  }
  const tdStyle: React.CSSProperties = {
    borderBottom: `1px solid ${token.colorFillSecondary}`, padding: '9px 8px', verticalAlign: 'middle',
  }
  // The narrow-list text ellipsis (the card flow's name span) — the 14px
  // thStyle/tdStyle stay for the wide table + the picked table.
  const ellipsis: React.CSSProperties = { overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }
  /** The value-keyed dict projection for string-token selects (value = label = the dict text). */
  const valueKeyedOptions = (dictItems: DictItem[]) =>
    dictItems
      .filter((item) => item.value)
      .map((item) => ({ value: item.value as string, label: item.value as string }))

  const statusHue = (status: UsOrderStatus) =>
    statusLabels.find((l) => l.status === status)?.hue ?? null
  const statusLabel = (status: UsOrderStatus) =>
    statusLabels.find((l) => l.status === status)?.label ?? status

  // the card rail's status chip — user ruling 2026-12-02 round 5 (药丸要大一点):
  // the tight 22px box grows to the SAME RCP pill padding as the wide chip
  // (6px 12px, line-height 1); the weight stays 500 (the card rail's own emphasis).
  // Round 6 (user ask + agree): the pill carries the solid-hue hairline — the SAME
  // border grammar as the selected filter chip.
  const statusChip = (row: UsOrderView) => {
    const pair = hueChipColors(statusHue(row.status), token)
    return (
      <span
        data-status-hue={statusHue(row.status)}
        style={{
          display: 'inline-flex', alignItems: 'center', padding: '6px 12px', lineHeight: 1,
          borderRadius: 999, whiteSpace: 'nowrap', fontWeight: 500,
          border: `1px solid ${pair.color}`,
          background: pair.background,
          // user ruling 2026-12-02 (the RCP status-tag grammar): the hue rides the
          // BACKGROUND only — the label keeps the default black ink (字体默认黑)
          color: token.colorText,
        }}
      >
        {statusLabel(row.status)}
      </span>
    )
  }

  // the wide status chip (user pick 2026-12-01, RCP StatusWrap/status-tag
  // reference): the RCP pill grammar — line-height 1, weight 400. The font size
  // stays the cell's own (user follow-up same day: 状态的字体大小不要改变).
  // User ruling 2026-12-02 (the RCP look): the hue carries on the BACKGROUND —
  // round 1 flipped the label to the default black ink; round 2 made the fill
  // the SATURATED hue token (the former font ink) and the side padding the RCP
  // verbatim 6px 12px (3px 10px read as too tight under the solid fill); round 5
  // grew the card rail's chip to this same pill padding (its old tight 22px box
  // is superseded — only the 500 weight still differs); round 6 added the
  // solid-hue hairline (the selected filter chip's border grammar).
  const wideStatusChip = (row: UsOrderView) => {
    const pair = hueChipColors(statusHue(row.status), token)
    return (
      <span
        data-status-hue={statusHue(row.status)}
        style={{
          display: 'inline-block', padding: '6px 12px',
          lineHeight: 1, borderRadius: 999, whiteSpace: 'nowrap', fontWeight: 400,
          textAlign: 'center',
          border: `1px solid ${pair.color}`,
          background: pair.background,
          color: token.colorText,
        }}
      >
        {statusLabel(row.status)}
      </span>
    )
  }

  const railRowActions = (row: UsOrderView, onEdit: (row: UsOrderView) => void) => (
    <div style={{ display: 'flex', alignItems: 'center', gap: 2 }}>
      {/* the 修改 entry (us-order-edit-web): REGISTERED only (the status gate —
          检查中/诊断中 lock the edit, cancellation stays the escape) + the
          `us:order:update` perm (the retired 登记 F-node's seeded slot). The verb
          rides the default edit glyph (ConsoleAction invariant: non-edit verbs
          declare their icon — the edit verb IS the default). Both entries (card
          tail + wide ops) share this renderer; the batch-8 ruling (拍板 2026-11-30
          RCP 同款) routes the HOST in: the compact card opens the in-place bench
          edit (openEdit), the wide ops opens the 1200px edit drawer
          (openEditDrawer) — the mode NEVER flips. */}
      {row.status === 'REGISTERED' && hasPerm('us:order:update') && (
        <ConsoleAction
          label="修改登记单"
          onClick={() => onEdit(row)}
        />
      )}
      {/* us-prereg-as-registered: NO 登记 action — 预登记 rows enter 已登记 at creation
          (预约=预登记, user ruling 2026-11-24); the only row action is 取消. The verb
          rides the shared ConsoleAction chrome (the glyph, never the emoji literal);
          the cancel rides the NEUTRAL glyph tone (user pick 2026-12-01 — the red
          ×-circle competed with the clinical-alarm semantics; the prototype's `.ract`
          rests gray) and KEEPS the hover tooltip (follow-up same day — its confirm
          is a modal, not the trigger-anchored popover the danger verbs must dodge);
          the GLYPH is the cancel ×-circle, NOT the trash — a cancel is a state
          transition, not a deletion (user ruling 2026-11-26). */}
      {LIVE_STATES.includes(row.status) && hasPerm('us:order:cancel') && (
        <ConsoleAction
          label="取消登记"
          icon="cancel"
          neutral
          onClick={() => {
            setCancelTarget(row)
            setCancelReason('')
          }}
        />
      )}
      {!LIVE_STATES.includes(row.status) && <span style={{ color: token.colorTextTertiary }}>—</span>}
    </div>
  )

  // the patient-source tag (user pick 2026-12-01 — "和 RCP 项目一样", the RCP
  // UserInfoColumn `.common-tag` port): an OUTLINED tag — colored text with the
  // matching currentcolor border, transparent fill. Font does NOT shrink to
  // RCP's 12px small (follow-up same day: "来源字体不要变小") — the optional
  // size keeps each surface's own scale (card ids line 16px, wide patient cell
  // 16px). Box follow-up same day ("边框压到文字"): the 20px box cramped the 16px
  // glyphs against the border — the fix sizes the BOX, never the font (the
  // standing ruling): height 24 + 8px side padding + 48px floor. Hue follow-ups
  // ("橘色不太合适" then "太丑了"): the RCP hues retire for the LOW-SATURATION
  // cool trio — the ruled hues live in `sourceTagHues` (src/theme/tokens.ts, the
  // sanctioned hex home; us-worklist-exam-time-default-web 2026-12-02 moved them
  // out of the page for the hex discipline); 急诊 keeps the alarm token red (the
  // only loud tag by design). Unmapped sources fall back to plain tertiary text.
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

  // ── the wide-branch helpers (us-registration-wide-web batch 2, D3/D7) ─────

  // the row stripe (D7): the card's stripe derivation DUPLICATED for the wide
  // branch (the compact branch stays frozen — the small pure logic is repeated,
  // not lifted into a shared edit of the frozen code): the dict-1031 hue map +
  // the CANCELLED diagonal hatch + the PRE_REGISTERED gray dash (card stripe
  // parity, user pick 2026-12-01 — the wide rows scan like the cards). The dash
  // marks the FUTURE booking only (user ruling 2026-12-02: 预登记的检查时间到了
  // 当天不应该显示为灰色虚线应该正常显示颜色) — once the exam day arrives
  // (booking date ≤ today) the prereg row reads its status hue like any live
  // order; the day granularity keeps the whole exam day "arrived" from 00:00.
  const rowStripe = (row: UsOrderView) =>
    row.status === 'CANCELLED'
      ? `repeating-linear-gradient(45deg, ${token.colorTextQuaternary} 0 3px, transparent 3px 6px)`
      : (row.registrationType === 'PRE_REGISTERED' && dayjs(row.bookingTime).isAfter(dayjs(), 'day'))
        ? `repeating-linear-gradient(180deg, ${token.colorTextQuaternary} 0 6px, transparent 6px 10px)`
        : ({ blue: token.colorPrimary, green: token.colorSuccess, amber: token.colorWarning, red: token.colorError } as Record<string, string>)[statusHue(row.status) ?? ''] ?? 'transparent'

  // the per-key cell base style (D3 + the batch-7 columns): the landed cell
  // styles keyed by column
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
      // the centered stamp family (2026-12-02 asks: 影像号/检查号/申请时间居中,
      // then the 统一 mono unification, then the 全部换默认 trial — the WHOLE
      // stamp family reads the DEFAULT font at the user's call; the mono ledger
      // grammar may return on their verdict): center + nowrap; headers center
      // since 2026-11-30. 检查类型 joins it (AD-8, the RCP modality-column
      // mirror).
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
      // line-2 grammar (2026-12-02 user ask: 字体颜色参考患者列 — 16px
      // tertiary); both lines read the default font since the 全部换默认 trial
      // (2026-12-02)
      case 'cardNo':
      case 'applyDocDept':
        return { ...tdStyle, whiteSpace: 'nowrap', color: token.colorTextSecondary }
      case 'note':
        // the cap rides the column width up (us-wide-table-fixed-widths-web) —
        // the ellipsis clips only the pathological diagnosis, never the viewport
        return { ...tdStyle, color: token.colorTextTertiary, maxWidth: 172, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }
      default:
        return tdStyle
    }
  }

  // the per-key cell content (D3): the two-line patient cell (identity line 2
  // ends with the pregnancy suffix), the capped items cell, the anchor vs audit
  // time columns
  const wideCellContent = (row: UsOrderView, key: string): ReactNode => {
    const snap = row.patientSnapshot
    switch (key) {
      case 'patient': {
        // the RCP UserInfoColumn shape (user ruling 2026-12-01): line 1 = 姓名
        // ALONE at the narrow card's name scale (20px / weight 500 / ellipsis —
        // the full name rides the title); line 2 = 来源 tag + 性别·年龄 at the
        // card's 16px identity scale, THEN the pregnancy suffix after the age
        // (follow-up same day: 孕期 belongs to the identity line — the card
        // head's suffix grammar, 16px cyan; the items-cell suffix retires).
        // The cardNo/patId slots retire from the wide cell with the ruling (the
        // card's ids line stays the number home). A 占位 snapshot (name null)
        // renders the dimmed 无名氏 + the dashed tag. The emergency mark rides
        // line 1 AFTER the name — the card's red-suffix grammar at the 16px
        // identity scale (2026-12-01 follow-up: BOTH 急 marks read 16px), NOT
        // the retired line-2 chip; the 8px lead (the card's after-name spacing)
        // keeps it off the name.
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
                  fontSize: 20, fontWeight: 500, ...ellipsis,
                  // the 占位 snapshot dims the 无名氏 fallback (the landed ruling)
                  ...(placeholder ? { color: token.colorTextTertiary } : {}),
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
                {/* user ruling 2026-12-02 (the RCP UserInfoColumn look): gender·age
                    reads the DEFAULT ink at the name's own weight (RCP's relative
                    grammar — one weight per identity line, the name leads by size) —
                    never the gray tertiary */}
                {genderAge && <span style={{ fontSize: 16, fontWeight: 500, color: token.colorText, whiteSpace: 'nowrap' }}>{genderAge}</span>}
                {pregnancy && <span style={{ flex: 'none', fontSize: 16, color: token.colorInfo, whiteSpace: 'nowrap' }}> · {pregnancy}</span>}
              </div>
            )}
          </>
        )
      }
      case 'items': {
        // batch 7 (D8) + the 2026-12-02 pass: the cap rides the column width up
        // (262 in the 280 column — the ellipsis clips only the pathological
        // multi-item list, never the viewport). The hover affordance (2026-12-02
        // user ask: 悬停显示提示全部项目) is an AntD Tooltip listing EVERY item
        // one per line — the native title retires with it (a hover would
        // otherwise double-bubble). The pregnancy suffix LEFT this cell
        // (2026-12-01 follow-up: 孕期 rides the patient line 2 after the age —
        // the identity line owns it).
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
        // the cap rides the column width up (112 in the 130 column)
        return (
          <span style={{ display: 'inline-block', maxWidth: 112, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }} title={row.roomName ?? undefined}>
            {row.roomName ?? ''}
          </span>
        )
      case 'status':
        return wideStatusChip(row)
      case 'accessionNo':
        return row.accessionNo
      // the merged number column (2026-12-02 user asks): line 1 = the 就诊卡号
      // (default font since the 全部换默认 trial — the mono ledger grammar may
      // return on the user's verdict); line 2 = 住院号/床号 — the / separator
      // (the —— trial retired same-day), a bare bed value gains the 床 suffix
      // (e.g. 12 → 12床; a stored value already ending 床 rides verbatim), and
      // the line reads the PATIENT line-2 grammar (16px tertiary ink, the 2px
      // rhythm margin). An absent line renders NOTHING — the no-em-dash-filler
      // ruling. Each line is a block div so the pair stacks (the td's nowrap
      // inherits per line — no mid-stamp wrap).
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
        // D7: the anchor — bookingTime when set else createTime (the card's read;
        // the real VO carries only the booking START, no slot range on the wire)
        return formatStamp(row.bookingTime || row.createTime, 'YYYY-MM-DD HH:mm')
      // the type/body pair (us-worklist-ops-columns AD-8): the backend's
      // catalog-joined aggregates VERBATIM — the frontend never re-joins the
      // catalog; a null projection renders BLANK (no em-dash filler), the raw
      // token renders as-is
      case 'examType':
        // the RCP `.modality-tag` mirror (user ruling 2026-12-03: 检查类型参照rcp
        // 带样式): the primary hue at 30% alpha + weight 600 at 20px (user ruling
        // 2026-12-03: 600 + 20px, the RCP tag weight at the name scale); the token renders as-is, blank when
        // null (the no-filler grammar)
        return row.examType ? (
          <span data-modality-tag style={{ fontSize: 20, fontWeight: 600, color: token.colorPrimary, opacity: 0.3 }}>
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
        // batch 7 (D8): CONSTANT placeholders — no wire field until the report
        // workflow proposal lands their source; they hold the EIS slots visible
        // (blank cells — the user ask 2026-12-02: no em-dash filler)
        return ''
      case 'createTime':
        // D7: the audit timestamp
        return formatStamp(row.createTime, 'YYYY-MM-DD HH:mm')
      case 'note':
        // the title affordance (us-wide-table-fixed-widths-web): the ellipsized
        // diagnosis stays reachable — the items/examRoom cells' grammar
        return <span title={row.note ?? undefined}>{row.note ?? ''}</span>
      default:
        return null
    }
  }

  // the visible column list (batch 3, D3): the stored order minus the hidden set,
  // mapped to the column defs — 患者 rides order's slot 0 (normalizeOrder pins
  // it), the ops column stays the pinned last <th> in the table markup
  const wideCols = columnPrefs.order
    .filter((key) => !columnPrefs.hidden.includes(key))
    .map((key) => COLUMN_BY_KEY[key])
    .filter((col): col is WideColumn => col !== undefined)

  // the sticky wide-head cells ride an OPAQUE composite backdrop (fix round 1):
  // the bare colorFillQuaternary is translucent (rgba) and scrolled rows bleed
  // through a pinned cell — the solid container color composes UNDER a
  // colorFillQuaternary overlay (the prototype's opaque tinted-white head,
  // composed from tokens instead of hex — hex discipline). Applied ONLY to the
  // wide thead th — thStyle itself stays translucent for the non-sticky
  // picked/dialog tables.
  const stickyHeadStyle: React.CSSProperties = {
    position: 'sticky', top: 0, zIndex: 2,
    backgroundImage: `linear-gradient(${token.colorFillQuaternary}, ${token.colorFillQuaternary})`,
    backgroundColor: token.colorBgContainer,
  }

  // the pinned ops BODY cells (batch 7, D8): the same composite pattern as the
  // sticky head but with the row's own background family — solid colorBgContainer
  // under the gradient overlay, so scrolling row content (stripes/hover) never
  // bleeds through the horizontally pinned cell
  const stickyBodyStyle: React.CSSProperties = {
    position: 'sticky', right: 0,
    backgroundImage: `linear-gradient(${token.colorBgContainer}, ${token.colorBgContainer})`,
    backgroundColor: token.colorBgContainer,
  }

  // the left divider of the pinned ops column (batch 7, D8): a crisp 1px shadow
  // line riding the table's own border token
  const opsPinShadow = `-1px 0 0 ${line}`

  // the pinned patient column (2026-12-01, the RCP double-pin ruling): the
  // mirror of the ops pin on the LEFT edge. The head cell rides sticky top+LEFT
  // with z3 — it lifts over the sibling sticky-top th's (equal z would tuck the
  // DOM-FIRST patient th under them once columns slide at the horizontal
  // overlap). The body cells mirror stickyBodyStyle: the solid row background
  // under the gradient overlay (no bleed-through under the pin) + the right
  // divider. No zIndex on the body cell: with both pins at z auto the DOM-later
  // ops cell wins the (super-narrow) overlap collision — actions never hide.
  const patientPinShadow = `1px 0 0 ${line}`
  const patientHeadStyle: React.CSSProperties = { left: 0, zIndex: 3, boxShadow: patientPinShadow }
  const stickyFirstBodyStyle: React.CSSProperties = {
    position: 'sticky', left: 0,
    backgroundImage: `linear-gradient(${token.colorBgContainer}, ${token.colorBgContainer})`,
    backgroundColor: token.colorBgContainer,
    boxShadow: patientPinShadow,
  }

  // the rail chips render shared by BOTH states: the compact rail-chips block (white,
  // under the tinted datenav band) and the wide head row
  const chipsRow = (
    <span
      role="group"
      aria-label="状态筛选"
      style={{ display: 'flex', alignItems: 'center', gap: 6, flexWrap: 'wrap', flex: mode === 'compact' ? '1 1 100%' : 1, minWidth: 0 }}
    >
      {RAIL_HEAD_STATUSES.map((status) => {
        const active = filters.status.includes(status)
        const hue = statusHue(status)
        const label = statusLabel(status)
        return (
          <span
            key={status}
            role="button"
            aria-pressed={active}
            data-status-hue={hue}
            aria-label={`${label} ${counts?.[status] ?? 0}`}
            style={{ ...schipStyle(active, hue) }}
            onClick={() => toggleStatus(status)}
          >
            <span aria-hidden style={{ ...chipCheckStyle(active, hue) }}>
              {active && <CheckOutlined />}
            </span>
            {label}
            <span style={{ fontFamily: 'monospace', fontSize: 13, paddingLeft: 1 }}>
              {counts?.[status] ?? 0}
            </span>
          </span>
        )
      })}
    </span>
  )

  return (
    <ConsolePage>
      {contextHolder}
      <div style={{ display: 'flex', gap: 8, alignItems: 'stretch', flex: 1, minHeight: 0 }}>
        {/* ── the rail card: BOTH states live here (compact grid / expanded xtable) ── */}
        <div
          data-rail-card
          style={{
            background: token.colorBgContainer,
            border: `1px solid ${line}`,
            borderRadius: 10,
            boxShadow: token.boxShadowSecondary,
            overflow: 'visible',
            position: 'relative',
            flex: mode === 'wide' ? '1 1 0%' : '1 0 30%',
            width: mode === 'wide' ? 'auto' : undefined,
            // the chip-bounded bounds (us-rail-chip-bounded-width): the wide-list
            // ternaries win (D4); the cap rides the live wideViewport flip
            minWidth: mode === 'wide' ? 0 : RAIL_MIN_WIDTH,
            maxWidth: mode === 'wide' ? undefined : wideViewport ? RAIL_MAX_WIDTH_WIDE : RAIL_MAX_WIDTH_DEFAULT,
            display: 'flex',
            flexDirection: 'column',
          }}
        >
          {/* the edge round button RETIRED (user ruling 2026-12-01, final pass): the
              compact straddle poked over the bench, but the wide rail IS the row's
              last element — the right: -17 protrusion over Content's 5px padding
              scrolled .ant-layout-content horizontally; the head-row inline trial
              read badly too. The toggle now rides the PAGINATION FOOT in BOTH
              states (the one band they share) — see the rail foot below. */}

          {/* the rail head, TWO rows (user ruling 2026-11-24, compact): row 1 =
              the datenav + the mini autorefresh (margin-left auto pins it right),
              row 2 = the grouped status chips on their own full-width line — the
              former chips-before-spacer order pushed the autorefresh onto a
              third row; the wide mode keeps chips-first + autorefresh right */}
          <div style={railHeadStyle}>
            {mode === 'compact' && (
              <span role="group" aria-label="日期导航" style={{ display: 'inline-flex', alignItems: 'center', gap: 5, fontSize: 20, minWidth: 0 }}>
                {/* us-wide-band-collapse-web: real chevron icons — the ‹ › punctuation
                    glyphs read too small and hang below the optical center (2026-12-01) */}
                <Button size="small" aria-label="上一日" style={{ width: 24, height: 28, minWidth: 24, padding: 0, fontSize: 16 }} icon={<LeftOutlined />} onClick={() => shiftDate(-1)} />
                {/* 2026-12-01: the range picker rides the BAND itself (user ask: the
                    control must be visible on the spot, not popover-buried) — the SAME
                    登记时间 pair as the wide band (one value, one handler) with the
                    preset group. The per-day badge calendar retired with it (the
                    antd panel covers month navigation; the badge prefetch + popover
                    were the only remaining chrome). */}
                <DatePicker.RangePicker
                  aria-label="登记时间条件"
                  size="small"
                  allowClear
                  presets={rangePresets}
                  // the 280 floor drops to a shrinkable basis (2026-12-02: on a
                  // narrow rail the picker YIELDS the room so the workbench
                  // toggle never wraps — the head row is nowrap)
                  style={{ width: 280, minWidth: 0 }}
                  value={createTimeRangeValue}
                  onChange={onFilterRangeChange('createTimeStart', 'createTimeEnd')}
                />
                <Button size="small" aria-label="下一日" style={{ width: 24, height: 28, minWidth: 24, padding: 0, fontSize: 16 }} icon={<RightOutlined />} onClick={() => shiftDate(1)} />
              </span>
            )}
            {mode === 'compact' && (
              // flex none + nowrap (2026-12-02 squeeze ruling): the CJK label's
              // min-content is ONE character — under the head's nowrap squeeze it
              // would wrap 自动刷/新; the cluster never shrinks, the datenav
              // picker owns ALL the yield
              <span style={{ display: 'inline-flex', alignItems: 'center', gap: 5, color: token.colorTextTertiary, marginLeft: 'auto', fontSize: 16, flex: 'none', whiteSpace: 'nowrap' }}>
                自动刷新
                <Switch id="us-autorefresh" aria-label="自动刷新" size="small" checked={autoRefresh} onChange={setAutoRefresh} />
              </span>
            )}
            {mode === 'wide' && chipsRow}
            {mode === 'wide' && (
              // flex none + nowrap — the same squeeze guard as the compact twin
              <span style={{ display: 'inline-flex', alignItems: 'center', gap: 5, color: token.colorTextTertiary, marginLeft: 12, fontSize: 16, flex: 'none', whiteSpace: 'nowrap' }}>
                自动刷新
                <Switch id="us-autorefresh" aria-label="自动刷新" size="small" checked={autoRefresh} onChange={setAutoRefresh} />
              </span>
            )}
            {/* the workbench toggle (user ruling 2026-12-02, final pass): the head
                row RIGHT of the autorefresh switch, in BOTH states (the sync
                ruling). The gap is deliberately WIDE (marginLeft 20 — the row's
                other gaps are 5) and the button reads at the 30px glyph scale
                (fontSize 20) so the mode anchor stays noticeable; inline, never
                absolute — no card-edge protrusion, no .ant-layout-content
                horizontal scrollbar. */}
            <Button
              aria-label="工作台切换"
              title={mode === 'compact' ? '展开完整列表（查询态）' : '返回工作台'}
              shape="circle"
              style={{
                marginLeft: 20, flex: 'none',
                width: 30, height: 30, minWidth: 30, padding: 0, fontSize: 20,
                background: token.colorBgContainer, color: token.colorPrimary,
                border: `1px solid ${token.colorPrimaryBorder}`,
              }}
              onClick={() => setMode((prev) => (prev === 'compact' ? 'wide' : 'compact'))}
            >
              {mode === 'compact' ? <DoubleRightOutlined /> : <DoubleLeftOutlined />}
            </Button>
          </div>

          {/* the prototype's rail-chips block (compact only): the chips + the quick
              search on WHITE with its own divider, below the tinted datenav band */}
          {mode === 'compact' && (
            <div style={railChipsStyle}>
              {chipsRow}
              <Input
                aria-label="快速查询"
                style={{ flex: '1 1 100%' }}
                placeholder="姓名 / 检查号 / 影像号"
                prefix={<SearchOutlined style={{ color: token.colorTextTertiary, fontSize: 12 }} />}
                allowClear
                value={railSearch}
                onChange={(e) => setRailSearch(e.target.value)}
              />
            </div>
          )}

          {/* the wide query zone (rail-xhead — wide mode only). ONE white band,
              ONE RCP-style responsive field grid (user ask 2026-12-01, the RCP
              plus-search pattern: the fields AND the action cell share ONE
              auto-fill grid — the 查询/重置/更多条件 cell occupies the next free
              slot after the fields, so there is no reserved side column and no
              blank area below the buttons). Cells are generous and uniform:
              minmax(380px, 1fr) keeps every cell ≥ 380px at ANY viewport, so the
              full-date range controls always clear the 2026-11-30 280px evidence
              floor — no span-2 tracks, and a viewport-driven wrap snaps to the
              column edges (1920 shows the RCP xl rhythm: 4 fields per row).
              DEFAULT view = the user's six key fields (登记时间 · 检查室 · 检查号 ·
              患者姓名 · 就诊卡号 · 患者来源 — the 2026-12-01 row ruling, 影像号 left
              the band per the same ruling's field list) + the action cell; the
              extras (检查时间 · 检查项目 → 申请时间) ride behind the restored
              更多条件 toggle, collapsed by default. The shared date defaults the
              登记时间 pair (the day query IS create-time) — the 检查时间 anchor
              rides empty until set. */}
          {mode === 'wide' && (
            <div style={{ padding: '9px 10px', borderBottom: `1px solid ${line}`, background: token.colorBgContainer }}>
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(380px, 1fr))', columnGap: 12, rowGap: 8 }}>
                <span style={qFieldStyle}>
                  {/* the 登记时间 range (us-order-query-extend-2): the row-1 lead per
                      the 2026-12-01 row ruling AND the owner of the shared-date
                      default (2026-12-01: the day query IS create-time — the datenav
                      day / the default today bounds this pair; the 检查时间 anchor
                      rides empty in the extras) */}
                  <span style={qLabelStyle}>登记时间</span>
                  <DatePicker.RangePicker
                    aria-label="登记时间条件"
                    size="small"
                    allowClear
                    // the 登记时间 pair carries the SAME preset group as the anchor
                    // (user ask 2026-12-01) — it is the primary day query now
                    presets={rangePresets}
                    style={{ flex: 1, minWidth: 0 }}
                    value={createTimeRangeValue}
                    onChange={onFilterRangeChange('createTimeStart', 'createTimeEnd')}
                  />
                </span>
                  <span style={qFieldStyle}>
                    <span style={qLabelStyle}>检查室</span>
                    {/* the IN-set multi-select (us-order-query-extend-2): the onChange
                        commits the ARRAY — empty = 不过滤 (the serializer drops it) */}
                    <Select aria-label="检查室条件" style={{ flex: 1, minWidth: 0 }} size="small" allowClear placeholder="全部" mode="multiple" value={filters.roomId}
                      options={stationRooms.map((r) => ({ value: r.id, label: r.name }))}
                      onChange={(value) => setFilters((p) => ({ ...p, roomId: value }))} />
                  </span>
                  <span style={qFieldStyle}>
                    <span style={qLabelStyle}>检查号</span>
                    <Input aria-label="检查号条件" style={{ ...inputStyle, flex: 1, minWidth: 0, fontFamily: 'monospace' }} size="small" value={filters.accessionNo} onChange={(e) => setFilters((p) => ({ ...p, accessionNo: e.target.value }))} allowClear />
                  </span>
                  <span style={qFieldStyle}>
                    <span style={qLabelStyle}>患者姓名</span>
                    {/* no placeholder hints on the query inputs (user ruling
                        2026-11-30): the label names the field already */}
                    <Input aria-label="患者姓名条件" style={{ ...inputStyle, flex: 1, minWidth: 0 }} size="small" value={filters.patientName} onChange={(e) => setFilters((p) => ({ ...p, patientName: e.target.value }))} allowClear />
                  </span>
                  <span style={qFieldStyle}>
                    <span style={qLabelStyle}>就诊卡号</span>
                    <Input aria-label="就诊卡号条件" style={{ ...inputStyle, flex: 1, minWidth: 0, fontFamily: 'monospace' }} size="small" value={filters.cardNo} onChange={(e) => setFilters((p) => ({ ...p, cardNo: e.target.value }))} allowClear />
                  </span>
                  <span style={qFieldStyle}>
                    {/* 患者来源 (the 2026-12-01 relabel from 来源, the user's row
                        ruling) — the IN-set multi-select commits the ARRAY */}
                    <span style={qLabelStyle}>患者来源</span>
                    <Select aria-label="患者来源条件" style={{ flex: 1, minWidth: 0 }} size="small" allowClear placeholder="全部" mode="multiple" value={filters.patientSource}
                      options={valueKeyedOptions(patientSourceItems)}
                      onChange={(value) => setFilters((p) => ({ ...p, patientSource: value }))} />
                  </span>
                  {extrasOpen && (
                    <>
                      {/* the extras ride the SAME grid (fixed order holds within the
                          layer; values live in the filters state, so a fold/unfold
                          round-trip never loses an entry) */}
                      <span style={qFieldStyle}>
                        {/* the 检查时间 anchor range (D1): the backend anchors
                            COALESCE(booking_time, create_time) behind the SAME
                            applyTimeStart/applyTimeEnd params (us-order-query-extend;
                            the old create_time-only binding is gone) — the frontend
                            completes the full-day bounds and never sends the
                            predicate. 2026-12-01 ruling: the anchor YIELDS the
                            shared-date default to 登记时间 and rides EMPTY until the
                            operator sets it; the 今天/昨天/近7天/近30天 presets stay
                            for the manual exam-time sweep */}
                        <span style={qLabelStyle}>检查时间</span>
                        <DatePicker.RangePicker
                          aria-label="检查时间条件"
                          size="small"
                          allowClear={false}
                          style={{ flex: 1, minWidth: 0 }}
                          value={applyRangeValue}
                          presets={rangePresets}
                          onChange={onApplyRangeChange}
                        />
                      </span>
                      <span style={qFieldStyle}>
                        <span style={qLabelStyle}>检查项目</span>
                        <Input aria-label="项目名称条件" style={{ ...inputStyle, flex: 1, minWidth: 0 }} size="small" value={filters.examItemName} onChange={(e) => setFilters((p) => ({ ...p, examItemName: e.target.value }))} allowClear />
                      </span>
                      {/* the report pair rides the params as plain filters — the
                          backend truthfully answers 0 rows until the report
                          workflow lands. 2026-12-02 order tweak: the time picker
                          LEADS each cluster (报告时间 → 报告医生; the 申请 trio
                          follows the same 时间-first rule) */}
                      <span style={qFieldStyle}>
                        <span style={qLabelStyle}>报告时间</span>
                        <DatePicker.RangePicker
                          aria-label="报告时间条件"
                          size="small"
                          allowClear
                          // the preset group rides EVERY band range pair (2026-12-02
                          // completion — this pair was one of the last two missing it)
                          presets={rangePresets}
                          style={{ flex: 1, minWidth: 0 }}
                          value={reportTimeRangeValue}
                          onChange={onFilterRangeChange('reportTimeStart', 'reportTimeEnd')}
                        />
                      </span>
                      <span style={qFieldStyle}>
                        <span style={qLabelStyle}>报告医生</span>
                        <Input aria-label="报告医生条件" style={{ ...inputStyle, flex: 1, minWidth: 0 }} size="small" value={filters.reportDoc} onChange={(e) => setFilters((p) => ({ ...p, reportDoc: e.target.value }))} allowClear />
                      </span>
                      <span style={qFieldStyle}>
                        <span style={qLabelStyle}>申请时间</span>
                        <DatePicker.RangePicker
                          aria-label="申请时间条件"
                          size="small"
                          allowClear
                          // the preset group rides EVERY band range pair (2026-12-02
                          // completion — this pair was one of the last two missing it)
                          presets={rangePresets}
                          style={{ flex: 1, minWidth: 0 }}
                          value={hisApplyTimeRangeValue}
                          onChange={onFilterRangeChange('hisApplyTimeStart', 'hisApplyTimeEnd')}
                        />
                      </span>
                      <span style={qFieldStyle}>
                        <span style={qLabelStyle}>申请医生</span>
                        <Input aria-label="申请医生条件" style={{ ...inputStyle, flex: 1, minWidth: 0 }} size="small" value={filters.hisApplyDoctor} onChange={(e) => setFilters((p) => ({ ...p, hisApplyDoctor: e.target.value }))} allowClear />
                      </span>
                      <span style={qFieldStyle}>
                        <span style={qLabelStyle}>申请科室</span>
                        <Input aria-label="申请科室条件" style={{ ...inputStyle, flex: 1, minWidth: 0 }} size="small" value={filters.hisApplyDept} onChange={(e) => setFilters((p) => ({ ...p, hisApplyDept: e.target.value }))} allowClear />
                      </span>
                    </>
                  )}
                  {/* the action cell rides the grid flow (the RCP plus-search pattern,
                      user ask 2026-12-01): the 查询/重置/更多条件 cluster occupies the
                      next free cell after the fields — no reserved side column, no
                      blank area below the buttons */}
                <div style={{ display: 'flex', alignItems: 'center', gap: 8, whiteSpace: 'nowrap' }}>
                  <Button type="primary" aria-label="查询" size="small" icon={<SearchOutlined />} onClick={refreshAll}>查询</Button>
                <Button
                  aria-label="重置条件"
                  size="small"
                  icon={<UndoOutlined />}
                  onClick={() => {
                    // us-order-query-extend-2: the arrays reset to [] and the new
                    // keys to '' — the anchor range falls back to the shared date
                    setFilters((prev) => ({ ...prev, accessionNo: '', patientName: '', patientId: '', patientSource: [], cardNo: '', examItemName: '', roomId: [], applyTimeStart: '', applyTimeEnd: '', createTimeStart: '', createTimeEnd: '', reportDoc: '', reportTimeStart: '', reportTimeEnd: '', hisApplyTimeStart: '', hisApplyTimeEnd: '', hisApplyDoctor: '', hisApplyDept: '' }))
                  }}
                >
                  重置
                </Button>
                  {/* 我的查询 (us-registration-wide-web batch 4, D5): the Modal-list
                      retires for the RCP SearchFilter isomorph popover — the star-iconed
                      trigger opens the saved list (apply / 设默认 / 删除 rows + the save
                      entry riding the footer; the standalone 保存条件 button retired).
                      The landed pre-fetch on open moved here from the Modal's onClick.
                      Persistence stays untouched (拍板 07-A). */}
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
                      (text + a real @ant-design/icons chevron, user-confirmed
                      2026-12-01 after the icon-only trial), never the ▴ ▾ glyph text
                      (the 2026-11-27 glyph retirement) */}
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
          )}

          {/* the COMPACT list (the per-order card flow; FINAL layout = the user-drawn
              us-rail-card-v2 prototype, approved 2026-11-26): the rail's narrow band
              cannot hold columns without shrinking fonts or scrolling sideways, so
              each order is ONE panel stacking the facts vertically —
              line 1 = 身份 ‖ 取消 (name 20px + gender·age 16px; the tail is the
              cancel action ONLY);
              hairline separator;
              time band = the single 检查时间 anchor (slot datetime for 预约单 /
              registration moment for 现场单) + room, normal ink / regular weight
              (only the NAME is bold — user ruling 2026-11-26) ‖ the status chip
              alone on the right whitespace (the visit source rides the head lead);
              line 3 = the items (+ pregnancy, 14px, 3-line clamp);
              line 4 = the ids (就诊卡号·检查流水号, icon-prefixed mono 16px) with the
              RED emergency glyph at the right edge (a centered head mark would
              collide with long minority names);
              the left stripe rides the dict tag hue (已取消 = hatch + dimmed).
              NO horizontal scroll, no squeezed columns; the wide state restores
              the xtable form (edge toggle). */}
          {mode === 'compact' && (
            <div style={{ flex: 1, overflowY: 'auto', minHeight: 0, display: 'flex', flexDirection: 'column', gap: 8, padding: '9px 10px' }}>
              {/* the card hover fill (user ruling 2026-12-02: 窄卡卡片要和宽列表一样
                  悬停有高亮) — the wide table's tr:hover grammar mirrored onto the
                  cards: the same colorPrimaryBg wash; the !important beats the
                  card's inline background (the wide table's pinned-cell override
                  pattern) */}
              <style>{`.us-ocard:hover { background: ${token.colorPrimaryBg} !important; }`}</style>
              {rows.map((row) => {
                // the card head's identity pair (user addition 2026-11-26): gender·age
                // beside the name, the same facts the wide table's patient cell renders
                // (gender resolves the 1004 dict with the raw-code fallback, age is the
                // composed 岁月天 string) — hidden when the snapshot carries neither.
                const snap = row.patientSnapshot
                const genderAge = [
                  snap?.gender != null ? resolveDictLabel(genderItems, snap.gender) : '',
                  snap?.age ?? '',
                ].filter(Boolean).join(' · ')
                // the variant-A state stripe (us-rail-card-v2, user pick 2026-11-26):
                // the dict tag hue rides a 4px left bar so the rail scans as a status
                // color column; 已取消 gets the diagonal hatch + a dimmed card (it
                // exits the visual field instead of alarming).
                const cancelled = row.status === 'CANCELLED'
                // the pre-registration dashed stripe rides FUTURE-NESS only (user
                // ruling 2026-12-02: 预登记的检查时间到了当天不应该显示为灰色虚线
                // 应该正常显示颜色) — the dash marks a booking whose exam day has
                // NOT arrived (booking date > today); once the day arrives the
                // card reads its status hue like any live order
                const prereg = row.registrationType === 'PRE_REGISTERED' && dayjs(row.bookingTime).isAfter(dayjs(), 'day')
                const stripeHue = ({ blue: token.colorPrimary, green: token.colorSuccess, amber: token.colorWarning, red: token.colorError } as Record<string, string>)[statusHue(row.status) ?? ''] ?? 'transparent'
                const stripe = cancelled
                  ? `repeating-linear-gradient(45deg, ${token.colorTextQuaternary} 0 3px, transparent 3px 6px)`
                  // the pre-registration dashed stripe (user picks 2026-12-01: dashed
                  // shape first, GRAY ink the same day — "和原型一样用灰色"): the
                  // prototype's stripe channel keeps its grays neutral (the cancel
                  // hatch rides --ink-4), so a booked-not-yet-here card renders the
                  // vertical dash in that SAME ink-4 gray instead of the status hue —
                  // the status chip alone carries the state; the cancel hatch still
                  // wins the edge
                  : prereg
                    ? `repeating-linear-gradient(180deg, ${token.colorTextQuaternary} 0 6px, transparent 6px 10px)`
                    : stripeHue
                // the single 检查时间 anchor (semantic ruling 2026-11-26): ALWAYS the
                // exam time — 预约单 renders the booked slot datetime; 现场单 renders
                // the registration moment (当天 + 登记时分, user follow-up same day;
                // the wide table's 登记时间 column keeps the audit value). Uniform
                // glyph + tint, no caption.
                const timeIsBooking = row.bookingTime != null && row.bookingTime !== ''
                return (
                <div
                  key={row.orderId}
                  className="us-ocard"
                  data-stripe={cancelled ? 'hatch' : statusHue(row.status) ?? 'none'}
                  style={{
                    position: 'relative', overflow: 'hidden',
                    // flexShrink: 0 (user report 2026-11-30): the card's own
                    // overflow:hidden zeroes its automatic flex minimum — without
                    // this the short-height rail COMPRESSES every card instead of
                    // the list scrolling (the viewport-lock chain's last link)
                    flexShrink: 0,
                    // the emergency border (user ruling 2026-11-26): LIVE emergency
                    // cards read a red frame — the clinical-alarm case where red is
                    // the right semantics; the left stripe stays the STATE channel
                    // (the two edges never compete). Cancelled cards keep the
                    // default line + the dim/hatch exit treatment (no alarm).
                    border: `1px solid ${!cancelled && row.emgFlag === 1 ? token.colorError : line}`,
                    borderRadius: 8, background: token.colorBgContainer,
                    padding: '9px 12px 11px 14px',
                    opacity: cancelled ? 0.55 : undefined,
                  }}
                >
                  <span aria-hidden data-stripe style={{ position: 'absolute', left: 0, top: 0, bottom: 0, width: 4, background: stripe }} />
                  <div style={{ display: 'flex', alignItems: 'center', gap: 5 }}>
                    <span style={{ display: 'flex', alignItems: 'center', gap: 5, minWidth: 0 }}>
                      <span style={{ fontSize: 20, fontWeight: 500, ...ellipsis }} title={row.patientSnapshot?.name ?? '无名氏'}>
                        {row.patientSnapshot?.name ?? '无名氏'}
                      </span>
                      {/* user ruling 2026-12-02 (the RCP look): gender·age reads the
                          DEFAULT ink at the name's own weight — never gray */}
                      {genderAge && <span style={{ flex: 'none', marginLeft: 8, fontSize: 16, fontWeight: 500, color: token.colorText, whiteSpace: 'nowrap' }}>{genderAge}</span>}
                      {/* the visit source LEFT the head (user pick 2026-12-01: it rides
                          the ids line's left edge — the head stays pure identity: name +
                          gender·age + pregnancy) */}
                      {/* the pregnancy suffix joins the head tail of the identity lead
                          (user pick 2026-12-01): after the visit source, off the items
                          line — the head stays one nowrap cluster */}
                      {rowPregnancy(row) && <span style={{ flex: 'none', fontSize: 16, color: token.colorInfo }}> · {rowPregnancy(row)}</span>}
                    </span>
                    {/* the head tail: the 修改登记单 action alone (2026-12-02 ruling —
                        the emergency mark LEFT the head for the ids row's right
                        edge; the head stays pure identity + action) */}
                    <span style={{ display: 'flex', alignItems: 'center', gap: 4, marginLeft: 'auto', flex: 'none' }}>
                      {railRowActions(row, openEdit)}
                    </span>
                  </div>
                  {/* the head/body hairline (user ruling 2026-11-26): the identity head
                      separates from the clinical body */}
                  <div style={{ height: 1, background: line, marginTop: 7 }} />
                  {/* the items line (user ruling 2026-11-26): ONE line by default, the
                      chevron expands to the full list on CLICK — no hover tooltips
                      (they jitter the layout). Multi-item cards only; single-item
                      rows carry no chevron noise. */}
                  <div style={{ marginTop: 7, display: 'flex', alignItems: 'flex-start', gap: 2 }}>
                    <div
                      style={{
                        flex: 1, minWidth: 0, fontSize: 14, color: token.colorTextSecondary, lineHeight: 1.5,
                        ...(expandedItems[row.orderId] ? {} : {
                          display: '-webkit-box', WebkitBoxOrient: 'vertical', WebkitLineClamp: 1,
                          overflow: 'hidden',
                        }),
                      }}
                    >
                      {rowItemsText(row) || ''}
                    </div>
                    {row.examItems.length > 1 && (
                      <Tooltip title={expandedItems[row.orderId] ? '收起项目' : '展开项目'}>
                        <Button
                          type="text"
                          size="small"
                          aria-label={expandedItems[row.orderId] ? '收起项目' : '展开项目'}
                          aria-expanded={!!expandedItems[row.orderId]}
                          icon={expandedItems[row.orderId]
                            ? <UpOutlined style={{ fontSize: 11, color: token.colorTextTertiary }} />
                            : <DownOutlined style={{ fontSize: 11, color: token.colorTextTertiary }} />}
                          onClick={() => setExpandedItems((prev) => ({ ...prev, [row.orderId]: !prev[row.orderId] }))}
                          style={{ flex: 'none', width: 22, height: 22, minWidth: 22, padding: 0 }}
                        />
                      </Tooltip>
                    )}
                  </div>
                  {/* the retrieval ids (user ruling 2026-11-26; the card-number slot
                      rides 影像号 instead — user pick 2026-12-01): icon-prefixed
                      影像号 (the snapshot patId — the US query DTO's 患者影像号 jsonb
                      key) + 检查流水号 — the glyphs teach the two numbers apart at
                      scan distance; the dot separator is gone (the icons delimit) */}
                  <div style={{ fontSize: 16, color: token.colorTextTertiary, marginTop: 6, display: 'flex', alignItems: 'center', gap: 10, fontFamily: 'monospace' }}>
                    {/* the visit source leads the ids row (user pick 2026-12-01: LEFT of
                        the 影像号 — the outlined tag anchors the metadata line; the head
                        stays pure identity), at the row's own 16px scale */}
                    {sourceTag(snap?.patientSource, 16)}
                    {/* no hover hints on the card (user pick 2026-12-01): the
                        glyphs alone teach 影像号/检查流水号 apart */}
                    {snap?.patId ? (
                      <span style={{ display: 'inline-flex', alignItems: 'center', gap: 4 }}>
                        <RiBodyScanLine size={14} />
                        {snap.patId}
                      </span>
                    ) : null}
                    <span style={{ display: 'inline-flex', alignItems: 'center', gap: 4 }}>
                      <BarcodeOutlined style={{ fontSize: 14 }} />
                      {row.accessionNo}
                    </span>
                    {/* the 急 mark anchors the ids row's RIGHT edge (user ruling
                        2026-12-02 — the v2 placement returns; the head tail keeps
                        the 修改登记单 action alone): marginLeft auto pins it right,
                        the alarm styling stays the identity scale (16px / weight
                        500 red; the live-emergency card border remains the louder
                        alarm channel) */}
                    {row.emgFlag === 1 && (
                      <span style={{ marginLeft: 'auto', flex: 'none', fontSize: 16, fontWeight: 500, color: token.colorError, whiteSpace: 'nowrap' }}>急</span>
                    )}
                  </div>
                  {/* the TIME BAND — the card's BOTTOM row (user ruling 2026-12-02):
                      the exam-time anchor + room chain slide BELOW the retrieval ids;
                      the status chip keeps the band's right edge (the bottom-right
                      corner answers 到哪步). 预约单 renders the booked slot datetime,
                      现场单 the registration moment; no field-label hover hints —
                      the glyph's aria-label announces the verb. */}
                  <div style={{ fontSize: 16, color: token.colorText, marginTop: 7, display: 'flex', alignItems: 'center', gap: 6 }}>
                    <span
                      role="img"
                      aria-label="检查时间"
                      style={{ display: 'inline-flex', alignItems: 'center', flex: 'none', color: token.colorTextTertiary }}
                    >
                      <ClockCircleOutlined style={{ fontSize: 16 }} />
                    </span>
                    <span style={{ fontFamily: 'monospace', flex: 'none' }}>
                      {formatStamp(timeIsBooking ? row.bookingTime : row.createTime, 'YYYY-MM-DD HH:mm')}
                    </span>
                    {/* the room rides THIS band (us-order-exam-room-web task 4.2):
                        WHEN + WHERE read as one line; a legacy/dangling room renders
                        nothing. The pin glyph replaces the old dot separator (the
                        icons delimit — same idiom as the ids row) */}
                    {row.roomName && (
                      <span style={{ display: 'inline-flex', alignItems: 'center', gap: 4, minWidth: 0 }}>
                        <EnvironmentOutlined style={{ fontSize: 14, color: token.colorTextTertiary, flex: 'none' }} />
                        <span style={{ ...ellipsis }} title={row.roomName}>{row.roomName}</span>
                      </span>
                    )}
                    <span style={{ marginLeft: 'auto', display: 'flex', alignItems: 'center', gap: 4, flex: 'none' }}>
                      {/* the emergency chip LEFT the band (user pick 2026-12-01: it rides
                          the head lead after the gender·age) — the right edge is the
                          status chip alone */}
                      {statusChip(row)}
                    </span>
                  </div>
                </div>
                )
              })}
              {rows.length === 0 && !loading && (
                <div style={{ padding: 16, color: token.colorTextTertiary, textAlign: 'center' }}>暂无登记单</div>
              )}
            </div>
          )}

          {/* the WIDE xtable (us-registration-wide-web batch 2, D3/D7: the 9-column
              rework — keyed columns render from WIDE_COLUMNS so batch 3's drag
              reorder slots in; the row stripe rides the dict hue with the CANCELLED
              hatch + dim; the header pins sticky and rows hover-fill).
              Batch 7 (D8): overflow on BOTH axes — the columns' FIXED widths
              (us-wide-table-fixed-widths-web, 2026-12-01: never compressed to fit;
              the horizontal scrollbar is the release valve, more fields coming)
              force the table past the card and THIS container scrolls horizontally */}
          {mode === 'wide' && (
            <div style={{ flex: 1, overflowX: 'auto', overflowY: 'auto', minHeight: 0 }}>
            {/* the row hover fill (the prototype's tr:hover) rides the page's own
                token-interpolated style injection — no new global file; the ops
                override (!important) lets the pinned cell fill with its row — its
                inline opaque backdrop would otherwise win over the plain rule */}
            <style>{`.us-otable > tbody > tr:hover > td { background: ${token.colorPrimaryBg}; }\n.us-otable > tbody > tr:hover > td[data-col="patient"] { background: ${token.colorPrimaryBg} !important; }\n.us-otable > tbody > tr:hover > td[data-col="ops"] { background: ${token.colorPrimaryBg} !important; }`}</style>
            {/* the fixed-layout lock (user ask 2026-12-01: 增加列但不要压缩列宽 —
                auto layout lets the browser squeeze the specified widths once the
                sum passes the viewport; fixed layout + max-content makes every
                column EXACTLY its specified width — the wrapper scrolls, and the
                min-width 100% keeps the short-table fill-stretch) */}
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
                        // the RCP double pin (2026-12-01): the patient head pins
                        // LEFT above the sibling sticky-top th's
                        ...(col.key === 'patient' ? patientHeadStyle : {}),
                        ...(col.head ?? {}),
                      }}
                    >
                      {col.label}
                    </th>
                  ))}
                  {/* batch 7 (D8): the ops column pins right — the vertical sticky
                      (batch 2) composes with the horizontal pin (both offsets) over
                      the opaque head composite + the left shadow divider */}
                  <th data-col="ops" style={{ ...thStyle, textAlign: 'center', ...stickyHeadStyle, right: 0, boxShadow: opsPinShadow, width: 76, minWidth: 76 }}>
                    {/* centered with the other headers — the gear rides the label
                        instead of pinning the right edge */}
                    <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 6 }}>
                      操作
                      {/* 列设置 (us-registration-wide-web batch 3, 拍板 07-A): the RCP
                          TableHeader isomorph — the landed show/hide-only Dropdown
                          retires with its literal-glyph trigger */}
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
                            // stickyFirstBodyStyle — sticky stays positioned,
                            // so the stripe span still anchors; the 6px stripe
                            // pushes the left padding up with it (2026-12-02
                            // user ask: 6px stripe + a roomier 10px gap = 16px
                            // left padding; the 8px/5px pair retires)
                            ...(idx === 0 ? { ...stickyFirstBodyStyle, paddingLeft: 16 } : {}),
                          }}
                        >
                          {/* the 6px state stripe rides the first cell (D3; the
                              card stripe grammar — hatch for CANCELLED; the
                              2026-12-02 user ask: 状态线粗一些 3 → 6) */}
                          {idx === 0 && (
                            <span aria-hidden data-stripe style={{ position: 'absolute', left: 0, top: 0, bottom: 0, width: 6, background: rowStripe(row) }} />
                          )}
                          {wideCellContent(row, col.key)}
                        </td>
                      ))}
                      {/* the horizontally pinned ops cell (batch 7, D8): the row's
                          opaque background family + the left shadow divider */}
                      {/* batch 8 (D9): the wide ops' 修改 opens the edit DRAWER —
                          the mode never flips to compact */}
                      <td data-col="ops" style={{ ...tdStyle, ...stickyBodyStyle, boxShadow: opsPinShadow }}>{railRowActions(row, openEditDrawer)}</td>
                    </tr>
                  )
                })}
                {rows.length === 0 && !loading && (
                  <tr><td colSpan={wideCols.length + 1} style={{ padding: 16, color: token.colorTextTertiary, textAlign: 'center' }}>暂无登记单</td></tr>
                )}
              </tbody>
            </table>
            </div>
          )}

          {/* the rail foot: the shared ConsolePagination in BOTH states (共 N 条 + antd
              pager, unified with the setting/system pages) - renders nothing at 0 单.
              The 工作台切换 toggle does NOT live here (the pagination-foot anchor
              read 不明显 — user ruling 2026-12-02); it rides the head row RIGHT of
              the autorefresh switch (below). */}
          <ConsolePagination
            total={total}
            current={pageNum}
            pageSize={pageSize}
            showSizeChanger={false}
            onChange={(next) => setPageNum(next)}
          />
        </div>

        {/* ── the bench card (compact only — the wide state takes the rail's full width) ── */}
        {mode === 'compact' && (
          <div
            style={{
              flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column',
              background: token.colorBgContainer, border: `1px solid ${line}`,
              borderRadius: 10, boxShadow: token.boxShadowSecondary, overflow: 'hidden',
            }}
          >
            {editingOrder ? (
              /* batch 8 (us-registration-wide-web D9, 拍板 2026-11-30 RCP 同款):
                  the edit surface fills the bench card IN PLACE — the landed
                  compact edit composed from the SHARED RegistrationEditForm (the
                  edit banner + the locked identity + sections 2/3 + the
                  amendment submit ride inside it). The CREATE branch below stays
                  byte-identical: create ≠ edit, the create path is NOT extracted. */
              <RegistrationEditForm
                order={editingOrder}
                items={items}
                genderItems={genderItems}
                pregnancyItems={pregnancyItems}
                stationRooms={stationRooms}
                roomsFailed={roomsFailed}
                statusChip={statusChip}
                messageApi={messageApi}
                onRefreshItems={refreshItems}
                onExit={exitEdit}
                onSaved={finishEdit}
              />
            ) : (
            <>
            {/* the resolve bar: 键型 seg + 键值 + 查询 + the matched chip */}
            <div style={{ display: 'flex', alignItems: 'center', gap: 10, padding: '9px 14px', borderBottom: `1px solid ${line}`, background: headBg, flexWrap: 'wrap' }}>
              <Radio.Group
                aria-label="解析字段"
                value={lookupField}
                onChange={(event) => setLookupField(event.target.value)}
                optionType="button"
                buttonStyle="solid"
                size="small"
                options={[
                  { value: 'cardNo', label: '就诊卡号' },
                  { value: 'idNo', label: '证件号' },
                  { value: 'phone', label: '手机号' },
                ]}
                disabled={!hasPerm('us:order:create')}
              />
              <Input
                aria-label="解析键值"
                style={{ width: 220 }}
                placeholder={lookupField === 'idNo' ? '证件号' : lookupField === 'cardNo' ? '就诊卡号' : '手机号'}
                value={lookupValue}
                onChange={(event) => setLookupValue(event.target.value)}
                onPressEnter={() => void runLookup()}
                disabled={!hasPerm('us:order:create')}
              />
              {hasPerm('us:order:create') && (
                <Button type="primary" aria-label="解析查询" onClick={() => void runLookup()}>
                  查询
                </Button>
              )}
              {matchedPatId && (
                <span style={{ display: 'inline-flex', alignItems: 'center', gap: 5, height: 24, padding: '0 10px', borderRadius: 999, background: token.colorSuccessBg, color: token.colorSuccess }}>
                  ✓ 已匹配档案 <span style={{ fontFamily: 'monospace' }}>{matchedPatId}</span>，已回填
                </span>
              )}
              {/* the 急诊 flag, pinned right on the resolve bar (user move 2026-11-25):
                  the "what kind of order" toggle rides the operator's entry toolbar.
                  Alarm-red styling (user rulings 2026-11-25 + 2026-12-01): the label
                  runs the error color at the card mark's scale — 20px / weight 500 —
                  the checked switch turns alarm red via the --lumen-switch-emg-bg
                  pipeline (red = clinical-alarm semantics). */}
              <span style={{ marginLeft: 'auto', display: 'inline-flex', alignItems: 'center', gap: 7, color: token.colorError, fontSize: 20, fontWeight: 500 }}>
                急
                <Switch id="us-emg" className="lumen-switch-emg" aria-label="急" size="small" checked={emg} onChange={(v) => setEmg(v)} />
              </span>
            </div>

            <Form
              form={form}
              disabled={saving}
              style={{ flex: 1, overflow: 'auto', display: 'flex', flexDirection: 'column' }}
              onValuesChange={(changed) => {
                // user ruling 2026-12-02: picking 急诊 as the 患者来源 flips the
                // resolve bar's 急 switch ON (one-way link — the switch stays
                // manually togglable and moving the source away never auto-clears
                // it). setFieldsValue (the reset/backfill paths) never fires this
                // handler — no loop.
                if (changed.patientSource === '急诊') setEmg(true)
                // the EIS year-pin (us-registration-birthdate-web design D2): an edited 岁
                // re-pins the picker's year only (month/day preserved). NO fabricated
                // dates: an empty picker + age edit is a no-op (invented month/day would
                // poison the archive); garbage/empty 岁 no-ops. setFieldsValue (backfill)
                // never fires this - no loop.
                if (!('ageYears' in changed)) return
                const years = Number(changed.ageYears)
                if (!changed.ageYears || !Number.isFinite(years) || years <= 0) return
                const base = form.getFieldValue('birthDate') as Dayjs | null
                if (!base) return
                form.setFieldsValue({ birthDate: base.year(dayjs().year() - years) })
              }}
            >
              <div style={{ padding: '10px 16px 4px', display: 'flex', flexDirection: 'column', flex: 1 }}>
                {/* 1 患者信息 - the vertical section spine (user ruling 2026-11-25):
                    the 4-char title rides a tinted left rail (writing-mode vertical),
                    the former header row's height budget goes to the fields.
                    Batch 8: the edit-mode twin (greyed spine + the LOCKED read-only
                    projection) moved into the shared RegistrationEditForm — this
                    create branch keeps the editable fields only. */}
                <div style={{ display: 'flex', alignItems: 'stretch', gap: 10, marginBottom: 10 }}>
                  <div style={{ flex: 'none', width: 24, alignSelf: 'flex-start', borderRadius: 6, background: token.colorPrimaryBg, display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 7, padding: '7px 0 9px' }}>
                    <span style={{ width: 16, height: 16, borderRadius: '50%', background: token.colorPrimary, color: token.colorBgContainer, fontSize: 11, fontWeight: 600, display: 'inline-flex', alignItems: 'center', justifyContent: 'center' }}>1</span>
                    <span style={{ writingMode: 'vertical-rl', letterSpacing: 4, marginBottom: -4, fontSize: 13, color: token.colorPrimary, lineHeight: '14px' }}>患者信息</span>
                  </div>
                  <Row gutter={[14, 9]} style={{ flex: 1, minWidth: 0, margin: 0 }}>
                  <Field label="就诊卡号" required>
                    <Form.Item name="cardNo" noStyle rules={[{ required: true, whitespace: true, message: '请填写就诊卡号' }]}>
                      <Input aria-label="卡号" style={inputStyle} />
                    </Form.Item>
                  </Field>
                  <Field label="姓名" required>
                    <Form.Item name="name" noStyle rules={[{ required: true, whitespace: true, message: '请填写姓名' }]}>
                      <Input aria-label="姓名" style={inputStyle} />
                    </Form.Item>
                  </Field>
                  {/* the gender/source pair shares one grid cell (user ruling
                      2026-11-26, the 住院/床号 pattern): two plain bordered selects
                      side by side, the placeholders identify each - no special
                      chrome, the cell just saves one column. 患者来源 returns to
                      患者信息 (its 请检信息 posting existed to accompany the
                      retired 类型 chip). */}
                  <Col xs={24} md={12} xl={8}>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 6, flex: 1, minWidth: 0 }}>
                      <span style={{ flex: 'none', color: token.colorTextSecondary, textAlign: 'right', whiteSpace: 'nowrap' }}>
                        <i style={{ color: token.colorError, fontStyle: 'normal' }}>* </i>性别
                      </span>
                      <Form.Item name="gender" noStyle rules={[{ required: true, message: '请选择性别' }]}>
                        <Select aria-label="性别" style={{ flex: 1, minWidth: 0 }} options={genderItems.filter((item) => item.code != null).map((item) => ({ value: item.code as number, label: item.value ?? '' }))} />
                      </Form.Item>
                      <span style={{ flex: 'none', color: token.colorTextSecondary, textAlign: 'right', whiteSpace: 'nowrap' }}>
                        <i style={{ color: token.colorError, fontStyle: 'normal' }}>* </i>来源
                      </span>
                      <Form.Item name="patientSource" noStyle rules={[{ required: true, message: '请选择患者来源' }]}>
                        <Select aria-label="患者来源" style={{ flex: 1, minWidth: 0 }} allowClear options={valueKeyedOptions(patientSourceItems)} />
                      </Form.Item>
                    </div>
                  </Col>
                  <Field label="年龄" required>
                    <div style={{ display: 'flex', gap: 6 }}>
                      <Form.Item
                        name="ageYears"
                        noStyle
                        rules={[{
                          validator: (_, value) =>
                            value || form.getFieldValue('ageMonths') || form.getFieldValue('ageDays')
                              ? Promise.resolve()
                              : Promise.reject(new Error('请填写年龄')),
                        }]}
                      >
                        <Input aria-label="年龄-岁" style={{ ...inputStyle, flex: '1 1 0', minWidth: 0 }} suffix={unitSuffix('岁')} />
                      </Form.Item>
                      <Form.Item name="ageMonths" noStyle>
                        <Input aria-label="年龄-月" style={{ ...inputStyle, flex: '1 1 0', minWidth: 0 }} suffix={unitSuffix('月')} />
                      </Form.Item>
                      <Form.Item name="ageDays" noStyle>
                        <Input aria-label="年龄-天" style={{ ...inputStyle, flex: '1 1 0', minWidth: 0 }} suffix={unitSuffix('天')} />
                      </Form.Item>
                    </div>
                  </Field>
                  <Field label="出生日期">
                    {/* us-registration-birthdate-web: the EIS-parity conversion pair -
                        a pick recomputes 岁/月/天 exactly; the reverse (岁 -> year-pin)
                        rides the Form's onValuesChange. Future dates are refused. */}
                    <Form.Item name="birthDate" noStyle>
                      <DatePicker
                        aria-label="出生日期"
                        style={{ width: '100%' }}
                        disabledDate={(current) => current != null && current.isAfter(dayjs(), 'day')}
                        onChange={(date) => {
                          // the age fields are the picker's shadow: a pick derives them,
                          // a clear resets them (no stale derived age may ship without
                          // its birth date - review 2026-11-25)
                          form.setFieldsValue(date
                            ? ageFieldsFromBirth(date)
                            : { ageYears: '', ageMonths: '', ageDays: '' })
                        }}
                        allowClear
                      />
                    </Form.Item>
                  </Field>
                  {/* The 证件 compound control (user ruling 2026-11-24): ONE bordered box -
                      the type Dropdown segment inside-left + the divider + the borderless
                      number input. idType registers via the hidden Form.Item so the
                      default fill / switch / submit / reset all stay live. No field
                      label - the control self-describes. */}
                  <Col xs={24} md={12} xl={8}>
                    <div
                      style={{
                        display: 'flex', alignItems: 'center', minWidth: 0,
                        height: token.controlHeight, border: `1px solid ${token.colorBorder}`,
                        borderRadius: token.borderRadius, background: token.colorBgContainer,
                      }}
                    >
                      <Form.Item name="idType" hidden>
                        <Input />
                      </Form.Item>
                      <Dropdown
                        trigger={['click']}
                        menu={{
                          items: idTypeItems
                            .filter((item) => item.value)
                            .map((item) => ({ key: item.value as string, label: item.value as string })),
                          selectedKeys: idType ? [idType] : [],
                          onClick: ({ key }) => form.setFieldsValue({ idType: key }),
                        }}
                      >
                        <span
                          role="button"
                          tabIndex={0}
                          aria-label="证件类型"
                          style={{
                            display: 'inline-flex', alignItems: 'center', gap: 4, flex: 'none', maxWidth: 110,
                            height: '100%', padding: '0 8px 0 11px', fontSize: 12,
                            borderRight: `1px solid ${token.colorBorderSecondary}`,
                            whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis',
                            color: idType ? token.colorText : token.colorTextTertiary,
                            cursor: 'pointer', userSelect: 'none',
                          }}
                        >
                          {idType ?? '类型'}
                          <DownOutlined style={{ fontSize: 10, color: token.colorTextTertiary }} />
                        </span>
                      </Dropdown>
                      <Form.Item name="idNo" noStyle>
                        <Input aria-label="证件号" variant="borderless" style={{ flex: 1, minWidth: 0 }} />
                      </Form.Item>
                    </div>
                  </Col>
                  <Field label="住院/床号">
                    <div style={{ display: 'flex', alignItems: 'center', gap: 6, flex: 1, minWidth: 0 }}>
                      <Form.Item name="admissionNumber" noStyle>
                        <Input aria-label="住院号" style={{ ...inputStyle, flex: 1, minWidth: 0 }} placeholder="住院号" />
                      </Form.Item>
                      <span style={{ color: token.colorTextTertiary }}>/</span>
                      <Form.Item name="bedNumber" noStyle>
                        <Input aria-label="床号" style={{ ...inputStyle, flex: '0 0 88px' }} placeholder="床号" />
                      </Form.Item>
                    </div>
                  </Field>
                  <Field label="身高/体重">
                    <div style={{ display: 'flex', alignItems: 'center', gap: 6, flex: 1, minWidth: 0 }}>
                      <Form.Item name="height" noStyle>
                        <InputNumber aria-label="身高" style={{ flex: 1, minWidth: 0 }} min={0} suffix={unitSuffix('cm')} />
                      </Form.Item>
                      <span style={{ color: token.colorTextTertiary }}>/</span>
                      <Form.Item name="weight" noStyle>
                        <InputNumber aria-label="体重" style={{ flex: 1, minWidth: 0 }} min={0} suffix={unitSuffix('kg')} />
                      </Form.Item>
                    </div>
                  </Field>
                  <Field label="手机号">
                    <Form.Item name="phone" noStyle>
                      <Input aria-label="电话" style={inputStyle} />
                    </Form.Item>
                  </Field>
                </Row>
                </div>

                {/* 2 请检信息 - vertical spine; the 2026-11-26 bench-height ruling
                    (round 5, as amended by the booking move below): row 1 = the
                    apply trio, rows 2-3 = the CONSTANT two-row band - 临床诊断
                    (fixed band height) on the LEFT, 妊娠 (female only) in the
                    right 8-col column. The booking column LEFT this section for
                    the 检查室 row in section 3 (user ruling 2026-11-26: booking
                    depends on the room - 先室后时段), superseding round 4's
                    booking-on-the-right; the band geometry rides the fixed-height
                    diagnosis box and never shifts with 妊娠's visibility; long
                    text scrolls, the user drags it taller. The hairline rule
                    between the sections rides the wrapper's top border
                    (2026-11-25). */}
                <div style={{ display: 'flex', alignItems: 'stretch', gap: 10, borderTop: `1px solid ${line}`, paddingTop: 10, marginBottom: 10 }}>
                  <div style={{ flex: 'none', width: 24, alignSelf: 'flex-start', borderRadius: 6, background: token.colorPrimaryBg, display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 7, padding: '7px 0 9px' }}>
                    <span style={{ width: 16, height: 16, borderRadius: '50%', background: token.colorPrimary, color: token.colorBgContainer, fontSize: 11, fontWeight: 600, display: 'inline-flex', alignItems: 'center', justifyContent: 'center' }}>2</span>
                    <span style={{ writingMode: 'vertical-rl', letterSpacing: 4, marginBottom: -4, fontSize: 13, color: token.colorPrimary, lineHeight: '14px' }}>请检信息</span>
                  </div>
                  <Row gutter={[14, 9]} style={{ flex: 1, minWidth: 0, margin: 0 }}>
                  {/* the HIS application origin (us-apply-info) leads the section:
                      the department / doctor / moment that opened the 检查申请单 -
                      free text per the coordination ruling, HIS identities are external */}
                  <Field label="申请时间">
                    <Form.Item name="applyTime" noStyle>
                      <Input aria-label="申请时间" style={inputStyle} />
                    </Form.Item>
                  </Field>
                  <Field label="申请科室">
                    <Form.Item name="applyDept" noStyle>
                      <Input aria-label="申请科室" style={inputStyle} />
                    </Form.Item>
                  </Field>
                  <Field label="申请医生">
                    <Form.Item name="applyDoctor" noStyle>
                      <Input aria-label="申请医生" style={inputStyle} />
                    </Form.Item>
                  </Field>
                  {/* the diagnosis band LEFT + the pregnancy column RIGHT (user
                      ruling 2026-11-26 round 4, amended the same day: the booking
                      column moved to the 检查室 row in section 3 - 先室后时段);
                      临床诊断 fills the CONSTANT two-row band on the left; 妊娠
                      (female only) is the right 8-col column's sole row. The
                      visit-classification compound is US-station-retired
                      (2026-11-25: on a single-modality station the type chip is
                      zero-information); the compound form [modality Select |
                      source] re-appears in the radiology workstation proposal. */}
                  <Col xs={24} md={24} xl={16}>
                    <FieldRow label="临床诊断">
                      <Form.Item name="note" noStyle>
                        {/* the box fills the CONSTANT two-row band (round 5):
                            2 controls + the 9px row gap - flush top and bottom on
                            BOTH genders, no dead band under it, nothing moves when
                            妊娠 toggles. Long text scrolls natively; resize:
                            vertical still lets the user drag it taller. */}
                        <Input.TextArea aria-label="临床诊断" maxLength={255} style={{ width: '100%', height: token.controlHeight * 2 + 9, resize: 'vertical' }} />
                      </Form.Item>
                    </FieldRow>
                  </Col>
                  <Col xs={24} md={12} xl={8}>
                    {gender === GENDER_FEMALE_CODE && (
                      <FieldRow label="妊娠">
                        <div style={{ display: 'flex', alignItems: 'center', gap: 6, flex: 1, minWidth: 0 }}>
                          <Form.Item name="pregnancyStatus" noStyle>
                            <Select aria-label="妊娠状态" style={{ flex: 1, minWidth: 0 }} allowClear placeholder="妊娠状态" options={valueKeyedOptions(pregnancyItems)} />
                          </Form.Item>
                          <Form.Item name="gestationalWeeks" noStyle>
                            <InputNumber aria-label="孕周" style={{ width: 96, flex: 'none' }} min={1} max={45} suffix={unitSuffix('周')} disabled={pregnancyStatus == null || PREGNANCY_DISABLE_VALUES.includes(pregnancyStatus)} />
                          </Form.Item>
                        </div>
                      </FieldRow>
                    )}
                  </Col>
                </Row>
                </div>

                {/* 3 检查信息 - the split picker (方案 C, user-approved prototype
                    2026-11-24): the picked list lives left, the common-item rail
                    right; the seek typeahead rides the trailing ADD row of the
                    picked table. Vertical spine (2026-11-25); the section fills
                    the remaining bench height. Ops-column family chrome:
                    trash-icon 删除 + the right-edge refresh glyph (the
                    ConsoleTable invariants). The add entry is the dashed-block
                    family pattern (the rep-template 添加测量项 ruling). */}
                <div style={{ display: 'flex', alignItems: 'stretch', gap: 10, borderTop: `1px solid ${line}`, paddingTop: 10, flex: 1, minHeight: 0 }}>
                  <div style={{ flex: 'none', width: 24, alignSelf: 'flex-start', borderRadius: 6, background: token.colorPrimaryBg, display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 7, padding: '7px 0 9px' }}>
                    <span style={{ width: 16, height: 16, borderRadius: '50%', background: token.colorPrimary, color: token.colorBgContainer, fontSize: 11, fontWeight: 600, display: 'inline-flex', alignItems: 'center', justifyContent: 'center' }}>3</span>
                    <span style={{ writingMode: 'vertical-rl', letterSpacing: 4, marginBottom: -4, fontSize: 13, color: token.colorPrimary, lineHeight: '14px' }}>检查信息</span>
                  </div>
                  <div style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column' }}>
                {/* the exam-room pick (us-order-exam-room-web task 2.2): the section's
                    FIRST row - 先定在哪个房间做，再挑项目; the standard control height
                    (no small density, form-control-height-parity). The default rides
                    the workstation's last choice (us-last-room); the required rule
                    gates the submit client-side, the server re-validates. */}
                <div style={{ display: 'flex', gap: 16, alignItems: 'stretch', flex: 1 }}>
                  <div style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column' }}>
                    {/* the exam-room pick (us-order-exam-room-web task 2.2) lives INSIDE
                        the left column (user ruling 2026-11-26): a full-width row above
                        the split pushed the 常用项目 rail down — the rail must stay
                        top-aligned with the 检查室 row. Standard control height (no
                        small density, form-control-height-parity); the default rides
                        the workstation's last choice (us-last-room). */}
                    <div style={{ display: 'flex', alignItems: 'center', gap: 8, marginBottom: 8 }}>
                      <span style={{ color: token.colorTextSecondary }}>检查室</span>
                      <Select
                        aria-label="检查室"
                        style={{ width: 240 }}
                        placeholder="选择检查室"
                        value={roomId ?? undefined}
                        onChange={(v) => setRoomId(v)}
                        options={stationRooms.map((r) => ({ value: r.id, label: r.name }))}
                        notFoundContent={roomsFailed ? '检查室目录加载失败' : '暂无可用检查室'}
                      />
                      {/* the booking trigger (moved here from section 2, user ruling
                          2026-11-26: booking depends on the room - 先室后时段; the
                          slot dialog's footer room select stays, both share the same
                          roomId state) - one trigger + dialog (2026-11-24 redesign),
                          NO resting text until a pick */}
                      <span style={{ color: token.colorTextSecondary }}>预约时间</span>
                      <div style={{ display: 'flex', alignItems: 'center', gap: 6, flex: 1, minWidth: 0 }}>
                        <Button
                          aria-label="选择预约时段"
                          type="primary"
                          ghost
                          disabled={!slotConfigured}
                          icon={<CalendarOutlined />}
                          onClick={openSlotDialog}
                        />
                        <span style={{ minWidth: 0, color: booking ? token.colorText : token.colorTextTertiary }}>
                          {booking ? (
                            <>
                              <span>周{WEEKDAYS[booking.date.day()]} {booking.date.format('MM-DD')}</span>{' '}
                              <span style={{ fontFamily: 'monospace', fontWeight: 600 }}>{booking.end ? `${booking.slot}–${booking.end}` : booking.slot}</span>
                            </>
                          ) : (
                            !slotConfigured && '未开通预约'
                          )}
                        </span>
                        {booking && (
                          <Button
                            type="text"
                            aria-label="清除预约时段"
                            title="清除（回到即到即检）"
                            onClick={() => setBooking(null)}
                            style={{ width: 18, height: 18, minWidth: 18, padding: 0, borderRadius: '50%', background: token.colorFillSecondary, color: token.colorTextTertiary }}
                          >
                            ×
                          </Button>
                        )}
                      </div>
                    </div>
                    <table style={{ width: '100%', borderCollapse: 'collapse' }}>
                      <thead>
                        <tr>
                          <th style={thStyle}>检查项目</th>
                          <th style={{ ...thStyle, width: 220 }}>检查部位</th>
                          <th style={{ ...thStyle, width: 88, textAlign: 'right' }}>单价(元)</th>
                          <th style={{ ...thStyle, width: 72 }}>
                            <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
                              <span>操作</span>
                              <Tooltip title="刷新列表">
                                <Button
                                  type="text"
                                  size="small"
                                  aria-label="刷新列表"
                                  icon={<ReloadOutlined style={{ color: token.colorPrimary }} />}
                                  loading={itemsBusy}
                                  onClick={() => void refreshItems()}
                                />
                              </Tooltip>
                            </div>
                          </th>
                        </tr>
                      </thead>
                      <tbody>
                        {picked.map((item) => (
                          <tr key={item.id}>
                            <td style={tdStyle}>{item.exam}</td>
                            <td style={tdStyle}>{item.bodyName ?? '—'}</td>
                            <td style={{ ...tdStyle, textAlign: 'right', fontFamily: 'monospace' }}>{(item.price ?? 0).toFixed(2)}</td>
                            <td style={{ ...tdStyle, textAlign: 'center' }}>
                              <Button type="text" size="small" danger aria-label={`删除 ${item.exam}`} icon={<DeleteOutlined />} onClick={() => removePick(item.id)} />
                            </td>
                          </tr>
                        ))}
                        {/* the trailing ADD row (user ruling 2026-11-24): its 检查项目 cell
                            IS the seek typeahead - picking a candidate appends the row
                            above and clears the keyword for the next add */}
                        <tr>
                          <td style={tdStyle}>
                            <AutoComplete
                              aria-label="搜索检查项目"
                              style={{ width: '100%' }}
                              value={seekKw}
                              onSearch={(v) => setSeekKw(v)}
                              onSelect={(value) => {
                                const item = items.find((i) => String(i.id) === value)
                                if (item && !isPicked(item.id)) togglePick(item)
                                setSeekKw('')
                              }}
                              options={seekOptions}
                              filterOption={false}
                              popupMatchSelectWidth={false}
                              notFoundContent={null}
                              placeholder="搜项目名/代码，回车添加"
                            />
                          </td>
                          <td style={tdStyle} />
                          <td style={tdStyle} />
                        </tr>
                      </tbody>
                    </table>
                    {hasPerm('us:order:create') && (
                      <Button color="primary" variant="dashed" block aria-label="添加项目" icon={<PlusOutlined />} style={{ marginTop: 10 }} onClick={() => setItemDialogOpen(true)}>
                        添加项目
                      </Button>
                    )}
                    {/* the selection summary docked at the LEFT COLUMN bottom (user
                        ruling 2026-11-26): marginTop auto pins it level with the
                        常用项目 rail bottom, never spanning under the rail */}
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', background: token.colorSuccessBg, borderRadius: 5, padding: '5px 12px', marginTop: 'auto', fontWeight: 600 }}>
                      <span>已选择<span style={{ color: token.colorPrimary, margin: '0 3px' }}>{picked.length}</span>个检查项目</span>
                      <span>合计：¥{pickedTotal.toFixed(2)}</span>
                    </div>
                  </div>
                  <div style={{ flex: 'none', width: 260, borderLeft: `1px solid ${line}`, paddingLeft: 16 }}>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 8, marginBottom: 8, fontSize: 12, fontWeight: 700, color: token.colorTextTertiary, letterSpacing: '0.08em' }}>
                      常用项目
                      <span style={{ flex: 1, height: 1, background: line }} />
                    </div>
                    <div style={{ display: 'flex', flexDirection: 'column', gap: 6, alignItems: 'stretch' }}>
                      {commonItems.map((item) => {
                        const used = isPicked(item.id)
                        return (
                          <span
                            key={item.id}
                            role="button"
                            aria-label={`${item.exam}${used ? '（已选，点击移除）' : ''}`}
                            title={used ? '点击移除' : '点击加入'}
                            style={{
                              display: 'inline-flex', alignItems: 'center', gap: 5, height: 32, padding: '0 11px',
                              fontSize: 16,
                              borderRadius: 7, border: `1px solid ${used ? token.colorPrimary : token.colorPrimaryBorder}`,
                              background: used ? token.colorPrimary : token.colorPrimaryBg,
                              color: used ? token.colorBgContainer : token.colorPrimary,
                              cursor: 'pointer', userSelect: 'none',
                            }}
                            onClick={() => togglePick(item)}
                          >
                            <span style={{ display: used ? 'inline' : 'none', fontWeight: 700 }}>✓</span>
                            <span style={{ flex: 1, minWidth: 0, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{item.exam}</span>
                          </span>
                        )
                      })}
                      {commonItems.length === 0 && (
                        <span style={{ color: token.colorTextTertiary, fontSize: 12 }}>暂无常用项目</span>
                      )}
                    </div>
                  </div>
                </div>
                  </div>
                </div>
              </div>
            </Form>

            {/* the bench foot: 重置/提交登记 (the long hint removed, user ruling
                2026-11-24). Batch 8: the EDIT foot (退出修改/恢复原值/保存修改,
                us-order-edit-web design D7) moved into the shared
                RegistrationEditForm — this create foot stays byte-identical. */}
            <div style={{ display: 'flex', justifyContent: 'flex-end', alignItems: 'center', gap: 10, padding: '9px 14px', borderTop: `1px solid ${line}`, background: headBg }}>
              <span style={{ display: 'flex', gap: 8 }}>
                {hasPerm('us:order:create') && (
                  <Button danger style={{ background: token.colorBgContainer }} onClick={resetWorkbench}>
                    重置
                  </Button>
                )}
                {hasPerm('us:order:create') && (
                  <Button type="primary" aria-label="提交登记" loading={saving} onClick={() => void save()}>
                    提交登记
                  </Button>
                )}
              </span>
            </div>
            </>
            )}
          </div>
        )}
      </div>

      {/* the 就诊人候选 dialog (the RCP pcard style: select then 是/否) */}
      <Modal title="就诊人" open={candidates != null} onCancel={() => { setCandidates(null); setCandidateChecked(null) }} footer={null} width={460}>
        <div style={{ display: 'flex', flexDirection: 'column', gap: 9, maxHeight: 320, overflow: 'auto', padding: '12px 14px' }}>
          {(candidates ?? []).map((identity) => {
            const checked = candidateChecked === identity.patUid
            return (
              <div
                key={identity.patUid}
                role="button"
                tabIndex={0}
                style={{
                  position: 'relative', border: `1px solid ${checked ? token.colorPrimary : line}`, borderRadius: 8,
                  padding: '10px 13px', background: checked ? token.colorPrimaryBg : token.colorBgLayout,
                  cursor: 'pointer', display: 'flex', alignItems: 'center', gap: 12,
                }}
                onClick={() => setCandidateChecked(identity.patUid)}
                onKeyDown={(event) => event.key === 'Enter' && setCandidateChecked(identity.patUid)}
              >
                <div>
                  <div style={{ display: 'flex', alignItems: 'baseline', gap: 8 }}>
                    <span style={{ fontSize: 16, fontWeight: 700 }}>{identity.name ?? '—'}</span>
                    <span style={{ color: token.colorTextSecondary, fontWeight: 600 }}>{identity.gender != null ? resolveDictLabel(genderItems, identity.gender) : ''}</span>
                    <span style={{ color: token.colorTextTertiary, fontFamily: 'monospace' }}>{identity.birthDate ?? ''}</span>
                  </div>
                  <div style={{ color: token.colorTextSecondary, lineHeight: 1.75 }}>
                    <span style={{ color: token.colorTextTertiary, marginRight: 2 }}>就诊号</span>{identity.cardNo ?? '—'} · <span style={{ color: token.colorTextTertiary, marginRight: 2 }}>证件号</span>{identity.idNo ?? '—'}
                  </div>
                </div>
                {checked && <span style={{ marginLeft: 'auto', width: 18, height: 18, borderRadius: '50%', background: token.colorBgContainer, color: token.colorPrimary, display: 'inline-flex', alignItems: 'center', justifyContent: 'center' }}>✓</span>}
              </div>
            )
          })}
        </div>
        <div style={{ padding: '9px 14px', borderTop: `1px solid ${line}`, display: 'flex', justifyContent: 'flex-end', gap: 8, background: headBg }}>
          <Button onClick={() => { setCandidates(null); setCandidateChecked(null) }}>否</Button>
          <Button
            type="primary"
            onClick={() => {
              const pickedIdentity = (candidates ?? []).find((identity) => identity.patUid === candidateChecked)
              if (pickedIdentity) {
                fillFromIdentity(pickedIdentity)
                messageApi.success(`已匹配档案 ${pickedIdentity.patId ?? ''}`)
              }
              setCandidates(null)
              setCandidateChecked(null)
            }}
          >
            是
          </Button>
        </div>
      </Modal>

      {/* the 添加项目 dialog - the precision picker (2026-11-24 redesign): the
          search live-filters with no dead 查询 button, rows toggle from the
          antd Checkbox or anywhere on the row itself, picked rows tint and
          common items carry the 常用 chip, the list scrolls under a sticky
          header, and the footer band carries the live 已选/合计 summary (the
          bench-foot chrome). */}
      <Modal title="添加检查项目" open={itemDialogOpen} onCancel={() => setItemDialogOpen(false)} footer={null} width={760}>
        <div style={{ padding: '14px 16px 12px', display: 'flex', gap: 8 }}>
          <Select
            aria-label="部位条件"
            style={{ width: 150, flex: 'none' }}
            placeholder="检查部位"
            allowClear
            value={dialogBody ?? undefined}
            onChange={(v) => setDialogBody(v ?? null)}
            options={bodyOptions.map((b) => ({ value: b, label: b }))}
          />
          <Input
            aria-label="项目搜索"
            allowClear
            style={{ flex: 1, minWidth: 0 }}
            prefix={<SearchOutlined style={{ color: token.colorTextTertiary }} />}
            placeholder="搜项目名称 / 编码，即时过滤"
            value={itemSearch}
            onChange={(event) => setItemSearch(event.target.value)}
          />
        </div>
        <div style={{ padding: '0 16px', maxHeight: '44vh', overflow: 'auto' }}>
          <table style={{ width: '100%', borderCollapse: 'collapse', tableLayout: 'fixed' }}>
            <thead>
              <tr>
                <th style={{ ...thStyle, width: 38, whiteSpace: 'nowrap', position: 'sticky', top: 0, background: token.colorBgContainer, boxShadow: `inset 0 -1px 0 ${line}` }}></th>
                <th style={{ ...thStyle, whiteSpace: 'nowrap', position: 'sticky', top: 0, background: token.colorBgContainer, boxShadow: `inset 0 -1px 0 ${line}` }}>检查项目</th>
                <th style={{ ...thStyle, width: 150, whiteSpace: 'nowrap', position: 'sticky', top: 0, background: token.colorBgContainer, boxShadow: `inset 0 -1px 0 ${line}` }}>检查部位</th>
                <th style={{ ...thStyle, width: 84, textAlign: 'right', whiteSpace: 'nowrap', position: 'sticky', top: 0, background: token.colorBgContainer, boxShadow: `inset 0 -1px 0 ${line}` }}>单价(元)</th>
              </tr>
            </thead>
            <tbody>
              {dialogItems.map((item) => {
                const used = isPicked(item.id)
                return (
                  <tr
                    key={item.id}
                    onClick={() => togglePick(item)}
                    style={{ background: used ? token.colorPrimaryBg : undefined, cursor: 'pointer' }}
                  >
                    <td style={{ ...tdStyle, padding: '7px 10px' }} onClick={(e) => e.stopPropagation()}>
                      <Checkbox aria-label={`选择 ${item.exam}`} checked={used} onChange={() => togglePick(item)} />
                    </td>
                    <td
                      title={item.exam}
                      style={{ ...tdStyle, padding: '7px 10px', display: 'flex', alignItems: 'center', fontWeight: used ? 600 : undefined, color: used ? token.colorPrimary : undefined }}
                    >
                      <span style={{ flex: 1, minWidth: 0, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{item.exam}</span>
                      {item.isCommon && (
                        <span
                          style={{
                            marginLeft: 6, flex: 'none', fontSize: 11, lineHeight: '16px', padding: '0 6px', borderRadius: 3,
                            background: token.colorPrimaryBg, border: `1px solid ${token.colorPrimaryBorder}`,
                            color: token.colorPrimary, fontWeight: 400, whiteSpace: 'nowrap',
                          }}
                        >
                          常用
                        </span>
                      )}
                    </td>
                    <td title={item.bodyName ?? '—'} style={{ ...tdStyle, padding: '7px 10px', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>{item.bodyName ?? '—'}</td>
                    <td style={{ ...tdStyle, padding: '7px 10px', textAlign: 'right', fontFamily: 'monospace', whiteSpace: 'nowrap' }}>{item.price != null ? item.price.toFixed(2) : '—'}</td>
                  </tr>
                )
              })}
              {dialogItems.length === 0 && (
                <tr><td colSpan={4} style={{ padding: '18px 9px', textAlign: 'center', color: token.colorTextTertiary, fontSize: 13 }}>无匹配检查项目</td></tr>
              )}
            </tbody>
          </table>
        </div>
        <div style={{ margin: '10px 16px 0', padding: '9px 0', borderTop: `1px solid ${line}`, display: 'flex', alignItems: 'center' }}>
          <span style={{ fontSize: 13, fontWeight: 600, display: 'inline-flex', alignItems: 'center' }}>
            <span style={{ color: token.colorPrimary }}>已选 {picked.length} 项</span>
            <span style={{ margin: '0 8px', color: token.colorTextTertiary }}>·</span>
            <span style={{ color: token.colorTextSecondary }}>合计：¥{pickedTotal.toFixed(2)}</span>
          </span>
          <span style={{ marginLeft: 'auto', display: 'flex', gap: 8 }}>
            <Button onClick={() => setItemDialogOpen(false)}>取消</Button>
            <Button type="primary" onClick={() => setItemDialogOpen(false)}>确认添加</Button>
          </span>
        </div>
      </Modal>

      {/* the cancel-reason modal (取消 requires a reason with confirmation); the
          2026-12-02 user ask: 弹框高一点、输入框大一点 — the 4-row textarea lifts
          both (the 255-char reason reads roomier) */}
      <Modal
        title={`取消登记单 ${cancelTarget?.accessionNo ?? ''}`}
        open={cancelTarget != null}
        onOk={() => void submitCancel()}
        onCancel={() => setCancelTarget(null)}
        okText="确定"
        cancelText="返回"
      >
        <Input.TextArea
          aria-label="取消原因"
          rows={4}
          maxLength={255}
          showCount
          placeholder="取消原因（必填，入档可溯）"
          value={cancelReason}
          onChange={(event) => setCancelReason(event.target.value)}
        />
      </Modal>

      {/* the save-search modal (the 我的查询 entry moved into the batch-4 popover
          footer; the Modal itself survives verbatim) */}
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

      {/* the wide-state edit drawer (batch 8, D9; 拍板 2026-11-30 RCP 同款): the
          1200px drawer hosts the SAME shared RegistrationEditForm the compact
          bench composes in place — the mode NEVER flips to compact. House drawer
          rulings: closable end + maskClosable false (the close = cancel, no side
          effects); destroyOnHidden gives each open a strict lifecycle (the
          surface's prefill re-runs on mount); the flex body lets the surface's
          landed cancel/submit foot pin at the drawer bottom. */}
      <Drawer
        open={editDrawerOpen && editingOrder != null}
        width={1200}
        title={(
          <span style={{ display: 'inline-flex', alignItems: 'baseline', gap: 10 }}>
            <span style={{ fontSize: 16, fontWeight: 600 }}>修改登记单</span>
            <span style={{ fontFamily: 'monospace', fontSize: 16, color: token.colorText }}>{editingOrder?.accessionNo}</span>
          </span>
        )}
        onClose={exitEdit}
        closable={{ placement: 'end' }}
        maskClosable={false}
        destroyOnHidden
        styles={{ body: { padding: 0, display: 'flex', flexDirection: 'column' } }}
      >
        {editingOrder && (
          <RegistrationEditForm
            order={editingOrder}
            inDrawer
            items={items}
            genderItems={genderItems}
            pregnancyItems={pregnancyItems}
            stationRooms={stationRooms}
            roomsFailed={roomsFailed}
            statusChip={statusChip}
            messageApi={messageApi}
            onRefreshItems={refreshItems}
            onExit={exitEdit}
            onSaved={finishEdit}
          />
        )}
      </Drawer>

      {/* the booking slot dialog (us-booking-slot-picker, the 2026-11-24 redesign):
          the ALWAYS-VISIBLE mini month calendar (D+1 floor, today grayed with the
          即到即检 note, day-level 余量 badges aggregated client-side over the
          per-date read) + the 上午/下午 slot grid with per-slot capacity meters +
          the day summary. 确定 writes the date+slot pair; the trigger × clears. */}
      <Modal
        title="选择预约时段"
        open={slotDlgOpen}
        onCancel={() => setSlotDlgOpen(false)}
        width={920}
        styles={{ body: { maxHeight: '70vh', overflowY: 'auto' }, header: { fontSize: 18 } }}
        footer={
          <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'flex-end', gap: 10 }}>
            {/* the exam-room pick (us-order-exam-room-web task 3.2): REQUIRED in the
                dialog footer - 预登记的检查室在预约时选定 (user ruling 2026-11-26);
                确定 gates on slot AND room; clearing the booking never clears the
                room (a per-order decision the walk-in path re-picks anyway) */}
            <span style={{ marginRight: 'auto', display: 'inline-flex', alignItems: 'center', gap: 8 }}>
              <span style={{ fontSize: 15, color: token.colorTextSecondary }}>检查室</span>
              <Select
                aria-label="检查室"
                style={{ width: 200 }}
                placeholder="选择检查室"
                value={roomId ?? undefined}
                onChange={(v) => setRoomId(v)}
                options={stationRooms.map((r) => ({ value: r.id, label: r.name }))}
                notFoundContent={roomsFailed ? '检查室目录加载失败' : '暂无可用检查室'}
              />
            </span>
            <Button onClick={() => setSlotDlgOpen(false)}>取消</Button>
            <Button type="primary" disabled={!dlgSlot || roomId == null} onClick={confirmSlotDialog}>
              确定
            </Button>
          </div>
        }
      >
        <div style={{ display: 'flex', gap: 14, alignItems: 'stretch' }}>
          <div style={{ flex: '0 0 272px', display: 'flex', flexDirection: 'column', border: `1px solid ${token.colorBorderSecondary}`, borderRadius: 8, background: token.colorBgContainer, padding: '10px 10px 8px' }}>
          <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: 6 }}>
            <Button size="small" type="text" aria-label="上一月" icon={<LeftOutlined />} onClick={() => setCalMonth((prev) => prev.subtract(1, 'month'))} />
            <span style={{ fontWeight: 600, fontSize: 16, letterSpacing: '0.05em' }}>{calMonth.format('YYYY 年 MM 月')}</span>
            <Button size="small" type="text" aria-label="下一月" icon={<RightOutlined />} onClick={() => setCalMonth((prev) => prev.add(1, 'month'))} />
          </div>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(7, 1fr)', gap: 2 }}>
            {['一', '二', '三', '四', '五', '六', '日'].map((week) => (
              <span key={week} style={{ fontSize: 14, color: token.colorTextTertiary, textAlign: 'center', paddingBottom: 2 }}>{week}</span>
            ))}
            {Array.from({ length: (calMonth.day() + 6) % 7 }, (_, i) => (
              <span key={`cal-blank-${i}`} />
            ))}
            {Array.from({ length: calMonth.daysInMonth() }, (_, i) => calMonth.date(i + 1)).map((day) => {
              const past = day.isBefore(tomorrow, 'day')
              const today = day.isSame(dayjs(), 'day')
              const selected = day.isSame(dlgDate, 'day')
              const badge = dayBadges[day.format('YYYY-MM-DD')]
              return (
                <button
                  key={day.format('YYYY-MM-DD')}
                  type="button"
                  disabled={past}
                  aria-label={day.format('YYYY-MM-DD')}
                  title={today ? '今天即到即检，不在此预约' : undefined}
                  onClick={() => {
                    setDlgDate(day)
                    setDlgSlot(null)
                  }}
                  style={{
                    height: 44, fontFamily: 'monospace', borderRadius: 6, border: 'none', padding: 0,
                    display: 'flex', flexDirection: 'column', alignItems: 'center', justifyContent: 'center', gap: 1,
                    cursor: past ? 'not-allowed' : 'pointer',
                    background: selected ? token.colorPrimary : 'transparent',
                    color: selected ? token.colorBgContainer : past ? token.colorTextQuaternary : token.colorText,
                    fontWeight: selected || today ? 700 : 400,
                    boxShadow: today && !selected ? `inset 0 0 0 1px ${token.colorPrimaryBorder}` : undefined,
                  }}
                >
                  <span style={{ fontSize: 15 }}>{day.date()}</span>
                  {badge != null && (
                    <span style={{ fontSize: 12, lineHeight: 1, fontWeight: 400, color: selected ? token.colorBgContainer : badge > 0 ? token.colorPrimary : token.colorTextTertiary }}>
                      {badge > 0 ? `余${badge}` : '满'}
                    </span>
                  )}
                </button>
              )
            })}
          </div>
          </div>
          <div style={{ flex: 1, minWidth: 0, paddingRight: 8 }}>
          {dlgGroups ? (
          dlgGroups.map((group) => (
            <div key={group.label} style={{ marginBottom: 12 }}>
              <div style={{ display: 'flex', alignItems: 'baseline', gap: 8, marginBottom: 8 }}>
                <span style={{ fontSize: 16, fontWeight: 700, letterSpacing: '0.12em', padding: '1px 10px', borderRadius: 999, background: group.info ? token.colorInfoBg : token.colorPrimaryBg, color: group.info ? token.colorInfo : token.colorPrimary }}>
                  {group.label}
                </span>
                <span style={{ fontSize: 15.5, color: token.colorTextTertiary, fontFamily: 'monospace', whiteSpace: 'nowrap' }}>
                  {group.list[0].start}–{group.list[group.list.length - 1].end}
                </span>
              </div>
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(4, minmax(0, 1fr))', gap: 8 }}>
                {group.list.map(renderSlotCard)}
              </div>
            </div>
          ))
        ) : (
          <div style={{ fontSize: 16, color: token.colorTextTertiary, textAlign: 'center', padding: '18px 0' }}>时段加载中…</div>
          )}
          </div>
        </div>
      </Modal>
    </ConsolePage>
  )
}

/** ── the SHARED edit surface (us-registration-wide-web batch 8, design D9;
 *  拍板 2026-11-30 RCP 同款) ──────────────────────────────────────────────────
 * The workbench form's EDIT-mode surface extracts here so BOTH hosts compose
 * it: the compact bench renders it in place (the landed us-order-edit-web
 * behavior, unchanged), and the wide state's 修改 opens the 1200px drawer
 * around the SAME component. Every us-order-edit behavioral contract stays
 * byte-preserved: the identity block is LOCKED (patient fields never ride the
 * PUT — ruling 4), the amendment body composition is the landed D6 one, the
 * REGISTERED-only status gate + the us:order:update perm gate stay in the
 * callers' row actions, and the edit banner facts are the landed ones.
 *
 * State isolation (D9): the surface owns its Form instance, picked, roomId,
 * booking and emg INTERNALLY — the bench create form's states are never read
 * nor written here, so a drawer edit cannot leak into the create form. The
 * landed openEdit prefill is ONE code path (prefill below) feeding both hosts
 * on mount / 恢复原值. The slot + add-item dialogs are the surface's own
 * instances (deliberately duplicated from the create path's page-level pair,
 * which stays untouched); while the surface is mounted the create dialogs stay
 * closed, so the duplicates never show together. */
function RegistrationEditForm({
  order,
  inDrawer = false,
  items,
  genderItems,
  pregnancyItems,
  stationRooms,
  roomsFailed,
  statusChip,
  messageApi,
  onRefreshItems,
  onExit,
  onSaved,
}: {
  /** the order under amendment (the edit banner reports its facts) */
  order: UsOrderView
  /** the drawer host paints its own 修改登记单 + accession title — the banner's
   *  identity unit (icon + label + number) retires there so the header is not
   *  duplicated (2026-12-02 user ask: 显示内容是重复的); the compact bench host
   *  keeps the full banner (its banner IS the title) */
  inDrawer?: boolean
  /** the loaded exam-item catalog (shared read — the page owns the load) */
  items: ExamItem[]
  genderItems: DictItem[]
  pregnancyItems: DictItem[]
  stationRooms: StationRoomRow[]
  roomsFailed: boolean
  /** the page's dict-1031 status chip (the banner keeps the landed resolver) */
  statusChip: (row: UsOrderView) => ReactNode
  /** the page's message channel — the verbatim refusal surface (D6) */
  messageApi: MessageInstance
  /** the page-level catalog reload (the picked-table refresh glyph) */
  onRefreshItems: () => Promise<void> | void
  /** cancel: 退出修改 / the drawer close — no post, no side effects */
  onExit: () => void
  /** amendment success: the host exits the edit state + refreshes the list */
  onSaved: () => void
}) {
  const hasPerm = usePerm()
  const navigate = useNavigate()
  const { token } = theme.useToken()
  // the dedicated Form instance (D9 isolation): the bench create form's
  // instance is never shared with the edit surface
  const [form] = Form.useForm<RegistrationFormValues>()
  const gender = Form.useWatch('gender', form)
  const pregnancyStatus = Form.useWatch('pregnancyStatus', form)
  const [picked, setPicked] = useState<ExamItem[]>([])
  const [roomId, setRoomId] = useState<number | null>(null)
  // the booking pair + the slot dialog states (us-booking-slot-picker): the
  // dialog opens on TOMORROW (D+1 - today = walk-in in place)
  const [booking, setBooking] = useState<{ date: Dayjs; slot: string; end: string } | null>(null)
  const [slotDlgOpen, setSlotDlgOpen] = useState(false)
  const [dlgDate, setDlgDate] = useState<Dayjs>(() => dayjs().add(1, 'day'))
  const [dlgSlot, setDlgSlot] = useState<string | null>(null)
  const [calMonth, setCalMonth] = useState<Dayjs>(() => dayjs().add(1, 'day').startOf('month'))
  const [slotOptions, setSlotOptions] = useState<SlotOptionsView | null>(null)
  const [slotOptionsDate, setSlotOptionsDate] = useState<string | null>(null)
  // the per-surface busy flag of the picked-table refresh glyph (the page-level
  // itemsBusy belongs to the create path)
  const [itemsBusy, setItemsBusy] = useState(false)
  const [emg, setEmg] = useState(false)
  const [saving, setSaving] = useState(false)
  const [seekKw, setSeekKw] = useState('')
  const [dayBadges, setDayBadges] = useState<Record<string, number>>({})
  const [itemDialogOpen, setItemDialogOpen] = useState(false)
  const [itemSearch, setItemSearch] = useState('')
  const [dialogBody, setDialogBody] = useState<string | null>(null)

  // ── the prefill (the landed openEdit body — us-order-edit-web design D5) ────
  // ONE code path feeds both hosts: it runs on mount / 恢复原值. The identity
  // fields are NEVER set (the locked block renders the snapshot read-only).
  const prefill = () => {
    form.resetFields()
    setEmg(order.emgFlag === 1)
    setRoomId(order.roomId ?? null)
    // the slot anchor prefill: the stored booking_time parses into the trigger pair;
    // the END bound is unknown until a re-pick (the dialog derives it from the grid),
    // so the trigger renders the start alone for a prefilled booking
    const anchor = order.bookingTime ? dayjs(order.bookingTime) : null
    setBooking(anchor && anchor.isValid() ? { date: anchor, slot: anchor.format('HH:mm'), end: '' } : null)
    // the picked list: the row's item refs join the loaded catalog rows (the body /
    // price restore); an item the catalog no longer carries renders as the ref stub
    setPicked((order.examItems ?? []).map((ref) => {
      const found = items.find((item) => item.id === ref.itemId)
      return found ?? examItemFromRef(ref)
    }))
    form.setFieldsValue({
      applyTime: order.applyTime ?? '',
      applyDept: order.applyDept ?? '',
      applyDoctor: order.applyDoctor ?? '',
      note: order.note ?? '',
      pregnancyStatus: order.pregnancyStatus ?? null,
      gestationalWeeks: order.gestationalWeeks ?? null,
    })
  }
  useEffect(() => {
    prefill()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [order.orderId])

  // ── the slot dialog plumbing (verbatim from the create path's page-level
  //    pair — the fetch/badge effects serve THIS surface's own trigger+dialog) ──
  const dlgDateKey = dlgDate.format('YYYY-MM-DD')
  useEffect(() => {
    let alive = true
    void listSlotOptions(dlgDateKey, 'US')
      .then((options) => {
        if (!alive) return
        setSlotOptions(options)
        setSlotOptionsDate(dlgDateKey)
      })
      .catch((error: unknown) => {
        if (!alive) return
        setSlotOptions(null)
        setSlotOptionsDate(null)
        messageApi.error(error instanceof ApiError ? error.msg : '预约时段加载失败')
      })
    return () => {
      alive = false
    }
  }, [dlgDateKey])
  const slotConfigured = slotOptions?.configured === true
  // The dialog grid binds to the FETCHED date (a new day never shows stale data).
  const dlgSlots = slotOptions && slotOptionsDate === dlgDateKey ? slotOptions.slots : null
  const dlgGroups = dlgSlots
    ? [
        { label: '上午', info: false, list: dlgSlots.filter((slot) => slot.start < '12:00') },
        { label: '下午', info: true, list: dlgSlots.filter((slot) => slot.start >= '12:00') },
      ].filter((group) => group.list.length > 0)
    : null
  const tomorrow = dayjs().add(1, 'day')

  const openSlotDialog = () => {
    const base = booking?.date ?? tomorrow
    setDlgDate(base)
    setDlgSlot(booking?.slot ?? null)
    setCalMonth(base.startOf('month'))
    setSlotDlgOpen(true)
  }

  // The badge prefetch: the displayed month's future days fan out over the
  // per-date read in parallel; a rejected/unconfigured day simply carries no
  // badge (the selected day's own fetch still surfaces errors).
  const calMonthKey = calMonth.format('YYYY-MM')
  useEffect(() => {
    if (!slotDlgOpen) return
    let alive = true
    const start = dayjs().add(1, 'day')
    const from = start.isAfter(calMonth.startOf('month'), 'day') ? start : calMonth.startOf('month')
    const keys: string[] = []
    for (let day = from; !day.isAfter(calMonth.endOf('month'), 'day'); day = day.add(1, 'day')) {
      keys.push(day.format('YYYY-MM-DD'))
    }
    void Promise.all(
      keys.map((key) =>
        listSlotOptions(key, 'US')
          .then((options) => [key, options] as const)
          .catch(() => [key, null] as const),
      ),
    ).then((results) => {
      if (!alive) return
      setDayBadges((prev) => {
        const next = { ...prev }
        for (const [key, options] of results) {
          if (options?.configured) {
            const totals = options.slots.reduce(
              (acc, slot) => ({ cap: acc.cap + slot.capacity, booked: acc.booked + slot.booked }),
              { cap: 0, booked: 0 },
            )
            next[key] = totals.cap - totals.booked
          } else {
            delete next[key]
          }
        }
        return next
      })
    })
    return () => {
      alive = false
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [slotDlgOpen, calMonthKey])

  const confirmSlotDialog = () => {
    if (!dlgSlot) return
    const slot = (slotOptions?.slots ?? []).find((item) => item.start === dlgSlot)
    setBooking({ date: dlgDate, slot: dlgSlot, end: slot?.end ?? dlgSlot })
    setSlotDlgOpen(false)
  }

  // One slot card: range + the segmented capacity meter (1 cell = 1 号; capacity
  // > 10 degrades to a progress bar) + the remaining count. Full slots render
  // grayed/disabled (满员标灰), the last-remaining slot gets the warning tint.
  const renderSlotCard = (slot: SlotOptionView) => {
    const full = slot.booked >= slot.capacity
    const left = slot.capacity - slot.booked
    const selected = dlgSlot === slot.start
    const meter =
      slot.capacity > 10 ? (
        <div style={{ height: 8, borderRadius: 4, background: token.colorFillSecondary, overflow: 'hidden' }}>
          <div style={{ width: `${(slot.booked / slot.capacity) * 100}%`, height: '100%', background: full ? token.colorTextQuaternary : token.colorPrimaryBorder }} />
        </div>
      ) : (
        <div style={{ display: 'flex', gap: 3, maxWidth: 120 }}>
          {Array.from({ length: slot.capacity }, (_, i) => (
            <span
              key={i}
              style={{
                flex: '1 1 0', minWidth: 0, height: 8, borderRadius: 2, border: `1px solid ${token.colorBorder}`,
                background: i < slot.booked ? (full ? token.colorFillSecondary : token.colorPrimaryBorder) : token.colorBgContainer,
              }}
            />
          ))}
        </div>
      )
    return (
      <div
        key={slot.start}
        role="button"
        tabIndex={0}
        aria-disabled={full || undefined}
        aria-label={full ? `预约时段 ${slot.start}–${slot.end}，已满` : `预约时段 ${slot.start}–${slot.end}，剩余 ${left} 号`}
        onClick={() => {
          if (!full) setDlgSlot((prev) => (prev === slot.start ? null : slot.start))
        }}
        onKeyDown={(event) => {
          if (!full && (event.key === 'Enter' || event.key === ' ')) {
            event.preventDefault()
            setDlgSlot((prev) => (prev === slot.start ? null : slot.start))
          }
        }}
        style={{
          position: 'relative', borderRadius: 8, padding: '10px 12px 9px', userSelect: 'none', minWidth: 0,
          border: `1px solid ${selected ? token.colorPrimary : token.colorBorder}`,
          background: selected ? token.colorPrimaryBg : full ? token.colorFillQuaternary : token.colorBgContainer,
          boxShadow: selected ? `inset 0 0 0 1px ${token.colorPrimary}` : undefined,
          cursor: full ? 'not-allowed' : 'pointer',
        }}
      >
        {selected && (
          <span style={{ position: 'absolute', top: -7, right: -6, width: 19, height: 19, borderRadius: '50%', background: token.colorPrimary, color: token.colorBgContainer, fontSize: 12, lineHeight: '19px', textAlign: 'center' }}>✓</span>
        )}
        <div style={{ fontSize: 18, fontWeight: 600, fontFamily: 'monospace', color: selected ? token.colorPrimary : token.colorText, whiteSpace: 'nowrap' }}>
          {slot.start}
          <span style={{ fontWeight: 400, fontSize: 15, color: token.colorTextTertiary }}>–{slot.end}</span>
        </div>
        <div style={{ marginTop: 6 }}>{meter}</div>
        <div style={{ marginTop: 5, fontSize: 15.5, fontFamily: 'monospace', fontWeight: !full && left === 1 ? 700 : 400, color: full ? token.colorTextTertiary : left === 1 ? token.colorWarning : token.colorTextSecondary }}>
          {full ? '已满' : `${left}/${slot.capacity}`}
        </div>
      </div>
    )
  }

  // ── the items helpers (verbatim from the create path — see the header note) ──
  const line = token.colorBorderSecondary
  const headBg = token.colorFillQuaternary
  const inputStyle: React.CSSProperties = {}
  const thStyle: React.CSSProperties = {
    textAlign: 'left', fontWeight: 500, color: token.colorTextSecondary,
    // unified with the page chrome (user ruling 2026-11-30): same token.fontSize
    // pin as the main component's thStyle — every table header sits at 18
    fontSize: token.fontSize,
    background: token.colorFillQuaternary, borderBottom: `1px solid ${line}`, padding: '6px 8px', whiteSpace: 'nowrap',
  }
  const tdStyle: React.CSSProperties = {
    borderBottom: `1px solid ${token.colorFillSecondary}`, padding: '9px 8px', verticalAlign: 'middle',
  }
  /** The value-keyed dict projection for string-token selects (value = label = the dict text). */
  const valueKeyedOptions = (dictItems: DictItem[]) =>
    dictItems
      .filter((item) => item.value)
      .map((item) => ({ value: item.value as string, label: item.value as string }))
  // The fixed unit suffix (the EIS hw-unit pattern, user ruling 2026-11-25):
  // the unit rides INSIDE the control - 岁/月/天 and cm/kg stay always visible.
  const unitSuffix = (t: string) => (
    <span style={{ color: token.colorTextTertiary, fontSize: 12 }}>{t}</span>
  )
  const commonItems = items.filter((item) => item.isCommon)
  const dialogItems = items.filter((item) => {
    const keyword = itemSearch.trim()
    const kwOk = !keyword || (item.exam ?? '').includes(keyword) || (item.code ?? '').includes(keyword)
    const bodyOk = !dialogBody || (item.bodyName ?? '') === dialogBody
    return kwOk && bodyOk
  })
  const bodyOptions = [...new Set(items.map((item) => item.bodyName).filter((b): b is string => !!b))]
  const isPicked = (id: number) => picked.some((item) => item.id === id)
  const togglePick = (item: ExamItem) => {
    setPicked((prev) =>
      isPicked(item.id) ? prev.filter((picked_) => picked_.id !== item.id) : [...prev, item],
    )
  }
  const removePick = (id: number) => setPicked((prev) => prev.filter((item) => item.id !== id))
  const pickedTotal = picked.reduce((sum, item) => sum + (item.price ?? 0), 0)
  // The header seek (方案 C 2026-11-24): fuzzy name/code match over the loaded
  // catalog, top 6; Enter/click adds directly - the dialog stays for browsing.
  // Picked options disable with the 已在单内 suffix; matched substrings bold.
  const seekKwTrim = seekKw.trim()
  const markMatch = (text: string): ReactNode => {
    if (!seekKwTrim || !(text ?? '').includes(seekKwTrim)) return text
    return text.split(seekKwTrim).map((seg, i) => (
      <Fragment key={i}>
        {i > 0 && <b>{seekKwTrim}</b>}
        {seg}
      </Fragment>
    ))
  }
  const seekOptions = seekKwTrim
    ? items
        .filter(
          (item) =>
            (item.exam ?? '').includes(seekKwTrim) ||
            (item.code ?? '').toLowerCase().includes(seekKwTrim.toLowerCase()),
        )
        .slice(0, 6)
        .map((item) => ({
          value: String(item.id),
          disabled: isPicked(item.id),
          label: (
            <span style={{ display: 'flex', alignItems: 'center', gap: 10, fontSize: 14, minWidth: 300 }}>
              <span style={{ color: token.colorTextTertiary, fontFamily: 'monospace', fontSize: 12 }}>{item.code}</span>
              <span>{markMatch(item.exam)}</span>
              <span style={{ color: token.colorTextTertiary, fontSize: 12, marginLeft: 'auto' }}>{item.bodyName ?? '—'}</span>
              {isPicked(item.id) && <span style={{ color: token.colorPrimary, fontSize: 11 }}>已在单内</span>}
            </span>
          ),
        }))
    : []
  // the picked-table refresh glyph: re-runs the page-level catalog load; the
  // busy flag is the SURFACE's own so the create path's glyph stays independent
  const refreshItems = async () => {
    setItemsBusy(true)
    try {
      await onRefreshItems()
    } finally {
      setItemsBusy(false)
    }
  }

  // the amendment submit (us-order-edit-web design D6): the identity-less body —
  // items-with-tokens + roomId + bookingTime (nullable 清约) + emgFlag + the ext
  // block IN FULL (the server's null-block default is no-op, never a clear). The
  // composition is BYTE-IDENTICAL to the landed saveAmend; the reads come from
  // the surface's own state (D9). Backend refusals surface VERBATIM through the
  // host's message channel and the edit state stays open; success hands back to
  // the host (exit + list refresh).
  const saveAmend = async () => {
    try {
      if (picked.length === 0) {
        messageApi.warning('检查项目不能为空')
        return
      }
      if (roomId == null) {
        messageApi.error('检查室不能为空')
        return
      }
      setSaving(true)
      const values = form.getFieldsValue([
        'pregnancyStatus', 'gestationalWeeks', 'note', 'applyDept', 'applyDoctor', 'applyTime',
      ])
      const bookingDate = booking ? booking.date.format('YYYY-MM-DD') : ''
      const bookingSlot = booking?.slot ?? ''
      const updated = await amendOrder(order.orderId, {
        examItems: picked.map((item) => ({
          itemId: item.id,
          itemName: item.exam,
          modality: item.modality ?? null,
        })),
        roomId,
        bookingTime: bookingDate && bookingSlot ? `${bookingDate} ${bookingSlot}:00` : null,
        emgFlag: emg ? 1 : 0,
        ext: {
          pregnancyStatus: values.pregnancyStatus ?? null,
          gestationalWeeks: values.gestationalWeeks ?? null,
          note: values.note ?? null,
          applyDept: (values.applyDept ?? '').trim() || null,
          applyDoctor: (values.applyDoctor ?? '').trim() || null,
          applyTime: (values.applyTime ?? '').trim() || null,
        },
      })
      messageApi.success(`已保存修改，检查号 ${updated.accessionNo}`)
      onSaved()
    } catch (error) {
      if (error instanceof ApiError) {
        messageApi.error(error.msg)
      } else {
        messageApi.error('保存失败')
      }
    } finally {
      setSaving(false)
    }
  }

  return (
    <>
      <div style={{ display: 'flex', flexDirection: 'column', flex: 1, minHeight: 0 }}>
        {/* the edit banner (us-order-edit-web design D3): the resolve bar's
            edit-mode twin — the identity is REPORTED (accession only here;
            the patient facts live in the locked section right below — the
            banner summary is retired, user ruling 2026-11-30); the 急诊
            switch keeps its right-edge home and the registration stamp rides
            after the status chip (the 预约单/现场单 preview chip is retired,
            same ruling — the server re-derives the category on save). The
            退出修改 button lives in the foot with the other actions — it pins
            at the drawer bottom when the drawer hosts this surface (D9). */}
        <div
          aria-label="编辑横条"
          style={{ display: 'flex', alignItems: 'center', gap: 9, padding: '9px 14px', flexWrap: 'wrap', background: token.colorPrimaryBg, borderBottom: `1px solid ${token.colorPrimaryBorder}`, borderLeft: `3px solid ${token.colorPrimary}` }}
        >
          {/* the identity unit (icon + label + mono accession) retires in the
              drawer host — the drawer header paints exactly those facts; the
              banner keeps its data strip (chip + stamp + 急) in both hosts */}
          {!inDrawer && (
            <>
              <span style={{ width: 26, height: 26, borderRadius: 6, background: token.colorPrimary, color: token.colorBgContainer, display: 'inline-flex', alignItems: 'center', justifyContent: 'center', flex: 'none' }}>
                <EditOutlined style={{ fontSize: 14 }} />
              </span>
              <span style={{ fontSize: 16, fontWeight: 600 }}>修改登记单</span>
              <span style={{ fontFamily: 'monospace', fontSize: 16, color: token.colorText }}>{order.accessionNo}</span>
            </>
          )}
          {statusChip(order)}
          {/* the registration stamp rides the preview chip's former slot
              (user ruling 2026-11-30: the chip retired — the server
              re-derives the category on save; no 登记 prefix — the banner
              title already says it — and the stamp rides the banner's
              uniform 15px secondary-ink tier) */}
          <span style={{ fontSize: 16, color: token.colorTextSecondary }}>
            {formatStamp(order.createTime, 'YYYY-MM-DD HH:mm')} · {order.createBy ?? '—'}
          </span>
          <span style={{ marginLeft: 'auto', display: 'inline-flex', alignItems: 'center', gap: 14 }}>
            {/* the 急诊 switch keeps its create-mode home (the operator bar's
                right edge) and its alarm-red semantics (2026-11-25 ruling) —
                the edit loads the ROW's flag and submits it via the amend body */}
            <span style={{ display: 'inline-flex', alignItems: 'center', gap: 7, color: token.colorError, fontSize: 16, fontWeight: 700 }}>
              急
              <Switch aria-label="急" className="lumen-switch-emg" size="small" checked={emg} onChange={(v) => setEmg(v)} />
            </span>
          </span>
        </div>

        <Form
          form={form}
          disabled={saving}
          style={{ flex: 1, overflow: 'auto', display: 'flex', flexDirection: 'column' }}
          onValuesChange={(changed) => {
            // the EIS year-pin (us-registration-birthdate-web design D2): an edited 岁
            // re-pins the picker's year only (month/day preserved). NO fabricated
            // dates: an empty picker + age edit is a no-op (invented month/day would
            // poison the archive); garbage/empty 岁 no-ops. setFieldsValue (backfill)
            // never fires this - no loop. (Inert on this surface — the identity
            // block is locked — carried verbatim from the landed Form.)
            if (!('ageYears' in changed)) return
            const years = Number(changed.ageYears)
            if (!changed.ageYears || !Number.isFinite(years) || years <= 0) return
            const base = form.getFieldValue('birthDate') as Dayjs | null
            if (!base) return
            form.setFieldsValue({ birthDate: base.year(dayjs().year() - years) })
          }}
        >
          <div style={{ padding: '10px 16px 4px', display: 'flex', flexDirection: 'column', flex: 1 }}>
            {/* 1 患者信息 - the vertical section spine (user ruling 2026-11-25).
                EDIT MODE (us-order-edit-web): the spine greys out and the fields
                yield to the LOCKED read-only projection of the row's snapshot —
                identity corrections ride the patient domain (the hint row with
                the archive-correction entry is retired, user ruling 2026-11-30). */}
            <div style={{ display: 'flex', alignItems: 'stretch', gap: 10, marginBottom: 10 }}>
              <div style={{ flex: 'none', width: 24, alignSelf: 'flex-start', borderRadius: 6, background: token.colorFillTertiary, display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 7, padding: '7px 0 9px' }}>
                <span style={{ width: 16, height: 16, borderRadius: '50%', background: token.colorTextTertiary, color: token.colorBgContainer, fontSize: 11, fontWeight: 600, display: 'inline-flex', alignItems: 'center', justifyContent: 'center' }}>1</span>
                <span style={{ writingMode: 'vertical-rl', letterSpacing: 4, marginBottom: -4, fontSize: 13, color: token.colorTextTertiary, lineHeight: '14px' }}>患者信息</span>
              </div>
              <div data-testid="locked-patient-section" style={{ flex: 1, minWidth: 0 }}>
                <Row gutter={[14, 9]} style={{ margin: 0 }}>
                  <Col xs={24} md={12} xl={8}>
                    <FieldRow label="就诊卡号"><span style={roValueStyle(token)}>{order.patientSnapshot?.cardNo ?? '—'}</span></FieldRow>
                  </Col>
                  <Col xs={24} md={12} xl={8}>
                    <FieldRow label="姓名"><span style={roValueStyle(token)}>{order.patientSnapshot?.name ?? '—'}</span></FieldRow>
                  </Col>
                  <Col xs={24} md={12} xl={8}>
                    <FieldRow label="性别">
                      <span style={{ ...roValueStyle(token), flex: 1, minWidth: 0 }}>
                        {order.patientSnapshot?.gender != null ? resolveDictLabel(genderItems, order.patientSnapshot.gender) : '—'}
                      </span>
                      <span style={{ flex: 'none', color: token.colorTextSecondary, fontSize: 14 }}>来源</span>
                      <span style={{ ...roValueStyle(token), flex: 1, minWidth: 0 }}>{order.patientSnapshot?.patientSource ?? '—'}</span>
                    </FieldRow>
                  </Col>
                  <Col xs={24} md={12} xl={8}>
                    <FieldRow label="年龄"><span style={roValueStyle(token)}>{order.patientSnapshot?.age ?? '—'}</span></FieldRow>
                  </Col>
                  {/* the archive-only facts render the em dash — the order snapshot
                      stays age-only (birth date lives on the archive; us-registration-
                      birthdate), and 证件/床号/身高体重 project from the archive too */}
                  <Col xs={24} md={12} xl={8}>
                    <FieldRow label="出生日期"><span style={roValueStyle(token)}>—</span></FieldRow>
                  </Col>
                  <Col xs={24} md={12} xl={8}>
                    <FieldRow label="证件"><span style={roValueStyle(token)}>—</span></FieldRow>
                  </Col>
                  <Col xs={24} md={12} xl={8}>
                    <FieldRow label="住院/床号"><span style={roValueStyle(token)}>—</span></FieldRow>
                  </Col>
                  <Col xs={24} md={12} xl={8}>
                    <FieldRow label="身高/体重"><span style={roValueStyle(token)}>—</span></FieldRow>
                  </Col>
                  <Col xs={24} md={12} xl={8}>
                    <FieldRow label="手机号"><span style={roValueStyle(token)}>{order.patientSnapshot?.phone ?? '—'}</span></FieldRow>
                  </Col>
                </Row>
                {/* the archive-correction entry RETURNS (patient-archive-correction-web,
                    user ruling 2026-12-02) — superseding the 2026-11-30 retirement: the
                    archive page now EXISTS (数据 → 档案 → 患者档案), so the locked section
                    links to it with the patient's uid (the deep-link preselection).
                    Identity corrections ride the patient domain — the fields above stay
                    unwritable; the link rides patient:archive:update visibility. */}
                {hasPerm('patient:archive:update') && (
                  <div style={{ display: 'flex', justifyContent: 'flex-end', marginTop: 4 }}>
                    <Button
                      type="link"
                      size="small"
                      aria-label="档案纠错"
                      onClick={() => navigate(`/system/patients?patUid=${order.patientUid}`)}
                    >
                      档案纠错 ↗
                    </Button>
                  </div>
                )}
              </div>
            </div>

            {/* 2 请检信息 - vertical spine; the 2026-11-26 bench-height ruling
                (round 5, as amended by the booking move below): row 1 = the
                apply trio, rows 2-3 = the CONSTANT two-row band - 临床诊断
                (fixed band height) on the LEFT, 妊娠 (female only) in the
                right 8-col column. The booking column LEFT this section for
                the 检查室 row in section 3 (user ruling 2026-11-26: booking
                depends on the room - 先室后时段), superseding round 4's
                booking-on-the-right; the band geometry rides the fixed-height
                diagnosis box and never shifts with 妊娠's visibility; long
                text scrolls, the user drags it taller. The hairline rule
                between the sections rides the wrapper's top border
                (2026-11-25). */}
            <div style={{ display: 'flex', alignItems: 'stretch', gap: 10, borderTop: `1px solid ${line}`, paddingTop: 10, marginBottom: 10 }}>
              <div style={{ flex: 'none', width: 24, alignSelf: 'flex-start', borderRadius: 6, background: token.colorPrimaryBg, display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 7, padding: '7px 0 9px' }}>
                <span style={{ width: 16, height: 16, borderRadius: '50%', background: token.colorPrimary, color: token.colorBgContainer, fontSize: 11, fontWeight: 600, display: 'inline-flex', alignItems: 'center', justifyContent: 'center' }}>2</span>
                <span style={{ writingMode: 'vertical-rl', letterSpacing: 4, marginBottom: -4, fontSize: 13, color: token.colorPrimary, lineHeight: '14px' }}>请检信息</span>
              </div>
              <Row gutter={[14, 9]} style={{ flex: 1, minWidth: 0, margin: 0 }}>
              {/* the HIS application origin (us-apply-info) leads the section:
                  the department / doctor / moment that opened the 检查申请单 -
                  free text per the coordination ruling, HIS identities are external */}
              <Field label="申请时间">
                <Form.Item name="applyTime" noStyle>
                  <Input aria-label="申请时间" style={inputStyle} />
                </Form.Item>
              </Field>
              <Field label="申请科室">
                <Form.Item name="applyDept" noStyle>
                  <Input aria-label="申请科室" style={inputStyle} />
                </Form.Item>
              </Field>
              <Field label="申请医生">
                <Form.Item name="applyDoctor" noStyle>
                  <Input aria-label="申请医生" style={inputStyle} />
                </Form.Item>
              </Field>
              {/* the diagnosis band LEFT + the pregnancy column RIGHT (user
                  ruling 2026-11-26 round 4, amended the same day: the booking
                  column moved to the 检查室 row in section 3 - 先室后时段);
                  临床诊断 fills the CONSTANT two-row band on the left; 妊娠
                  (female only) is the right 8-col column's sole row. The
                  visit-classification compound is US-station-retired
                  (2026-11-25: on a single-modality station the type chip is
                  zero-information); the compound form [modality Select |
                  source] re-appears in the radiology workstation proposal. */}
              <Col xs={24} md={24} xl={16}>
                <FieldRow label="临床诊断">
                  <Form.Item name="note" noStyle>
                    {/* the box fills the CONSTANT two-row band (round 5):
                        2 controls + the 9px row gap - flush top and bottom on
                        BOTH genders, no dead band under it, nothing moves when
                        妊娠 toggles. Long text scrolls natively; resize:
                        vertical still lets the user drag it taller. */}
                    <Input.TextArea aria-label="临床诊断" maxLength={255} style={{ width: '100%', height: token.controlHeight * 2 + 9, resize: 'vertical' }} />
                  </Form.Item>
                </FieldRow>
              </Col>
              <Col xs={24} md={12} xl={8}>
                {gender === GENDER_FEMALE_CODE && (
                  <FieldRow label="妊娠">
                    <div style={{ display: 'flex', alignItems: 'center', gap: 6, flex: 1, minWidth: 0 }}>
                      <Form.Item name="pregnancyStatus" noStyle>
                        <Select aria-label="妊娠状态" style={{ flex: 1, minWidth: 0 }} allowClear placeholder="妊娠状态" options={valueKeyedOptions(pregnancyItems)} />
                      </Form.Item>
                      <Form.Item name="gestationalWeeks" noStyle>
                        <InputNumber aria-label="孕周" style={{ width: 96, flex: 'none' }} min={1} max={45} suffix={unitSuffix('周')} disabled={pregnancyStatus == null || PREGNANCY_DISABLE_VALUES.includes(pregnancyStatus)} />
                      </Form.Item>
                    </div>
                  </FieldRow>
                )}
              </Col>
              </Row>
            </div>

            {/* 3 检查信息 - the split picker (方案 C, user-approved prototype
                2026-11-24): the picked list lives left, the common-item rail
                right; the seek typeahead rides the trailing ADD row of the
                picked table. Vertical spine (2026-11-25); the section fills
                the remaining height. Ops-column family chrome:
                trash-icon 删除 + the right-edge refresh glyph (the
                ConsoleTable invariants). The add entry is the dashed-block
                family pattern (the rep-template 添加测量项 ruling). */}
            <div style={{ display: 'flex', alignItems: 'stretch', gap: 10, borderTop: `1px solid ${line}`, paddingTop: 10, flex: 1, minHeight: 0 }}>
              <div style={{ flex: 'none', width: 24, alignSelf: 'flex-start', borderRadius: 6, background: token.colorPrimaryBg, display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 7, padding: '7px 0 9px' }}>
                <span style={{ width: 16, height: 16, borderRadius: '50%', background: token.colorPrimary, color: token.colorBgContainer, fontSize: 11, fontWeight: 600, display: 'inline-flex', alignItems: 'center', justifyContent: 'center' }}>3</span>
                <span style={{ writingMode: 'vertical-rl', letterSpacing: 4, marginBottom: -4, fontSize: 13, color: token.colorPrimary, lineHeight: '14px' }}>检查信息</span>
              </div>
              <div style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column' }}>
            {/* the exam-room pick (us-order-exam-room-web task 2.2): the section's
                FIRST row - 先定在哪个房间做，再挑项目; the standard control height
                (no small density, form-control-height-parity). The default rides
                the prefill (the row's roomId); the required rule gates the
                submit client-side, the server re-validates. */}
            <div style={{ display: 'flex', gap: 16, alignItems: 'stretch', flex: 1 }}>
              <div style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column' }}>
                {/* the exam-room pick (us-order-exam-room-web task 2.2) lives INSIDE
                    the left column (user ruling 2026-11-26): a full-width row above
                    the split pushed the 常用项目 rail down — the rail must stay
                    top-aligned with the 检查室 row. Standard control height (no
                    small density, form-control-height-parity). */}
                <div style={{ display: 'flex', alignItems: 'center', gap: 8, marginBottom: 8 }}>
                  <span style={{ color: token.colorTextSecondary }}>检查室</span>
                  <Select
                    aria-label="检查室"
                    style={{ width: 240 }}
                    placeholder="选择检查室"
                    value={roomId ?? undefined}
                    onChange={(v) => setRoomId(v)}
                    options={stationRooms.map((r) => ({ value: r.id, label: r.name }))}
                    notFoundContent={roomsFailed ? '检查室目录加载失败' : '暂无可用检查室'}
                  />
                  {/* the booking trigger (moved here from section 2, user ruling
                      2026-11-26: booking depends on the room - 先室后时段; the
                      slot dialog's footer room select stays, both share the same
                      roomId state) - one trigger + dialog (2026-11-24 redesign),
                      NO resting text until a pick */}
                  <span style={{ color: token.colorTextSecondary }}>预约时间</span>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 6, flex: 1, minWidth: 0 }}>
                    <Button
                      aria-label="选择预约时段"
                      type="primary"
                      ghost
                      disabled={!slotConfigured}
                      icon={<CalendarOutlined />}
                      onClick={openSlotDialog}
                    />
                    <span style={{ minWidth: 0, color: booking ? token.colorText : token.colorTextTertiary }}>
                      {booking ? (
                        <>
                          <span>周{WEEKDAYS[booking.date.day()]} {booking.date.format('MM-DD')}</span>{' '}
                          <span style={{ fontFamily: 'monospace', fontWeight: 600 }}>{booking.end ? `${booking.slot}–${booking.end}` : booking.slot}</span>
                        </>
                      ) : (
                        !slotConfigured && '未开通预约'
                      )}
                    </span>
                    {booking && (
                      <Button
                        type="text"
                        aria-label="清除预约时段"
                        title="清除（回到即到即检）"
                        onClick={() => setBooking(null)}
                        style={{ width: 18, height: 18, minWidth: 18, padding: 0, borderRadius: '50%', background: token.colorFillSecondary, color: token.colorTextTertiary }}
                      >
                        ×
                      </Button>
                    )}
                  </div>
                </div>
                <table style={{ width: '100%', borderCollapse: 'collapse' }}>
                  <thead>
                    <tr>
                      <th style={thStyle}>检查项目</th>
                      <th style={{ ...thStyle, width: 220 }}>检查部位</th>
                      <th style={{ ...thStyle, width: 88, textAlign: 'right' }}>单价(元)</th>
                      <th style={{ ...thStyle, width: 72 }}>
                        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
                          <span>操作</span>
                          <Tooltip title="刷新列表">
                            <Button
                              type="text"
                              size="small"
                              aria-label="刷新列表"
                              icon={<ReloadOutlined style={{ color: token.colorPrimary }} />}
                              loading={itemsBusy}
                              onClick={() => void refreshItems()}
                            />
                          </Tooltip>
                        </div>
                      </th>
                    </tr>
                  </thead>
                  <tbody>
                    {picked.map((item) => (
                      <tr key={item.id}>
                        <td style={tdStyle}>{item.exam}</td>
                        <td style={tdStyle}>{item.bodyName ?? '—'}</td>
                        <td style={{ ...tdStyle, textAlign: 'right', fontFamily: 'monospace' }}>{(item.price ?? 0).toFixed(2)}</td>
                        <td style={{ ...tdStyle, textAlign: 'center' }}>
                          <Button type="text" size="small" danger aria-label={`删除 ${item.exam}`} icon={<DeleteOutlined />} onClick={() => removePick(item.id)} />
                        </td>
                      </tr>
                    ))}
                    {/* the trailing ADD row (user ruling 2026-11-24): its 检查项目 cell
                        IS the seek typeahead - picking a candidate appends the row
                        above and clears the keyword for the next add */}
                    <tr>
                      <td style={tdStyle}>
                        <AutoComplete
                          aria-label="搜索检查项目"
                          style={{ width: '100%' }}
                          value={seekKw}
                          onSearch={(v) => setSeekKw(v)}
                          onSelect={(value) => {
                            const item = items.find((i) => String(i.id) === value)
                            if (item && !isPicked(item.id)) togglePick(item)
                            setSeekKw('')
                          }}
                          options={seekOptions}
                          filterOption={false}
                          popupMatchSelectWidth={false}
                          notFoundContent={null}
                          placeholder="搜项目名/代码，回车添加"
                        />
                      </td>
                      <td style={tdStyle} />
                      <td style={tdStyle} />
                    </tr>
                  </tbody>
                </table>
                {hasPerm('us:order:create') && (
                  <Button color="primary" variant="dashed" block aria-label="添加项目" icon={<PlusOutlined />} style={{ marginTop: 10 }} onClick={() => setItemDialogOpen(true)}>
                    添加项目
                  </Button>
                )}
                {/* the selection summary docked at the LEFT COLUMN bottom (user
                    ruling 2026-11-26): marginTop auto pins it level with the
                    常用项目 rail bottom, never spanning under the rail */}
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', background: token.colorSuccessBg, borderRadius: 5, padding: '5px 12px', marginTop: 'auto', fontWeight: 600 }}>
                  <span>已选择<span style={{ color: token.colorPrimary, margin: '0 3px' }}>{picked.length}</span>个检查项目</span>
                  <span>合计：¥{pickedTotal.toFixed(2)}</span>
                </div>
              </div>
              <div style={{ flex: 'none', width: 260, borderLeft: `1px solid ${line}`, paddingLeft: 16 }}>
                <div style={{ display: 'flex', alignItems: 'center', gap: 8, marginBottom: 8, fontSize: 12, fontWeight: 700, color: token.colorTextTertiary, letterSpacing: '0.08em' }}>
                  常用项目
                  <span style={{ flex: 1, height: 1, background: line }} />
                </div>
                <div style={{ display: 'flex', flexDirection: 'column', gap: 6, alignItems: 'stretch' }}>
                  {commonItems.map((item) => {
                    const used = isPicked(item.id)
                    return (
                      <span
                        key={item.id}
                        role="button"
                        aria-label={`${item.exam}${used ? '（已选，点击移除）' : ''}`}
                        title={used ? '点击移除' : '点击加入'}
                        style={{
                          display: 'inline-flex', alignItems: 'center', gap: 5, height: 32, padding: '0 11px',
                          fontSize: 16,
                          borderRadius: 7, border: `1px solid ${used ? token.colorPrimary : token.colorPrimaryBorder}`,
                          background: used ? token.colorPrimary : token.colorPrimaryBg,
                          color: used ? token.colorBgContainer : token.colorPrimary,
                          cursor: 'pointer', userSelect: 'none',
                        }}
                        onClick={() => togglePick(item)}
                      >
                        <span style={{ display: used ? 'inline' : 'none', fontWeight: 700 }}>✓</span>
                        <span style={{ flex: 1, minWidth: 0, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{item.exam}</span>
                      </span>
                    )
                  })}
                  {commonItems.length === 0 && (
                    <span style={{ color: token.colorTextTertiary, fontSize: 12 }}>暂无常用项目</span>
                  )}
                </div>
              </div>
            </div>
              </div>
            </div>
          </div>
        </Form>

        {/* the edit foot (us-order-edit-web design D7): the landed cancel/submit
            pair — the same handlers serve the drawer bottom (D9). 恢复原值
            re-runs the prefill (the ONE code path); hint band, audit hint and
            the left stamp all retired — the stamp rides the edit banner,
            ruling 2026-11-30. */}
        <div style={{ display: 'flex', justifyContent: 'flex-end', alignItems: 'center', gap: 10, padding: '9px 14px', borderTop: `1px solid ${line}`, background: headBg }}>
          <span style={{ display: 'flex', gap: 8 }}>
            <Button aria-label="退出修改" onClick={onExit}>退出修改</Button>
            <Button onClick={prefill}>恢复原值</Button>
            <Button type="primary" aria-label="保存修改" loading={saving} onClick={() => void saveAmend()}>
              保存修改
            </Button>
          </span>
        </div>
      </div>

      {/* the 添加项目 dialog - the precision picker (2026-11-24 redesign): the
          search live-filters with no dead 查询 button, rows toggle from the
          antd Checkbox or anywhere on the row itself, picked rows tint and
          common items carry the 常用 chip, the list scrolls under a sticky
          header, and the footer band carries the live 已选/合计 summary (the
          bench-foot chrome). This is the SURFACE's own instance — the create
          path keeps its page-level twin (deliberate duplication, D9 isolation). */}
      <Modal title="添加检查项目" open={itemDialogOpen} onCancel={() => setItemDialogOpen(false)} footer={null} width={760}>
        <div style={{ padding: '14px 16px 12px', display: 'flex', gap: 8 }}>
          <Select
            aria-label="部位条件"
            style={{ width: 150, flex: 'none' }}
            placeholder="检查部位"
            allowClear
            value={dialogBody ?? undefined}
            onChange={(v) => setDialogBody(v ?? null)}
            options={bodyOptions.map((b) => ({ value: b, label: b }))}
          />
          <Input
            aria-label="项目搜索"
            allowClear
            style={{ flex: 1, minWidth: 0 }}
            prefix={<SearchOutlined style={{ color: token.colorTextTertiary }} />}
            placeholder="搜项目名称 / 编码，即时过滤"
            value={itemSearch}
            onChange={(event) => setItemSearch(event.target.value)}
          />
        </div>
        <div style={{ padding: '0 16px', maxHeight: '44vh', overflow: 'auto' }}>
          <table style={{ width: '100%', borderCollapse: 'collapse', tableLayout: 'fixed' }}>
            <thead>
              <tr>
                <th style={{ ...thStyle, width: 38, whiteSpace: 'nowrap', position: 'sticky', top: 0, background: token.colorBgContainer, boxShadow: `inset 0 -1px 0 ${line}` }}></th>
                <th style={{ ...thStyle, whiteSpace: 'nowrap', position: 'sticky', top: 0, background: token.colorBgContainer, boxShadow: `inset 0 -1px 0 ${line}` }}>检查项目</th>
                <th style={{ ...thStyle, width: 150, whiteSpace: 'nowrap', position: 'sticky', top: 0, background: token.colorBgContainer, boxShadow: `inset 0 -1px 0 ${line}` }}>检查部位</th>
                <th style={{ ...thStyle, width: 84, textAlign: 'right', whiteSpace: 'nowrap', position: 'sticky', top: 0, background: token.colorBgContainer, boxShadow: `inset 0 -1px 0 ${line}` }}>单价(元)</th>
              </tr>
            </thead>
            <tbody>
              {dialogItems.map((item) => {
                const used = isPicked(item.id)
                return (
                  <tr
                    key={item.id}
                    onClick={() => togglePick(item)}
                    style={{ background: used ? token.colorPrimaryBg : undefined, cursor: 'pointer' }}
                  >
                    <td style={{ ...tdStyle, padding: '7px 10px' }} onClick={(e) => e.stopPropagation()}>
                      <Checkbox aria-label={`选择 ${item.exam}`} checked={used} onChange={() => togglePick(item)} />
                    </td>
                    <td
                      title={item.exam}
                      style={{ ...tdStyle, padding: '7px 10px', display: 'flex', alignItems: 'center', fontWeight: used ? 600 : undefined, color: used ? token.colorPrimary : undefined }}
                    >
                      <span style={{ flex: 1, minWidth: 0, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{item.exam}</span>
                      {item.isCommon && (
                        <span
                          style={{
                            marginLeft: 6, flex: 'none', fontSize: 11, lineHeight: '16px', padding: '0 6px', borderRadius: 3,
                            background: token.colorPrimaryBg, border: `1px solid ${token.colorPrimaryBorder}`,
                            color: token.colorPrimary, fontWeight: 400, whiteSpace: 'nowrap',
                          }}
                        >
                          常用
                        </span>
                      )}
                    </td>
                    <td title={item.bodyName ?? '—'} style={{ ...tdStyle, padding: '7px 10px', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>{item.bodyName ?? '—'}</td>
                    <td style={{ ...tdStyle, padding: '7px 10px', textAlign: 'right', fontFamily: 'monospace', whiteSpace: 'nowrap' }}>{item.price != null ? item.price.toFixed(2) : '—'}</td>
                  </tr>
                )
              })}
              {dialogItems.length === 0 && (
                <tr><td colSpan={4} style={{ padding: '18px 9px', textAlign: 'center', color: token.colorTextTertiary, fontSize: 13 }}>无匹配检查项目</td></tr>
              )}
            </tbody>
          </table>
        </div>
        <div style={{ margin: '10px 16px 0', padding: '9px 0', borderTop: `1px solid ${line}`, display: 'flex', alignItems: 'center' }}>
          <span style={{ fontSize: 13, fontWeight: 600, display: 'inline-flex', alignItems: 'center' }}>
            <span style={{ color: token.colorPrimary }}>已选 {picked.length} 项</span>
            <span style={{ margin: '0 8px', color: token.colorTextTertiary }}>·</span>
            <span style={{ color: token.colorTextSecondary }}>合计：¥{pickedTotal.toFixed(2)}</span>
          </span>
          <span style={{ marginLeft: 'auto', display: 'flex', gap: 8 }}>
            <Button onClick={() => setItemDialogOpen(false)}>取消</Button>
            <Button type="primary" onClick={() => setItemDialogOpen(false)}>确认添加</Button>
          </span>
        </div>
      </Modal>

      {/* the booking slot dialog (us-booking-slot-picker, the 2026-11-24 redesign):
          the ALWAYS-VISIBLE mini month calendar (D+1 floor, today grayed with the
          即到即检 note, day-level 余量 badges aggregated client-side over the
          per-date read) + the 上午/下午 slot grid with per-slot capacity meters +
          the day summary. 确定 writes the date+slot pair; the trigger × clears.
          The SURFACE's own instance — the create path keeps its page-level twin. */}
      <Modal
        title="选择预约时段"
        open={slotDlgOpen}
        onCancel={() => setSlotDlgOpen(false)}
        width={920}
        styles={{ body: { maxHeight: '70vh', overflowY: 'auto' }, header: { fontSize: 18 } }}
        footer={
          <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'flex-end', gap: 10 }}>
            {/* the exam-room pick (us-order-exam-room-web task 3.2): REQUIRED in the
                dialog footer - 预登记的检查室在预约时选定 (user ruling 2026-11-26);
                确定 gates on slot AND room; clearing the booking never clears the
                room (a per-order decision the walk-in path re-picks anyway) */}
            <span style={{ marginRight: 'auto', display: 'inline-flex', alignItems: 'center', gap: 8 }}>
              <span style={{ fontSize: 15, color: token.colorTextSecondary }}>检查室</span>
              <Select
                aria-label="检查室"
                style={{ width: 200 }}
                placeholder="选择检查室"
                value={roomId ?? undefined}
                onChange={(v) => setRoomId(v)}
                options={stationRooms.map((r) => ({ value: r.id, label: r.name }))}
                notFoundContent={roomsFailed ? '检查室目录加载失败' : '暂无可用检查室'}
              />
            </span>
            <Button onClick={() => setSlotDlgOpen(false)}>取消</Button>
            <Button type="primary" disabled={!dlgSlot || roomId == null} onClick={confirmSlotDialog}>
              确定
            </Button>
          </div>
        }
      >
        <div style={{ display: 'flex', gap: 14, alignItems: 'stretch' }}>
          <div style={{ flex: '0 0 272px', display: 'flex', flexDirection: 'column', border: `1px solid ${token.colorBorderSecondary}`, borderRadius: 8, background: token.colorBgContainer, padding: '10px 10px 8px' }}>
          <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: 6 }}>
            <Button size="small" type="text" aria-label="上一月" icon={<LeftOutlined />} onClick={() => setCalMonth((prev) => prev.subtract(1, 'month'))} />
            <span style={{ fontWeight: 600, fontSize: 16, letterSpacing: '0.05em' }}>{calMonth.format('YYYY 年 MM 月')}</span>
            <Button size="small" type="text" aria-label="下一月" icon={<RightOutlined />} onClick={() => setCalMonth((prev) => prev.add(1, 'month'))} />
          </div>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(7, 1fr)', gap: 2 }}>
            {['一', '二', '三', '四', '五', '六', '日'].map((week) => (
              <span key={week} style={{ fontSize: 14, color: token.colorTextTertiary, textAlign: 'center', paddingBottom: 2 }}>{week}</span>
            ))}
            {Array.from({ length: (calMonth.day() + 6) % 7 }, (_, i) => (
              <span key={`cal-blank-${i}`} />
            ))}
            {Array.from({ length: calMonth.daysInMonth() }, (_, i) => calMonth.date(i + 1)).map((day) => {
              const past = day.isBefore(tomorrow, 'day')
              const today = day.isSame(dayjs(), 'day')
              const selected = day.isSame(dlgDate, 'day')
              const badge = dayBadges[day.format('YYYY-MM-DD')]
              return (
                <button
                  key={day.format('YYYY-MM-DD')}
                  type="button"
                  disabled={past}
                  aria-label={day.format('YYYY-MM-DD')}
                  title={today ? '今天即到即检，不在此预约' : undefined}
                  onClick={() => {
                    setDlgDate(day)
                    setDlgSlot(null)
                  }}
                  style={{
                    height: 44, fontFamily: 'monospace', borderRadius: 6, border: 'none', padding: 0,
                    display: 'flex', flexDirection: 'column', alignItems: 'center', justifyContent: 'center', gap: 1,
                    cursor: past ? 'not-allowed' : 'pointer',
                    background: selected ? token.colorPrimary : 'transparent',
                    color: selected ? token.colorBgContainer : past ? token.colorTextQuaternary : token.colorText,
                    fontWeight: selected || today ? 700 : 400,
                    boxShadow: today && !selected ? `inset 0 0 0 1px ${token.colorPrimaryBorder}` : undefined,
                  }}
                >
                  <span style={{ fontSize: 15 }}>{day.date()}</span>
                  {badge != null && (
                    <span style={{ fontSize: 12, lineHeight: 1, fontWeight: 400, color: selected ? token.colorBgContainer : badge > 0 ? token.colorPrimary : token.colorTextTertiary }}>
                      {badge > 0 ? `余${badge}` : '满'}
                    </span>
                  )}
                </button>
              )
            })}
          </div>
          </div>
          <div style={{ flex: 1, minWidth: 0, paddingRight: 8 }}>
          {dlgGroups ? (
          dlgGroups.map((group) => (
            <div key={group.label} style={{ marginBottom: 12 }}>
              <div style={{ display: 'flex', alignItems: 'baseline', gap: 8, marginBottom: 8 }}>
                <span style={{ fontSize: 16, fontWeight: 700, letterSpacing: '0.12em', padding: '1px 10px', borderRadius: 999, background: group.info ? token.colorInfoBg : token.colorPrimaryBg, color: group.info ? token.colorInfo : token.colorPrimary }}>
                  {group.label}
                </span>
                <span style={{ fontSize: 15.5, color: token.colorTextTertiary, fontFamily: 'monospace', whiteSpace: 'nowrap' }}>
                  {group.list[0].start}–{group.list[group.list.length - 1].end}
                </span>
              </div>
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(4, minmax(0, 1fr))', gap: 8 }}>
                {group.list.map(renderSlotCard)}
              </div>
            </div>
          ))
        ) : (
          <div style={{ fontSize: 16, color: token.colorTextTertiary, textAlign: 'center', padding: '18px 0' }}>时段加载中…</div>
          )}
          </div>
        </div>
      </Modal>
    </>
  )
}

/** The 88px-right-label + flexing-control row, WITHOUT the grid cell - the
 *  unit every Field cell wraps and the booking/pregnancy stack composes
 *  directly (user ruling 2026-11-26 round 2). */
function FieldRow({ label, required, children }: {
  label: string
  required?: boolean
  children: React.ReactNode
}) {
  const { token } = theme.useToken()
  return (
    <div style={{ display: 'flex', alignItems: 'center', minWidth: 0 }}>
      <span style={{ flex: '0 0 88px', width: 88, color: token.colorTextSecondary, textAlign: 'right', paddingRight: 8, whiteSpace: 'nowrap' }}>
        {required && <i style={{ color: token.colorError, fontStyle: 'normal' }}>* </i>}
        {label}
      </span>
      <div style={{ flex: 1, minWidth: 0 }}>{children}</div>
    </div>
  )
}

/** The prototype's `field` row wrapped in the RESPONSIVE grid cell (xl 三列 /
 *  md 两列 / xs 单列 - the prototype's own 1180px media collapse, antd-native):
 *  a FieldRow inside the cell. Compound placements (the booking/pregnancy
 *  stack, the diagnosis band) compose FieldRow inside their own Col. */
function Field({ label, required, children }: {
  label: string
  required?: boolean
  children: React.ReactNode
}) {
  return (
    <Col xs={24} md={12} xl={8}>
      <FieldRow label={label} required={required}>{children}</FieldRow>
    </Col>
  )
}
