import { Button, Drawer, Empty, Form, Input, InputNumber, Modal, Popconfirm, Select, Tag, Upload, message, theme, TreeSelect } from 'antd'
import { CaretRightOutlined, PlusOutlined } from '@ant-design/icons'
import { useCallback, useEffect, useMemo, useState } from 'react'
import type { Key, MouseEvent as ReactMouseEvent } from 'react'
import {
  createExamBody,
  deleteExamBody,
  listExamBodies,
  updateExamBody,
} from '@/api/exam-body'
import { ApiError } from '@/api/client'
import type { BodyTreeNode, DictItem, ExamBody } from '@/api/types'
import {
  createLesionTag,
  deleteLesionTag,
  listBodyMaps,
  removeBodyMap,
  updateLesionTag,
  upsertBodyMap,
} from '@/api/setting-bodymap'
import type { BodyMapItem, LesionTagItem } from '@/api/setting-bodymap'
import { MODALITY_DICT_ID, TAG_COLOR_DICT_ID } from '@/utils/dict-items'
import { useDictItems } from '@/hooks/use-dict-items'
import { tagColor } from '@/components/station/report/lesion-tag-picker'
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

interface TagFormValues {
  tagName: string
  tagColor: LesionTagItem['tagColor']
  sortNo: number
}

/** The palette failure face: the value is unset, so the swatch itself is neutral. */
const TAG_NEUTRAL_ROW: DictItem = { code: null, value: null, tag: '中性' }

interface ParentOption {
  title: string
  value: number
  children?: ParentOption[]
}

interface MapBody {
  id: number
  name: string
}

