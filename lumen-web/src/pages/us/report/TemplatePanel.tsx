import { FolderOutlined, FileTextOutlined, SearchOutlined } from '@ant-design/icons'
import { Empty, Input, Modal, Tree, theme } from 'antd'
import type { DataNode } from 'antd/es/tree'
import { useEffect, useMemo, useState } from 'react'
import * as templateApi from '@/api/us-report-template'
import type { ReportTemplateNode } from '@/api/us-report-template'
import type { ReportContent } from '@/api/us-report'

/**
 * The template tree + apply surface (us-report-workflow-web task 4.3 —
 * the client-driven apply per ruling #9: the server only exposes the
 * content skeleton, the writing surface owns the confirm-before-overwrite
 * dialog and the local content replacement).
 *
 * The apply verb rides a plain text op (the prototype's `.op` span), NOT
 * a Button inside a Tree node — rc-tree's row container swallows nested
 * button clicks. The confirm is the imperative Modal.confirm (the
 * patients-page precedent), avoiding a nested controlled Modal.
 */
export interface TemplatePanelProps {
  onApply: (content: ReportContent) => void
}

export function TemplatePanel({ onApply }: TemplatePanelProps) {
  const { token } = theme.useToken()
  const [tree, setTree] = useState<ReportTemplateNode[]>([])
  const [keyword, setKeyword] = useState('')
  const [loading, setLoading] = useState(false)

  useEffect(() => {
    let alive = true
    setLoading(true)
    templateApi
      .listReportTemplates('US')
      .then((nodes) => {
        if (alive) setTree(nodes)
      })
      .catch(() => {
        // the honest-empty degrade: a failed Feign read shows an empty
        // tree rather than blocking the page
        if (alive) setTree([])
      })
      .finally(() => {
        if (alive) setLoading(false)
      })
    return () => {
      alive = false
    }
  }, [])

  const filteredTree = useMemo(() => {
    if (!keyword.trim()) return tree
    const kw = keyword.trim()
    const walk = (nodes: ReportTemplateNode[]): ReportTemplateNode[] =>
      nodes
        .map((node) => {
          if (node.flag === 0) {
            const children = node.children ? walk(node.children) : []
            return children.length ? { ...node, children } : null
          }
          return node.name.includes(kw) ? node : null
        })
        .filter((node): node is ReportTemplateNode => node != null)
    return walk(tree)
  }, [tree, keyword])

  const askApply = (node: ReportTemplateNode) => {
    Modal.confirm({
      title: '套用模板',
      content: `套用「${node.name}」将按模板骨架重建节区并回填固定所见/意见，当前未保存的书写内容会被覆盖。确认继续？`,
      okText: '确认套用',
      cancelText: '取消',
      onOk: () =>
        templateApi
          .applyReportTemplate(node.id)
          .then((content) => onApply(content))
          .catch(() => undefined),
    })
  }

  const toTreeData = (nodes: ReportTemplateNode[]): DataNode[] =>
    nodes.map((node) => ({
      key: node.id,
      title: (
        <span
          style={{ display: 'inline-flex', alignItems: 'center', gap: 6, flex: 1, minWidth: 0 }}
          onDoubleClick={() => node.flag === 1 && askApply(node)}
        >
          <span style={{ flex: 1, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{node.name}</span>
          {node.flag === 1 && (
            <span
              role="button"
              aria-label={`套用 ${node.name}`}
              onClick={(event) => {
                event.stopPropagation()
                askApply(node)
              }}
              style={{
                flex: 'none', fontSize: 12, color: token.colorPrimary, cursor: 'pointer',
                padding: '0 6px', borderRadius: 4,
              }}
            >
              套用
            </span>
          )}
          {node.sectionCount != null && (
            <span style={{ flex: 'none', fontSize: 11, color: token.colorTextTertiary }}>{node.sectionCount}节</span>
          )}
        </span>
      ),
      icon: node.flag === 0 ? <FolderOutlined /> : <FileTextOutlined />,
      children: node.children ? toTreeData(node.children) : undefined,
    }))

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 8, height: '100%', minHeight: 0 }}>
      <Input
        aria-label="模板搜索"
        allowClear
        size="small"
        placeholder="搜索模板名"
        prefix={<SearchOutlined style={{ color: token.colorTextTertiary, fontSize: 12 }} />}
        value={keyword}
        onChange={(event) => setKeyword(event.target.value)}
      />
      <div style={{ flex: 1, minHeight: 0, overflowY: 'auto' }}>
        {filteredTree.length === 0 && !loading ? (
          <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无模板" style={{ margin: '12px 0' }} />
        ) : (
          <Tree showIcon blockNode selectable={false} treeData={toTreeData(filteredTree)} defaultExpandAll />
        )}
      </div>
      <div style={{ fontSize: 11, color: token.colorTextTertiary, lineHeight: 1.5 }}>
        套用 = 按模板重建节区（覆盖前确认）
      </div>
    </div>
  )
}
