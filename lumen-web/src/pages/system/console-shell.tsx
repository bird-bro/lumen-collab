import {
  ArrowRightOutlined,
  CloseCircleOutlined,
  DeleteOutlined,
  DownloadOutlined,
  EditOutlined,
  EllipsisOutlined,
  EyeOutlined,
  FileTextOutlined,
  LockOutlined,
  PlusOutlined,
  ReloadOutlined,
  CloseCircleFilled,
  ExclamationCircleFilled,
  InfoCircleFilled,
  SafetyCertificateOutlined,
  SearchOutlined,
  StarOutlined,
} from '@ant-design/icons'
import { Button, Pagination, Space, Spin, Table, Tooltip, Typography, theme } from 'antd'
import type { TableColumnsType, TableProps } from 'antd'
import type { FormInstance } from 'antd'
import { Children, type CSSProperties, type ReactNode } from 'react'

/**
 * Shared console page chrome (batch 6a of web-foundation-auth-console, tasks
 * 6.1-6.3; brief § 页面公共规范 - the three pages must present one OPS pattern).
 *
 * Visual ground truth: the user-confirmed prototypes
 * `openspec/changes/web-foundation-auth-console/prototype/console-shell.html`
 * (users table page: `.main > .panel` > `.search` + `.tbl` + `.pager`) and
 * `prototype/org-deps.html` (dept page: `.work` = `.tree-panel` aside +
 * `.list-panel`). Every block below maps onto one of those selectors.
 *
 * Hex discipline (`specs/web-design-system` § OPS Palette Tokens): no color
 * literal appears in this file - every value reads the AntD token pipeline via
 * `theme.useToken()`; the header tint stays on component tokens while the row
 * chrome (OPS-parity zebra + 15%-primary ruling, 2026-11-09) lives in
 * basic-layout.css via the `--lumen-row-*` vars registered in BasicLayout.
 * Table component tokens in `src/theme/tokens.ts` (brief: 不动).
 */

/** Fixed left console rail width. */
export const CONSOLE_ASIDE_WIDTH = 360

/** Prototype `.pager{height:60px}` (rev.6: pagination centered, 60px row).
 * Tightened 60 -> 48 (user ruling 2026-12-02, the dicts master-detail pager
 * pair: the size-changer-less left bar read short next to the select-bearing
 * right bar at 60 - one tighter shared row height; sits level with the 52px
 * tool row). */
const PAGER_HEIGHT = 48

/** OPS `.hpage-card` surface (user ruling 2026-11-09): white, radius 6, soft
 * shadow - the query row, the table and the pager each sit on it as an
 * independent panel over the gray page background. */
const cardSurface = (token: ReturnType<typeof theme.useToken>['token']) =>
  ({
    background: token.colorBgContainer,
    borderRadius: 6,
    boxShadow: '0 4px 8px rgba(50, 50, 50, 0.15)',
  }) as const

/**
 * Transparent page container (OPS `.hpage-*` pattern, user ruling 2026-11-09):
 * the query card, the table card and the pager card are independent panels
 * floating on the gray Layout.Content background - `ConsolePage` owns NO
 * surface of its own, just the 6px rhythm between them. Card-bearing asides
 * (orgs hospital profile / deps org tree) and the menus tree page keep the
 * single-card `ConsolePanel` instead.
 */
export function ConsolePage({ children }: { children: ReactNode }) {
  return (
    <section
      style={{
        height: '100%',
        flex: 1,
        minWidth: 0,
        background: 'transparent',
        display: 'flex',
        flexDirection: 'column',
        gap: 6,
      }}
    >
      {children}
    </section>
  )
}

/**
 * OPS compact content card (prototype `.panel`): a bordered white card with a
 * hairline shadow and NO title block - brief 「无页头标题块;内容区直接
 * 工具行 → 表格 → 分页」. Still the chrome for card-bearing asides and the
 * menus tree page; standard list pages use `ConsolePage` above.
 */
