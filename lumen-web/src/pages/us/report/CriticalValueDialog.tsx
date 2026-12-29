import { ReportWorkbenchProvider } from '@/components/station/report/report-runtime'
import { usReportWorkbenchConfig } from './station'
import CriticalValueDialogShared from '@/components/station/report/CriticalValueDialog'

export default function CriticalValueDialog(props: Parameters<typeof CriticalValueDialogShared>[0]) {
  return (
    <ReportWorkbenchProvider value={usReportWorkbenchConfig}>
      <CriticalValueDialogShared {...props} />
    </ReportWorkbenchProvider>
  )
}
