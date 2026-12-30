import { AutoComplete, Col, Form, Input, Modal, Row, Segmented } from 'antd'
import { useEffect } from 'react'
import type { DictItem } from '@/api/types'
import type { PathologyView, PathologyBackfillBody } from '@/api/endo-reports'
import { HP_RESULT_DICT_ID, SCREEN_RESULT_DICT_ID } from '@/utils/dict-items'
import { useDictItems } from '@/hooks/use-dict-items'

export type PathologyDialogMode = 'edit' | 'backfill'

type ThreeState = string | null

interface PathologyFormValues {
  hbsag: ThreeState
  hcvAb: ThreeState
  hivAb: ThreeState
  tpAb: ThreeState
  hp: ThreeState
  biopsySite?: string | null
  pathologyNo?: string | null
  pathoFinding?: string | null
  pathoImpression?: string | null
}

/** One dialog for both envelopes; backfill locks every non-result control.
 *  The centered-modal form matches the tail-group siblings (申请单/危急值/
 *  改信息/存模板) — the side-drawer anatomy retired per user ruling 2026-12-30. */
export function PathologyDialog({
  open,
  mode,
  pathology,
  biopsyOptions = [],
  saving,
  onClose,
  onSave,
}: {
  open: boolean
  mode: PathologyDialogMode
  pathology: PathologyView | null
  /** Body-map tag names are the configured biopsy-site vocabulary. */
  biopsyOptions?: string[]
  saving?: boolean
  onClose: () => void
  onSave: (values: Record<string, unknown>) => void
}) {
  const dictItems = useDictItems([HP_RESULT_DICT_ID, SCREEN_RESULT_DICT_ID])
  // Seeded result rows use `value` as the machine token and `tag` as the label;
  // a null `value` is not selectable because it has no token to save.
  const resultOptions = (items: DictItem[]) => items.flatMap((item) => (
    item.value ? [{ value: item.value, label: item.tag?.trim() || item.value }] : []
  ))
  const screenOptions = resultOptions(dictItems[SCREEN_RESULT_DICT_ID])
  const hpOptions = resultOptions(dictItems[HP_RESULT_DICT_ID])

  const [form] = Form.useForm<PathologyFormValues>()
  useEffect(() => {
    if (!open) return
    form.setFieldsValue({
      hbsag: pathology?.hbsag ?? null,
      hcvAb: pathology?.hcvAb ?? null,
      hivAb: pathology?.hivAb ?? null,
      tpAb: pathology?.tpAb ?? null,
      hp: pathology?.hp ?? null,
      biopsySite: pathology?.biopsySite ?? undefined,
      pathologyNo: pathology?.pathologyNo ?? undefined,
      pathoFinding: pathology?.pathoFinding ?? undefined,
      pathoImpression: pathology?.pathoImpression ?? undefined,
    })
  }, [form, open, pathology])
  // Backfill is the only post-sign mode today: its result section stays writable.

  const diagnosisLocked = mode !== 'edit'

  const save = async () => {
    const values = await form.validateFields()
    onSave(values as unknown as Record<string, unknown>)
  }

  return (
    <Modal
      className="us-pathology-modal"
      title={mode === 'edit' ? '病理信息' : '病理回填'}
      width={720}
      open={open}
      onCancel={onClose}
      onOk={() => void save()}
      okText="保存"
      cancelText="取消"
      confirmLoading={saving}
      destroyOnHidden
    >
      <Form form={form} layout="vertical">
        {/* the compact single-screen grouping (user rulings 2026-12-30): the
            pathology block LEADS — the backfill writable section sits first —
            the screening pair rides a 2×2 grid below, HP closes it */}
        <Row gutter={12}>
          <Col span={12}>
            <Form.Item name="pathologyNo" label="病理号">
              <Input />
            </Form.Item>
          </Col>
          <Col span={12}>
            <Form.Item name="biopsySite" label="活检部位">
              {/* AutoComplete over the body-map tag vocabulary (EIS fills free
                  text): suggestions when 部位管理 has tags, free typing always —
                  a bare Select answers nothing when no tags are configured */}
              <AutoComplete
                allowClear
                disabled={diagnosisLocked}
                options={[...new Set(biopsyOptions)].map((site) => ({ value: site }))}
              />
            </Form.Item>
          </Col>
        </Row>
        <Form.Item name="pathoFinding" label="病理所见">
          <Input.TextArea rows={3} />
        </Form.Item>
        <Form.Item name="pathoImpression" label="病理诊断">
          <Input.TextArea rows={3} />
        </Form.Item>
        <Row gutter={12}>
          <Col span={12}>
            <Form.Item name="hbsag" label="乙肝表面抗原（HBsAg）">
              <Segmented options={[...screenOptions]} disabled={diagnosisLocked} />
            </Form.Item>
          </Col>
          <Col span={12}>
            <Form.Item name="hcvAb" label="丙肝抗体（抗-HCV）">
              <Segmented options={[...screenOptions]} disabled={diagnosisLocked} />
            </Form.Item>
          </Col>
          <Col span={12}>
            <Form.Item name="hivAb" label="艾滋抗体（抗-HIV）">
              <Segmented options={[...screenOptions]} disabled={diagnosisLocked} />
            </Form.Item>
          </Col>
          <Col span={12}>
            <Form.Item name="tpAb" label="梅毒抗体（TP）">
              <Segmented options={[...screenOptions]} disabled={diagnosisLocked} />
            </Form.Item>
          </Col>
          <Col span={12}>
            <Form.Item name="hp" label="幽门螺杆菌（HP）">
              <Segmented options={[...hpOptions]} disabled={diagnosisLocked} />
            </Form.Item>
          </Col>
        </Row>
      </Form>
    </Modal>
  )
}

export type { PathologyBackfillBody, PathologyView }