export function ConsolePanel({ children }: { children: ReactNode }) {
  const { token } = theme.useToken()
  return (
    <section
      style={{
        height: '100%',
        flex: 1,
        minWidth: 0,
        background: token.colorBgContainer,
        border: `1px solid ${token.colorSplit}`,
        borderRadius: token.borderRadiusLG,
        boxShadow: '0 1px 2px rgba(15, 53, 106, 0.04)',
        overflow: 'hidden',
        display: 'flex',
        flexDirection: 'column',
        // The dicts 6px rhythm inside single-card hosts too (user ruling
        // 2026-12-02: 查询行↔列表↔分页 gaps on EVERY page - number-rule and
        // friends stacked flush). Single-child aside hosts are unaffected.
        gap: 6,
      }}
    >
      {children}
    </section>
  )
}

/**
 * Two-zone work area: the fixed
 * 360px console aside + the flexible right panel with a compact 6px gap.
 */
export function ConsoleWorkArea({ aside, children }: { aside: ReactNode; children: ReactNode }) {
  return (
    <div style={{ display: 'flex', gap: 6, alignItems: 'stretch', height: '100%' }}>
      <div style={{ flex: `0 0 ${CONSOLE_ASIDE_WIDTH}px`, width: CONSOLE_ASIDE_WIDTH }}>
        {aside}
      </div>
      <div style={{ flex: 1, minWidth: 0 }}>{children}</div>
    </div>
  )
}

/**
 * Tool row (console-shell.html `.search`, org-deps.html `.tool-row`): query
 * controls LEFT, the primary add action RIGHT (`.push{margin-left:auto}`).
 * Its own white card on the cardSurface chrome - query panel and table panel
 * read as two independent cards (user ruling 2026-11-09, superseding the
 * transparent-search take: the OPS reference carries a background here too).
 */
export function ConsoleToolRow({ children, trailing }: { children?: ReactNode; trailing?: ReactNode }) {
  const { token } = theme.useToken()
  const hasChildren = Children.count(children) > 0

  return (
    <div
      style={{
        display: 'flex',
        justifyContent: hasChildren ? 'space-between' : 'flex-end',
        alignItems: 'center',
        gap: 12,
        flexWrap: 'wrap',
        // The query row never donates height to an overflowing table (user
        // ruling 2026-12-02: tool row and pager hold their 48px rows).
        flexShrink: 0,
        ...cardSurface(token),
        // 48px query row (user ruling 2026-12-02: one uniform row height with
        // the pager - 8px padding around the 32px middle controls), was 10/52.
        padding: 8,
      }}
    >
      {hasChildren && (
        <Space wrap size={12} style={{ flex: 1, minWidth: 0 }}>
          {children}
        </Space>
      )}
      <Space wrap size={12}>
        {trailing}
      </Space>
    </div>
  )
}

/** Primary add button: PlusOutlined + text (the AntD equivalent of the prototype's CirclePlus + 文字). */
export function ConsoleAddButton({
  label,
  disabled,
  onClick,
}: {
  label: string
  disabled?: boolean
  onClick: () => void
}) {
  return (
    <Button type="primary" icon={<PlusOutlined />} disabled={disabled} onClick={onClick}>
      {label}
    </Button>
  )
}

/** Query button carrying the search glyph (prototype `.btn` + magnifier). */
export function ConsoleQueryButton({
  label = '查询',
  disabled,
  onClick,
}: {
  label?: string
  disabled?: boolean
  onClick: () => void
}) {
  return (
    <Button icon={<SearchOutlined />} disabled={disabled} onClick={onClick}>
      {label}
    </Button>
  )
}

