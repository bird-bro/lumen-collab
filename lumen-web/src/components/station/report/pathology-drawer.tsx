import { Button, Drawer, Form, Input, Segmented, Select, theme } from 'antd'
import { useEffect } from 'react'
import type { PathologyView, PathologyBackfillBody } from '@/api/endo-reports'

export type PathologyDrawerMode = 'edit' | 'backfill'

type ThreeState = 'NEGATIVE' | 'POSITIVE' | 'NOT_CHECKED' | null

interface PathologyFormValues {
  hbsag: ThreeState
  hcvAb: ThreeState
  hivAb: ThreeState
  tpAb: ThreeState
  hp: 'NEGATIVE' | 'POSITIVE' | 'NOT_TESTED' | null
  biopsySite?: string | null
  pathologyNo?: string | null
  pathoFinding?: string | null
  pathoImpression?: string | null
}

/** One drawer for both envelopes; backfill locks every non-result control. */
export function PathologyDrawer({
  open,
  mode,
  patientName,
  accessionNo,
  pathology,
  biopsyOptions = [],
  saving,
  onClose,
  onSave,
}: {
  open: boolean
  mode: PathologyDrawerMode
  patientName?: string | null
  accessionNo?: string | null
  pathology: PathologyView | null
  /** Body-map tag names are the configured biopsy-site vocabulary. */
  biopsyOptions?: string[]
  saving?: boolean
  onClose: () => void
  onSave: (values: Record<string, unknown>) => void
}) {
  const [form] = Form.useForm<PathologyFormValues>()
  const { token } = theme.useToken()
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

  const screenOptions = [
    { value: 'NEGATIVE', label: '阴性' },
    { value: 'POSITIVE', label: '阳性' },
    { value: 'NOT_CHECKED', label: '未查' },
  ] as const
  const hpOptions = [
    { value: 'NEGATIVE', label: '阴性' },
    { value: 'POSITIVE', label: '阳性' },
    { value: 'NOT_TESTED', label: '未做' },
  ] as const

  const save = async () => {
    const values = await form.validateFields()
    onSave(values as unknown as Record<string, unknown>)
  }

  return (
    <Drawer
      title="病理与感染信息"
      width={540}
      open={open}
      onClose={onClose}
      maskClosable={false}
      destroyOnClose
      styles={{ body: { display: 'flex', flexDirection: 'column', gap: 12, paddingBottom: 12 } }}
      footer={
        <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
          <Button onClick={onClose}>取消</Button>
          <Button type="primary" loading={saving} onClick={() => void save()}>保存</Button>
        </div>
      }
    >
      <div style={{ color: token.colorTextTertiary, fontSize: 12, display: 'flex', justifyContent: 'space-between' }}>
        <span>{[patientName, accessionNo].filter(Boolean).join(' · ')}</span>
        <span>{mode === 'edit' ? '诊断中可编辑' : '签发后仅结果段可编辑'}</span>
      </div>
      <Form form={form} layout="vertical">
        <Form.Item name="hbsag" label="乙肝表面抗原（HBsAg）">
          <Segmented<ThreeState> options={[...screenOptions]} disabled={diagnosisLocked} />
        </Form.Item>
        <Form.Item name="hcvAb" label="丙肝抗体（抗-HCV）">
          <Segmented<ThreeState> options={[...screenOptions]} disabled={diagnosisLocked} />
        </Form.Item>
        <Form.Item name="hivAb" label="艾滋抗体（抗-HIV）">
          <Segmented<ThreeState> options={[...screenOptions]} disabled={diagnosisLocked} />
        </Form.Item>
        <Form.Item name="tpAb" label="梅毒抗体（TP）">
          <Segmented<ThreeState> options={[...screenOptions]} disabled={diagnosisLocked} />
        </Form.Item>
        <Form.Item name="biopsySite" label="活检部位">
          <Select
            allowClear
            disabled={diagnosisLocked}
            options={[...new Set([...(pathology?.biopsySite ? [pathology.biopsySite] : []), ...biopsyOptions])]
              .map((site) => ({ value: site, label: site }))}
          />
        </Form.Item>
        <Form.Item name="pathologyNo" label="病理号">
          <Input />
        </Form.Item>
        <Form.Item name="hp" label="幽门螺杆菌（HP）">
          <Segmented options={[...hpOptions]} disabled={diagnosisLocked} />
        </Form.Item>
        <Form.Item name="pathoFinding" label="病理所见">
          <Input.TextArea rows={3} />
        </Form.Item>
        <Form.Item name="pathoImpression" label="病理诊断">
          <Input.TextArea rows={3} />
        </Form.Item>
      </Form>
      <div
        style={{
          background: token.colorPrimaryBg, color: token.colorPrimary, padding: '8px 12px', borderRadius: 8,
          fontSize: 12, lineHeight: 1.8, marginTop: 'auto',
        }}
      >
        签发后报告经「病理回填」打开同一抽屉，仅病理结果段可编辑；感染筛查阳性在患者条红标提示。
      </div>
    </Drawer>
  )
}

export type { PathologyBackfillBody, PathologyView }
