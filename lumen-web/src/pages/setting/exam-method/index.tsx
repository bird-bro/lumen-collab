import { Button, Drawer, Form, Input, InputNumber, Popconfirm, Select, Tag, message, theme } from 'antd'
import { useCallback, useEffect, useState } from 'react'
import { createExamMethod, deleteExamMethod, pageExamMethods, updateExamMethod } from '@/api/exam-method'
import { ApiError } from '@/api/client'
import type { ExamMethod, ExamMethodPageQuery } from '@/api/types'
import { dictItemsById, MODALITY_DICT_ID } from '@/utils/dict-items'
import type { DictItem } from '@/api/types'
import { usePerm } from '@/utils/perm'
import {
  ConsoleAction,
  ConsoleAddButton,
  ConsolePage,
  ConsolePanel,
  ConsolePagination,
  ConsoleQueryButton,
  ConsoleStationColumn,
  ConsoleStationTable,
  ConsoleToolRow,
} from '@/pages/system/console-shell'

/**
 * 检查方法 page (exam-setting-web task 3.1; spec delta `web-system-console`
 * § Exam Method Page): the 检查类型 filter loads from the shared dict 检查类型
 * (resolved by catalog name server-side - the V27 ruling), the 名称/编码 query
 * types collapse into ONE keyword box matched against both columns, and the
 * table pages server-side (newest first). The drawer create/edits one method;
 * a delete refused for live item bindings surfaces the backend's count message
 * verbatim and the row stays.
 *
 * Permission gating: `setting:method:list` gates the page surface (the route
 * itself is menu-granted); each mutation affordance answers to its own F-node
 * string (`setting:method:create/update/delete`).
 */

interface MethodFormValues {
  name: string
  code?: string
  deviceDesc?: string
  sort?: number | null
  remark?: string | null
}

