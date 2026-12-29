import * as captureApi from '@/api/endo-reports'
import * as orderApi from '@/api/endo-orders'
import * as reportApi from '@/api/endo-reports'
import * as templateApi from '@/api/endo-reports'
import { listBodyMaps } from '@/api/setting-bodymap'
import { hasPerm } from '@/utils/perm'
import { ENDO_CAPTURE_RETRY_DATABASE } from '@/utils/capture-retry-db'
import type { EndoOrderView } from '@/api/endo-orders'
import type { ReportWorkbenchConfig } from '@/components/station/report/report-contracts'
import {
  ENDO_REPORT_STATUS_DICT_ID,
  REPORT_STATUS_BRIDGES,
  reportStatusChipIndex,
  reportStatusFallbackLabels,
  reportStatusLabels,
} from '@/utils/dict-items'

export const endoReportWorkbenchConfig: ReportWorkbenchConfig = {
  stationCode: 'endo',
  modality: 'ENDO',
  storagePrefix: 'endo',
  captureStreamKey: '__endoCaptureStream',
  captureRetryDatabaseName: ENDO_CAPTURE_RETRY_DATABASE,
  permissions: {
    enter: 'endo:report:enter',
    draft: 'endo:report:draft',
    submit: 'endo:report:submit',
    abandon: 'endo:report:abandon',
    capture: 'endo:report:capture',
    paste: 'endo:report:paste',
    order: 'endo:report:order',
    history: 'endo:report:history',
  },
  statusDictId: ENDO_REPORT_STATUS_DICT_ID,
  statusBridge: REPORT_STATUS_BRIDGES[ENDO_REPORT_STATUS_DICT_ID],
  statusResolver: {
    fallbackLabels: () => reportStatusFallbackLabels(ENDO_REPORT_STATUS_DICT_ID),
    labels: () => reportStatusLabels(ENDO_REPORT_STATUS_DICT_ID),
    chipIndex: (labels) => reportStatusChipIndex(labels),
  },
  bodyHeadings: { finding: '内镜所见', impression: '内镜诊断' },
  worklistRoute: '/endoscopy/worklist',
  reportRoute: (orderId) => `/endoscopy/report/${orderId}`,
  extension: {
    amendExtension: () => null,
    specialContent: {
      loadBodyMap: async (_orderId, examBody) => {
        if (!examBody) return null
        const maps = await listBodyMaps('ENDO')
        const map = maps.find((row) => row.bodyName === examBody && !!row.imageUrl)
        const imageUrl = map?.imageUrl
        if (!map || !imageUrl) return null
        return {
          bodyId: map.bodyId,
          bodyName: map.bodyName,
          imageUrl,
          updateTime: map.updateTime,
          tags: map.tags.map((tag) => ({
            id: tag.id,
            tagName: tag.tagName,
            tagColor: tag.tagColor,
            coordX: Number(tag.coordX),
            coordY: Number(tag.coordY),
            sortNo: tag.sortNo,
          })),
        }
      },
      loadScopeDevices: async (orderId) => {
        const devices = await reportApi.listScopeDeviceOptions(orderId)
        return devices.map((device) => ({
          id: device.id,
          label: device.model ? `${device.name}（${device.model}）` : device.name,
        }))
      },
      pathology: {
        canEdit: () => hasPerm('endo:report:pathology'),
        canBackfill: () => hasPerm('endo:report:backfill'),
      },
    },
  },
  api: {
    report: reportApi,
    capture: captureApi,
    template: templateApi,
    order: orderApi as unknown as ReportWorkbenchConfig['api']['order'],
  },
}

export function reportRoute(row: EndoOrderView): string {
  return `/endoscopy/report/${row.orderId}`
}

export default function EndoReportStation() {
  return null
}

export type { EndoOrderView }
