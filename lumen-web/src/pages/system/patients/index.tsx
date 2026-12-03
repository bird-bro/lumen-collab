import { useEffect, useState } from 'react'
import type { CSSProperties, ReactNode } from 'react'
import { Button, Drawer, Form, Input, Modal, Radio, theme, Tooltip, message } from 'antd'
import { ReloadOutlined } from '@ant-design/icons'
import dayjs from 'dayjs'
import {
  ConsoleAction,
  ConsoleFormHint,
  ConsolePage,
  ConsolePagination,
  ConsoleQueryButton,
  ConsoleToolRow,
  readForm,
} from '@/pages/system/console-shell'
import { dictItemsById, GENDER_DICT_ID } from '@/utils/dict-items'
import type { DictItem } from '@/api/types'
import {
  getPatientArchive,
  pagePatientArchives,
  updatePatientArchive,
  type PatientArchive,
} from '@/api/patients'
import { ApiError } from '@/api/client'
import { usePerm } from '@/utils/perm'

/**
 * 患者档案修正页 (patient-archive-correction-web task 2.2; spec delta
 * `web-patient-archive`): the console's 数据 → 档案 → 患者档案 page. The query band
 * drives the paged live-unmerged archive list (the wire-truth columns — the card
 * number / channel / in-flight orders stay in their own domains per the
 * coordination ruling 2026-12-02). patient-archive-page-sync (user rulings
 * 2026-12-03): the LIST rides the station table grammar — the /us/worklist
 * `us-otable` mirror (D5: duplicated, never imported): the two-line pinned
 * patient cell (NO row stripe — every row shares one hue here, the line carried
 * no data and the project rule 没有数据不要显示 retired it), the RCP status
 * pills, the centered stamp families at the DEFAULT font (出生日期 rides its own
 * column; 证件号/联系电话 stay OFF the list), the sticky header + the injected
 * row-hover fill + fixed width+minWidth columns with the horizontal scrollbar as
 * the release valve — inside the console fill card; the query band and the pager
 * keep the console chrome. 没有数据不要显示 (project rule 2026-12-03): absent
 * values render BLANK cells — never an em-dash filler, never a placeholder word.
 * 修正档案 opens the correction drawer (the house drawer rulings — the vertical
 * Form fields, the footer save button, the bottom-pinned facts strip; the 证件号
 * diff asks before saving — the duplicate-archive detection confirm, never a
 * silent overwrite).
 * Real backend only (ruling 2026-11-05): a deny envelope surfaces verbatim, never
 * a fabricated result. The `?patUid=` deep link opens that patient's drawer
 * pre-selected — the amendment drawer's 档案纠错 landing.
 */

/** The row timestamps format defensively through dayjs (the worklist's
 * module-scope mirror): absent/invalid renders BLANK — the no-data-no-display
 * ruling 2026-12-03 (never an em-dash filler). */
const formatStamp = (value?: string | null, fmt = 'YYYY-MM-DD HH:mm') => {
  if (value == null || value === '') return ''
  const d = dayjs(value)
  return d.isValid() ? d.format(fmt) : ''
}

/** The archive list columns = the station fixed-width grammar (width+minWidth
 * double-pinned, the horizontal scrollbar as the release valve): the name rides
 * the two-line patient cell (the RCP UserInfoColumn mirror — the age segment
 * alone on L2; 性别 pulls OUT to its own narrow column, user ruling 2026-12-03
 * 这个列表数据比较少 性别单独一列), the stored 出生日期 rides its own centered
 * stamp column (2026-12-03 列中需要显示出生日期; 证件号/联系电话 retire the same
 * day — 不要显示), the status rides the RCP pill, and the ops column stays the
 * pinned last <th> in the table markup. */
const LIST_COLUMNS: { key: string; label: string; head: CSSProperties }[] = [
  { key: 'patient', label: '患者', head: { width: 220, minWidth: 220 } },
  { key: 'gender', label: '性别', head: { width: 70, minWidth: 70 } },
  { key: 'birthDate', label: '出生日期', head: { width: 120, minWidth: 120 } },
  { key: 'status', label: '档案状态', head: { width: 110, minWidth: 110 } },
  { key: 'updateTime', label: '更新时间', head: { width: 175, minWidth: 175 } },
]

