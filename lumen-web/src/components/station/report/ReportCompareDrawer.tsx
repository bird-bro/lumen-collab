import { Button, Empty, Image, Modal, Spin, message, theme } from 'antd'
import { CloseOutlined } from '@ant-design/icons'
import { Fragment, useEffect, useMemo, useState, type ReactNode } from 'react'
import { useReportWorkbench } from './report-runtime'
import type { ReportContent, ReportHistoryDetail, ReportHistoryItem, ReportImageItem } from './report-contracts'
import { GENDER_DICT_ID, resolveDictLabel } from '@/utils/dict-items'
import { useDictItems } from '@/hooks/use-dict-items'

/** The current report's compare snapshot — the page assembles it from live state. */
export interface CompareCurrentColumn {
  accessionNo: string | null
  examItemName: string | null
  patientName: string | null
  gender: number | null
  signedAt: string | null
  signedByName: string | null
  content: ReportContent
  images: ReportImageItem[]
}

/** The 所见/意见 pair a write-back carries, with the source report's naming anchors. */
export interface CompareWritePair {
  findingsText: string | null
  impression: string | null
}

export interface CompareWriteSource {
  accessionNo: string | null
  examItemName: string | null
}

interface CompareColumn extends CompareCurrentColumn {
  key: string
  source: 'current' | 'picked'
  reportId?: number
}

const hasWritePair = (col: CompareColumn) =>
  Boolean((col.content.findingsText ?? '').trim() || (col.content.impression ?? '').trim())

const writePairOf = (col: CompareColumn): CompareWritePair => ({
  findingsText: col.content.findingsText ?? null,
  impression: col.content.impression ?? null,
})

/**
 * The compare drawer in the per-report panel form (us-report-compare-redesign,
 * user ruling 2026-12-16 方案 A — prototype docs/prototypes/us-compare-drawer-layouts.html):
 * one panel per report — header with meta + hide/restore (min one panel), body in the
 * print-sheet density (per-section two-column measure grid, prose, thumbnails). Each
 * panel mirrors its OWN stored skeleton — no cross-report measure union. The drawer
 * never mutates content — write-back rides onWriteBack (the page owns the state).
 */
