import { Button, Drawer, Empty, Form, Input, InputNumber, Popconfirm, Select, Spin, Tree, Upload, message, theme } from 'antd'
import type { DataNode } from 'antd/es/tree'
import { useCallback, useEffect, useMemo, useState } from 'react'
import { ApiError } from '@/api/client'
import { listExamBodies } from '@/api/exam-body'
import {
  createLesionTag,
  deleteLesionTag,
  listBodyMaps,
  removeBodyMap,
  updateLesionTag,
  upsertBodyMap,
} from '@/api/setting-bodymap'
import type { BodyMapItem, LesionTagItem } from '@/api/setting-bodymap'
import type { BodyTreeNode } from '@/api/types'
import { MODALITY_DICT_ID } from '@/utils/dict-items'
import { useDictItems } from '@/hooks/use-dict-items'
import { usePerm } from '@/utils/perm'
import { ConsolePanel, ConsolePage, ConsoleStationTable, ConsoleToolRow } from '@/pages/system/console-shell'

interface TagFormValues {
  tagName: string
  tagColor: LesionTagItem['tagColor']
  sortNo: number
}

const PALETTE: LesionTagItem['tagColor'][] = ['BLUE', 'GREEN', 'AMBER']
const PALETTE_LABELS: Record<LesionTagItem['tagColor'], string> = {
  BLUE: '蓝',
  GREEN: '绿',
  AMBER: '琥珀',
}

