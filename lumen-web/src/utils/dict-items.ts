import { fetchDictItemsMap } from '@/api/dicts';
import type { DictItem } from '@/api/types';
import type { UsOrderStatus } from '@/api/us-orders';

/**
 * Session-cached dict-item resolver (role-type-dict-web tasks 1.2; the
 * `password-cipher.ts` shape - module-level cache, one wire call per catalog
 * per session). The FIRST consumer is the roles console's 类型 column +
 * drawer Select. Failed lookups are NOT cached - the next call retries the
 * wire (a transient backend error must not poison the session); successes
 * cache the promise so concurrent callers dedupe.
 *
 * ANCHOR DISCIPLINE (dict-lookup-by-id ruling 2026-11-19): every consumer looks
 * up by the catalog ID (`dictItemsById` - the id never moves; the operator may
 * rename a catalog freely). The by-name helpers are retired (dict-batch-map-web).
 */
const ITEMS_CACHE = new Map<string, Promise<DictItem[]>>();

/** The 「编号类型」 catalog id - number-rule-type-dict seed V44 (id-anchored). */
export const NUMBER_TYPE_DICT_ID = 1028;

/** The 「编号格式」 (stamp pattern) catalog id - number-rule-format-dict seed V43/V45. */
export const NUMBER_STAMP_FORMAT_DICT_ID = 1029;

/**
 * The modality catalog id - dict 1024 「设备类型」, the SINGLE modality catalog
 * since the V27 unification (「检查类型」 1021 retired). ID-ANCHORED per the
 * dict-lookup-by-id ruling 2026-11-19 (the id never moves; the operator may rename
 * the catalog freely) - the setting pages resolve their 检查类型/设备类型 vocabulary
 * through `dictItemsById(MODALITY_DICT_ID)`, never by name
 * (modality-dict-id-anchor-web).
 */
export const MODALITY_DICT_ID = 1024;

/**
 * The 标记颜色 catalog id - the tag-color-dict-driven seed (catalogue code
 * `tagColor`). ID-ANCHORED per the dict-lookup-by-id ruling 2026-11-19; dict
 * `value` is the stored tag-color token and `tag` carries its display label.
 */
export const TAG_COLOR_DICT_ID = 1038;

/**
 * The endo pathology result catalog ids - the pathology-token-dict-driven seed.
 * The dict `value` is the stored pathology token; `tag` carries its display
 * label. HP evolves separately from the shared infection-screen vocabulary.
 */
export const HP_RESULT_DICT_ID = 1039;
export const SCREEN_RESULT_DICT_ID = 1040;

/**
 * The 「性别」 catalog id - the V6 dict seed (stable rcp ca_id anchor). The stored
 * token is the dict detail's numeric `code` (data-spec ruling: gender 100401 男);
 * consumers render labels through `resolveDictLabel` with the raw-code fallback.
 */
export const GENDER_DICT_ID = 1004;

/**
 * The 「证件类型」 catalog id - the V6 dict seed (stable rcp ca_id anchor). The
 * order/archive column is a string, so the stored token is the dict `value`
 * text itself (the modality catalogs' value-keyed shape).
 */
export const ID_TYPE_DICT_ID = 1006;

/**
 * The female dict detail code - 100402 女 (the V6 seed; the data spec pins the
 * code as the stored token, e.g. gender 100401 男). Gender-conditioned UI (the
 * US 妊娠 cell) branches on this code, never on a hard-coded legacy 0/1/2.
 */
export const GENDER_FEMALE_CODE = 100402;

/**
 * The 「患者来源」 catalog id - user ruling 2026-11-24 (us-vocab-dict-catalogs
 * seed V52, reusing the dissolved 诊室类型 band slot V27 retired unseeded). The
 * stored token is the dict `value` text (the string patient_source column keeps
 * the dict text - the modality catalogs' value-keyed shape).
 */
export const PATIENT_SOURCE_DICT_ID = 1023;

/**
 * The 「妊娠状态」 catalog id - user ruling 2026-11-24 (us-vocab-dict-catalogs
 * seed V52, reusing the mislabeled rcp ORG_TYPE slot V6 excluded). The stored
 * token is the dict `value` text (ext.pregnancy_status - value-keyed).
 */
export const PREGNANCY_STATUS_DICT_ID = 1002;

