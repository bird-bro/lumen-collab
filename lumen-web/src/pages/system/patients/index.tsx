import { useEffect, useState } from 'react'
import { Button, Drawer, Input, Modal, Radio, Tag, theme } from 'antd'
import dayjs from 'dayjs'
import {
  ConsoleAction,
  ConsoleFormHint,
  ConsolePage,
  ConsolePagination,
  ConsoleQueryButton,
  ConsoleTable,
  ConsoleToolRow,
  type ConsoleActionColumn,
} from '@/pages/system/console-shell'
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
 * coordination ruling 2026-12-02); 修正档案 opens the correction drawer (the locked
 * strip + the FIVE editable demographics fields; the 证件号 diff asks before
 * saving — the duplicate-archive detection confirm, never a silent overwrite).
 * Real backend only (ruling 2026-11-05): a deny envelope surfaces verbatim, never
 * a fabricated result. The `?patUid=` deep link opens that patient's drawer
 * pre-selected — the amendment drawer's 档案纠错 landing.
 */

/** The gender wire ints -> the display words (0 未知 / 1 男 / 2 女). */
const GENDER_WORDS: Record<number, string> = { 0: '未知', 1: '男', 2: '女' }

interface DrawerForm {
  id: number
  patId: string
  idType: string
  name: string
  gender: number
  birthDate: string | null
  idNo: string
  /** The STORED 证件号 at open time — the diff baseline for the save confirm. */
  storedIdNo: string
  phone: string
  createTime: string | null
  updateTime: string | null
}

