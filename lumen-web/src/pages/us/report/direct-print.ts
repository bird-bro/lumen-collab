import { runDirectPrint as runSharedDirectPrint } from '@/components/station/report/direct-print'
import { usReportWorkbenchConfig } from './station'

export function runDirectPrint(orderId: number, onPrinted: (status: string) => void): Promise<void> {
  return runSharedDirectPrint(orderId, onPrinted, usReportWorkbenchConfig.api.report)
}