/** The FIVE editable demographics fields (the drawer's form-bound block; the
 * 证件类型 never edits — it rides the archive echo back to the wire). */
interface CorrectionForm {
  name: string
  gender: number
  birthDate?: string
  idNo: string
  phone: string
}

/** The drawer's identifier-domain echo (never editable): the update target, the
 * title patId, the bottom strip facts and the 证件号 diff baseline. */
interface ArchiveEcho {
  id: number
  patId: string
  /** The STORED 证件类型 — posted back verbatim. */
  idType: string
  /** The STORED 证件号 at open time — the diff baseline for the save confirm. */
  storedIdNo: string
  createTime: string | null
  updateTime: string | null
}

export default function PatientArchivePage() {
  const { token } = theme.useToken()
  const hasPerm = usePerm()
  const [messageApi, contextHolder] = message.useMessage()
  const canUpdate = hasPerm('patient:archive:update')

  // the gender vocabulary (dict 1004 性别, id-anchored — the worklist's mirror):
  // the archive gender column stores the dict CODE (100401 男 / 100402 女 /
  // 100403 未知 — the data spec's wire token; the worklist snapshots ride the
  // same codes). A failed fetch degrades to the 未知 fallback + one error
  // message, never blocking the page.
  const [genderItems, setGenderItems] = useState<DictItem[]>([])

  const [filters, setFilters] = useState({ idNo: '', cardNo: '', name: '' })
  const [rows, setRows] = useState<PatientArchive[]>([])
  const [total, setTotal] = useState(0)
  const [current, setCurrent] = useState(1)
  const [pageSize, setPageSize] = useState(20)
  const [loading, setLoading] = useState(false)
  const [listError, setListError] = useState('')

  // the correction drawer rides the house Form-instance idiom (the drawer-form
  // rulings: vertical Form.Item fields, the footer save button, the bottom-pinned
  // echo strip): the FIVE editable fields live in the form store, the
  // identifier-domain echo rides the archive state
  const [form] = Form.useForm<CorrectionForm>()
  const [archive, setArchive] = useState<ArchiveEcho | null>(null)
  const [saving, setSaving] = useState(false)
  const [saveError, setSaveError] = useState('')

  const load = async (page: number, size: number, f: typeof filters) => {
    setLoading(true)
    setListError('')
    try {
      const result = await pagePatientArchives({
        pageNum: page,
        pageSize: size,
        idNo: f.idNo,
        cardNo: f.cardNo,
        name: f.name,
      })
      setRows(result.records)
      setTotal(result.total)
      setCurrent(result.current)
      setPageSize(result.size)
    } catch (cause) {
      // the honest degrade: the deny/validation envelope shows verbatim, the
      // rows stay empty — no fabricated result (ruling 2026-11-05)
      setRows([])
      setTotal(0)
      setListError(cause instanceof ApiError ? cause.msg : '查询失败，请稍后重试')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    void load(1, pageSize, filters)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  // the gender vocabulary load (dict 1004, id-anchored): a failed fetch keeps
  // the 未知 fallback + one error message (never blocks the page — the
  // worklist's dict-effect mirror).
  useEffect(() => {
    let alive = true
    void dictItemsById(GENDER_DICT_ID)
      .then((items) => {
        if (alive) setGenderItems(items)
      })
      .catch((error: unknown) => {
        if (alive) messageApi.error(error instanceof ApiError ? error.msg : '性别字典加载失败')
      })
    return () => {
      alive = false
    }
  }, [messageApi])

  // the deep link (?patUid= — the amendment drawer's 档案纠错 landing): the
  // by-id read opens that patient's drawer pre-selected, past the list
  useEffect(() => {
    const patUid = new URLSearchParams(window.location.search).get('patUid')
    if (!patUid || !/^\d+$/.test(patUid)) return
    getPatientArchive(Number(patUid))
      .then((archive) => openDrawer(archive))
      .catch(() => {
        /* a foreign/missing uid degrades to the plain list — never a fake row */
      })
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  const openDrawer = (row: PatientArchive) => {
    setSaveError('')
    setArchive({
      id: row.id,
      patId: row.patId,
      idType: row.idType ?? '',
      storedIdNo: row.idNo ?? '',
      createTime: row.createTime ?? null,
      updateTime: row.updateTime ?? null,
    })
    // the FIVE editable demographics fields prefill from the by-id detail
    form.setFieldsValue({
      name: row.name,
      gender: row.gender ?? 100403,
      birthDate: row.birthDate ?? undefined,
      idNo: row.idNo ?? '',
      phone: row.phone ?? '',
    })
  }

  const openById = async (id: number) => {
    try {
      openDrawer(await getPatientArchive(id))
    } catch (cause) {
      // the detail read rides the same perm family — the refusal shows on the list
      setListError(cause instanceof ApiError ? cause.msg : '读取档案失败')
    }
  }

  const doSave = async (values: CorrectionForm) => {
    if (!archive) return
    setSaving(true)
    setSaveError('')
    try {
      await updatePatientArchive(archive.id, {
        idType: archive.idType,
        idNo: values.idNo,
        name: values.name,
        gender: values.gender,
        birthDate: values.birthDate || undefined,
        phone: values.phone,
      })
      setArchive(null)
      await load(current, pageSize, filters)
    } catch (cause) {
      // the verbatim refusal (the merged-row guard, the A0715 family) stays in
      // the drawer — nothing pretends success
      setSaveError(cause instanceof ApiError ? cause.msg : '保存失败，请稍后重试')
    } finally {
      setSaving(false)
    }
  }

  const onSave = async () => {
    if (!archive) return
    // the validation gate (readForm swallows AntD's rejection — the field errors
    // render themselves); the 证件号 diff asks BEFORE the post (the stored
    // snapshot is the baseline): the duplicate-archive detection
    // (resolve-or-merge) is the server's answer to a colliding identity — the
    // confirm makes the semantics explicit, never a silent overwrite
    const values = await readForm(form)
    if (!values) return
    if (values.idNo && values.idNo !== archive.storedIdNo) {
      Modal.confirm({
        title: '证件号变更确认',
        content:
          '证件号变更将触发重复档案检测：新证件号若已命中其他档案，保存将转为合并确认，不会静默覆盖。',
        okText: '确认保存',
        cancelText: '返回',
        onOk: () => doSave(values),
      })
      return
    }
    await doSave(values)
  }

  // ── the list = the station table grammar's mirror (the /us/worklist list
  // style — user ruling 2026-12-03 项目级统一; D5: duplicated, never imported) ──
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
  // cell (the registration fix round 1's mirror).
  const stickyHeadStyle: CSSProperties = {
    position: 'sticky', top: 0, zIndex: 2,
    backgroundImage: `linear-gradient(${token.colorFillQuaternary}, ${token.colorFillQuaternary})`,
    backgroundColor: token.colorBgContainer,
  }
  // the pinned ops BODY cells: the row's own solid background family + the left
  // shadow divider (the registration batch-7 D8 idiom's mirror).
  const stickyBodyStyle: CSSProperties = {
    position: 'sticky', right: 0,
    backgroundImage: `linear-gradient(${token.colorBgContainer}, ${token.colorBgContainer})`,
    backgroundColor: token.colorBgContainer,
  }
  // the pinned patient column (the RCP double-pin ruling's mirror): the head
  // cell pins LEFT above the sibling sticky-top th's (z3); the body cell rides
  // the solid row background + the right divider — no zIndex on the body cell:
  // with both pins at z auto the DOM-later ops cell wins the overlap collision.
  const patientPinShadow = `1px 0 0 ${line}`
  const opsPinShadow = `-1px 0 0 ${line}`
  const patientHeadStyle: CSSProperties = { left: 0, zIndex: 3, boxShadow: patientPinShadow }
  const stickyFirstBodyStyle: CSSProperties = {
    position: 'sticky', left: 0,
    backgroundImage: `linear-gradient(${token.colorBgContainer}, ${token.colorBgContainer})`,
    backgroundColor: token.colorBgContainer,
    boxShadow: patientPinShadow,
  }

  // the per-key cell base style — the worklist wideCellStyle's mirror: the
  // stamps ride the centered nowrap secondary-ink family at the DEFAULT font
  // (the mono audit family retires — the wide-table default-font ruling), the
  // status column centers its pill.
  const cellStyle = (key: string): CSSProperties => {
    switch (key) {
      case 'birthDate':
      case 'updateTime':
        return { ...tdStyle, textAlign: 'center', whiteSpace: 'nowrap', color: token.colorTextSecondary }
      // the centered identity families: the gender word (its own narrow column,
      // default ink) and the status pill
      case 'gender':
      case 'status':
        return { ...tdStyle, textAlign: 'center' }
      default:
        return tdStyle
    }
  }

  // the status hue pair (the worklist hueChipColors' two-hue slice): the RCP
  // pill grammar — black text + pastel *BgHover fill + solid hue hairline;
  // PROVISIONAL rides the warning amber, the settled archive the primary blue.
  // (The row stripe does NOT ride along here — user ruling 2026-12-03: every
  // row shares one hue on this list, so the line carries no data — and the
  // project rule 没有数据不要显示 retires it.)
  const statusPair = (row: PatientArchive) =>
    row.archiveStatus === 'PROVISIONAL'
      ? { hue: 'amber', color: token.colorWarning, background: token.colorWarningBgHover, label: '预建档' }
      : { hue: 'blue', color: token.colorPrimary, background: token.colorPrimaryBgHover, label: '已建档' }

  // the per-key cell content — the worklist wideCellContent's mirror: the
  // two-line patient cell, the em-dash'd numbers/stamps, the status pill.
  const cellContent = (row: PatientArchive, key: string): ReactNode => {
    switch (key) {
      case 'patient': {
        // the RCP UserInfoColumn shape (the worklist patient grammar's mirror,
        // adapted per the 2026-12-03 ruling — the list is small so 性别 rides
        // its own column): L1 = the name at the narrow card's name scale (20px /
        // weight 500 / ellipsis + native title); L2 = the computed age segment
        // ALONE (16px / weight 500, default ink — never gray), rendered only
        // when the birthDate exists — the no-data-no-display ruling 2026-12-03.
        const ageWord = row.birthDate ? `${dayjs().diff(dayjs(row.birthDate), 'year')}岁` : ''
        return (
          <>
            <div style={{ display: 'flex', alignItems: 'center', gap: 5, minWidth: 0 }}>
              <span
                style={{ fontSize: 20, fontWeight: 500, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}
                title={row.name}
              >
                {row.name}
              </span>
            </div>
            {ageWord && (
              <div style={{ display: 'flex', alignItems: 'center', gap: 5, marginTop: 2 }}>
                <span style={{ fontSize: 16, fontWeight: 500, color: token.colorText, whiteSpace: 'nowrap' }}>{ageWord}</span>
              </div>
            )}
          </>
        )
      }
      case 'gender':
        // the dict-1004 word in its OWN column (the 2026-12-03 ruling); absent
        // renders BLANK — the no-data-no-display ruling (never a 未知 filler,
        // never the raw code)
        return genderItems.find((item) => item.code === row.gender)?.value ?? ''
      case 'birthDate':
        // the STORED birth date (YYYY-MM-DD — the column carries the date
        // itself, the computed age stays in the patient cell's identity line);
        // absent renders BLANK — the no-data-no-display ruling (never '—')
        return row.birthDate ? formatStamp(row.birthDate, 'YYYY-MM-DD') : ''
      case 'status': {
        const pair = statusPair(row)
        return (
          <span
            data-status-hue={pair.hue}
            style={{
              display: 'inline-block', padding: '6px 12px', lineHeight: 1,
              borderRadius: 999, whiteSpace: 'nowrap', fontWeight: 400, textAlign: 'center',
              border: `1px solid ${pair.color}`, background: pair.background, color: token.colorText,
            }}
          >
            {pair.label}
          </span>
        )
      }
      case 'updateTime':
        return formatStamp(row.updateTime)
      default:
        return null
    }
  }

  const inputStyle = { width: 190 } as const

  return (
    <ConsolePage>
      {contextHolder}
      <ConsoleToolRow>
        <Input
          aria-label="证件号条件"
          placeholder="证件号"
          style={{ ...inputStyle, fontFamily: 'monospace' }}
          value={filters.idNo}
          onChange={(event) => setFilters((p) => ({ ...p, idNo: event.target.value }))}
          allowClear
        />
        <Input
          aria-label="就诊卡号条件"
          placeholder="就诊卡号"
          style={{ ...inputStyle, fontFamily: 'monospace' }}
          value={filters.cardNo}
          onChange={(event) => setFilters((p) => ({ ...p, cardNo: event.target.value }))}
          allowClear
        />
        <Input
          aria-label="姓名条件"
          placeholder="姓名"
          style={{ width: 150 }}
          value={filters.name}
          onChange={(event) => setFilters((p) => ({ ...p, name: event.target.value }))}
          allowClear
          onPressEnter={() => void load(1, pageSize, filters)}
        />
        <ConsoleQueryButton onClick={() => void load(1, pageSize, filters)} />
      </ConsoleToolRow>
      {/* the list card = the station fill mode (the worklist table-area mirror):
          the card clips its height and the table scrolls INSIDE — the pager
          keeps its 48px and narrow viewports get a horizontal scrollbar instead
          of compressed columns (the fixed width+minWidth columns never squeeze). */}
      <div
        data-list-card
        style={{
          background: token.colorBgContainer,
          borderRadius: 6,
          boxShadow: '0 4px 8px rgba(50, 50, 50, 0.15)',
          padding: 10,
          flex: 1, minWidth: 0, minHeight: 0, overflow: 'hidden',
          display: 'flex', flexDirection: 'column',
        }}
      >
        <div style={{ flex: 1, minHeight: 0, overflowX: 'auto', overflowY: 'auto' }}>
          {/* the injected row-hover fill (the worklist idiom's mirror): the
              pinned patient/ops cells need the !important over their solid
              gradient backdrops */}
          <style>{`.pt-otable > tbody > tr:hover > td { background: ${token.colorPrimaryBg}; }\n.pt-otable > tbody > tr:hover > td[data-col="patient"] { background: ${token.colorPrimaryBg} !important; }\n.pt-otable > tbody > tr:hover > td[data-col="ops"] { background: ${token.colorPrimaryBg} !important; }`}</style>
          {/* the fixed-layout lock (the station grammar): fixed layout +
              max-content makes every column EXACTLY its specified width — the
              wrapper scrolls, and the min-width 100% keeps the short-table
              fill-stretch */}
          <table className="pt-otable" style={{ width: 'max-content', minWidth: '100%', tableLayout: 'fixed', borderCollapse: 'collapse' }}>
            <thead>
              <tr>
                {LIST_COLUMNS.map((col) => (
                  <th
                    key={col.key}
                    data-col={col.key}
                    style={{
                      ...thStyle,
                      ...stickyHeadStyle,
                      // the RCP double pin: the patient head pins LEFT above
                      // the sibling sticky-top th's
                      ...(col.key === 'patient' ? patientHeadStyle : {}),
                      ...col.head,
                    }}
                  >
                    {col.label}
                  </th>
                ))}
                <th data-col="ops" style={{ ...thStyle, ...stickyHeadStyle, right: 0, boxShadow: opsPinShadow, width: 120, minWidth: 120 }}>
                  {/* the refresh glyph rides the ops header's right edge (the
                      console idiom preserved verbatim) */}
                  <span style={{ position: 'relative', display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
                    操作
                    <Tooltip title="刷新列表">
                      <Button
                        type="text"
                        size="small"
                        aria-label="刷新列表"
                        style={{ position: 'absolute', right: 0, top: '50%', transform: 'translateY(-50%)' }}
                        icon={<ReloadOutlined style={{ color: token.colorPrimary }} />}
                        onClick={() => void load(current, pageSize, filters)}
                      />
                    </Tooltip>
                  </span>
                </th>
              </tr>
            </thead>
            <tbody>
              {rows.map((row) => (
                <tr key={row.id}>
                  {LIST_COLUMNS.map((col, idx) => (
                    <td
                      key={col.key}
                      data-col={col.key}
                      style={{
                        ...cellStyle(col.key),
                        // the pinned patient body cell (idx 0) rides
                        // stickyFirstBodyStyle (the RCP double-pin mirror — the
                        // stripe does NOT ride along: user ruling 2026-12-03,
                        // one hue on every row carries no data)
                        ...(idx === 0 ? stickyFirstBodyStyle : {}),
                      }}
                    >
                      {cellContent(row, col.key)}
                    </td>
                  ))}
                  <td data-col="ops" style={{ ...tdStyle, ...stickyBodyStyle, boxShadow: opsPinShadow }}>
                    <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 4 }}>
                      {canUpdate ? (
                        <ConsoleAction label="修正档案" icon="edit" onClick={() => void openById(row.id)} />
                      ) : null}
                    </div>
                  </td>
                </tr>
              ))}
              {rows.length === 0 && !loading && (
                <tr><td colSpan={LIST_COLUMNS.length + 1} style={{ padding: 16, color: token.colorTextTertiary, textAlign: 'center' }}>暂无患者档案</td></tr>
              )}
            </tbody>
          </table>
        </div>
      </div>
      {listError && (
        <div style={{ padding: '8px 2px', color: token.colorError, fontSize: 13.5 }}>
          {listError}
        </div>
      )}
      <ConsolePagination
        total={total}
        current={current}
        pageSize={pageSize}
        onChange={(page, size) => void load(page, size, filters)}
        onShowSizeChange={(_current, size) => void load(1, size, filters)}
      />

      {/* the correction drawer (the house drawer rulings: closable end / the
          vertical Form.Item fields / the footer save button / the bottom-pinned
          echo strip — user ruling 2026-12-03 与其他抽屉页统一): the bottom cluster
          carries the identifier-domain facts + the save refusal, the form carries
          exactly the FIVE editable demographics fields (the outbox hint retired
          the same day) */}
      <Drawer
        open={archive != null}
        width={520}
        title={
          <span style={{ display: 'inline-flex', alignItems: 'baseline', gap: 10 }}>
            <span style={{ fontSize: 16, fontWeight: 600 }}>患者档案修正</span>
            <span style={{ fontFamily: 'monospace', fontSize: 15, color: token.colorTextSecondary }}>
              {archive?.patId}
            </span>
          </span>
        }
        onClose={() => setArchive(null)}
        closable={{ placement: 'end' }}
        maskClosable={false}
        destroyOnHidden
        styles={{ body: { display: 'flex', flexDirection: 'column' } }}
        footer={
          <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
            <Button onClick={() => setArchive(null)}>取消</Button>
            <Button type="primary" loading={saving} onClick={() => void onSave()}>
              保存档案
            </Button>
          </div>
        }
      >
        {archive && (
          <>
            <Form form={form} layout="vertical" disabled={saving}>
              <Form.Item name="name" label="姓名" rules={[{ required: true, message: '请输入姓名' }]}>
                <Input />
              </Form.Item>
              <Form.Item name="gender" label="性别">
                {/* the dict-1004 vocabulary verbatim (code = the stored token,
                    value = the label — the house form idiom; a failed fetch
                    degrades to no options, never fabricated ints) */}
                <Radio.Group>
                  {genderItems.map((item) => (
                    <Radio key={item.code} value={item.code as number}>{item.value}</Radio>
                  ))}
                </Radio.Group>
              </Form.Item>
              <Form.Item name="birthDate" label="出生日期">
                <Input placeholder="YYYY-MM-DD" />
              </Form.Item>
              <Form.Item name="idNo" label="证件号">
                <Input style={{ fontFamily: 'monospace' }} />
              </Form.Item>
              <Form.Item name="phone" label="联系电话">
                <Input style={{ fontFamily: 'monospace' }} />
              </Form.Item>
            </Form>
            {/* the bottom cluster pinned just above the drawer footer (the
                2026-11-24 ruling's sticky-wrapper slot): the save refusal rides
                above the identifier-domain facts strip */}
            <div style={{ marginTop: 'auto', position: 'sticky', bottom: 0 }}>
              {saveError && (
                <div style={{ marginBottom: 12 }}>
                  <ConsoleFormHint tone="error">{saveError}</ConsoleFormHint>
                </div>
              )}
              <div
                style={{
                  display: 'flex',
                  gap: 16,
                  flexWrap: 'wrap',
                  padding: '9px 12px',
                  background: token.colorFillQuaternary,
                  border: `1px solid ${token.colorBorderSecondary}`,
                  borderRadius: 6,
                  fontSize: 13,
                  color: token.colorTextTertiary,
                }}
              >
                <span>建档<b style={{ fontFamily: 'monospace', marginLeft: 4 }}>{archive.createTime?.slice(0, 10) ?? '—'}</b></span>
                <span>最近修正<b style={{ fontFamily: 'monospace', marginLeft: 4 }}>{archive.updateTime?.slice(0, 16) ?? '—'}</b></span>
              </div>
            </div>
          </>
        )}
      </Drawer>
    </ConsolePage>
  )
}