/** The icon verbs the 6a pages use; each maps to one prototype `.act` glyph. */
const ACTION_ICONS = {
  edit: EditOutlined,
  remove: DeleteOutlined,
  /** 重置密码 - the closed-padlock glyph (user ruling 2026-11-09: the former
   * key glyph read as a magnifier at 14px and collided with the query button). */
  key: LockOutlined,
  /** 菜单授权 - the shield-with-check glyph, the AntD-ecosystem standard for
   * grant/permission verbs (user ruling 2026-11-09: the former key glyph -
   * ported from the 随访 role page's `<Key />` - was indistinguishable from
   * `SearchOutlined` at 14px; the apartment tree glyph had already been ruled
   * out as "org structure", not "grant"). `key` (重置密码) shares neither
   * glyph now but stays a separate verb - the two never co-occupy one table. */
  assign: SafetyCertificateOutlined,
  /** 设为默认 - the star reads as the canonical/default marker. */
  star: StarOutlined,
  /** 新建子目录 - a plain plus (user ruling 2026-11-20 follow-up: the
   * folder-add glyph's folder+plus detail muddies at 14px beside the pencil
   * and trash — the bare plus keeps the tree's [+] [✎] [🗑] trio legible;
   * lineage: the borrowed star read as 设为默认 2026-11-18, ex-FolderAddOutlined). */
  folderAdd: PlusOutlined,
  /** 取消单据类动词（取消登记/取消预约）- the ×-in-circle glyph (user ruling
   * 2026-11-26: the former trash `remove` read as physical deletion, but a
   * cancel is a STATE TRANSITION - the order stays for audit and lands in the
   * 已取消 status; the ×-circle is the ecosystem's cancel verb and mirrors the
   * landed status). NOT shared with 删除 verbs - those keep `remove`. */
  cancel: CloseCircleOutlined,
  /** 诊断/进入工作台类动词 (us-worklist-web) - the arrow-right glyph reads as
   * "go into": the US worklist row's 诊断 action navigates into the diagnosis
   * workbench. Declared per the ConsoleAction invariant (non-edit verbs
   * explicitly declare their icon - `edit` stays the only default). */
  enter: ArrowRightOutlined,
  /** ── us-worklist-ops-columns-web W2 (the US worklist ops column mirrors the
   * RCP diagnose grammar - the common-operator-wrap: two visible icon buttons
   * + a More popover hosting the collapsed actions; user rulings 2026-12-02).
   * Every new verb declares its icon explicitly (the invariant - `enter` was
   * added the same way); ADDITIVE keys only, `enter` stays for its verbs. */
  /** 诊断 - the report-document glyph: the RCP report-doc mirror (user ruling
   * 2026-12-02 superseding the enter arrow for THIS verb; `enter` keeps its
   * other navigation verbs). */
  report: FileTextOutlined,
  /** 影像 - the eye reads as "view" (the 影像调阅 hint verb until the 影像
   * 集成 proposal lands). */
  image: EyeOutlined,
  /** 更多 - the ellipsis trigger hosting the collapsed-actions popover (the
   * RCP More trigger's mirror). */
  more: EllipsisOutlined,
  /** 申请单 - the same doc glyph as `report`: the tooltip disambiguates (RCP's
   * own grammar reuses the family for its collapsed 查看申请单). */
  applyForm: FileTextOutlined,
  /** 下载影像 - the down-into-tray download glyph. */
  download: DownloadOutlined,
} as const

/**
 * Icon-only operation button (prototype `.act` / `.act.danger`: the cell shows
 * the glyph alone, the Chinese verb lives in the Tooltip). The verb is handed
 * to Tooltip + aria-label so it stays visible on hover and announceable while
 * no text renders - the test asserts the button carries no text node of its own.
 */