/** The 「职称」 catalog id - the V6 seed (users profile 职称 select). */
export const USER_TITLE_DICT_ID = 1005;

/** The 「角色类型」 catalog id - the V23 seed (roles console 类型 vocabulary). */
export const ROLE_TYPE_DICT_ID = 1020;

/** The 「审核权限」 catalog id - the V26 seed (users profile 审核权限 select). */
export const REP_AUDIT_DICT_ID = 1022;

/** The 「设备状态」 catalog id - the V27 seed (device archive status vocabulary). */
export const DEVICE_STATUS_DICT_ID = 1025;

/** The 「归属类型」 catalog id - the V27 seed (device archive ownership vocabulary). */
export const DEVICE_OWNER_DICT_ID = 1026;

/** The 「审计日志类型」 catalog id - the V25 seed (audit-log 类别 filter/column). */
export const AUDIT_LOG_TYPE_DICT_ID = 1030;

let BATCH_CACHE: Promise<Map<number, DictItem[]>> | null = null;

function batchMapPromise(): Promise<Map<number, DictItem[]>> {
  if (BATCH_CACHE) return BATCH_CACHE;
  BATCH_CACHE = fetchDictItemsMap()
    .then((raw) => {
      const map = new Map<number, DictItem[]>();
      for (const [id, items] of Object.entries(raw)) {
        map.set(Number(id), items ?? []);
      }
      return map;
    })
    .catch((error: unknown) => {
      BATCH_CACHE = null;
      throw error;
    });
  return BATCH_CACHE;
}

/** The numeric-keyed map for the session batch (the hook's direct handle). */
export function dictItemsAll(): Promise<Map<number, DictItem[]>> {
  return batchMapPromise();
}

/**
 * The catalog's enabled items by ID - the id-anchored resolver, re-routed onto
 * the session batch (one wire call per session total; signature + semantics
 * unchanged: dedupes concurrent calls, survives route remounts).
 */
export function dictItemsById(catalogId: number): Promise<DictItem[]> {
  return batchMapPromise().then((map) => map.get(catalogId) ?? []);
}

/**
 * Drops every cached catalog (the `password-cipher.invalidateKeyCache` shape -
 * one self-heal step for the caller). Production never calls it; unit tests do,
 * so a suite's mocked lookups cannot leak into the next suite's session cache.
 */
export function invalidateDictItemsCache(): void {
  ITEMS_CACHE.clear();
  BATCH_CACHE = null;
}

/**
 * The display label for a stored code: the dict `value` matched by `code`,
 * falling back to the RAW number when the dictionary lacks the entry or never
 * loaded (coordination D4 - the page never renders a blank cell).
 */
export function resolveDictLabel(items: DictItem[], code: number): string {
  const match = items.find((item) => item.code === code);
  return match?.value ?? String(code);
}

/**
 * The display label for a stored VALUE-keyed token: the modality catalogs
 * (设备类型/检查类型, org-device-room ruling 2026-11-12) make the dict `value`
 * itself the machine token ('CT'/'DR' - business matching joins on it), so the
 * stored row text matches `item.value` rather than the numeric admin `code`.
 * Falls back to the RAW token when the dictionary lacks the entry or never
 * loaded (same never-a-blank-cell rule as `resolveDictLabel`).
 */
export function resolveDictLabelByValue(items: DictItem[], value: string): string {
  const match = items.find((item) => item.value === value);
  return match?.value ?? value;
}

/**
 * The 「登记单状态」 catalog id - the V55 seed (registration-order-status-dict-sev;
 * user ruling 2026-11-26). ID-ANCHORED per the dict-lookup-by-id ruling 2026-11-19
 * (the id never moves; the operator may rename the catalog freely). LABEL-ONLY
 * vocabulary: the stored/wire status token stays the backend enum name; the dict
 * supplies the desk's chip/state-tag labels through the code bridge below.
 */
export const US_ORDER_STATUS_DICT_ID = 1031;

