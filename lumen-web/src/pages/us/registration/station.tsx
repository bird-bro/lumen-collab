import { DatePicker, Form, Input, InputNumber, Select } from 'antd'
import { Col } from 'antd'
import dayjs from 'dayjs'
import type { Dayjs } from 'dayjs'
import {
  GENDER_DICT_ID,
  GENDER_FEMALE_CODE,
  ID_TYPE_DICT_ID,
  PATIENT_SOURCE_DICT_ID,
  PREGNANCY_STATUS_DICT_ID,
  US_ORDER_STATUS_BRIDGE,
  usOrderStatusFallbackLabels,
  usOrderStatusLabels,
} from '@/utils/dict-items'
import {
  amendOrder,
  cancelOrder,
  createOrder,
  listSlotOptions,
  listStationRooms,
  pageOrders,
  resolvePatients,
  statusCounts,
} from '@/api/us-orders'
import type { UsOrderCreateBody, UsOrderView } from '@/api/us-orders'
import { pageExamItems } from '@/api/exam-item'
import {
  createFilter,
  deleteFilter,
  listFilters,
  setDefaultFilter,
} from '@/api/search-filters'
import type { StationApi, StationRegistrationConfig } from '@/components/station/station-config'
import type { FormInstance } from 'antd'
import RegistrationStationPage, {
  diffYmd,
  Field,
  FieldRow,
} from '@/components/station/registration-page'
import { rangePresets } from '@/utils/date-presets'

export { diffYmd }
export const RAIL_WIDE_MEDIA_QUERY = '(min-width: 1920px)'

const PREGNANCY_DISABLE_VALUES = ['未孕', '未知']
const EXTENSION_FIELDS = [
  'pregnancyStatus',
  'gestationalWeeks',
  'applyDept',
  'applyDoctor',
  'applyTime',
] as const

const api = {
  amendOrder,
  cancelOrder,
  createFilter,
  createOrder,
  deleteFilter,
  listFilters,
  listSlotOptions,
  listStationRooms,
  pageExamItems,
  pageOrders,
  resolvePatients,
  setDefaultFilter,
  statusCounts,
} as unknown as StationApi

const extensionPayload = (form: FormInstance<Record<string, any>>) => {
  const values = form.getFieldsValue([...EXTENSION_FIELDS])
  return {
    pregnancyStatus: values.pregnancyStatus ?? null,
    gestationalWeeks: values.gestationalWeeks ?? null,
    applyDept: (values.applyDept ?? '').trim() || null,
    applyDoctor: (values.applyDoctor ?? '').trim() || null,
    applyTime: (values.applyTime ?? '').trim() || null,
  }
}

const QueryExtensionFields = ({ values, setValues }: {
  values: Record<string, string>
  setValues: (values: Record<string, string>) => void
}) => {
  const rangeValue: [Dayjs, Dayjs] | null =
    values.hisApplyTimeStart && values.hisApplyTimeEnd
      ? [dayjs(values.hisApplyTimeStart), dayjs(values.hisApplyTimeEnd)]
      : null
  return (
    <>
      <span style={{ display: 'flex', alignItems: 'center', gap: 6, minWidth: 0 }}>
        <span style={{ flex: 'none', width: '4em', fontSize: 14, color: 'rgba(0,0,0,0.45)', whiteSpace: 'nowrap' }}>申请时间</span>
        <Col style={{ display: 'flex', flex: 1, minWidth: 0 }}>
          <DatePicker.RangePicker
            aria-label="申请时间条件"
            size="small"
            allowClear
            presets={rangePresets()}
            style={{ flex: 1, minWidth: 0 }}
            value={rangeValue}
            onChange={(_dates: unknown, raw: Array<string | null>) => setValues({
              ...values,
              hisApplyTimeStart: raw?.[0] ? `${raw[0]} 00:00:00` : '',
              hisApplyTimeEnd: raw?.[1] ? `${raw[1]} 23:59:59` : '',
            })}
          />
        </Col>
      </span>
      <span style={{ display: 'flex', alignItems: 'center', gap: 6, minWidth: 0 }}>
        <span style={{ flex: 'none', width: '4em', fontSize: 14, color: 'rgba(0,0,0,0.45)', whiteSpace: 'nowrap' }}>申请医生</span>
        <Input aria-label="申请医生条件" style={{ flex: 1, minWidth: 0 }} size="small" value={values.hisApplyDoctor ?? ''} onChange={(event) => setValues({ ...values, hisApplyDoctor: event.target.value })} allowClear />
      </span>
      <span style={{ display: 'flex', alignItems: 'center', gap: 6, minWidth: 0 }}>
        <span style={{ flex: 'none', width: '4em', fontSize: 14, color: 'rgba(0,0,0,0.45)', whiteSpace: 'nowrap' }}>申请科室</span>
        <Input aria-label="申请科室条件" style={{ flex: 1, minWidth: 0 }} size="small" value={values.hisApplyDept ?? ''} onChange={(event) => setValues({ ...values, hisApplyDept: event.target.value })} allowClear />
      </span>
    </>
  )
}