export function ConsoleAction({
  label,
  icon = 'edit',
  danger,
  neutral,
  disabled,
  onClick,
}: {
  label: string
  icon?: keyof typeof ACTION_ICONS
  danger?: boolean
  /** Neutral glyph (user picks 2026-12-01): the confirm-gated verbs that are
   * state transitions — 取消's ×-circle — render tertiary gray, NOT the danger
   * red (red stays reserved for the clinical-alarm semantics; 删除 keeps
   * `danger`). The tooltip STAYS (follow-up same day: "取消登记需要和修改登记单
   * 一样有鼠标悬停提示") — 取消's confirm is a centered MODAL, not a
   * trigger-anchored popover, so the tooltip covers nothing. */
  neutral?: boolean
  disabled?: boolean
  onClick: () => void
}) {
  // The styled AntD Tooltip replaces the browser's unstyled (and small)
  // native `title` hint. The aria-label keeps the verb announceable.
  //
  // Glyph color (user feedback 2026-11-05): the verb icon carries the action
  // primary - the same blue as the primary buttons' background - instead of
  // the plain text black; `danger` verbs keep AntD's danger red.
  //
  // DANGER VERBS SKIP THE TOOLTIP (user ruling 2026-12-01): the danger family is
  // exactly the 删除 actions, and their Popconfirm anchors on the same trigger -
  // on hover-then-click it covers the popover's 删除 choice. The neutral 取消
  // keeps its tooltip (its confirm rides a modal, not the trigger). The
  // aria-label keeps the verb announceable either way.
  const { token } = theme.useToken()
  const Icon = ACTION_ICONS[icon]
  const button = (
    <Button
      type="text"
      size="small"
      danger={danger}
      disabled={disabled}
      aria-label={label}
      icon={<Icon style={neutral ? { color: token.colorTextTertiary } : danger ? undefined : { color: token.colorPrimary }} />}
      onClick={onClick}
    />
  )
  if (danger) {
    return button
  }
  return (
    <Tooltip
      title={label}
      styles={{
        body: {
          fontSize: token.fontSize,
          lineHeight: token.lineHeight,
        },
      }}
    >
      {button}
    </Tooltip>
  )
}

/** The operation column: a page composes its icon-only verbs for one row. */
export interface ConsoleActionColumn<RowType> {
  width?: number
  render: (row: RowType) => ReactNode
}

/**
 * Console table (prototype `.tbl`): the 操作 header carries the small refresh
 * glyph pinned to the cell's right edge - the label itself stays centered with
 * the other headers (user request 2026-11-05: refresh sits right of the 操作
 * header). Its cells hold icon-only actions, and omitting `actions` renders a
 * purely read-only table - no 操作 header at all. Pagination is NOT owned
 * here: pages render `ConsolePagination` beneath. Zebra/header colors come
 * from the existing Table component tokens.
 */
