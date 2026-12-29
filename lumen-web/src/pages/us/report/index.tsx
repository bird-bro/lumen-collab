import { ReportWorkbenchProvider } from '@/components/station/report/report-runtime'
import { usReportWorkbenchConfig } from './station'
import ReportWorkbenchPageShared from '@/components/station/report'

export type UsReportEnterState = import('@/components/station/report').ReportEnterState

export default function UsReportPage() {
  return (
    <ReportWorkbenchProvider value={usReportWorkbenchConfig}>
      <ReportWorkbenchPageShared />
    </ReportWorkbenchProvider>
  )
}