export function ReportCompareDrawer({
  open,
  onClose,
  picked,
  current,
  editable,
  detailReader,
  onWriteBack,
}: {
  open: boolean
  onClose: () => void
  picked: ReportHistoryItem[]
  current: CompareCurrentColumn | null
  editable: boolean
  /** Optional read seam; absent keeps the history/same-name contract unchanged. */
  detailReader?: (reportId: number) => Promise<ReportHistoryDetail>
  onWriteBack: (mode: 'replace' | 'insert', pair: CompareWritePair, source: CompareWriteSource) => void
}) {
  const { api, bodyHeadings } = useReportWorkbench()
  const reportApi = api.report
  const { token } = theme.useToken()
  const dicts = useDictItems([GENDER_DICT_ID])
  const [pickedColumns, setPickedColumns] = useState<CompareColumn[]>([])
  const [loading, setLoading] = useState(false)
  const [hidden, setHidden] = useState<Set<string>>(new Set())

  // fresh details per open; hide/restore operates on the resolved set only
  useEffect(() => {
    if (!open) return undefined
    let alive = true
    setHidden(new Set())
    setLoading(true)
    Promise.all(
      picked.map(async (row) => {
        const read = detailReader ?? reportApi.readReportHistoryDetail
        const detail = await read(row.reportId)
        return {
          key: String(row.reportId),
          source: 'picked' as const,
          reportId: row.reportId,
          accessionNo: row.accessionNo,
          examItemName: row.examItemName,
          patientName: row.patientName,
          gender: row.gender,
          signedAt: row.signedAt,
          signedByName: row.signedByName,
          content: detail.content,
          images: detail.images,
        }
      }),
    )
      .then((cols) => {
        if (alive) setPickedColumns(cols)
      })
      .catch(() => {
        if (alive) setPickedColumns([])
      })
      .finally(() => {
        if (alive) setLoading(false)
      })
    return () => {
      alive = false
    }
  }, [open, picked, detailReader])

  const columns = useMemo<CompareColumn[]>(() => {
    const base: CompareColumn[] = current ? [{ key: 'current', source: 'current', ...current }] : []
    return base.concat(pickedColumns)
  }, [current, pickedColumns])
  const included = useMemo(() => columns.filter((col) => !hidden.has(col.key)), [columns, hidden])
  const hiddenColumns = useMemo(() => columns.filter((col) => hidden.has(col.key)), [columns, hidden])

  // the last remaining panel cannot be hidden
  const hide = (key: string) => {
    if (included.length <= 1) {
      message.warning('至少保留一份报告面板')
      return
    }
    setHidden((prev) => new Set(prev).add(key))
  }
  const restore = (key: string) => {
    setHidden((prev) => {
      const next = new Set(prev)
      next.delete(key)
      return next
    })
  }

  const genderLabel = (col: CompareColumn) =>
    col.gender != null ? resolveDictLabel(dicts[GENDER_DICT_ID], col.gender) : ''

  const panelBorderStyle = (col: CompareColumn): React.CSSProperties =>
    col.source === 'current'
      ? { borderColor: token.colorPrimary, boxShadow: `inset 0 0 0 1px ${token.colorPrimary}` }
      : { borderColor: token.colorBorderSecondary }

  // the meta grammar mirrors the page's patient strip (.pf .k 15px label / .v 16px value)
  const metaItem = (label: string, sel: string, value: ReactNode) => (
    <span style={{ display: 'inline-flex', alignItems: 'baseline', gap: 6 }}>
      <span style={{ color: token.colorTextTertiary, fontSize: 15, flex: 'none' }}>{label}</span>
      <span data-meta={sel} style={{ color: token.colorText, fontWeight: 500 }}>{value}</span>
    </span>
  )

  const panelNode = (col: CompareColumn) => (
    <div
      key={col.key}
      data-compare-panel={col.key}
      style={{
        width: 430,
        flexShrink: 0,
        border: '1px solid',
        borderRadius: 8,
        boxShadow: token.boxShadowTertiary,
        overflow: 'hidden',
        display: 'flex',
        flexDirection: 'column',
        background: token.colorBgContainer,
        ...panelBorderStyle(col),
      }}
    >
      <div
        style={{
          position: 'relative',
          padding: '12px 14px 10px',
          background: token.colorFillQuaternary,
          borderBottom: `1px solid ${token.colorBorderSecondary}`,
        }}
      >
        <div data-meta="exam" style={{ fontSize: 16, fontWeight: 700, paddingRight: 74 }}>{col.examItemName}</div>
        <div style={{ display: 'flex', flexWrap: 'wrap', gap: '2px 14px', alignItems: 'baseline', marginTop: 5 }}>
          {metaItem('患者', 'patient', [col.patientName, genderLabel(col)].filter(Boolean).join(' / '))}
          {metaItem('签发时间', 'signedAt', <span style={{ fontFamily: 'monospace' }}>{col.signedAt}</span>)}
          {metaItem('检查号', 'acc', <span style={{ fontFamily: 'monospace' }}>{col.accessionNo}</span>)}
          {metaItem('报告医生', 'doctor', col.signedByName)}
        </div>
        {col.source === 'current' ? (
          <span
            style={{
              position: 'absolute', top: 0, right: 0, padding: '0 8px',
              fontSize: 12, lineHeight: '20px', color: token.colorWhite,
              background: token.colorPrimary, borderRadius: '0 0 0 4px',
            }}
          >
            当前
          </span>
        ) : (
          <>
            <Button
              aria-label="移出对比"
              type="text"
              size="small"
              icon={<CloseOutlined />}
              style={{ position: 'absolute', top: 6, right: 8, color: token.colorTextTertiary }}
              onClick={() => hide(col.key)}
            />
            {editable && hasWritePair(col) && (
              <div style={{ marginTop: 8, display: 'flex', gap: 8 }}>
                <Button
                  size="small"
                  onClick={() => onWriteBack('replace', writePairOf(col), { accessionNo: col.accessionNo, examItemName: col.examItemName })}
                >
                  替换
                </Button>
                <Button
                  size="small"
                  onClick={() => onWriteBack('insert', writePairOf(col), { accessionNo: col.accessionNo, examItemName: col.examItemName })}
                >
                  插入
                </Button>
              </div>
            )}
          </>
        )}
      </div>
      <div style={{ padding: '4px 14px 12px' }}>
        {(col.content?.sections ?? []).map((section) => (
          <Fragment key={section.name}>
            <div
              data-compare-section={section.name}
              style={{
                display: 'flex', alignItems: 'center', gap: 8,
                margin: '10px -14px 6px', padding: '5px 14px',
                background: token.colorFillQuaternary, fontSize: 16, fontWeight: 600, color: token.colorText,
              }}
            >
              <span style={{ width: 3, height: 12, background: token.colorPrimary, borderRadius: 2 }} />
              {section.name}
            </div>
            <div
              style={{
                display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 1,
                background: token.colorBorderSecondary, border: `1px solid ${token.colorBorderSecondary}`,
                borderRadius: 6, overflow: 'hidden',
              }}
            >
              {(section.measures ?? []).map((measure) => (
                <div
                  key={measure.code || measure.label}
                  style={{
                    display: 'flex', justifyContent: 'space-between', alignItems: 'baseline', gap: 8,
                    padding: '6px 10px', background: token.colorBgContainer, minWidth: 0,
                  }}
                >
                  <span style={{ color: token.colorText, fontSize: 16, whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                    {measure.label}
                  </span>
                  <span style={{ fontSize: 16, fontWeight: 500, fontVariantNumeric: 'tabular-nums', whiteSpace: 'nowrap' }}>
                    <span data-mv>{measure.value || ''}</span>
                    {measure.unit && <span style={{ fontSize: 12, fontWeight: 400, color: token.colorTextTertiary, marginLeft: 2 }}>{measure.unit}</span>}
                  </span>
                </div>
              ))}
            </div>
          </Fragment>
        ))}
        <div style={{ marginTop: 10 }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 4, fontSize: 16, fontWeight: 600, color: token.colorText, marginBottom: 4 }}>
            <span style={{ color: token.colorPrimary, fontSize: 12 }}>▎</span>{bodyHeadings.finding}
          </div>
          <div style={{ fontSize: 16, lineHeight: 1.9, whiteSpace: 'pre-wrap', color: token.colorText, wordBreak: 'break-word' }}>
            {col.content.findingsText}
          </div>
        </div>
        <div style={{ marginTop: 10 }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 4, fontSize: 16, fontWeight: 600, color: token.colorText, marginBottom: 4 }}>
            <span style={{ color: token.colorPrimary, fontSize: 12 }}>▎</span>{bodyHeadings.impression}
          </div>
          <div style={{ fontSize: 16, lineHeight: 1.9, whiteSpace: 'pre-wrap', color: token.colorText, wordBreak: 'break-word' }}>
            {col.content.impression}
          </div>
        </div>
        {col.images.length > 0 && (
          <div style={{ display: 'flex', flexWrap: 'wrap', gap: 6, marginTop: 10 }}>
            {col.images.map((image) => (
              <Image
                key={image.id}
                src={image.url}
                alt={`贴图 ${image.numberNo}`}
                width={64}
                height={64}
                style={{ objectFit: 'cover', borderRadius: 6, flexShrink: 0 }}
              />
            ))}
          </div>
        )}
      </div>
    </div>
  )

  return (
    <Modal
      open={open}
      title={included.length > 1 ? '检查对比' : '检查详情'}
      width="min(1300px, 96vw)"
      centered
      onCancel={onClose}
      footer={null}
      styles={{ body: { maxHeight: 'calc(100vh - 170px)', overflow: 'auto', padding: '4px 16px 16px' } }}
    >
      {columns.length === 0 && !loading ? (
        <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无报告" style={{ margin: '40px 0' }} />
      ) : (
        <>
          {hiddenColumns.length > 0 && (
            <div style={{ display: 'flex', flexWrap: 'wrap', gap: 8, padding: '2px 4px 0' }}>
              {hiddenColumns.map((col) => (
                <Button
                  key={col.key}
                  size="small"
                  type="dashed"
                  onClick={() => restore(col.key)}
                >
                  + 恢复「{col.examItemName} {col.accessionNo}」
                </Button>
              ))}
            </div>
          )}
          {loading ? (
            <div style={{ flex: 1, display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
              <Spin />
            </div>
          ) : (
            <div style={{ display: 'flex', gap: 14, alignItems: 'flex-start', padding: '8px 4px 4px', overflowX: 'auto', flex: 1, minHeight: 0 }}>
              {included.map(panelNode)}
            </div>
          )}
        </>
      )}
    </Modal>
  )
}

export default ReportCompareDrawer
