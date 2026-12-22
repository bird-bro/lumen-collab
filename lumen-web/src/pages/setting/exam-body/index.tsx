import { Button, Drawer, Form, Input, InputNumber, Popconfirm, Select, Tag, message, theme, TreeSelect } from 'antd'
import { CaretRightOutlined } from '@ant-design/icons'
import { useCallback, useEffect, useMemo, useState } from 'react'
import type { Key } from 'react'
import {
  createExamBody,
  deleteExamBody,
  listExamBodies,
  updateExamBody,
} from '@/api/exam-body'
import { ApiError } from '@/api/client'
import type { BodyTreeNode, ExamBody } from '@/api/types'
import { MODALITY_DICT_ID } from '@/utils/dict-items'
import { useDictItems } from '@/hooks/use-dict-items'
import { usePerm } from '@/utils/perm'
import {
  ConsoleAction,
  ConsoleAddButton,
  ConsolePage,
  ConsolePanel,
  ConsoleQueryButton,
  ConsoleStationColumn,
  ConsoleStationTable,
  ConsoleToolRow,
} from '@/pages/system/console-shell'

/**
 * 检查部位 page (body-tree-unify task 2.1; spec delta `web-system-console`
 * § Exam Body Page): the in-page 部位分组 layer retired - ONE tree from
 * `listExamBodies(modality)` covers the whole modality (former groups are
 * ordinary top-level nodes), so the page is a single tree editor. The tool row
 * carries 新建根部位 + the 检查类型 select + the 部位 keyword filter
 * (prune-to-hits-plus-ancestors); every node carries 新建子部位/编辑/删除
 * (`setting:body:*`, the delete glyph) and a refused delete surfaces the
 * backend's blocking message. The 编辑 drawer's 上级部位 is a tree picker
 * excluding the edited node's own subtree (a parent-under-own-descendant move
 * would cycle the pair out of the server's tree render).
 */

/** AntD tree-row shape: the API keeps `children` on every node, but rc-table
 * reads an EMPTY array as "has children" and renders a dead collapsed expand
 * button on the leaf - strip empties so leaves render clean. */
type BodyTreeRow = Omit<BodyTreeNode, 'children'> & { children?: BodyTreeRow[] }
const toTreeRows = (nodes: BodyTreeNode[]): BodyTreeRow[] =>
  nodes.map(({ children, ...rest }) => ({
    ...rest,
    ...(children.length > 0 ? { children: toTreeRows(children) } : {}),
  }))

interface BodyFormValues {
  upId?: number | null
  name: string
  code?: string
  deviceBodyPart?: string
  sort?: number | null
  remark?: string
}

interface ParentOption {
  title: string
  value: number
  children?: ParentOption[]
}