export function ConsoleTable<RowType extends object>({
  rowKey,
  columns,
  dataSource,
  loading,
  actions,
  onRefresh,
  onRow,
  selectedRowKey,
  expandable,
  scrollX,
}: {
  rowKey: (row: RowType) => number | string
  columns: TableColumnsType<RowType>
  dataSource: RowType[]
  loading?: boolean
  actions?: ConsoleActionColumn<RowType>
  onRefresh?: () => void
  onRow?: (row: RowType) => React.HTMLAttributes<HTMLTableRowElement>
  /** OPS dict-page `highlight-current-row` (2026-11-05): the row matching this
   * key gets the `lumen-console-row-current` chrome (basic-layout.css) - the
   * master-side selection marker on master-detail pages. */
  selectedRowKey?: number | string | null
  /** AntD tree-table passthrough (exam-body tree ruling 2026-11-16): rows with
   * a `children` field render as tree rows; the page owns the expansion state.
   * Undefined keeps the flat behavior - every existing page is unaffected. */
  expandable?: TableProps<RowType>['expandable']
  /** Fill-mode total width (px, the sum of EVERY column's width incl. the
   * action column). The card clips its height and the table scrolls INSIDE it -
   * the pager below keeps its 48px, and narrow viewports get a horizontal
   * scrollbar instead of compressed wrapping columns (user ruling 2026-12-02,
   * the logs/users audit). Undefined keeps the grow-with-content card. */
  scrollX?: number
}) {
  const { token } = theme.useToken()
  const actionColumns: TableColumnsType<RowType> = actions
    ? [
        {
          key: 'actions',
          width: actions.width ?? 130,
          align: 'center',
          title: (
            <span
              style={{
                position: 'relative',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
              }}
            >
              操作
              {onRefresh ? (
                <Tooltip title="刷新列表">
                  <Button
                    type="text"
                    size="small"
                    aria-label="刷新列表"
                    style={{
                      position: 'absolute',
                      right: 0,
                      top: '50%',
                      transform: 'translateY(-50%)',
                    }}
                    icon={<ReloadOutlined style={{ color: token.colorPrimary }} />}
                    onClick={onRefresh}
                  />
                </Tooltip>
              ) : null}
            </span>
          ),
          render: (_, row) => (
            <Space size={6} key={`actions-${String(rowKey(row))}`}>
              {actions.render(row)}
            </Space>
          ),
        },
      ]
    : []

  return (
    // The OPS `.hpage-table` card on the shared surface chrome, 10px padding;
    // `flex: 1` stretches it to the panel bottom so short lists stay white
    // instead of exposing the gray page tint below the last row (user ruling
    // 2026-11-09).
    <div
      className={scrollX != null ? 'lumen-console-table-fill' : undefined}
      style={{
        ...cardSurface(token),
        padding: 10,
        minWidth: 0,
        flex: 1,
        ...(scrollX != null
          ? { minHeight: 0, overflow: 'hidden', display: 'flex', flexDirection: 'column' }
          : {}),
      }}
    >
      <Table<RowType>
        rowKey={rowKey}
        className="lumen-console-table"
        tableLayout="fixed"
        columns={[...columns, ...actionColumns]}
        dataSource={dataSource}
        loading={loading}
        pagination={false}
        size="middle"
        onRow={onRow}
        expandable={expandable}
        scroll={scrollX != null ? { x: scrollX } : undefined}
        rowClassName={
          selectedRowKey == null
            ? undefined
            : (row) => (rowKey(row) === selectedRowKey ? 'lumen-console-row-current' : '')
        }
      />
    </div>
  )
}

/** The station-grammar column def (console-station-table-web, 2026-12-03): the
 * fixed width+minWidth double-pin, the align family and the cell ink family ride
 * the def — the render stays per-page. */
export interface ConsoleStationColumn<RowType> {
  key: string
  title: string
  /** The comfortable fixed width (width+minWidth together — the horizontal
   * scrollbar is the release valve, the station ruling). Omit it on a fill
   * column: the fixed layout distributes the leftover space. */
  width?: number
  /** The body-cell alignment (right joins for the money columns); headers
   * center ALWAYS (the 2026-11-30 station ruling). */
  align?: 'left' | 'center' | 'right'
  /** The cell ink family: default (identity words) / secondary (stamps and
   * audit text) / tertiary. */
  ink?: 'default' | 'secondary' | 'tertiary'
  /** nowrap defaults TRUE (the station cells clip inside their fixed width);
   * false lets a wrapping render (URL) own the line. */
  nowrap?: boolean
  render?: (row: RowType) => ReactNode
}

/**
 * The station table (console-station-table-web 2026-12-03): the /us/worklist
 * `us-otable` grammar generalized over the console pages — the sticky
 * opaque-composite header (centered, weight 500), the injected row-hover fill,
 * `tableLayout fixed` + `width max-content` / `minWidth 100%` inside the
 * clipping card, width+minWidth double-pinned columns, the first column pinned
 * LEFT (the RCP double pin) and the ops column pinned RIGHT (the console
 * idiom's refresh glyph verbatim), the selected-row rule (data-selected, after
 * the hover rules so a selected row keeps its chrome while hovered), the plain
 * tertiary empty row, and the 没有数据不要显示 blank-cell rule (absent values
 * render NOTHING — the page renders decide; never an em-dash filler). NO row
 * stripe anywhere (a stripe needs per-row hue data — the no-data rule). The
 * console page chrome stays: ConsoleToolRow / ConsolePage / ConsolePagination.
 */