export default function ExamBodyPage() {
  const hasPerm = usePerm()
  const { token } = theme.useToken()
  const [messageApi, contextHolder] = message.useMessage()

  const dictItems = useDictItems([MODALITY_DICT_ID, TAG_COLOR_DICT_ID], messageApi)
  const modalityOpts = dictItems[MODALITY_DICT_ID]
  const tagColors = dictItems[TAG_COLOR_DICT_ID]
  const [modality, setModality] = useState<string>('')

  const [bodies, setBodies] = useState<BodyTreeNode[]>([])
  const [bodyMaps, setBodyMaps] = useState<BodyMapItem[]>([])
  const [loading, setLoading] = useState(false)
  const [mapBody, setMapBody] = useState<MapBody | null>(null)
  const [mapModalOpen, setMapModalOpen] = useState(false)
  const [tagModalOpen, setTagModalOpen] = useState(false)
  const [editingTag, setEditingTag] = useState<LesionTagItem | null>(null)
  const [pendingCoord, setPendingCoord] = useState<{ x: number; y: number } | null>(null)
  const [activeTagId, setActiveTagId] = useState<number | null>(null)
  const [savingTag, setSavingTag] = useState(false)
  const [uploadingMap, setUploadingMap] = useState(false)
  const [removingMap, setRemovingMap] = useState(false)
  const [tagForm] = Form.useForm<TagFormValues>()

  // The seed stores the machine token in `value`; `tag` is its display label.
  const tagColorLabel = (color: string): string =>
    tagColors.find((row) => row.value === color)?.tag?.trim() || color || '中性'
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
        const [tree, maps] = await Promise.all([
          listExamBodies(target),
          hasPerm('setting:bodymap:list') ? listBodyMaps(target) : Promise.resolve([]),
        ])
        setBodies(tree)
        setBodyMaps(maps)
      } catch (error) {
        messageApi.error(error instanceof ApiError ? error.msg : '部位列表加载失败')
      } finally {
        setLoading(false)
      }
    },
    [hasPerm, messageApi],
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

  // ===================== body map editor =====================

  const mapByBody = useMemo(() => new Map(bodyMaps.map((row) => [row.bodyId, row])), [bodyMaps])
  const selectedMap = mapBody ? mapByBody.get(mapBody.id) ?? null : null
  const selectedTags = selectedMap?.tags ?? []
  const editingBodyMap = editingBody ? mapByBody.get(editingBody.id) ?? null : null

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

  // EIS-parity placement (user ruling 2026-12-30): with the inline tag form
  // open the click stages the coordinate for the pending save; with a plain
  // selected row the click repositions that tag immediately - the save body is
  // the FULL tag row because LesionTagSaveRequest pins coordX/coordY @NotNull.
  const pickCoordinate = (event: ReactMouseEvent<HTMLDivElement>) => {
    const rect = event.currentTarget.getBoundingClientRect()
    const x = Math.min(Math.max(((event.clientX - rect.left) / rect.width) * 100, 0), 100)
    const y = Math.min(Math.max(((event.clientY - rect.top) / rect.height) * 100, 0), 100)
    const point = { x: Number(x.toFixed(2)), y: Number(y.toFixed(2)) }
    if (tagModalOpen) {
      setPendingCoord(point)
      return
    }
    const activeTag = activeTagId != null
      ? selectedTags.find((row) => row.id === activeTagId) ?? null
      : null
    if (!activeTag) {
      messageApi.info('先在右侧选中一个标签，再点击底图取点')
      return
    }
    void repositionTag(activeTag, point)
  }

  const repositionTag = async (tag: LesionTagItem, point: { x: number; y: number }) => {
    if (!mapBody) return
    try {
      await updateLesionTag(tag.id, {
        bodyId: mapBody.id,
        tagName: tag.tagName,
        tagColor: tag.tagColor,
        coordX: point.x,
        coordY: point.y,
        sortNo: tag.sortNo,
      })
      messageApi.success('点位已更新')
      await loadBodies(modality)
    } catch (error) {
      messageApi.error(error instanceof ApiError ? error.msg : '点位更新失败')
    }
  }

  const openTagForm = (tag: LesionTagItem | null) => {
    setEditingTag(tag)
    tagForm.resetFields()
    tagForm.setFieldsValue({
      tagName: tag?.tagName ?? '',
      tagColor: tag?.tagColor ?? 'BLUE',
      sortNo: tag?.sortNo ?? selectedTags.length + 1,
    })
    setPendingCoord(tag ? { x: Number(tag.coordX), y: Number(tag.coordY) } : null)
    setTagModalOpen(true)
  }

  const saveTag = async () => {
    if (!mapBody || !selectedMap) return
    if (!pendingCoord) {
      messageApi.error('底图点位不能为空：点击底图取点')
      return
    }
    try {
      const values = await tagForm.validateFields()
      setSavingTag(true)
      const body = {
        bodyId: mapBody.id,
        tagName: values.tagName.trim(),
        tagColor: values.tagColor,
        coordX: pendingCoord.x,
        coordY: pendingCoord.y,
        sortNo: values.sortNo,
      }
      if (editingTag) await updateLesionTag(editingTag.id, body)
      else await createLesionTag(body)
      messageApi.success('保存成功')
      setTagModalOpen(false)
      setPendingCoord(null)
      await loadBodies(modality)
    } catch (error) {
      if (error instanceof ApiError) {
        const isName = error.msg.includes('标签名')
        tagForm.setFields([{ name: isName ? 'tagName' : 'tagColor', errors: [error.msg] }])
      } else if (error && typeof error === 'object' && 'errorFields' in error) {
        return
      } else {
        messageApi.error('保存失败')
      }
    } finally {
      setSavingTag(false)
    }
  }

  const removeTag = async (tag: LesionTagItem) => {
    try {
      await deleteLesionTag(tag.id)
      messageApi.success('删除成功')
      await loadBodies(modality)
    } catch (error) {
      messageApi.error(error instanceof ApiError ? error.msg : '删除失败')
    }
  }

  const uploadBaseMap = async (file: File) => {
    if (!mapBody) return
    setUploadingMap(true)
    try {
      await upsertBodyMap(mapBody.id, file)
      messageApi.success('底图已上传')
      await loadBodies(modality)
    } catch (error) {
      messageApi.error(error instanceof ApiError ? error.msg : '底图上传失败')
    } finally {
      setUploadingMap(false)
    }
  }

  const removeBaseMap = async () => {
    if (!mapBody || !selectedMap) return
    setRemovingMap(true)
    try {
      await removeBodyMap(mapBody.id)
      messageApi.success('底图已移除')
      await loadBodies(modality)
    } catch (error) {
      messageApi.error(error instanceof ApiError ? error.msg : '底图移除失败')
    } finally {
      setRemovingMap(false)
    }
  }

  const tagColumns: ConsoleStationColumn<LesionTagItem>[] = [
    {
      key: 'color',
      title: '颜色',
      width: 64,
      align: 'center',
      render: (row) => (
        <span
          aria-label={tagColorLabel(row.tagColor)}
          style={{
            width: 12,
            height: 12,
            borderRadius: '50%',
            display: 'inline-block',
            background: tagColor(token, row.tagColor),
          }}
        />
      ),
    },
    { key: 'tagName', title: '标签', render: (row) => row.tagName },
    {
      key: 'coord',
      title: '坐标',
      align: 'center',
      render: (row) => `${Number(row.coordX).toFixed(2)}, ${Number(row.coordY).toFixed(2)}`,
    },
    { key: 'sortNo', title: '排序', width: 72, align: 'center', render: (row) => row.sortNo },
  ]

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
            width: 220,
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

      {/* tail-group modal chrome (pathology-dialog family): 6px content padding
          and a re-gridded header/close/body — the default 20/24 padding reads
          too airy for a working dialog (user ruling 2026-12-30). */}
      <style>{`
        .setting-bodymap-modal .ant-modal-content {
          display: grid;
          grid-template-columns: minmax(0, 1fr) auto;
          grid-template-areas:
            "header close"
            "body body"
            "footer footer";
          align-items: center;
          padding: 6px;
        }
        .setting-bodymap-modal .ant-modal-header {
          grid-area: header;
          min-width: 0;
          display: flex;
          align-items: center;
          margin-bottom: 0;
          padding: 4px 0 4px 8px;
          background: transparent;
          border-bottom: none;
        }
        .setting-bodymap-modal .ant-modal-title {
          flex: 1 1 auto;
          min-width: 0;
          overflow: hidden;
          white-space: nowrap;
          text-overflow: ellipsis;
          font-size: 16px;
          line-height: 1.25;
        }
        .setting-bodymap-modal .ant-modal-close {
          grid-area: close;
          position: static;
          width: 28px;
          height: 28px;
          margin: 4px 6px 4px 8px;
        }
        .setting-bodymap-modal .ant-modal-body {
          grid-area: body;
          min-width: 0;
          height: 480px;
          padding: 8px 10px 10px;
        }
      `}</style>
      <Modal
        title="部位示意图"
        className="setting-bodymap-modal"
        width={960}
        open={mapModalOpen}
        onCancel={() => setMapModalOpen(false)}
        footer={null}
        destroyOnClose
        zIndex={1100}
      >
        <div style={{ display: 'flex', gap: 20, alignItems: 'stretch', height: '100%' }}>
          <div style={{ width: 360, flex: 'none', overflowY: 'auto' }}>
          {selectedMap?.imageUrl ? (
              <div
                data-testid="coordinate-picker"
                onClick={pickCoordinate}
                style={{
                  position: 'relative',
                  border: `1px solid ${token.colorBorderSecondary}`,
                  borderRadius: token.borderRadiusLG,
                  padding: 10,
                  cursor: 'crosshair',
                }}
              >
                <img
                  src={selectedMap.imageUrl}
                  alt={selectedMap.bodyName}
                  style={{ width: '100%', display: 'block', pointerEvents: 'none' }}
                />
                {selectedTags.map((tag) => (
                  <span
                    key={tag.id}
                    aria-label={`标签点位 ${tag.tagName}`}
                    style={{
                      position: 'absolute',
                      left: `${Number(tag.coordX)}%`,
                      top: `${Number(tag.coordY)}%`,
                      transform: 'translate(-50%, -50%)',
                      width: 14,
                      height: 14,
                      borderRadius: '50%',
                      background: tagColor(token, tag.tagColor),
                      border: activeTagId === tag.id
                        ? `2px solid ${token.colorText}`
                        : `2px solid ${token.colorBgContainer}`,
                    }}
                  />
                ))}
              </div>
            ) : (
              <div
                style={{
                  border: `1px dashed ${token.colorBorder}`,
                  borderRadius: token.borderRadiusLG,
                  padding: 24,
                  textAlign: 'center',
                }}
              >
                <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无底图" />
                {hasPerm('setting:bodymap:update') && (
                  <Upload
                    accept=".png,.jpg,.jpeg,.webp"
                    showUploadList={false}
                    beforeUpload={(file) => {
                      void uploadBaseMap(file)
                      return false
                    }}
                  >
                    <Button type="primary" size="small" loading={uploadingMap}>上传底图</Button>
                  </Upload>
                )}
              </div>
            )}
            {selectedMap?.imageUrl && (
              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8, marginTop: 8 }}>
                {selectedMap && hasPerm('setting:bodymap:delete') && (
                  <Popconfirm title="确定移除底图？" onConfirm={() => void removeBaseMap()}>
                    <Button size="small" danger loading={removingMap}>移除底图</Button>
                  </Popconfirm>
                )}
                {hasPerm('setting:bodymap:update') && (
                  <Upload
                    accept=".png,.jpg,.jpeg,.webp"
                    showUploadList={false}
                    beforeUpload={(file) => {
                      void uploadBaseMap(file)
                      return false
                    }}
                  >
                    <Button size="small" loading={uploadingMap}>更换底图</Button>
                  </Upload>
                )}
              </div>
            )}
          </div>

          <div style={{ flex: 1, minWidth: 0, height: '100%', display: 'flex', flexDirection: 'column', overflowY: 'auto' }}>
          <ConsoleStationTable<LesionTagItem>
            rowKey={(row) => row.id}
            columns={tagColumns}
            dataSource={selectedTags}
            emptyText="暂无标签"
            selectedRowKey={activeTagId}
            onRow={(row) => ({ onClick: () => setActiveTagId(row.id) })}
            actions={{
              width: 90,
              render: (row) => (
                <span style={{ display: 'inline-flex', gap: 4 }}>
                  {hasPerm('setting:bodymap:update') && (
                    <ConsoleAction label="编辑" onClick={() => openTagForm(row)} />
                  )}
                  {hasPerm('setting:bodymap:delete') && (
                    <Popconfirm title={`确定删除标签“${row.tagName}”？`} onConfirm={() => void removeTag(row)}>
                      <ConsoleAction label="删除" icon="remove" danger onClick={() => undefined} />
                    </Popconfirm>
                  )}
                </span>
              ),
            }}
          />
          <Button
            type="dashed"
            block
            icon={<PlusOutlined />}
            style={{ marginTop: 10 }}
            disabled={!selectedMap?.imageUrl || !hasPerm('setting:bodymap:create')}
            onClick={() => openTagForm(null)}
          >
            新增标签
          </Button>
          </div>
        </div>
      </Modal>

      {/* tag add/edit rides its OWN centered modal (user ruling 2026-12-30): the
          editor modal layout never shifts, and the form carries its own base-map
          preview so coordinate picking stays self-contained. zIndex above the
          editor modal (1100). */}
      <Modal
        title={editingTag ? '编辑标签' : '新增标签'}
        width={520}
        open={tagModalOpen}
        onCancel={() => setTagModalOpen(false)}
        destroyOnClose
        zIndex={1200}
        footer={
          <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
            <Button onClick={() => setTagModalOpen(false)}>取消</Button>
            <Button type="primary" loading={savingTag} onClick={() => void saveTag()}>保存</Button>
          </div>
        }
      >
        <Form form={tagForm} layout="vertical">
          <Form.Item name="tagName" label="标签名称" rules={[{ required: true, message: '标签名称不能为空' }]}>
            <Input maxLength={64} placeholder="如 胃体" />
          </Form.Item>
          <Form.Item name="tagColor" label="颜色" rules={[{ required: true, message: '颜色不能为空' }]}>
            {/* EIS-parity swatches (config/tag/index.vue): the color IS the
                control, selection = an offset ring in the swatch's own hue -
                never a filled button that masks the color (user ruling). */}
            <div style={{ display: 'flex', gap: 10 }}>
              {(tagColors.filter((row) => !!row.value).length > 0
                ? tagColors.filter((row): row is DictItem & { value: string } => !!row.value)
                : [TAG_NEUTRAL_ROW]).map((row) => {
                  const value = row.value ?? null
                  const label = tagColorLabel(row.value ?? '')
                  return (
                    <Form.Item key={row.code ?? label} noStyle shouldUpdate>
                      {({ getFieldValue }) => (
                        <button
                          type="button"
                          aria-label={label}
                          aria-pressed={value != null && getFieldValue('tagColor') === value}
                          onClick={value ? () => tagForm.setFieldValue('tagColor', value) : undefined}
                          style={{
                            width: 20,
                            height: 20,
                            borderRadius: '50%',
                            padding: 0,
                            border: 'none',
                            cursor: value ? 'pointer' : 'default',
                            background: value ? tagColor(token, value) : token.colorTextTertiary,
                            boxShadow: value != null && getFieldValue('tagColor') === value
                              ? `0 0 0 2px ${token.colorBgContainer}, 0 0 0 4px ${tagColor(token, value)}`
                              : `0 0 0 1px ${token.colorBorderSecondary}`,
                          }}
                        />
                      )}
                    </Form.Item>
                  )
                })}
            </div>
          </Form.Item>
          <Form.Item label="底图点位（点击底图取点）" required>
            {selectedMap?.imageUrl ? (
              <div
                data-testid="tag-coordinate-picker"
                onClick={pickCoordinate}
                style={{
                  position: 'relative',
                  border: `1px solid ${token.colorBorderSecondary}`,
                  borderRadius: token.borderRadiusLG,
                  padding: 10,
                  cursor: 'crosshair',
                }}
              >
                <img
                  src={selectedMap.imageUrl}
                  alt={`底图 ${selectedMap.bodyName}`}
                  style={{ width: '100%', display: 'block', pointerEvents: 'none' }}
                />
                {pendingCoord && (
                  <span
                    aria-label={`待存点位 ${pendingCoord.x.toFixed(2)}, ${pendingCoord.y.toFixed(2)}`}
                    style={{
                      position: 'absolute',
                      left: `${pendingCoord.x}%`,
                      top: `${pendingCoord.y}%`,
                      transform: 'translate(-50%, -50%)',
                      width: 14,
                      height: 14,
                      borderRadius: '50%',
                      background: token.colorPrimary,
                      border: `2px solid ${token.colorBgContainer}`,
                      opacity: 0.85,
                    }}
                  />
                )}
              </div>
            ) : (
              <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="请先上传底图" />
            )}
            {!pendingCoord && (
              <div style={{ marginTop: 8, fontSize: token.fontSizeSM, color: token.colorWarning }}>
                尚未取点：点击上方底图选取坐标
              </div>
            )}
          </Form.Item>
          <Form.Item name="sortNo" label="排序">
            <InputNumber min={0} style={{ width: 120 }} />
          </Form.Item>
        </Form>
      </Modal>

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
        {/* 示意图 entry rides the EDIT drawer only (user ruling 2026-12-30) - a
            body being CREATED has no id to hang a base map on yet. */}
        {/* 示意图 entry rides the EDIT drawer only (user ruling 2026-12-30) - a
            body being CREATED has no id to hang a base map on yet. The thumbnail
            IS the entry (user ruling: a bare button reads wrong; the preview
            opens the modal, the unconfigured face states the action). */}
        {editingBody && hasPerm('setting:bodymap:list') && (
          <div
            style={{
              marginTop: token.marginSM,
              paddingTop: token.marginSM,
              borderTop: `1px solid ${token.colorBorderSecondary}`,
            }}
          >
            <div style={{ marginBottom: 8, fontSize: token.fontSizeSM, color: token.colorTextSecondary }}>
              部位示意图
            </div>
            <button
              type="button"
              aria-label="示意图配置"
              onClick={() => {
                setMapBody({ id: editingBody.id, name: editingBody.name })
                setMapModalOpen(true)
              }}
              style={{
                display: 'block',
                width: '100%',
                padding: 0,
                border: `1px solid ${editingBodyMap?.imageUrl ? token.colorBorderSecondary : token.colorBorder}`,
                borderRadius: token.borderRadiusLG,
                background: token.colorBgContainer,
                cursor: 'pointer',
                overflow: 'hidden',
              }}
            >
              {editingBodyMap?.imageUrl ? (
                <img
                  src={editingBodyMap.imageUrl}
                  alt={`部位示意图 ${editingBody.name}`}
                  style={{ display: 'block', width: '100%', maxHeight: 140, objectFit: 'contain' }}
                />
              ) : (
                <span
                  style={{
                    display: 'flex',
                    height: 64,
                    alignItems: 'center',
                    justifyContent: 'center',
                    color: token.colorTextTertiary,
                    fontSize: token.fontSizeSM,
                  }}
                >
                  未配置 · 点击设置
                </span>
              )}
            </button>
          </div>
        )}
      </Drawer>
    </ConsolePage>
  )
}