/**
 * The enum-name ↔ dict-code bridge (the recorded cross-stack contract in
 * openspec/coordination/registration-order-status-dict.md): code = the
 * catalog-id-prefixed family 103101-103106 (catalId*100 + seq — the 100401 性别
 * anchor shape, the user's 2026-11-26 correction superseding the draft's bare 1-6),
 * `fallback` = the 中文 label rendered when the dict item is missing/disabled or
 * the fetch failed (the desk meter must survive a dict outage - the coordination
 * doc's deliberate deviation from the form vocabularies' empty-options degrade).
 * CONTRACT, not a vocabulary option set (the Dict-Resolved Vocabularies carve-out
 * in the delta spec).
 */
export const US_ORDER_STATUS_BRIDGE: Record<
  UsOrderStatus,
  { code: number; fallback: string }
> = {
  REGISTERED: { code: 103101, fallback: '已登记' },
  IN_EXAM: { code: 103102, fallback: '检查中' },
  IN_DIAGNOSIS: { code: 103103, fallback: '诊断中' },
  COMPLETED: { code: 103104, fallback: '已完成' },
  PRINTED: { code: 103105, fallback: '已打印' },
  CANCELLED: { code: 103106, fallback: '已取消' },
};

/** One resolved status-label row: the enum token, its bridge code, the rendered label
 * and the DB-configured color token (`tag`, null when unconfigured/fallback). */
export interface UsOrderStatusLabel {
  status: UsOrderStatus;
  code: number;
  label: string;
  /** The dict-`tag` color token as configured in 字典管理 (e.g. 'blue'/'amber'); the
   * page maps it through the design-token hue map. Null = no tag / bridge fallback. */
  hue: string | null;
  /** True when the label came off the wire (dict value); false = bridge fallback. */
  fromDict: boolean;
}

/**
 * The six statuses in bridge-code order with their FALLBACK labels - the desk
 * meter's degradation floor (never blocks, never blanks).
 */
export function usOrderStatusFallbackLabels(): UsOrderStatusLabel[] {
  return (Object.keys(US_ORDER_STATUS_BRIDGE) as UsOrderStatus[]).map((status) => ({
    status,
    code: US_ORDER_STATUS_BRIDGE[status].code,
    label: US_ORDER_STATUS_BRIDGE[status].fallback,
    hue: null,
    fromDict: false,
  }));
}

/**
 * The status labels resolved through the id-anchored lookup (session-cached by
 * `dictItemsById`): the statuses whose dict items are enabled render the dict
 * `value` IN DICT ORDER (the backend returns items sort-ordered - the chip order
 * follows it), any status whose item is missing/disabled falls back to the bridge
 * label appended in code order, and the six statuses ALWAYS render (the meter is
 * never blank). Throws when the dict fetch fails - the PAGE owns the one error
 * message + the `usOrderStatusFallbackLabels` degradation (this resolver never
 * swallows: a swallowed failure would silently mask the backend, ruling 2026-11-05).
 */
export async function usOrderStatusLabels(): Promise<UsOrderStatusLabel[]> {
  const items = await dictItemsById(US_ORDER_STATUS_DICT_ID);
  const codeToStatus = new Map<number, UsOrderStatus>(
    (Object.keys(US_ORDER_STATUS_BRIDGE) as UsOrderStatus[]).map((status) => [
      US_ORDER_STATUS_BRIDGE[status].code,
      status,
    ]),
  );
  const resolved: UsOrderStatusLabel[] = [];
  const seen = new Set<UsOrderStatus>();
  for (const item of items) {
    const status = item.code != null ? codeToStatus.get(item.code) : undefined;
    if (!status) continue;
    seen.add(status);
    resolved.push({
      status,
      code: US_ORDER_STATUS_BRIDGE[status].code,
      label: item.value ?? US_ORDER_STATUS_BRIDGE[status].fallback,
      hue: item.tag || null,
      fromDict: item.value != null,
    });
  }
  // the uncovered statuses ride the bridge floor, in code order after the dict block
  for (const label of usOrderStatusFallbackLabels()) {
    if (!seen.has(label.status)) resolved.push(label);
  }
  return resolved;
}

/**
 * The per-modality report-status catalog ids (报告状态 - us-report-status-dict
 * seeds V59; user ruling 2026-12-02 with the ids assigned). ID-ANCHORED per the
 * dict-lookup-by-id ruling. LABEL-ONLY vocabulary: the stored/wire status token
 * stays the backend enum name; the catalog is the diagnostic surface's chip
 * label/color authority. 1032 超声报告状态 is the LIVE /us/worklist vocabulary;
 * 1033 内镜 / 1034 放射 seed the two-level audit chain (RCP RayReportStatusEnum
 * shape, 含已拒绝) whose audit rows are DORMANT until the report-audit workflow
 * lands - no page consumes those two catalogs yet.
 */