export function ConsoleStationTable<RowType extends object>({
  rowKey,
  columns,
  dataSource,
  loading,
  actions,
  onRefresh,
  onRow,
  selectedRowKey,
  pinnedFirst = true,
  emptyText = '暂无数据',
}: {
  rowKey: (row: RowType) => number | string
  columns: ConsoleStationColumn<RowType>[]
  dataSource: RowType[]
  loading?: boolean
  actions?: ConsoleActionColumn<RowType>
  onRefresh?: () => void
  onRow?: (row: RowType) => React.HTMLAttributes<HTMLTableRowElement>
  selectedRowKey?: number | string | null
  /** The first column pins LEFT (the station identity-column grammar); false
   * releases it for pages whose lead column is not an identity anchor. */
  pinnedFirst?: boolean
  emptyText?: string
}) {
  const { token } = theme.useToken()
  const line = token.colorBorderSecondary
  const thStyle: CSSProperties = {
    textAlign: 'center', fontWeight: 500, color: token.colorTextSecondary,
    fontSize: token.fontSize, background: token.colorFillQuaternary,
    borderBottom: `1px solid ${line}`, padding: '6px 8px', whiteSpace: 'nowrap',
  }
  const tdStyle: CSSProperties = {
    borderBottom: `1px solid ${token.colorFillSecondary}`, padding: '9px 8px', verticalAlign: 'middle',
  }
  // the sticky head cells ride an OPAQUE composite backdrop — the bare
  // colorFillQuaternary is translucent and scrolled rows bleed through a pinned
  // cell (the registration fix round 1).
  const stickyHeadStyle: CSSProperties = {
    position: 'sticky', top: 0, zIndex: 2,
    backgroundImage: `linear-gradient(${token.colorFillQuaternary}, ${token.colorFillQuaternary})`,
    backgroundColor: token.colorBgContainer,
  }
  // the pinned BODY cells: the row's own solid background family + the divider
  // shadow (the registration batch-7 D8 idiom).
  const stickyBodyStyle: CSSProperties = {
    position: 'sticky', right: 0,
    backgroundImage: `linear-gradient(${token.colorBgContainer}, ${token.colorBgContainer})`,
    backgroundColor: token.colorBgContainer,
  }
  const firstPinShadow = `1px 0 0 ${line}`
  const opsPinShadow = `-1px 0 0 ${line}`
  const firstHeadStyle: CSSProperties = { left: 0, zIndex: 3, boxShadow: firstPinShadow }
  const firstBodyStyle: CSSProperties = {
    position: 'sticky', left: 0,
    backgroundImage: `linear-gradient(${token.colorBgContainer}, ${token.colorBgContainer})`,
    backgroundColor: token.colorBgContainer,
    boxShadow: firstPinShadow,
  }
  const inkMap: Record<string, string> = {
    default: token.colorText,
    secondary: token.colorTextSecondary,
    tertiary: token.colorTextTertiary,
  }
  const cellStyleFor = (col: ConsoleStationColumn<RowType>): CSSProperties => ({
    ...tdStyle,
    textAlign: col.align === 'center' || col.align === 'right' ? col.align : 'left',
    whiteSpace: col.nowrap === false ? undefined : 'nowrap',
    color: inkMap[col.ink ?? 'default'],
  })
  const isSelected = (row: RowType) => selectedRowKey != null && rowKey(row) === selectedRowKey
  const opsWidth = actions?.width ?? 120

  return (
    <div
      data-station-card
      style={{
        ...cardSurface(token),
        padding: 10,
        flex: 1, minWidth: 0, minHeight: 0, overflow: 'hidden',
        display: 'flex', flexDirection: 'column', position: 'relative',
      }}
    >
      {/* the loading veil (the spinner over a translucent card wash — no flex
          disruption, and the wash reads the token, never an ad-hoc hex) */}
      {loading && (
        <>
          <div style={{ position: 'absolute', inset: 0, background: token.colorBgContainer, opacity: 0.65, zIndex: 5 }} />
          <div style={{ position: 'absolute', inset: 0, display: 'flex', alignItems: 'center', justifyContent: 'center', zIndex: 6 }}>
            <Spin />
          </div>
        </>
      )}
      <div style={{ flex: 1, minHeight: 0, overflowX: 'auto', overflowY: 'auto' }}>
        <style>{`.station-otable > tbody > tr:hover > td { background: ${token.colorPrimaryBg}; }\n.station-otable > tbody > tr:hover > td[data-station-pin] { background: ${token.colorPrimaryBg} !important; }\n.station-otable > tbody > tr[data-selected="true"] > td { background: ${token.colorPrimaryBg} !important; }`}</style>
        {/* the fixed-layout lock (the station grammar): fixed layout + max-content
            makes every column EXACTLY its specified width — the wrapper scrolls,
            and the min-width 100% keeps the short-table fill-stretch */}
        <table className="station-otable" style={{ width: 'max-content', minWidth: '100%', tableLayout: 'fixed', borderCollapse: 'collapse' }}>
          <thead>
            <tr>
              {columns.map((col, idx) => (
                <th
                  key={col.key}
                  data-col={col.key}
                  style={{
                    ...thStyle,
                    ...stickyHeadStyle,
                    ...(pinnedFirst && idx === 0 ? firstHeadStyle : {}),
                    ...(col.width ? { width: col.width, minWidth: col.width } : {}),
                  }}
                >
                  {col.title}
                </th>
              ))}
              {actions && (
                <th data-col="ops" style={{ ...thStyle, ...stickyHeadStyle, right: 0, boxShadow: opsPinShadow, width: opsWidth, minWidth: opsWidth }}>
                  {/* the refresh glyph rides the ops header's right edge (the
                      console idiom preserved verbatim) */}
                  <span style={{ position: 'relative', display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
                    操作
                    {onRefresh ? (
                      <Tooltip title="刷新列表">
                        <Button
                          type="text"
                          size="small"
                          aria-label="刷新列表"
                          style={{ position: 'absolute', right: 0, top: '50%', transform: 'translateY(-50%)' }}
                          icon={<ReloadOutlined style={{ color: token.colorPrimary }} />}
                          onClick={onRefresh}
                        />
                      </Tooltip>
                    ) : null}
                  </span>
                </th>
              )}
            </tr>
          </thead>
          <tbody>
            {dataSource.map((row) => (
              <tr key={rowKey(row)} data-selected={isSelected(row) ? 'true' : undefined} {...(onRow ? onRow(row) : {})}>
                {columns.map((col, idx) => (
                  <td
                    key={col.key}
                    data-col={col.key}
                    data-station-pin={pinnedFirst && idx === 0 ? 'first' : undefined}
                    style={{ ...cellStyleFor(col), ...(pinnedFirst && idx === 0 ? firstBodyStyle : {}) }}
                  >
                    {col.render ? col.render(row) : ((row as Record<string, unknown>)[col.key] as ReactNode)}
                  </td>
                ))}
                {actions && (
                  <td data-col="ops" data-station-pin="ops" style={{ ...tdStyle, ...stickyBodyStyle, boxShadow: opsPinShadow }}>
                    <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 4 }}>
                      {actions.render(row)}
                    </div>
                  </td>
                )}
              </tr>
            ))}
            {dataSource.length === 0 && !loading && (
              <tr><td colSpan={columns.length + (actions ? 1 : 0)} style={{ padding: 16, color: token.colorTextTertiary, textAlign: 'center' }}>{emptyText}</td></tr>
            )}
          </tbody>
        </table>
      </div>
    </div>
  )
}

