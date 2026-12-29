import { ReportWorkbenchProvider } from '@/components/station/report/report-runtime'
import { usReportWorkbenchConfig } from './station'
import PrintPreviewDialogShared from '@/components/station/report/print-preview-dialog'

export default function PrintPreviewDialog(props: Parameters<typeof PrintPreviewDialogShared>[0]) {
  return (
    <ReportWorkbenchProvider value={usReportWorkbenchConfig}>
      <PrintPreviewDialogShared {...props} />
    </ReportWorkbenchProvider>
  )
}