export default function BodyMapPage() {
  const hasPerm = usePerm()
  const { token } = theme.useToken()
  const [messageApi, contextHolder] = message.useMessage()
  const modalityOpts = useDictItems([MODALITY_DICT_ID], messageApi)[MODALITY_DICT_ID]
  const [modality, setModality] = useState<string>('ENDO')
  const [bodies, setBodies] = useState<BodyTreeNode[]>([])
  const [bodyMaps, setBodyMaps] = useState<BodyMapItem[]>([])
  const [loading, setLoading] = useState(false)
  const [selectedBody, setSelectedBody] = useState<BodyTreeNode | null>(null)
  const [tagDrawerOpen, setTagDrawerOpen] = useState(false)
  const [editingTag, setEditingTag] = useState<LesionTagItem | null>(null)
  const [coordinate, setCoordinate] = useState<{ x: number; y: number } | null>(null)
  const [saving, setSaving] = useState(false)
  const [uploading, setUploading] = useState(false)
  const [removingMap, setRemovingMap] = useState(false)
  const [tagForm] = Form.useForm<TagFormValues>()

  const loadPage = useCallback(async (target: string) => {
    setLoading(true)
    try {
      const [tree, maps] = await Promise.all([listExamBodies(target), listBodyMaps(target)])
      setBodies(tree)
      setBodyMaps(maps)
    } catch (error) {
      messageApi.error(error instanceof ApiError ? error.msg : '配置加载失败')
    } finally {
      setLoading(false)
    }
  }, [messageApi])

  useEffect(() => {
    void loadPage(modality)
  }, [modality, loadPage])

  const mapByBody = useMemo(() => new Map(bodyMaps.map((row) => [row.bodyId, row])), [bodyMaps])
  const selectedMap = selectedBody ? mapByBody.get(selectedBody.id) ?? null : null
  const selectedTags = selectedMap?.tags ?? []

  const treeData = useMemo<DataNode[]>(() => {
    const build = (nodes: BodyTreeNode[]): DataNode[] => nodes.map((node) => {
      const map = mapByBody.get(node.id)
      const status = map?.imageUrl
        ? `示意图 ✓ · 标签 ${map.tags.length}`
        : map?.tags.length
          ? `标签 ${map.tags.length} · 未配置示意图`
          : '未配置'
      return {
        key: node.id,
        title: (
          <span style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
            {node.name}
            <span style={{ fontSize: 11, color: map ? token.colorPrimary : token.colorTextTertiary }}>{status}</span>
          </span>
        ),
        children: node.children.length > 0 ? build(node.children) : undefined,
      }
    })
    return build(bodies)
  }, [bodies, mapByBody, token])

  const openTagDrawer = (tag: LesionTagItem | null) => {
    setEditingTag(tag)
    tagForm.resetFields()
    tagForm.setFieldsValue({
      tagName: tag?.tagName ?? '',
      tagColor: tag?.tagColor ?? 'BLUE',
      sortNo: tag?.sortNo ?? selectedTags.length + 1,
    })
    setCoordinate(tag ? { x: Number(tag.coordX), y: Number(tag.coordY) } : null)
    setTagDrawerOpen(true)
  }

  const pickCoordinate = (event: React.MouseEvent<HTMLDivElement>) => {
    const rect = event.currentTarget.getBoundingClientRect()
    const x = Math.min(Math.max(((event.clientX - rect.left) / rect.width) * 100, 0), 100)
    const y = Math.min(Math.max(((event.clientY - rect.top) / rect.height) * 100, 0), 100)
    setCoordinate({
      x: Number(x.toFixed(2)),
      y: Number(y.toFixed(2)),
    })
  }

  const saveTag = async () => {
    if (!selectedBody || !selectedMap) return
    if (!coordinate) {
      messageApi.error('底图点位不能为空')
      return
    }
    try {
      const values = await tagForm.validateFields()
      setSaving(true)
      const body = {
        bodyId: selectedBody.id,
        tagName: values.tagName.trim(),
        tagColor: values.tagColor,
        coordX: coordinate.x,
        coordY: coordinate.y,
        sortNo: values.sortNo,
      }
      if (editingTag) await updateLesionTag(editingTag.id, body)
      else await createLesionTag(body)
      messageApi.success('保存成功')
      setTagDrawerOpen(false)
      await loadPage(modality)
    } catch (error) {
      if (error instanceof ApiError) {
        const isName = error.msg.includes('标签名')
        tagForm.setFields([{
          name: isName ? 'tagName' : 'tagColor',
          errors: [error.msg],
        }])
      } else if (error && typeof error === 'object' && 'errorFields' in error) {
        return
      } else {
        messageApi.error('保存失败')
      }
    } finally {
      setSaving(false)
    }
  }

  const removeTag = async (tag: LesionTagItem) => {
    try {
      await deleteLesionTag(tag.id)
      messageApi.success('删除成功')
      await loadPage(modality)
    } catch (error) {
      messageApi.error(error instanceof ApiError ? error.msg : '删除失败')
    }
  }

  const uploadBaseMap = async (file: File) => {
    if (!selectedBody) return
    setUploading(true)
    try {
      await upsertBodyMap(selectedBody.id, file)
      messageApi.success('底图已上传')
      await loadPage(modality)
    } catch (error) {
      messageApi.error(error instanceof ApiError ? error.msg : '底图上传失败')
    } finally {
      setUploading(false)
    }
  }

  const removeBaseMap = async () => {
    if (!selectedBody || !selectedMap) return
    setRemovingMap(true)
    try {
      await removeBodyMap(selectedBody.id)
      messageApi.success('底图已移除')
      await loadPage(modality)
    } catch (error) {
      messageApi.error(error instanceof ApiError ? error.msg : '底图移除失败')
    } finally {
      setRemovingMap(false)
    }
  }

  const columns = [
    {
      key: 'color',
      title: '颜色',
      width: 64,
      render: (row: LesionTagItem) => (
        <span
          aria-label={PALETTE_LABELS[row.tagColor]}
          style={{
            width: 12, height: 12, borderRadius: '50%', display: 'inline-block',
            background: row.tagColor === 'BLUE' ? token.colorPrimary : row.tagColor === 'GREEN' ? token.colorSuccess : token.colorWarning,
          }}
        />
      ),
    },
    { key: 'tagName', title: '标签名称', render: (row: LesionTagItem) => row.tagName },
    {
      key: 'coord',
      title: '点位坐标（x%, y%）',
      render: (row: LesionTagItem) => `${Number(row.coordX).toFixed(2)}, ${Number(row.coordY).toFixed(2)}`,
    },
    { key: 'sortNo', title: '排序', width: 72, align: 'center' as const, render: (row: LesionTagItem) => row.sortNo },
  ]

  return (
    <ConsolePage>
      {contextHolder}
      <ConsolePanel>
        <ConsoleToolRow>
          <Select
            aria-label="检查类型"
            style={{ width: 130 }}
            value={modality}
            onChange={setModality}
            options={modalityOpts.map((item) => ({ value: item.value!, label: item.value! }))}
          />
        </ConsoleToolRow>
        <div style={{ display: 'grid', gridTemplateColumns: '340px 1fr', gap: 12, padding: 12, alignItems: 'start' }}>
          <section aria-label="检查部位" style={{ border: `1px solid ${token.colorBorderSecondary}`, borderRadius: 8, background: token.colorBgContainer }}>
            <div style={{ padding: '12px 14px', fontWeight: 600, borderBottom: `1px solid ${token.colorBorderSecondary}` }}>检查部位</div>
            <div style={{ padding: 8, minHeight: 320 }}>
              {loading ? <Spin /> : <Tree blockNode treeData={treeData} defaultExpandAll onSelect={(keys) => {
                const id = Number(keys[0])
                const find = (nodes: BodyTreeNode[]): BodyTreeNode | null => {
                  for (const node of nodes) {
                    if (node.id === id) return node
                    const child = find(node.children)
                    if (child) return child
                  }
                  return null
                }
                setSelectedBody(find(bodies))
              }} />}
            </div>
          </section>

          {selectedBody ? (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 12, minWidth: 0 }}>
              <section aria-label="底图配置" style={{ border: `1px solid ${token.colorBorderSecondary}`, borderRadius: 8, background: token.colorBgContainer }}>
                <div style={{ display: 'flex', alignItems: 'center', gap: 10, padding: '12px 16px', borderBottom: `1px solid ${token.colorBorderSecondary}` }}>
                  <strong>底图</strong>
                  <span style={{ color: token.colorTextTertiary, fontSize: 12 }}>部位「{selectedBody.name}」（{modality}）</span>
                  <span style={{ marginLeft: 'auto', display: 'inline-flex', gap: 8 }}>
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
                        <Button size="small" loading={uploading}>{selectedMap?.imageUrl ? '更换底图' : '上传底图'}</Button>
                      </Upload>
                    )}
                  </span>
                </div>
                <div style={{ display: 'grid', gridTemplateColumns: '420px 1fr', gap: 20, padding: 16 }}>
                  {selectedMap?.imageUrl ? (
                    <div style={{ border: `1px solid ${token.colorBorderSecondary}`, borderRadius: 8, padding: 10 }}>
                      <img src={selectedMap.imageUrl} alt={selectedMap.bodyName} style={{ width: '100%', display: 'block' }} />
                    </div>
                  ) : (
                    <Empty description="暂无底图" style={{ gridArea: 'auto', border: `1px dashed ${token.colorBorder}`, borderRadius: 8, padding: 24 }} />
                  )}
                  <div style={{ display: 'flex', flexDirection: 'column', gap: 8, fontSize: 13 }}>
                    {selectedMap?.imageUrl && <div><strong>更新时间</strong> {selectedMap.updateTime ?? ''}</div>}
                    <div><strong>格式</strong> PNG / JPG / WEBP，建议 ≥ 800px 宽</div>
                    <div><strong>消费方</strong> 内镜报告「部位示意图」按登记单检查部位取本配置；其他科室可复用</div>
                  </div>
                </div>
              </section>

              <section aria-label="病灶标签" style={{ border: `1px solid ${token.colorBorderSecondary}`, borderRadius: 8, background: token.colorBgContainer }}>
                <div style={{ display: 'flex', alignItems: 'center', gap: 10, padding: '12px 16px', borderBottom: `1px solid ${token.colorBorderSecondary}` }}>
                  <strong>病灶标签</strong>
                  <span style={{ color: token.colorTextTertiary, fontSize: 12 }}>标签自带颜色与底图点位；贴图时选标签即继承</span>
                  <span style={{ marginLeft: 'auto' }}>
                    <Button type="primary" size="small" disabled={!selectedMap?.imageUrl || !hasPerm('setting:bodymap:create')} onClick={() => openTagDrawer(null)}>＋ 新增标签</Button>
                  </span>
                </div>
                <ConsoleStationTable<LesionTagItem>
                  rowKey={(row) => row.id}
                  columns={columns}
                  dataSource={selectedTags}
                  emptyText="暂无标签"
                  actions={{
                    width: 110,
                    render: (row) => (
                      <span style={{ display: 'inline-flex', gap: 4 }}>
                        {hasPerm('setting:bodymap:update') && (
                          <Button type="text" size="small" onClick={() => openTagDrawer(row)}>编辑</Button>
                        )}
                        {hasPerm('setting:bodymap:delete') && (
                          <Popconfirm title={`确定删除标签“${row.tagName}”？`} onConfirm={() => void removeTag(row)}>
                            <Button type="text" size="small" danger>删除</Button>
                          </Popconfirm>
                        )}
                      </span>
                    ),
                  }}
                />
              </section>
            </div>
          ) : (
            <section style={{ border: `1px solid ${token.colorBorderSecondary}`, borderRadius: 8, background: token.colorBgContainer, minHeight: 420 }}>
              <Empty description="请选择检查部位" style={{ marginTop: 140 }} />
            </section>
          )}
        </div>
      </ConsolePanel>

      <Drawer
        title={`${editingTag ? '编辑标签' : '新增标签'} — 部位「${selectedBody?.name ?? ''}」`}
        width={540}
        open={tagDrawerOpen}
        onClose={() => setTagDrawerOpen(false)}
        maskClosable={false}
        destroyOnClose
        footer={
          <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
            <Button onClick={() => setTagDrawerOpen(false)}>取消</Button>
            <Button type="primary" loading={saving} onClick={() => void saveTag()}>保存</Button>
          </div>
        }
      >
        <Form form={tagForm} layout="vertical">
          <Form.Item name="tagName" label="标签名称" rules={[{ required: true, message: '标签名称不能为空' }]}>
            <Input maxLength={64} placeholder="如 胃体" />
          </Form.Item>
          <Form.Item name="tagColor" label="颜色" rules={[{ required: true, message: '颜色不能为空' }]}>
            <div style={{ display: 'flex', gap: 10 }}>
              {PALETTE.map((color) => (
                <Form.Item key={color} noStyle shouldUpdate>
                  {({ getFieldValue }) => (
                    <Button
                      type={getFieldValue('tagColor') === color ? 'primary' : 'default'}
                      onClick={() => tagForm.setFieldValue('tagColor', color)}
                    >
                      <span
                        aria-hidden
                        style={{
                          width: 10, height: 10, borderRadius: '50%', display: 'inline-block', marginRight: 6,
                          background: color === 'BLUE' ? token.colorPrimary : color === 'GREEN' ? token.colorSuccess : token.colorWarning,
                        }}
                      />
                      {PALETTE_LABELS[color]}
                    </Button>
                  )}
                </Form.Item>
              ))}
            </div>
          </Form.Item>
          <Form.Item label="底图点位（点击底图取点）" required>
            {selectedMap?.imageUrl ? (
              <div
                data-testid="coordinate-picker"
                onClick={pickCoordinate}
                style={{ position: 'relative', border: `1px solid ${token.colorBorderSecondary}`, borderRadius: 8, padding: 10, cursor: 'crosshair' }}
              >
                <img src={selectedMap.imageUrl} alt={selectedMap.bodyName} style={{ width: '100%', display: 'block', pointerEvents: 'none' }} />
                {coordinate && (
                  <span
                    aria-label={`底图点位 ${coordinate.x.toFixed(2)}, ${coordinate.y.toFixed(2)}`}
                    style={{
                      position: 'absolute', left: `${coordinate.x}%`, top: `${coordinate.y}%`,
                      transform: 'translate(-50%, -50%)', width: 14, height: 14, borderRadius: '50%',
                      background: token.colorPrimary, border: `2px solid ${token.colorBgContainer}`,
                    }}
                  />
                )}
              </div>
            ) : (
              <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="请先上传底图" />
            )}
            <div style={{ marginTop: 8, fontSize: 12, color: token.colorTextSecondary }}>
              {coordinate ? `coord_x ${coordinate.x.toFixed(2)}% · coord_y ${coordinate.y.toFixed(2)}%（点击可重取）` : ''}
            </div>
          </Form.Item>
          <Form.Item name="sortNo" label="排序">
            <InputNumber min={0} style={{ width: 120 }} />
          </Form.Item>
        </Form>
        <div style={{ background: token.colorPrimaryBg, color: token.colorPrimary, padding: '10px 14px', borderRadius: 8, fontSize: 12 }}>
          同一部位内标签名称不可重复；颜色仅 蓝/绿/琥珀（红保留给临床警示）。
        </div>
      </Drawer>
    </ConsolePage>
  )
}

