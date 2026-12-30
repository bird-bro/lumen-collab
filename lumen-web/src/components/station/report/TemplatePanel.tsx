import { FileOutlined, FolderOutlined, FileTextOutlined, SearchOutlined, StarOutlined } from '@ant-design/icons'
import { TemplateAppendIcon, TemplateReplaceIcon } from '@/components/ops-icons'
import { Button, Empty, Input, Segmented, Tooltip, Tree, theme } from 'antd'
import type { DataNode } from 'antd/es/tree'
import { useEffect, useMemo, useState } from 'react'
import { useReportWorkbench } from './report-runtime'
import type { ReportContent, ReportTemplateNode } from './report-contracts'
import { deriveExpandedKeys } from './template-expand'

/**
 * The template tree + apply surface (us-report-workflow-web task 4.3 —
 * the client-driven apply per ruling #9: the server only exposes the
 * content skeleton, the writing surface owns the local content replacement).
 */
export type TemplateScope = 'public' | 'personal'

export interface TemplatePanelProps {
  /** 替换: the picked content REBUILDS the writing surface. */
  onApply: (content: ReportContent) => void
  /** 追加: the picked content MERGES into the current document
   * (the page owns the current content, so the concat is its seam). */
  onAppend: (content: ReportContent) => void
  /** the selected knowledge-base scope (the parent owns it so a save can switch tabs). */
  scope: TemplateScope
  /** The page's scope writer (the save action sets 个人 after a successful save). */
  onScopeChange: (scope: TemplateScope) => void
  /** Parent-driven reload token (a save bumps it after switching to 个人). */
  refreshKey?: number
  /** The order's backend expand keys (the body-anchor hit chain) — the public
   * tree opens exactly these folders; empty/undefined = the one-level fallback. */
  anchorKeys?: number[]
  /** the signed-report view (2026-12-08): the verbs hide — a signed document takes
   * no template writes until the explicit 修改报告 re-open. */
  readOnly?: boolean
  /** the save-as-template opener: the search-row's right-end star opens the
   * page-owned save modal; rendered only when provided. */
  onSaveAsTemplate?: () => void
}

