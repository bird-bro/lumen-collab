import { DatePicker, Input } from 'antd'
import dayjs from 'dayjs'
import {
  GENDER_DICT_ID,
  PATIENT_SOURCE_DICT_ID,
  REPORT_STATUS_BRIDGES,
  US_REPORT_STATUS_DICT_ID,
  reportStatusFallbackLabels,
  reportStatusLabels,
} from '@/utils/dict-items'
import { listStationRooms, pageOrders, statusCounts } from '@/api/us-orders'
import type { UsOrderView } from '@/api/us-orders'
import {
  createFilter,
  deleteFilter,
  listFilters,
  setDefaultFilter,
} from '@/api/search-filters'
import type { StationApi, StationReportStatusLabel, StationWorklistConfig } from '@/components/station/station-config'
import WorklistStationPage from '@/components/station/worklist-page'
import { rangePresets } from '@/utils/date-presets'

const api = {
  createFilter,
  deleteFilter,
  listFilters,
  listStationRooms,
  pageOrders,
  setDefaultFilter,
  statusCounts,
} as unknown as StationApi

const statusChipIndex = (labels: StationReportStatusLabel[]): Map<string, StationReportStatusLabel> =>
  new Map(labels.flatMap((label) => label.tokens.map((token) => [token, label] as const)))

const QueryExtensionFields = ({ values, setValues }: {
  values: Record<string, string>
  setValues: (values: Record<string, string>) => void
}) => {
  const rangeValue: [dayjs.Dayjs, dayjs.Dayjs] | null =
    values.hisApplyTimeStart && values.hisApplyTimeEnd
      ? [dayjs(values.hisApplyTimeStart), dayjs(values.hisApplyTimeEnd)]
      : null
  return (
    <>
      <span style={{ display: 'flex', alignItems: 'center', gap: 6, minWidth: 0 }}>
        <span style={{ flex: 'none', width: '4em', fontSize: 14, color: 'rgba(0,0,0,0.45)', whiteSpace: 'nowrap' }}>申请时间</span>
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

const usWorklistConfig: StationWorklistConfig = {
  stationCode: 'us',
  modality: 'US',
  savedSearchPageKey: 'us/worklist',
  columnPersistenceKey: 'us-worklist.columns.v2',
  wideMediaQuery: '(min-width: 1920px)',
  permissions: { view: 'us:order:list', edit: 'us:order:update' },
  dictIds: [GENDER_DICT_ID, PATIENT_SOURCE_DICT_ID],
  patientSourceDictId: PATIENT_SOURCE_DICT_ID,
  genderDictId: GENDER_DICT_ID,
  reportStatusDictId: US_REPORT_STATUS_DICT_ID,
  reportStatusBridge: REPORT_STATUS_BRIDGES[US_REPORT_STATUS_DICT_ID],
  statusFallbackLabels: () => reportStatusFallbackLabels(US_REPORT_STATUS_DICT_ID),
  statusLabels: () => reportStatusLabels(US_REPORT_STATUS_DICT_ID),
  statusChipIndex,
  reportRoute: (row) => `/us/report/${(row as UsOrderView).orderId}`,
  reportEnterState: (row, filters) => ({
    row,
    query: {
      status: (filters as { status?: string[] }).status ?? [],
      roomId: (filters as { roomId?: number[] }).roomId ?? [],
      examStart: (filters as { applyTimeStart?: string }).applyTimeStart ?? '',
      examEnd: (filters as { applyTimeEnd?: string }).applyTimeEnd ?? '',
      keyword: [
        (filters as { patientName?: string }).patientName,
        (filters as { accessionNo?: string }).accessionNo,
        (filters as { cardNo?: string }).cardNo,
      ].find((value) => value?.trim())?.trim() ?? '',
    },
  }),
  extension: {
    columns: [
      { key: 'applyTime', label: '申请时间', head: { width: 200, minWidth: 200 } },
      { key: 'applyDocDept', label: '申请医生', head: { width: 160, minWidth: 160 } },
    ],
    orderCellStyle: (key) => {
      if (key === 'applyTime') return { textAlign: 'center', whiteSpace: 'nowrap', color: 'rgba(0,0,0,0.45)' }
      if (key === 'applyDocDept') return { whiteSpace: 'nowrap', color: 'rgba(0,0,0,0.45)' }
      return {}
    },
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
      return order.pregnancyStatus
        ? `${order.pregnancyStatus}${order.gestationalWeeks ? `${order.gestationalWeeks}周` : ''}`
        : null
    },
    savedFilterKeys: [
      'hisApplyDoctor',
      'hisApplyDept',
      'hisApplyTimeStart',
      'hisApplyTimeEnd',
    ],
    renderQueryFields: (props) => <QueryExtensionFields {...props} />,
    applyModalRows: (row) => {
      if (!row) return []
      const order = row as UsOrderView
      const stamp = (value?: string | number | null) => {
        if (value == null || value === '') return ''
        const time = dayjs(value)
        return time.isValid() ? time.format('YYYY-MM-DD HH:mm') : ''
      }
      return [
        { label: '申请科室', value: order.applyDept ?? '' },
        { label: '申请医生', value: order.applyDoctor ?? '' },
        { label: '申请时间', value: stamp(order.applyTime) },
      ]
    },
  },
  api,
}

export default function UsWorklistPage() {
  return <WorklistStationPage config={usWorklistConfig} />
}

export type { UsOrderView }
