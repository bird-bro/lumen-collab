import { ReportWorkbenchProvider } from '@/components/station/report/report-runtime'
import { usReportWorkbenchConfig } from './station'
import HistorySideRailShared from '@/components/station/report/HistorySideRail'

export function HistorySideRail(props: Parameters<typeof HistorySideRailShared>[0]) {
  return (
    <ReportWorkbenchProvider value={usReportWorkbenchConfig}>
      <HistorySideRailShared {...props} />
    </ReportWorkbenchProvider>
  )
}
