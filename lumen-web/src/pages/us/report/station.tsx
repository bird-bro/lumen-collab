import * as captureApi from '@/api/us-capture'
import * as orderApi from '@/api/us-orders'
import * as reportApi from '@/api/us-report'
import * as templateApi from '@/api/us-report-template'
import type { ReportWorkbenchConfig } from '@/components/station/report/report-contracts'
import {
  REPORT_STATUS_BRIDGES,
  US_REPORT_STATUS_DICT_ID,
  reportStatusChipIndex,
  reportStatusFallbackLabels,
  reportStatusLabels,
} from '@/utils/dict-items'

export const usReportWorkbenchConfig: ReportWorkbenchConfig = {
  stationCode: 'us',
  modality: 'US',
  storagePrefix: 'us',
  captureStreamKey: '__usCaptureStream',
  permissions: {
    enter: 'us:report:enter',
    draft: 'us:report:draft',
    submit: 'us:report:submit',
    abandon: 'us:report:abandon',
    capture: 'us:report:capture',
    paste: 'us:report:paste',
    order: 'us:report:order',
    history: 'us:report:history',
  },
  statusDictId: US_REPORT_STATUS_DICT_ID,
  statusBridge: REPORT_STATUS_BRIDGES[US_REPORT_STATUS_DICT_ID],
  statusResolver: {
    fallbackLabels: () => reportStatusFallbackLabels(US_REPORT_STATUS_DICT_ID),
    labels: () => reportStatusLabels(US_REPORT_STATUS_DICT_ID),
    chipIndex: (labels) => reportStatusChipIndex(labels),
  },
  bodyHeadings: { finding: '影像学所见', impression: '影像学意见' },
  worklistRoute: '/us/worklist',
  reportRoute: (orderId) => `/us/report/${orderId}`,
  extension: {
    amendExtension: (row, values) => ({
      pregnancyStatus: row.pregnancyStatus ?? null,
      gestationalWeeks: row.gestationalWeeks ?? null,
      note: row.note ?? null,
      applyDept: (values.applyDept ?? '').trim() || null,
      applyDoctor: (values.applyDoctor ?? '').trim() || null,
      applyTime: row.applyTime ?? null,
    }),
  },
  api: {
    report: reportApi,
    capture: captureApi,
    template: templateApi,
    order: orderApi as unknown as ReportWorkbenchConfig["api"]["order"],
  },
}

export default function UsReportStation() {
  return null
}