export const US_REPORT_STATUS_DICT_ID = 1032;
export const ENDO_REPORT_STATUS_DICT_ID = 1033;
export const RADIOLOGY_REPORT_STATUS_DICT_ID = 1034;

/**
 * One report-status chip: the bridge code (catalId*100 + seq - the 103101 anchor
 * family), the fallback label rendered when the dict item is missing/disabled or
 * the fetch failed, and the machine tokens the chip COVERS. The MERGED chip
 * 待诊断 owns {REGISTERED, IN_EXAM} (the report has not started under either -
 * the EIS US worklist semantics, coordination
 * us-report-status-dict.md); every other chip is 1:1, and a DORMANT row (no
 * producing kernel machine state yet - the audit chain) carries an EMPTY token
 * set so it can never be toggled or matched.
 */
export interface ReportStatusChip {
  code: number;
  fallback: string;
  tokens: UsOrderStatus[];
}

/**
 * The catalog-id ↔ chips bridge (the recorded cross-stack contract in
 * openspec/coordination/us-report-status-dict.md). The chip order = the seed
 * `sort` order. 1033 uses the one-level live bridge; 1034's audit-chain rows ride empty
 * token sets until the report-audit workflow activates them.
 */
export const REPORT_STATUS_BRIDGES: Record<number, ReportStatusChip[]> = {
  [US_REPORT_STATUS_DICT_ID]: [
    { code: 103201, fallback: '待诊断', tokens: ['REGISTERED', 'IN_EXAM'] },
    { code: 103202, fallback: '诊断中', tokens: ['IN_DIAGNOSIS'] },
    { code: 103203, fallback: '已诊断', tokens: ['COMPLETED'] },
    { code: 103204, fallback: '已打印', tokens: ['PRINTED'] },
    { code: 103205, fallback: '已取消', tokens: ['CANCELLED'] },
  ],
  [ENDO_REPORT_STATUS_DICT_ID]: [
    { code: 103301, fallback: '待诊断', tokens: ['REGISTERED', 'IN_EXAM'] },
    { code: 103302, fallback: '诊断中', tokens: ['IN_DIAGNOSIS'] },
    { code: 103306, fallback: '已审核', tokens: ['COMPLETED'] },
    { code: 103307, fallback: '已打印', tokens: ['PRINTED'] },
    { code: 103309, fallback: '已取消', tokens: ['CANCELLED'] },
  ],
  [RADIOLOGY_REPORT_STATUS_DICT_ID]: [
    { code: 103401, fallback: '待诊断', tokens: ['REGISTERED'] },
    { code: 103402, fallback: '诊断中', tokens: ['IN_DIAGNOSIS'] },
    { code: 103403, fallback: '待初审', tokens: [] },
    { code: 103404, fallback: '待终审', tokens: [] },
    { code: 103405, fallback: '审核中', tokens: [] },
    { code: 103406, fallback: '已审核', tokens: [] },
    { code: 103407, fallback: '已打印', tokens: ['PRINTED'] },
    { code: 103408, fallback: '已拒绝', tokens: [] },
  ],
};

/** One resolved report-status chip row: the bridge code, the rendered label,
 * the DB-configured color token and the covered machine tokens. */
export interface ReportStatusLabel {
  code: number;
  label: string;
  /** The dict-`tag` color token as configured in 字典管理. Null = no tag /
   * bridge fallback. */
  hue: string | null;
  /** True when the label came off the wire (dict value); false = fallback. */
  fromDict: boolean;
  tokens: UsOrderStatus[];
}

/**
 * The chips in bridge-code order with their FALLBACK labels - the diagnostic
 * meter's degradation floor (never blocks, never blanks). Unknown catalog ids
 * degrade to the empty list (the D2 never-break-a-page stance).
 */
export function reportStatusFallbackLabels(catalogId: number): ReportStatusLabel[] {
  const chips = REPORT_STATUS_BRIDGES[catalogId] ?? [];
  return chips.map((chip) => ({
    code: chip.code,
    label: chip.fallback,
    hue: null,
    fromDict: false,
    tokens: [...chip.tokens],
  }));
}

