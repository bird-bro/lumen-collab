import { FileTextOutlined } from '@ant-design/icons'
import { Button, Modal, theme } from 'antd'
import dayjs from 'dayjs'
import type { ReactNode } from 'react'
import type { DictItem } from '@/api/types'
import type { UsOrderView } from '@/api/us-orders'
import { resolveDictLabel } from '@/utils/dict-items'
import { printStripRed } from '@/theme/tokens'

/**
 * The report bench's 申请单 fact sheet (prototype
 * `docs/prototypes/us-report-apply-order.html`): the application-stage view,
 * NOT the registered 导检单. 影像号/检查号/检查室 are deliberately absent — those
 * identifiers exist only after registration/execution. Absent values stay BLANK
 * (the no-filler ruling), and the footer is disabled; the close affordance stays on the header.
 */
export function ApplyOrderModal({
  row,
  genderItems,
  onClose,
  onViewPaperApply,
}: {
  row: UsOrderView | null
  genderItems: DictItem[]
  onClose: () => void
  onViewPaperApply?: () => void
}) {
  const { token } = theme.useToken()
  const stamp = (value?: string | number | null) => {
    if (value == null || value === '') return ''
    const d = dayjs(value)
    return d.isValid() ? d.format('YYYY-MM-DD HH:mm') : ''
  }
  const snap = row?.patientSnapshot
  const genderLabel = snap?.gender != null ? resolveDictLabel(genderItems, snap.gender) : ''
  const admissionBed: ReactNode = (
    <>
      <strong>住院号：</strong>{snap?.admissionNumber ?? ''}
      {'　'}
      <strong>床号：</strong>{snap?.bedNumber ?? ''}
    </>
  )
  const css = `
    .us-apply-modal .ant-modal-content {
      display: grid;
      grid-template-columns: minmax(0, 1fr) auto;
      grid-template-areas:
        "header close"
        "body body";
      align-items: center;
      padding: 0;
      overflow: hidden;
    }
    .us-apply-modal .ant-modal-header {
      grid-area: header;
      display: flex; align-items: center; min-width: 0;
      padding: 4px 0 4px 8px;
      margin-bottom: 0;
      border-bottom: none;
      background: transparent;
    }
    .us-apply-modal .ant-modal-close {
      grid-area: close;
      position: static;
      width: 28px; height: 28px;
      margin: 4px 6px 4px 8px;
    }
    .us-apply-modal .ant-modal-body {
      grid-area: body;
      min-width: 0;
      padding: 20px 24px;
      border-top: 1px solid ${token.colorBorderSecondary};
    }
    .us-apply-modal .ant-modal-title {
      flex: 1 1 auto; min-width: 0;
      display: flex; align-items: center; gap: 12px;
      overflow: hidden; white-space: nowrap; text-overflow: ellipsis;
      font-size: 16px; line-height: 1.25; font-weight: 650;
    }
    .us-apply-modal-title {
      display: inline-flex; align-items: center; gap: 12px;
      min-width: 0;
    }
    .us-apply-paper-btn.ant-btn {
      flex: 0 0 auto;
      display: inline-flex; align-items: center; gap: 6px;
      height: 32px; padding: 0 10px; border-radius: 8px;
      font-size: 14px; line-height: 1;
    }
    .us-apply-paper-btn.ant-btn:disabled {
      color: ${token.colorPrimary};
      background: ${token.colorPrimaryBg};
      border-color: ${token.colorPrimaryBorder};
      opacity: .58;
    }    .us-apply-sheet { color: ${token.colorText}; }
    .us-apply-header { text-align: center; padding-bottom: 16px; }
    .us-apply-title { margin-top: 6px; font-size: 24px; font-weight: 700; letter-spacing: 2px; }
    .us-apply-strip-head { display: flex; justify-content: space-between; gap: 16px; margin-bottom: 6px; }
    .us-apply-strip {
      border-top: 2px solid ${printStripRed}; border-bottom: 2px solid ${token.colorText};
      padding: 8px 0; margin-bottom: 20px; font-size: 15px; line-height: 1.7;
    }
    .us-apply-row { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 2px 4px; margin-top: 2px; }
    .us-apply-cell { min-width: 0; overflow: hidden; white-space: nowrap; text-overflow: ellipsis; }
    .us-apply-cell strong, .us-apply-strip-head strong { font-weight: 700; }
    .us-apply-card { padding: 16px 18px 18px; border: 1px solid ${token.colorText}; border-radius: 3px; }
    .us-apply-info + .us-apply-info { margin-top: 20px; }
    .us-apply-label { font-size: 16px; font-weight: 600; margin-bottom: 10px; }
    .us-apply-text { padding-left: 2em; font-size: 16px; line-height: 1.85; white-space: pre-wrap; overflow-wrap: anywhere; }
    .us-apply-footer { display: flex; justify-content: space-between; gap: 18px; flex-wrap: wrap; padding-top: 20px; margin-top: 22px; border-top: 1px solid ${token.colorBorderSecondary}; }
    .us-apply-foot-item { display: flex; align-items: baseline; gap: 8px; min-width: 180px; }
    .us-apply-foot-label { color: ${token.colorTextSecondary}; font-size: 14px; }
    .us-apply-foot-label::after { content: "："; }
    .us-apply-foot-value { font-size: 16px; overflow-wrap: anywhere; }
    @media (max-width: 900px) {
      .us-apply-row { grid-template-columns: minmax(0, 1fr); }
      .us-apply-cell { white-space: normal; overflow-wrap: anywhere; }
      .us-apply-foot-item { min-width: calc(50% - 12px); }
    }
  `
  return (
    <Modal
      title={(
        <span className="us-apply-modal-title">
          检查申请单
          <Button
            className="us-apply-paper-btn"
            type="default"
            disabled={!onViewPaperApply}
            title={onViewPaperApply ? '查看纸质申请单' : '纸质申请单附件待接入'}
            onClick={onViewPaperApply}
          >
            <FileTextOutlined />
            查看纸质申请单
          </Button>
        </span>
      )}
      open={!!row}
      onCancel={onClose}
      width={900}
      rootClassName="us-apply-modal"
      footer={null}
    >
      <style>{css}</style>
      <article className="us-apply-sheet">
        <header className="us-apply-header">
          <div className="us-apply-title">US检查申请单</div>
        </header>

        <div className="us-apply-strip-head">
          <span><strong>申请科室：</strong>{row?.applyDept ?? ''}</span>
          <span><strong>申请单号：</strong>{row?.applyNo ?? ''}</span>
        </div>

        <div className="us-apply-strip">
          <div className="us-apply-row">
            <span className="us-apply-cell"><strong>姓名：</strong>{snap?.name ?? ''}</span>
            <span className="us-apply-cell"><strong>性别：</strong>{genderLabel}{'　'}<strong>年龄：</strong>{snap?.age ?? ''}</span>
            <span className="us-apply-cell"><strong>联系电话：</strong>{snap?.phone ?? ''}</span>
          </div>
          <div className="us-apply-row">
            <span className="us-apply-cell"><strong>就诊卡号：</strong>{snap?.cardNo ?? ''}</span>
            <span className="us-apply-cell">{admissionBed}</span>
            <span className="us-apply-cell"><strong>患者类型：</strong>{snap?.patientSource ?? ''}</span>
          </div>
        </div>

        <div className="us-apply-card">
          <div className="us-apply-info">
            <div className="us-apply-label">临床诊断</div>
            <div className="us-apply-text">{row?.note ?? ''}</div>
          </div>
          <div className="us-apply-info">
            <div className="us-apply-label">检查项目</div>
            <div className="us-apply-text">{(row?.examItems ?? []).map((item) => item.itemName).join('、')}</div>
          </div>
        </div>

        <footer className="us-apply-footer">
          <div className="us-apply-foot-item">
            <span className="us-apply-foot-label">申请医生</span>
            <span className="us-apply-foot-value">{row?.applyDoctor ?? ''}</span>
          </div>
          <div className="us-apply-foot-item">
            <span className="us-apply-foot-label">申请时间</span>
            <span className="us-apply-foot-value">{stamp(row?.applyTime)}</span>
          </div>
        </footer>
      </article>
    </Modal>
  )
}