export default function PatientArchivePage() {
  const { token } = theme.useToken()
  const hasPerm = usePerm()
  const canUpdate = hasPerm('patient:archive:update')

  const [filters, setFilters] = useState({ idNo: '', cardNo: '', name: '' })
  const [rows, setRows] = useState<PatientArchive[]>([])
  const [total, setTotal] = useState(0)
  const [current, setCurrent] = useState(1)
  const [pageSize, setPageSize] = useState(20)
  const [loading, setLoading] = useState(false)
  const [listError, setListError] = useState('')

  const [drawerForm, setDrawerForm] = useState<DrawerForm | null>(null)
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

  const openDrawer = (archive: PatientArchive) => {
    setSaveError('')
    setDrawerForm({
      id: archive.id,
      patId: archive.patId,
      idType: archive.idType ?? '',
      name: archive.name,
      gender: archive.gender ?? 0,
      birthDate: archive.birthDate ?? null,
      idNo: archive.idNo ?? '',
      storedIdNo: archive.idNo ?? '',
      phone: archive.phone ?? '',
      createTime: archive.createTime ?? null,
      updateTime: archive.updateTime ?? null,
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

  const doSave = async () => {
    if (!drawerForm) return
    setSaving(true)
    setSaveError('')
    try {
      await updatePatientArchive(drawerForm.id, {
        idType: drawerForm.idType,
        idNo: drawerForm.idNo,
        name: drawerForm.name,
        gender: drawerForm.gender,
        birthDate: drawerForm.birthDate ?? undefined,
        phone: drawerForm.phone,
      })
      setDrawerForm(null)
      await load(current, pageSize, filters)
    } catch (cause) {
      // the verbatim refusal (the merged-row guard, the A0715 family) stays in
      // the drawer — nothing pretends success
      setSaveError(cause instanceof ApiError ? cause.msg : '保存失败，请稍后重试')
    } finally {
      setSaving(false)
    }
  }

  const onSave = () => {
    if (!drawerForm) return
    // the 证件号 diff asks BEFORE the post (the stored snapshot is the baseline):
    // the duplicate-archive detection (resolve-or-merge) is the server's answer to
    // a colliding identity — the confirm makes the semantics explicit, never a
    // silent overwrite
    if (drawerForm.idNo && drawerForm.idNo !== drawerForm.storedIdNo) {
      Modal.confirm({
        title: '证件号变更确认',
        content:
          '证件号变更将触发重复档案检测：新证件号若已命中其他档案，保存将转为合并确认，不会静默覆盖。',
        okText: '确认保存',
        cancelText: '返回',
        onOk: () => doSave(),
      })
      return
    }
    void doSave()
  }

  const columns = [
    {
      title: '姓名',
      dataIndex: 'name',
      key: 'name',
      width: 140,
      render: (value: string) => <span style={{ fontWeight: 600 }}>{value}</span>,
    },
    {
      title: '性别',
      dataIndex: 'gender',
      key: 'gender',
      width: 70,
      render: (value: number | null | undefined) => GENDER_WORDS[value ?? 0] ?? '未知',
    },
    {
      title: '年龄',
      dataIndex: 'birthDate',
      key: 'birthDate',
      width: 70,
      render: (value: string | null | undefined) =>
        value ? `${dayjs().diff(dayjs(value), 'year')}岁` : '—',
    },
    {
      title: '证件号',
      dataIndex: 'idNo',
      key: 'idNo',
      width: 200,
      render: (value: string | null | undefined) =>
        value ? (
          <span style={{ fontFamily: 'monospace', fontSize: 16 }}>{value}</span>
        ) : (
          '—'
        ),
    },
    {
      title: '联系电话',
      dataIndex: 'phone',
      key: 'phone',
      width: 150,
      render: (value: string | null | undefined) =>
        value ? (
          <span style={{ fontFamily: 'monospace', fontSize: 16 }}>{value}</span>
        ) : (
          '—'
        ),
    },
    {
      title: '档案状态',
      dataIndex: 'archiveStatus',
      key: 'archiveStatus',
      width: 100,
      render: (value: string | null | undefined) =>
        value === 'PROVISIONAL' ? (
          <Tag color="warning">预建档</Tag>
        ) : (
          <Tag color="primary">已建档</Tag>
        ),
    },
    {
      title: '更新时间',
      dataIndex: 'updateTime',
      key: 'updateTime',
      width: 175,
      render: (value: string | null | undefined) => (
        <span style={{ fontFamily: 'monospace', fontSize: 16, whiteSpace: 'nowrap' }}>
          {value ?? '—'}
        </span>
      ),
    },
  ]

  const actions: ConsoleActionColumn<PatientArchive> = {
    width: 110,
    render: (row) =>
      canUpdate ? (
        <ConsoleAction
          label="修正档案"
          icon="edit"
          onClick={() => void openById(row.id)}
        />
      ) : null,
  }

  const inputStyle = { width: 190 } as const

  return (
    <ConsolePage>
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
      {/* scrollX = the fixed column widths (140/70/70/200/150/100/175) + the
          110px action column = 1015: the card scrolls INSIDE, the columns never
          compress on narrow viewports (2026-12-02 ruling, the logs/users audit
          idiom). */}
      <ConsoleTable
        rowKey={(row) => row.id}
        columns={columns}
        dataSource={rows}
        loading={loading}
        actions={actions}
        scrollX={1015}
        onRefresh={() => void load(current, pageSize, filters)}
      />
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

      {/* the correction drawer (house rulings: closable end / 平铺单列 / 钉底 hint /
          16px 回显): the locked strip carries the identifier-domain facts, the form
          carries exactly the FIVE editable demographics fields */}
      <Drawer
        open={drawerForm != null}
        width={520}
        title={
          <span style={{ display: 'inline-flex', alignItems: 'baseline', gap: 10 }}>
            <span style={{ fontSize: 16, fontWeight: 600 }}>患者档案修正</span>
            <span style={{ fontFamily: 'monospace', fontSize: 15, color: token.colorTextSecondary }}>
              {drawerForm?.patId}
            </span>
          </span>
        }
        onClose={() => setDrawerForm(null)}
        closable={{ placement: 'end' }}
        maskClosable={false}
        destroyOnHidden
      >
        {drawerForm && (
          <>
            <div
              style={{
                display: 'flex',
                gap: 16,
                flexWrap: 'wrap',
                padding: '9px 12px',
                background: token.colorFillQuaternary,
                border: `1px solid ${token.colorBorderSecondary}`,
                borderRadius: 6,
                marginBottom: 14,
                fontSize: 13,
                color: token.colorTextTertiary,
              }}
            >
              <span>建档<b style={{ fontFamily: 'monospace', marginLeft: 4 }}>{drawerForm.createTime?.slice(0, 10) ?? '—'}</b></span>
              <span>最近修正<b style={{ fontFamily: 'monospace', marginLeft: 4 }}>{drawerForm.updateTime?.slice(0, 16) ?? '—'}</b></span>
            </div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
              <div style={{ display: 'grid', gridTemplateColumns: '74px 1fr', alignItems: 'center', gap: 10 }}>
                <label style={{ textAlign: 'right', fontSize: 14, color: token.colorTextSecondary }}>
                  姓名<span style={{ color: token.colorError }}>*</span>
                </label>
                <Input
                  aria-label="姓名"
                  value={drawerForm.name}
                  onChange={(event) => setDrawerForm((p) => (p ? { ...p, name: event.target.value } : p))}
                />
              </div>
              <div style={{ display: 'grid', gridTemplateColumns: '74px 1fr', alignItems: 'center', gap: 10 }}>
                <label style={{ textAlign: 'right', fontSize: 14, color: token.colorTextSecondary }}>性别</label>
                <Radio.Group
                  aria-label="性别"
                  value={drawerForm.gender}
                  onChange={(event) => setDrawerForm((p) => (p ? { ...p, gender: event.target.value } : p))}
                >
                  <Radio value={2}>女</Radio>
                  <Radio value={1}>男</Radio>
                  <Radio value={0}>未知</Radio>
                </Radio.Group>
              </div>
              <div style={{ display: 'grid', gridTemplateColumns: '74px 1fr', alignItems: 'center', gap: 10 }}>
                <label style={{ textAlign: 'right', fontSize: 14, color: token.colorTextSecondary }}>出生日期</label>
                <Input
                  aria-label="出生日期"
                  placeholder="YYYY-MM-DD"
                  value={drawerForm.birthDate ?? ''}
                  onChange={(event) =>
                    setDrawerForm((p) => (p ? { ...p, birthDate: event.target.value || null } : p))
                  }
                />
              </div>
              <div style={{ display: 'grid', gridTemplateColumns: '74px 1fr', alignItems: 'center', gap: 10 }}>
                <label style={{ textAlign: 'right', fontSize: 14, color: token.colorTextSecondary }}>证件号</label>
                <Input
                  aria-label="证件号"
                  style={{ fontFamily: 'monospace' }}
                  value={drawerForm.idNo}
                  onChange={(event) => setDrawerForm((p) => (p ? { ...p, idNo: event.target.value } : p))}
                />
              </div>
              <div style={{ display: 'grid', gridTemplateColumns: '74px 1fr', alignItems: 'center', gap: 10 }}>
                <label style={{ textAlign: 'right', fontSize: 14, color: token.colorTextSecondary }}>联系电话</label>
                <Input
                  aria-label="联系电话"
                  style={{ fontFamily: 'monospace' }}
                  value={drawerForm.phone}
                  onChange={(event) => setDrawerForm((p) => (p ? { ...p, phone: event.target.value } : p))}
                />
              </div>
            </div>
            {saveError && (
              <div style={{ marginTop: 12 }}>
                <ConsoleFormHint tone="error">{saveError}</ConsoleFormHint>
              </div>
            )}
            {/* the pinned hint (ConsoleFormHint 钉底): the outbox semantics — the
                correction page never touches the orders themselves */}
            <div style={{ marginTop: 14 }}>
              <ConsoleFormHint tone="info">
                保存后系统经 PATIENT_CHANGED outbox 自动刷新该患者在途登记单的患者快照——登记台回到登记页即见新档案，无需逐单修改。
              </ConsoleFormHint>
            </div>
            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8, marginTop: 14 }}>
              <Button onClick={() => setDrawerForm(null)}>取消</Button>
              <Button type="primary" loading={saving} onClick={onSave}>
                保存档案
              </Button>
            </div>
          </>
        )}
      </Drawer>
    </ConsolePage>
  )
}