const ExtensionFormFields = ({ form, patientGender }: {
  form: FormInstance<Record<string, any>>
  patientGender?: number | null
}) => {
  const pregnancyStatus = Form.useWatch('pregnancyStatus', form)
  return (
    <>
      <Field label="申请时间">
        <Form.Item name="applyTime" noStyle>
          <Input aria-label="申请时间" />
        </Form.Item>
      </Field>
      <Field label="申请科室">
        <Form.Item name="applyDept" noStyle>
          <Input aria-label="申请科室" />
        </Form.Item>
      </Field>
      <Field label="申请医生">
        <Form.Item name="applyDoctor" noStyle>
          <Input aria-label="申请医生" />
        </Form.Item>
      </Field>
      <Col xs={24} md={12} xl={8}>
        {patientGender === GENDER_FEMALE_CODE && (
          <FieldRow label="妊娠">
            <div style={{ display: 'flex', alignItems: 'center', gap: 6, flex: 1, minWidth: 0 }}>
              <Form.Item name="pregnancyStatus" noStyle>
                <Select aria-label="妊娠状态" style={{ flex: 1, minWidth: 0 }} allowClear placeholder="妊娠状态" options={pregnancyOptions} />
              </Form.Item>
              <Form.Item name="gestationalWeeks" noStyle>
                <InputNumber aria-label="孕周" style={{ width: 96, flex: 'none' }} min={1} max={45} suffix={unitSuffix('周')} disabled={pregnancyStatus == null || PREGNANCY_DISABLE_VALUES.includes(pregnancyStatus)} />
              </Form.Item>
            </div>
          </FieldRow>
        )}
      </Col>
    </>
  )
}

const pregnancyOptions = [
  '未孕',
  '早孕',
  '中孕',
  '晚孕',
  '产后',
  '未知',
].map((value) => ({ value, label: value }))

const unitSuffix = (text: string) => (
  <span style={{ color: 'rgba(0,0,0,0.45)', fontSize: 12 }}>{text}</span>
)

const usRegistrationConfig: StationRegistrationConfig = {
  stationCode: 'us',
  modality: 'US',
  savedSearchPageKey: 'us-registration',
  columnPersistenceKey: 'us-registration.columns.v3',
  lastRoomPersistenceKey: 'us-last-room',
  wideMediaQuery: RAIL_WIDE_MEDIA_QUERY,
  permissions: {
    create: 'us:order:create',
    edit: 'us:order:update',
    cancel: 'us:order:cancel',
    view: 'us:order:list',
  },
  statusBridge: US_ORDER_STATUS_BRIDGE,
  dictIds: [GENDER_DICT_ID, ID_TYPE_DICT_ID, PATIENT_SOURCE_DICT_ID, PREGNANCY_STATUS_DICT_ID],
  genderFemaleCode: GENDER_FEMALE_CODE,
  patientSourceDictId: PATIENT_SOURCE_DICT_ID,
  genderDictId: GENDER_DICT_ID,
  idTypeDictId: ID_TYPE_DICT_ID,
  extensionDictId: PREGNANCY_STATUS_DICT_ID,
  statusHead: ['REGISTERED', 'IN_EXAM', 'IN_DIAGNOSIS', 'COMPLETED', 'PRINTED', 'CANCELLED'],
  liveStates: ['REGISTERED', 'IN_EXAM', 'IN_DIAGNOSIS'],
  statusFallbackLabels: usOrderStatusFallbackLabels,
  statusLabels: usOrderStatusLabels,
  api,
  extension: {
    columns: [
      { key: 'applyTime', label: '申请时间', head: { width: 200, minWidth: 200 } },
      { key: 'applyDocDept', label: '申请医生', head: { width: 160, minWidth: 160 } },
    ],
    orderCellValue: (row, key) => {
      const order = row as UsOrderView
      if (key === 'applyDocDept') {
        return order.applyDoctor ? (
          <div style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }} title={order.applyDoctor}>
            {order.applyDoctor}
          </div>
        ) : null
      }
      if (key === 'applyTime') return order.applyTime ?? ''
      return null
    },
    renderOrderLine: (row) => {
      const order = row as UsOrderView
      return order.pregnancyStatus
        ? `${order.pregnancyStatus}${order.gestationalWeeks ? `${order.gestationalWeeks}周` : ''}`
        : null
    },
    savedFilterKeys: ['hisApplyDoctor', 'hisApplyDept'],
    renderQueryFields: (props) => <QueryExtensionFields {...props} />,
    renderCreateFields: (props) => <ExtensionFormFields {...props} />,
    renderCreateTailFields: () => null,
    renderAmendFields: (props) => <ExtensionFormFields {...props} />,
    renderAmendTailFields: () => null,
    createPayload: extensionPayload,
    amendPayload: extensionPayload,
    prefill: (row) => {
      const order = row as UsOrderView
      return {
        applyTime: order.applyTime ?? '',
        applyDept: order.applyDept ?? '',
        applyDoctor: order.applyDoctor ?? '',
        pregnancyStatus: order.pregnancyStatus ?? null,
        gestationalWeeks: order.gestationalWeeks ?? null,
      }
    },
  },
}

export default function UsRegistrationPage() {
  return <RegistrationStationPage config={usRegistrationConfig} />
}

export type { UsOrderCreateBody, UsOrderView }
