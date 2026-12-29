import { Button, Input, message, Modal } from 'antd'
import { useEffect, useState } from 'react'
import dayjs from 'dayjs'

import { ApiError } from '@/api/client'
import type { ReportCriticalValueView, ReportInstanceView } from './report-contracts'
import { useReportWorkbench } from './report-runtime'

interface CriticalValueDialogProps {
  open: boolean
  orderId: number
  value: ReportCriticalValueView | null
  onClose: () => void
  onSaved: (view: ReportInstanceView) => void
}

/** The report workbench's free-text critical-value close loop. The backend event
 * is the state source; changing a submitted description requires explicit revocation. */
export default function CriticalValueDialog({
  open, orderId, value, onClose, onSaved,
}: CriticalValueDialogProps) {
  const usReportApi = useReportWorkbench().api.report
  const [text, setText] = useState('')
  const [reporting, setReporting] = useState(false)
  const [confirming, setConfirming] = useState(false)
  const confirmed = value?.status === 'CONFIRMED'
  const cancelled = value?.status === 'CANCELLED'
  const cancellable = value?.status === 'REPORTED' || confirmed
  const reportable = !value || cancelled

  useEffect(() => {
    if (open) setText(value?.criticalText ?? '')
  }, [open, value])

  const description = text.trim()
  const canReport = reportable && description.length > 0

  const report = async () => {
    setReporting(true)
    try {
      const view = await usReportApi.reportCriticalValue(orderId, description)
      onSaved(view)
      onClose()
      message.success('危急值已上报')
    } catch (error) {
      message.error(error instanceof ApiError ? error.msg : '危急值上报失败')
    } finally {
      setReporting(false)
    }
  }

  const confirm = async () => {
    setConfirming(true)
    try {
      const view = await usReportApi.confirmCriticalValue(orderId)
      onSaved(view)
      onClose()
      message.success('危急值已确认')
    } catch (error) {
      message.error(error instanceof ApiError ? error.msg : '危急值确认失败')
    } finally {
      setConfirming(false)
    }
  }

  const cancel = async () => {
    setConfirming(true)
    try {
      const view = await usReportApi.cancelCriticalValue(orderId)
      onSaved(view)
      onClose()
      message.success('危急值已撤销')
    } catch (error) {
      message.error(error instanceof ApiError ? error.msg : '危急值撤销失败')
    } finally {
      setConfirming(false)
    }
  }

  const statusTime = cancelled
    ? value?.cancelledAt
    : confirmed ? value?.confirmedAt
      : value?.status === 'REPORTED' ? value?.reportedAt : null
  const statusTimeLabel = cancelled ? '撤销时间' : confirmed ? '确认时间' : '上报时间'

  const footerButtons = [
    <Button key="cancel" onClick={onClose}>取消</Button>,
    cancellable && (
      <Button key="revoke" loading={confirming} onClick={() => void cancel()}>
        撤销
      </Button>
    ),
    value?.status === 'REPORTED' && (
      <Button key="confirm" loading={confirming} onClick={() => void confirm()}>
        确认
      </Button>
    ),
    reportable && (
      <Button key="report" type="primary" loading={reporting} disabled={!canReport} onClick={() => void report()}>
        上报
      </Button>
    ),
  ].filter(Boolean)

  return (
    <>
      <style>{`
        .us-critical-value-modal .ant-modal-content {
          display: grid;
          grid-template-columns: minmax(0, 1fr) auto;
          grid-template-areas:
            "header close"
            "body body"
            "footer footer";
          align-items: center;
          padding: 6px;
        }
        .us-critical-value-modal .ant-modal-header {
          grid-area: header;
          min-width: 0;
          display: flex;
          align-items: center;
          margin-bottom: 0;
          padding: 4px 0 4px 8px;
          background: transparent;
          border-bottom: none;
        }
        .us-critical-value-modal .ant-modal-title {
          flex: 1 1 auto;
          min-width: 0;
          overflow: hidden;
          white-space: nowrap;
          text-overflow: ellipsis;
          font-size: 16px;
          line-height: 1.25;
        }
        .us-critical-value-modal .ant-modal-close {
          grid-area: close;
          position: static;
          width: 28px;
          height: 28px;
          margin: 4px 6px 4px 8px;
        }
        .us-critical-value-modal .ant-modal-body {
          grid-area: body;
          min-width: 0;
          padding: 8px 6px 6px;
        }
        .us-critical-value-modal .ant-modal-footer {
          grid-area: footer;
          margin-top: 0;
          padding: 0 6px 6px;
        }
        .critical-value-footer {
          display: flex;
          align-items: center;
          justify-content: space-between;
          gap: 12px;
          min-width: 0;
        }
        .critical-value-footer-time {
          min-width: 0;
          overflow: hidden;
          white-space: nowrap;
          text-overflow: ellipsis;
          color: rgba(0, 0, 0, 0.45);
          font-size: 13px;
        }
        .critical-value-footer-actions {
          display: inline-flex;
          align-items: center;
          gap: 8px;
          flex: none;
        }
      `}</style>
      <Modal
        className="us-critical-value-modal"
        width={720}
        title="危急值"
        open={open}
        onCancel={onClose}
        maskClosable={false}
        destroyOnHidden
        footer={(
          <div className="critical-value-footer">
            {statusTime && (
              <div className="critical-value-footer-time">
                {statusTimeLabel}：{dayjs(statusTime).format('YYYY-MM-DD HH:mm:ss')}
              </div>
            )}
            <div className="critical-value-footer-actions">{footerButtons}</div>
          </div>
        )}
      >
        <Input.TextArea
          aria-label="危急值描述"
          value={text}
          disabled={!reportable}
          maxLength={255}
          autoSize={{ minRows: 8 }}
          placeholder="根据实际情况填写危急值描述"
          onChange={(event) => setText(event.target.value)}
        />
        <div
          aria-label="危急值描述字数"
          style={{ marginTop: 4, textAlign: 'right', color: 'rgba(0, 0, 0, 0.45)', fontSize: 12 }}
        >
          {text.length}/255
        </div>
      </Modal>
    </>
  )
}