export default function ExamBodyPage() {
  const hasPerm = usePerm()
  const { token } = theme.useToken()
  const [messageApi, contextHolder] = message.useMessage()

  const modalityOpts = useDictItems([MODALITY_DICT_ID], messageApi)[MODALITY_DICT_ID]
  const [modality, setModality] = useState<string>('')

  const [bodies, setBodies] = useState<BodyTreeNode[]>([])
  const [loading, setLoading] = useState(false)
  const [bodyDrawerOpen, setBodyDrawerOpen] = useState(false)
  const [editingBody, setEditingBody] = useState<ExamBody | null>(null)
  const [bodySaving, setBodySaving] = useState(false)
  const [bodyForm] = Form.useForm<BodyFormValues>()

  // 部位 fuzzy filter (draft commits on 查询/Enter, users-page idiom):
  // client-side prune-to-match over the loaded forest - no new API contract.
  const [nameDraft, setNameDraft] = useState('')
  const [nameFilter, setNameFilter] = useState('')

  const loadBodies = useCallback(
    async (target: string) => {
      setLoading(true)
      try {
        setBodies(await listExamBodies(target))
      } catch (error) {
        messageApi.error(error instanceof ApiError ? error.msg : '部位列表加载失败')
      } finally {
        setLoading(false)
      }
    },
    [messageApi],
  )

  // the 检查类型 vocabulary rides the session batch; the default filter selects
  // the first modality once the map lands (a failed batch leaves the empty set).
  useEffect(() => {
    if (modalityOpts.length > 0) setModality(modalityOpts[0].value ?? '')
  }, [modalityOpts])

  useEffect(() => {
    if (modality) {
      void loadBodies(modality)
    }
  }, [modality, loadBodies])

  // Context switch invalidates the name filter - a stale keyword would read as
  // "no rows" on a fresh modality.
  useEffect(() => {
    setNameDraft('')
    setNameFilter('')
  }, [modality])

  // 查询 commits the draft keyword; the fuzzy match itself applies client-side
  // over the loaded forest.
  const runQuery = () => {
    setNameFilter(nameDraft)
    void loadBodies(modality)
  }

  // Expansion is controlled and re-opens every level on refetch (the per-
  // modality dataset is small); users may still collapse rows.
  const [expandedKeys, setExpandedKeys] = useState<Key[]>([])
  useEffect(() => {
    const keys: Key[] = []
    const walk = (nodes: BodyTreeNode[]) => {
      for (const node of nodes) {
        // only expandable rows ride the controlled keys - a leaf forced into
        // expandedRowKeys makes AntD render a dead expand button on it
        if (node.children.length > 0) {
          keys.push(node.id)
          walk(node.children)
        }
      }
    }
    walk(bodies)
    setExpandedKeys(keys)
  }, [bodies])

  // Prune-to-match keyword filter: a hit keeps its ancestor chain (肺 under
  // 胸部 still shows 胸部); branches without a match drop entirely.
  const filteredBodies = useMemo(() => {
    if (!nameFilter) return bodies
    const prune = (nodes: BodyTreeNode[]): BodyTreeNode[] => {
      const kept: BodyTreeNode[] = []
      for (const node of nodes) {
        const children = prune(node.children)
        if (node.name.includes(nameFilter) || children.length > 0) {
          kept.push({ ...node, children })
        }
      }
      return kept
    }
    return prune(bodies)
  }, [bodies, nameFilter])

  const bodyTreeRows = useMemo(() => toTreeRows(filteredBodies), [filteredBodies])

  // the station tree grammar (console-station-table-web batch 3b): the forest
  // flattens to the VISIBLE row sequence (depth-first, only expanded branches
  // recurse); each visible row carries its depth for the first cell's indent.
  const toggleExpanded = useCallback((id: number) => {
    setExpandedKeys((prev) =>
      prev.includes(id) ? prev.filter((key) => key !== id) : [...prev, id],
    )
  }, [])
  interface BodyVisibleRow extends BodyTreeRow {
    depth: number
  }
  const visibleBodyRows = useMemo(() => {
    const rows: BodyVisibleRow[] = []
    const walk = (nodes: BodyTreeRow[], depth: number) => {
      for (const node of nodes) {
        rows.push({ ...node, depth })
        if (node.children && node.children.length > 0 && expandedKeys.includes(node.id)) {
          walk(node.children, depth + 1)
        }
      }
    }
    walk(bodyTreeRows, 0)
    return rows
  }, [bodyTreeRows, expandedKeys])

  // ===================== body CRUD =====================

  const openBodyAdd = (parent: { id: number } | null) => {
    setEditingBody(null)
    bodyForm.resetFields()
    bodyForm.setFieldsValue({ upId: parent?.id ?? null })
    setBodyDrawerOpen(true)
  }

  const openBodyEdit = (row: ExamBody) => {
    setEditingBody(row)
    bodyForm.setFieldsValue({
      upId: row.upId,
      name: row.name,
      code: row.code ?? undefined,
      deviceBodyPart: row.deviceBodyPart ?? undefined,
      sort: row.sort,
      remark: row.remark ?? undefined,
    })
    setBodyDrawerOpen(true)
  }

  const saveBody = async () => {
    try {
      const values = await bodyForm.validateFields()
      setBodySaving(true)
      if (editingBody) {
        await updateExamBody(editingBody.id, {
          modality: editingBody.modality,
          upId: values.upId ?? null,
          name: values.name,
          code: values.code ?? null,
          deviceBodyPart: values.deviceBodyPart?.trim() || null,
          sort: values.sort ?? null,
          enable: editingBody.enable,
          remark: values.remark ?? null,
        })
        messageApi.success('修改成功')
      } else {
        await createExamBody({
          modality,
          upId: values.upId ?? null,
          name: values.name,
          deviceBodyPart: values.deviceBodyPart?.trim() || null,
          code: values.code ?? null,
          sort: values.sort ?? null,
          enable: 1,
          remark: values.remark ?? null,
        })
        messageApi.success('添加成功')
      }
      setBodyDrawerOpen(false)
      await loadBodies(modality)
    } catch (error) {
      if (error instanceof ApiError) {
        messageApi.error(error.msg)
      } else if (error && typeof error === 'object' && 'errorFields' in error) {
        return
      } else {
        messageApi.error('保存失败')
      }
    } finally {
      setBodySaving(false)
    }
  }

  const removeBody = async (row: ExamBody) => {
    try {
      await deleteExamBody(row.id)
      messageApi.success('删除成功')
      await loadBodies(modality)
    } catch (error) {
      // "该部位下仍有子部位…" surfaces verbatim; the node stays in the tree.
      messageApi.error(error instanceof ApiError ? error.msg : '删除失败')
    }
  }

  // The 上级部位 tree data: the whole forest minus the edited node's own
  // subtree (skipping the node drops its descendants with it).
  const parentTreeData = useMemo<ParentOption[]>(() => {
    const build = (nodes: BodyTreeNode[]): ParentOption[] =>
      nodes.flatMap((node) =>
        editingBody && node.id === editingBody.id
          ? []
          : [{ title: node.name, value: node.id, children: build(node.children) }],
      )
    return build(bodies)
  }, [bodies, editingBody])

  const bodyColumns: ConsoleStationColumn<BodyVisibleRow>[] = [
    {
      key: 'name',
      title: '部位',
      width: 260,
      render: (node) => (
        <div style={{ display: 'flex', alignItems: 'center', gap: 4, minWidth: 0, paddingLeft: node.depth * 16 }}>
          {node.children && node.children.length > 0 ? (
            <button
              type="button"
              data-tree-toggle
              aria-label={expandedKeys.includes(node.id) ? `收起 ${node.name}` : `展开 ${node.name}`}
              aria-expanded={expandedKeys.includes(node.id)}
              onClick={(event) => {
                event.stopPropagation()
                toggleExpanded(node.id)
              }}
              style={{ border: 'none', background: 'none', padding: 0, cursor: 'pointer', display: 'inline-flex', flex: 'none', color: token.colorTextTertiary }}
            >
              <CaretRightOutlined
                style={{ fontSize: 12, transform: expandedKeys.includes(node.id) ? 'rotate(90deg)' : undefined, transition: 'transform 0.15s' }}
              />
            </button>
          ) : (
            <span style={{ width: 12, flex: 'none' }} />
          )}
          <span style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{node.name}</span>
        </div>
      ),
    },
    {
      // 编码 header (user request 2026-11-16; the drawer label stays 部位编码);
      // 创建时间 left the list (2026-11-17 - the catalogs are
      // initialization-imported data).
      key: 'code',
      title: '编码',
      width: 160,
      align: 'center',
      ink: 'secondary',
      render: (node) => node.code ?? '',
    },
    {
      // 设备 (exam-body-device-field-cleanup): the single MWL device-facing field,
      // the DICOM Body Part term in monospace (the ids-row exception).
      key: 'device',
      title: '设备',
      width: 200,
      align: 'center',
      ink: 'secondary',
      render: (node) =>
        node.deviceBodyPart ? (
          <span style={{ fontFamily: 'monospace' }}>{node.deviceBodyPart}</span>
        ) : (
          ''
        ),
    },
    // 排序 left the table (user ruling 2026-11-16 - the drawer field stays);
    // the 备注 column (user request 2026-11-16) takes its slot — the span cap +
    // native title keeps long prose reachable, absent renders BLANK.
    {
      key: 'remark',
      title: '备注',
      width: 220,
      render: (node) => (
        <span style={{ display: 'inline-block', maxWidth: 200, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }} title={node.remark ?? undefined}>
          {node.remark ?? ''}
        </span>
      ),
    },
  ]

  return (
    <ConsolePage>
      {contextHolder}
      <ConsolePanel>
        <ConsoleToolRow
          trailing={
            hasPerm('setting:body:create') && (
              <ConsoleAddButton label="新建根部位" onClick={() => openBodyAdd(null)} />
            )
          }
        >
          <Select
            aria-label="检查类型"
            style={{ width: 130 }}
            value={modality || undefined}
            onChange={(value) => setModality(value)}
            options={modalityOpts.map((item) => ({ value: item.value, label: item.value }))}
          />
          <Input
            allowClear
            style={{ width: 220 }}
            placeholder="部位"
            aria-label="部位模糊查询"
            value={nameDraft}
            onChange={(event) => setNameDraft(event.target.value)}
            onPressEnter={runQuery}
          />
          <ConsoleQueryButton onClick={runQuery} />
        </ConsoleToolRow>
        <ConsoleStationTable<BodyVisibleRow>
          rowKey={(node) => node.id}
          loading={loading}
          columns={bodyColumns}
          dataSource={visibleBodyRows}
          onRefresh={() => void loadBodies(modality)}
          actions={{
            width: 170,
            render: (node) => (
              <>
                {hasPerm('setting:body:create') && (
                  <ConsoleAction
                    label="新建子部位"
                    icon="folderAdd"
                    onClick={() => openBodyAdd(node)}
                  />
                )}
                {hasPerm('setting:body:update') && (
                  <ConsoleAction label="编辑" onClick={() => openBodyEdit(node)} />
                )}
                {hasPerm('setting:body:delete') && (
                  <Popconfirm
                    title={`确定删除部位“${node.name}”？`}
                    onConfirm={() => void removeBody(node)}
                  >
                    <ConsoleAction label="删除" icon="remove" danger onClick={() => undefined} />
                  </Popconfirm>
                )}
              </>
            ),
          }}
        />
      </ConsolePanel>

      {/* 部位抽屉 */}
      <Drawer
        title={editingBody ? '编辑部位' : '新建部位'}
        width={480}
        open={bodyDrawerOpen}
        onClose={() => setBodyDrawerOpen(false)}
        closable={{ placement: 'end' }}
        maskClosable={false}
        destroyOnClose
        footer={
          <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
            <Button onClick={() => setBodyDrawerOpen(false)}>取消</Button>
            <Button type="primary" loading={bodySaving} onClick={() => void saveBody()}>
              保存
            </Button>
          </div>
        }
      >
        <Form form={bodyForm} layout="vertical">
          {/* 检查类型 echo: plain label row (info echoes merge into the label,
              no Form.Item control slot). */}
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
              {editingBody ? editingBody.modality : modality}
            </Tag>
          </div>
          <Form.Item name="upId" label="上级部位">
            <TreeSelect
              allowClear
              treeDefaultExpandAll
              placeholder="无（顶层）"
              treeData={parentTreeData}
            />
          </Form.Item>
          <Form.Item
            name="name"
            label="部位"
            rules={[{ required: true, message: '部位不能为空' }]}
          >
            <Input maxLength={64} />
          </Form.Item>
          <Form.Item name="code" label="部位编码">
            <Input maxLength={32} />
          </Form.Item>
          <Form.Item name="deviceBodyPart" label="部位token">
            <Input maxLength={32} placeholder="DICOM 标准部位词（如 CHEST/ABDOMEN）" />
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