/** The hint band's severity tones (user ruling 2026-11-19: yellow = warning-class,
 * red = error-class - ordinary hints stay on the info blue). */
export type ConsoleFormHintTone = 'info' | 'warning' | 'error'

const HINT_TONES: Record<ConsoleFormHintTone, { bg: string; fg: string; Icon: typeof InfoCircleFilled }> = {
  info: { bg: 'colorInfoBg', fg: 'colorInfo', Icon: InfoCircleFilled },
  warning: { bg: 'colorWarningBg', fg: 'colorWarning', Icon: ExclamationCircleFilled },
  error: { bg: 'colorErrorBg', fg: 'colorError', Icon: CloseCircleFilled },
}

/**
 * The drawer form-hint band (user ruling 2026-11-19, chrome reference: the OPS
 * project's `.filter-notice` - icon + text on a soft tinted row): a standalone
 * hint/preview block inside a drawer renders as a 16px glyph band with small
 * text, never naked tertiary text. Default tone = info blue; yellow stays for
 * warning-class notes and red for error-class (the semantic ruling). First
 * consumer: the number-rule drawer's 号码形如 preview; the users reset-password
 * and deps drawer hints follow the same chrome.
 */
export function ConsoleFormHint({
  children,
  tone = 'info',
}: {
  children: ReactNode
  tone?: ConsoleFormHintTone
}) {
  const { token } = theme.useToken()
  const { bg, fg, Icon } = HINT_TONES[tone]
  return (
    <div
      style={{
        display: 'flex',
        alignItems: 'center',
        gap: 8,
        margin: '0 0 16px',
        padding: '8px 12px',
        borderRadius: token.borderRadiusSM,
        background: token[bg as keyof typeof token] as string,
        color: token.colorText,
        fontSize: token.fontSizeSM,
        lineHeight: 1.6,
      }}
    >
      <Icon style={{ fontSize: 16, color: token[fg as keyof typeof token] as string, flex: '0 0 auto' }} />
      <span>{children}</span>
    </div>
  )
}