export default function ExamMethodPage() {
  const hasPerm = usePerm()
  const { token } = theme.useToken()
  const [messageApi, contextHolder] = message.useMessage()

  // 检查类型 options (dict 检查类型) + the filter state (defaults to the first value).
  const [modalityOpts, setModalityOpts] = useState<DictItem[]>([])
  const [modality, setModality] = useState<string>('')
  const [keyword, setKeyword] = useState('')

  const [rows, setRows] = useState<ExamMethod[]>([])
  const [total, setTotal] = useState(0)
  const [pageNum, setPageNum] = useState(1)
  const [pageSize, setPageSize] = useState(20)
  const [loading, setLoading] = useState(false)

  const [drawerOpen, setDrawerOpen] = useState(false)
  const [editing, setEditing] = useState<ExamMethod | null>(null)
  const [saving, setSaving] = useState(false)
  const [form] = Form.useForm<MethodFormValues>()

  const load = useCallback(
    async (query: ExamMethodPageQuery) => {
      setLoading(true)
      try {
        const page = await pageExamMethods(query)
        setRows(page.records)
        setTotal(page.total)
      } catch (error) {
        messageApi.error(error instanceof ApiError ? error.msg : '方法列表加载失败')
      } finally {
        setLoading(false)
      }
    },
    [messageApi],
  )

  useEffect(() => {
    let alive = true
    dictItemsById(MODALITY_DICT_ID)
      .then((items) => {
        if (!alive) return
        setModalityOpts(items)
        if (items.length > 0) setModality(items[0].value ?? '')
      })
      .catch(() => {
        if (alive) messageApi.error('检查类型字典加载失败')
      })
    return () => {
      alive = false
    }
  }, [messageApi])

  useEffect(() => {
    if (modality) {
      void load({ modality, keyword: keyword || undefined, pageNum, pageSize })
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [modality, pageNum, pageSize])

  const search = () => {
    setPageNum(1)
    void load({ modality, keyword: keyword || undefined, pageNum: 1, pageSize })
  }

  const openAdd = () => {
    setEditing(null)
    form.resetFields()
    setDrawerOpen(true)
  }

  const openEdit = (row: ExamMethod) => {
    setEditing(row)
    form.setFieldsValue({
      name: row.name,
      code: row.code ?? undefined,
      deviceDesc: row.deviceDesc ?? undefined,
      sort: row.sort,
      remark: row.remark ?? undefined,
    })
    setDrawerOpen(true)
  }

  const save = async () => {
    try {
      const values = await form.validateFields()
      setSaving(true)
      if (editing) {
        await updateExamMethod(editing.id, {
          modality: editing.modality,
          name: values.name,
          code: values.code ?? null,
          deviceDesc: values.deviceDesc?.trim() || null,
          sort: values.sort ?? null,
          enable: editing.enable,
          remark: values.remark ?? null,
        })
        messageApi.success('修改成功')
      } else {
        await createExamMethod({
          modality,
          name: values.name,
          code: values.code ?? null,
          deviceDesc: values.deviceDesc?.trim() || null,
          sort: values.sort ?? null,
          enable: 1,
          remark: values.remark ?? null,
        })
        messageApi.success('添加成功')
      }
      setDrawerOpen(false)
      await load({ modality, keyword: keyword || undefined, pageNum, pageSize })
    } catch (error) {
      if (error instanceof ApiError) {
        // Backend refusals (duplicate code A0400 etc.) surface verbatim.
        messageApi.error(error.msg)
      } else if (error && typeof error === 'object' && 'errorFields' in error) {
        // AntD validation rejection - keep the drawer open on the fields.
        return
      } else {
        messageApi.error('保存失败')
      }
    } finally {
      setSaving(false)
    }
  }

  const remove = async (row: ExamMethod) => {
    try {
      await deleteExamMethod(row.id)
      messageApi.success('删除成功')
      await load({ modality, keyword: keyword || undefined, pageNum, pageSize })
    } catch (error) {
      // The guard's count message ("该方法仍被 N 个检查项目使用…") surfaces verbatim.
      messageApi.error(error instanceof ApiError ? error.msg : '删除失败')
    }
  }

  // the station column defs (console-station-table-web batch 2): comfortable
  // fixed widths (width+minWidth double-pinned, the h-scroll release valve),
  // 没有数据不要显示 — absent values render BLANK (the em-dash filler retires);
  // long text keeps the span cap + native title affordance.
  const columns: ConsoleStationColumn<ExamMethod>[] = [
    { key: 'name', title: '方法', width: 220, render: (row) => (
      <span style={{ display: 'inline-block', maxWidth: 200, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }} title={row.name ?? undefined}>
        {row.name ?? ''}
      </span>
    ) },
    { key: 'code', title: '编码', width: 160, align: 'center', ink: 'secondary', render: (row) => row.code ?? '' },
    { key: 'deviceDesc', title: '设备描述', width: 220, ink: 'secondary', render: (row) => (
      <span style={{ display: 'inline-block', maxWidth: 200, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }} title={row.deviceDesc ?? undefined}>
        {row.deviceDesc ?? ''}
      </span>
    ) },
    { key: 'remark', title: '备注', width: 240, ink: 'secondary', render: (row) => (
      <span style={{ display: 'inline-block', maxWidth: 220, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }} title={row.remark ?? undefined}>
        {row.remark ?? ''}
      </span>
    ) },
  ]

  return (
    <ConsolePage>
      {contextHolder}
      <ConsolePanel>
        <ConsoleToolRow
          trailing={
            hasPerm('setting:method:create') && (
              <ConsoleAddButton label="新建方法" onClick={openAdd} />
            )
          }
        >
          <Select
            aria-label="检查类型"
            style={{ width: 140 }}
            value={modality || undefined}
            onChange={(value) => {
              setModality(value)
              setKeyword('')
              setPageNum(1)
            }}
            options={modalityOpts.map((item) => ({ value: item.value, label: item.value }))}
          />
          <Input
            aria-label="关键词"
            style={{ width: 220 }}
            placeholder="请输入关键词"
            value={keyword}
            onChange={(event) => setKeyword(event.target.value)}
            onPressEnter={search}
          />
          <ConsoleQueryButton onClick={search} />
        </ConsoleToolRow>
        <ConsoleStationTable<ExamMethod>
          rowKey={(row) => row.id}
          loading={loading}
          columns={columns}
          dataSource={rows}
          // Shared ops chrome (2026-11-17, the exam-item review convention): the
          // verbs ride the shell's action column - 删除 carries the delete glyph
          // and the 操作 header gains the right-edge refresh affordance.
          onRefresh={() => void load({ modality, keyword: keyword || undefined, pageNum, pageSize })}
          actions={{
            width: 130,
            render: (row) => (
              <>
                {hasPerm('setting:method:update') && (
                  <ConsoleAction label="编辑" onClick={() => openEdit(row)} />
                )}
                {hasPerm('setting:method:delete') && (
                  <Popconfirm
                    title={`确定删除方法“${row.name}”？`}
                    onConfirm={() => void remove(row)}
                  >
                    <ConsoleAction label="删除" icon="remove" danger onClick={() => undefined} />
                  </Popconfirm>
                )}
              </>
            ),
          }}
        />
        <ConsolePagination
          current={pageNum}
          pageSize={pageSize}
          total={total}
          onChange={(page, size) => {
            setPageNum(page)
            setPageSize(size)
          }}
        />
      </ConsolePanel>

      <Drawer
        title={editing ? '编辑方法' : '新建方法'}
        width={480}
        open={drawerOpen}
        onClose={() => setDrawerOpen(false)}
        closable={{ placement: 'end' }}
        maskClosable={false}
        destroyOnClose
        footer={
          <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
            <Button onClick={() => setDrawerOpen(false)}>取消</Button>
            <Button type="primary" loading={saving} onClick={() => void save()}>
              保存
            </Button>
          </div>
        }
      >
        <Form form={form} layout="vertical">
          {/* 检查类型 echo: plain label row (2026-11-16 ruling - info echoes
              merge into the label, no Form.Item control slot). */}
          <div
            style={{
              display: 'flex',
              alignItems: 'center',
              gap: 8,
              marginBottom: token.marginLG,
              color: token.colorTextHeading,
              fontSize: token.fontSize,
            }}
          >
            检查类型：
            <Tag
              style={{ marginInlineEnd: 0, flex: '0 0 auto', fontSize: token.fontSize, fontWeight: 600 }}
            >
              {editing ? editing.modality : modality}
            </Tag>
          </div>
          <Form.Item
            name="name"
            label="方法名称"
            rules={[{ required: true, message: '方法名称不能为空' }]}
          >
            <Input maxLength={64} />
          </Form.Item>
          <Form.Item name="code" label="方法编码">
            <Input maxLength={32} />
          </Form.Item>
          <Form.Item name="deviceDesc" label="设备描述">
            <Input maxLength={128} placeholder="拉丁文本（供不支持中文的设备）" />
          </Form.Item>
          <Form.Item name="sort" label="排序">
            <InputNumber min={0} style={{ width: '100%' }} />
          </Form.Item>
          <Form.Item name="remark" label="备注">
            <Input.TextArea rows={4} maxLength={255} style={{ minHeight: 32 }} />
          </Form.Item>
        </Form>
      </Drawer>
    </ConsolePage>
  )
}
