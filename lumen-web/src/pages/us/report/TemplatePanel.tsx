import { CheckOutlined, FolderOutlined, FileTextOutlined, SearchOutlined } from '@ant-design/icons'
import { Button, Empty, Input, Modal, Tree, theme } from 'antd'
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
 */
export interface TemplatePanelProps {
  onApply: (content: ReportContent) => void
}

export function TemplatePanel({ onApply }: TemplatePanelProps) {
  const { token } = theme.useToken()
  const [tree, setTree] = useState<ReportTemplateNode[]>([])
  const [keyword, setKeyword] = useState('')
  const [pending, setPending] = useState<ReportTemplateNode | null>(null)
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

  const toTreeData = (nodes: ReportTemplateNode[]): DataNode[] =>
    nodes.map((node) => ({
      key: node.id,
      title: (
        <span style={{ display: 'inline-flex', alignItems: 'center', gap: 6, flex: 1, minWidth: 0 }}>
          <span style={{ flex: 1, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{node.name}</span>
          {node.flag === 1 && (
            <Button
              size="small"
              type="text"
              aria-label="套用"
              onClick={(event) => {
                event.stopPropagation()
                setPending(node)
              }}
            >
              套用
            </Button>
          )}
        </span>
      ),
      icon: node.flag === 0 ? <FolderOutlined /> : <FileTextOutlined />,
      children: node.children ? toTreeData(node.children) : undefined,
    }))

  const confirmApply = () => {
    if (!pending) return
    templateApi
      .applyReportTemplate(pending.id)
      .then((content) => {
        onApply(content)
        setPending(null)
      })
      .catch(() => setPending(null))
  }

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
          <Tree
            showIcon
            blockNode
            selectable={false}
            treeData={toTreeData(filteredTree)}
            defaultExpandAll
          />
        )}
      </div>
      <Modal
        open={pending != null}
        title="套用模板"
        onCancel={() => setPending(null)}
        footer={[
          <Button key="cancel" onClick={() => setPending(null)}>取消</Button>,
          <Button key="ok" type="primary" icon={<CheckOutlined />} onClick={confirmApply}>
            确认套用
          </Button>,
        ]}
      >
        <p style={{ fontSize: 13, color: token.colorTextSecondary, marginBottom: 0 }}>
          套用「{pending?.name}」将按模板骨架重建节区并回填固定所见/意见，当前未保存的书写内容会被覆盖。确认继续？
        </p>
      </Modal>
    </div>
  )
}