export function TemplatePanel({
  onApply,
  onAppend,
  scope,
  onScopeChange,
  refreshKey = 0,
  readOnly,
  anchorKeys,
  onSaveAsTemplate,
}: TemplatePanelProps) {
  const workbench = useReportWorkbench()
  const templateApi = workbench.api.template
  const { token } = theme.useToken()
  const [tree, setTree] = useState<ReportTemplateNode[]>([])
  const [keyword, setKeyword] = useState('')
  const [loading, setLoading] = useState(false)
  // Controlled expansion (us-template-body-expand 2026-12-21): replacing the
  // latent defaultExpandAll mount-time no-op — rc-tree only reads it at mount
  // and this tree mounts on empty async data. The personal scope is never
  // anchor-driven; manual toggles survive until a re-derivation trigger.
  const [expandedKeys, setExpandedKeys] = useState<number[]>([])

  useEffect(() => {
    let alive = true
    setLoading(true)
    const loader = scope === 'personal'
      ? templateApi.listPersonalReportTemplates(workbench.modality)
      : templateApi.listReportTemplates(workbench.modality)
    loader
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
  }, [scope, refreshKey])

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

  useEffect(() => {
    setExpandedKeys(deriveExpandedKeys(filteredTree, scope === 'public' ? anchorKeys ?? [] : [], keyword))
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [filteredTree, anchorKeys, scope, keyword])

  // the apply verbs ride plain text ops (the prototype's `.op` span), NOT
  // Buttons inside Tree nodes — rc-tree's row container swallows nested
  // button clicks. The click applies DIRECTLY (user ruling 2026-12-07: the
  // overwrite-confirm modal retires — the writing surface owns the result).
  const applyNow = (node: ReportTemplateNode, mode: 'replace' | 'append') => {
    // the signed view takes no template writes (the 2026-12-08 read-only gate)
    if (readOnly) return
    const loader = scope === 'personal'
      ? templateApi.applyPersonalReportTemplate(node.id)
      : templateApi.applyReportTemplate(node.id)
    void loader
      .then((content) => (mode === 'replace' ? onApply(content) : onAppend(content)))
      .catch(() => undefined)
  }

  const toTreeData = (nodes: ReportTemplateNode[]): DataNode[] =>
    nodes.map((node) => ({
      key: node.id,
      title: (
        <span
          // the title shrinks inside the wrapper's flex row — the verb icons
          // pin the RIGHT edge so unequal name lengths never shift them
          style={{ display: 'flex', flex: 1, minWidth: 0, alignItems: 'center', gap: 6 }}
          onDoubleClick={() => node.flag === 1 && applyNow(node, 'replace')}
        >
          <span style={{ flex: 1, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{node.name}</span>
          {node.flag === 1 && !readOnly && (
            // the verb pair (user ruling 2026-12-07): 替换 rebuilds, 追加 merges
            // in — the glyphs port the EIS TemplateTree's own op icons verbatim.
            // Still role=button spans, NOT nested <button>s — rc-tree's row
            // container swallows those.
            <>
              <span
                role="button"
                aria-label={`替换 ${node.name}`}
                title="替换"
                onClick={(event) => {
                  event.stopPropagation()
                  applyNow(node, 'replace')
                }}
                style={{
                  flex: 'none', fontSize: 16, color: token.colorPrimary, cursor: 'pointer',
                  padding: '0 4px', borderRadius: 4, display: 'inline-flex', alignItems: 'center',
                }}
              >
                <TemplateReplaceIcon />
              </span>
              <span
                role="button"
                aria-label={`追加 ${node.name}`}
                title="追加"
                onClick={(event) => {
                  event.stopPropagation()
                  applyNow(node, 'append')
                }}
                style={{
                  flex: 'none', fontSize: 16, color: token.colorPrimary, cursor: 'pointer',
                  padding: '0 4px', borderRadius: 4, display: 'inline-flex', alignItems: 'center',
                }}
              >
                <TemplateAppendIcon />
              </span>
            </>
          )}
        </span>
      ),
      // the leaf kinds ride DISTINCT icons (user ruling 2026-12-07): the
      // sectioned template = the text document, the prose 普通模板 = the
      // plain file; folders keep the folder glyph
      icon: node.flag === 0
        ? <FolderOutlined />
        : node.sectionCount != null
          ? <FileTextOutlined />
          : <FileOutlined />,
      children: node.children ? toTreeData(node.children) : undefined,
    }))

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 8, height: '100%', minHeight: 0 }}>
      <Segmented
        block
        value={scope}
        onChange={(value) => onScopeChange(value as TemplateScope)}
        options={[
          { label: '公共', value: 'public' },
          { label: '个人', value: 'personal' },
        ]}
      />
      <div style={{ display: 'flex', alignItems: 'center', gap: 4, minWidth: 0 }}>
        <Input
          aria-label="模板搜索"
          allowClear
          size="small"
          placeholder="搜索模板名"
          prefix={<SearchOutlined style={{ color: token.colorTextTertiary, fontSize: 12 }} />}
          value={keyword}
          onChange={(event) => setKeyword(event.target.value)}
          style={{ flex: 1, minWidth: 0 }}
        />
        {onSaveAsTemplate && (
          <Tooltip title="另存为模板">
            <Button
              type="text"
              size="small"
              aria-label="另存为模板"
              icon={<StarOutlined />}
              disabled={readOnly}
              onClick={onSaveAsTemplate}
              style={{ flex: 'none' }}
            />
          </Tooltip>
        )}
      </div>
      <div style={{ flex: 1, minHeight: 0, overflowY: 'auto', padding: '0 2px' }}>
        {/* the tree rows stay ONE line (user ruling 2026-12-07): with showIcon
            rc-tree renders the node icon INSIDE the content-wrapper as an
            inline-block, and a block-level title would always start on the
            NEXT line — so the wrapper itself becomes the flex row: iconEle is
            a fixed item, the title shrinks (min-width: 0) and the name
            ellipsizes inside */}
        <style>{`
          .tpl-tree .ant-tree-treenode { flex-wrap: nowrap !important; align-items: center; }
          .tpl-tree .ant-tree-node-content-wrapper { display: flex !important; align-items: center; flex: 1 1 0 !important; min-width: 0; overflow: hidden; white-space: nowrap; }
          .tpl-tree .ant-tree-iconEle { flex: none; }
          .tpl-tree .ant-tree-title { flex: 1 1 0 !important; min-width: 0; overflow: hidden; white-space: nowrap; }
        `}</style>
        {filteredTree.length === 0 && !loading ? (
          <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无模板" style={{ margin: '12px 0' }} />
        ) : (
          <Tree className="tpl-tree" showIcon blockNode selectable={false} treeData={toTreeData(filteredTree)} expandedKeys={expandedKeys} onExpand={(keys) => setExpandedKeys(keys as number[])} style={{ fontSize: 16 }} />
        )}
      </div>
    </div>
  )
}