/**
 * The report-status chips resolved through the id-anchored lookup
 * (session-cached by `dictItemsById`): chips whose dict items are enabled
 * render the dict `value` IN DICT ORDER (the chip order follows the seed
 * sort), any chip whose item is missing/disabled falls back to the bridge
 * label appended in code order, and the catalog's chips ALWAYS render (the
 * meter is never blank). Throws when the dict fetch fails - the PAGE owns the
 * one error message + the fallback degradation (this resolver never swallows:
 * a swallowed failure would silently mask the backend, ruling 2026-11-05).
 */
export async function reportStatusLabels(catalogId: number): Promise<ReportStatusLabel[]> {
  const chips = REPORT_STATUS_BRIDGES[catalogId] ?? [];
  const items = await dictItemsById(catalogId);
  const codeToChip = new Map(chips.map((chip) => [chip.code, chip]));
  const resolved: ReportStatusLabel[] = [];
  const seen = new Set<number>();
  for (const item of items) {
    const chip = item.code != null ? codeToChip.get(item.code) : undefined;
    if (!chip) continue;
    seen.add(chip.code);
    resolved.push({
      code: chip.code,
      label: item.value ?? chip.fallback,
      hue: item.tag || null,
      fromDict: item.value != null,
      tokens: [...chip.tokens],
    });
  }
  // the uncovered chips ride the bridge floor, in code order after the dict block
  for (const chip of chips) {
    if (!seen.has(chip.code)) {
      resolved.push({
        code: chip.code,
        label: chip.fallback,
        hue: null,
        fromDict: false,
        tokens: [...chip.tokens],
      });
    }
  }
  return resolved;
}

/**
 * The machine-token → chip index for row rendering: each machine token resolves
 * to the FIRST chip covering it (the merged chip answers for BOTH its tokens).
 * Tokens no live chip covers (the dormant audit rows' absence) are simply
 * absent - the caller renders the raw token (never a blank cell).
 */
export function reportStatusChipIndex(
  labels: ReportStatusLabel[],
): Map<UsOrderStatus, ReportStatusLabel> {
  const index = new Map<UsOrderStatus, ReportStatusLabel>();
  for (const label of labels) {
    for (const token of label.tokens) {
      if (!index.has(token)) index.set(token, label);
    }
  }
  return index;
}

/**
 * The endo pathology dialog's tri-state screening catalog ids (V78 seeds; user
 * ruling 2026-12-30 — the options ride dict data EIS-style). LABEL-ONLY
 * vocabulary per the V55/1031 stance: the stored token stays the backend enum
 * name; the bridge below is the code contract. 1036 serves the four infection
 * screens (one shared vocabulary), 1037 serves HP (未做 ≠ the screens' 未查).
 */
export const PATHOLOGY_SCREEN_DICT_ID = 1036;
export const PATHOLOGY_HP_DICT_ID = 1037;

/** enum token → dict detail code (catalId*100 + seq, the V55 anchor family). */
export const PATHOLOGY_SCREEN_BRIDGE: Record<string, number> = {
  NEGATIVE: 103601,
  POSITIVE: 103602,
  NOT_CHECKED: 103603,
};
export const PATHOLOGY_HP_BRIDGE: Record<string, number> = {
  NEGATIVE: 103701,
  POSITIVE: 103702,
  NOT_TESTED: 103703,
};

/**
 * The dict-driven form options (the form-vocabularies' empty-options degrade —
 * a failed/empty fetch renders NO options, no fallback floor): the enabled
 * items IN WIRE (sort) ORDER, each mapped to its enum token through the
 * code bridge; items whose code no bridge token claims are skipped.
 */
export function dictEnumOptions(
  items: DictItem[],
  bridge: Record<string, number>,
): { value: string; label: string }[] {
  const codeToToken = new Map<number, string>(
    Object.entries(bridge).map(([token, code]) => [code, token]),
  );
  const options: { value: string; label: string }[] = [];
  for (const item of items) {
    const token = item.code != null ? codeToToken.get(item.code) : undefined;
    if (token) options.push({ value: token, label: item.value ?? token });
  }
  return options;
}