/**
 * Centered ~60px pager row (prototype `.pager{justify-content:center;height:60px}`
 * + the OPS `共 N 条` counter). Renders nothing when `total` is 0 - a page with
 * no rows has nothing to page through (the table's own empty state shows).
 * Own white-card chrome on the gray page background (OPS `.hpage-table.has-pagination`
 * keeps the pager inside the card surface; the sibling-card form keeps the
 * shell's page-owned pagination API without restructuring every page).
 */
export function ConsolePagination({
  total,
  current,
  pageSize,
  showSizeChanger = true,
  onChange,
  onShowSizeChange,
}: {
  total: number
  current: number
  pageSize: number
  showSizeChanger?: boolean
  onChange: (page: number, pageSize: number) => void
  onShowSizeChange?: (current: number, size: number) => void
}) {
  const { token } = theme.useToken()
  if (total === 0) return null
  return (
    <div
      style={{
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        gap: 10,
        height: PAGER_HEIGHT,
        // Never compressed by an overflowing table above (user ruling
        // 2026-12-02: the pager holds its 48px row on every page).
        flexShrink: 0,
        ...cardSurface(token),
        padding: `0 ${token.paddingMD}px`,
        marginTop: 'auto',
      }}
    >
      <Typography.Text type="secondary" style={{ fontSize: token.fontSizeSM }}>
        共 {total} 条
      </Typography.Text>
      <Pagination
        size="small"
        current={current}
        total={total}
        pageSize={pageSize}
        showSizeChanger={showSizeChanger}
        onChange={onChange}
        onShowSizeChange={onShowSizeChange}
      />
    </div>
  )
}

/**
 * Reads a dialog form, swallowing AntD's validation rejection: a rejected
 * `validateFields()` inside a drawer footer submit would leave an unhandled promise
 * (AntD renders the field errors itself). `null` means "invalid - stay open,
 * do nothing". Shared by the 6a console dialogs (orgs / deps / users).
 */
export async function readForm<ValueT extends object>(
  form: FormInstance<ValueT>,
): Promise<ValueT | null> {
  try {
    return await form.validateFields()
  } catch {
    return null
  }
}
