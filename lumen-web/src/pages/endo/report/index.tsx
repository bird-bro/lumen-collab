import { ReportWorkbenchProvider } from '@/components/station/report/report-runtime'
import { endoReportWorkbenchConfig } from './station'
import ReportWorkbenchPageShared from '@/components/station/report'

export default function EndoReportPage() {
  return (
    <ReportWorkbenchProvider value={endoReportWorkbenchConfig}>
      <ReportWorkbenchPageShared />
    </ReportWorkbenchProvider>
  )
}

export type { EndoOrderView } from './station'
