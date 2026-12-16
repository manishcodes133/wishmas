import { useState } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { useToast } from '@/components/feedback/useToast'
import { SelectField } from '@/components/forms/SelectField'
import { TextareaField } from '@/components/forms/TextareaField'
import { Dialog } from '@/components/overlay/Dialog'
import { Button } from '@/components/ui/Button'
import { describeAuthError } from '@/features/auth/errors'
import { useReport } from './hooks'
import { reportReasons } from './labels'
import type { WallReportReason } from './types'

export interface ReportTarget {
  kind: 'POST' | 'COMMENT'
  id: string
  preview: string
}

/** Reports go to the event's organizers. The author is never told who reported them. */
export function WallReportDialog({ eventId, target, onClose }: { eventId: string; target: ReportTarget | null; onClose: () => void }) {
  const toast = useToast()
  const [reason, setReason] = useState<WallReportReason | ''>('')
  const [details, setDetails] = useState('')
  const report = useReport(eventId)
  const noun = target?.kind === 'COMMENT' ? 'comment' : 'post'

  const close = () => {
    if (report.isPending) return
    setReason('')
    setDetails('')
    report.reset()
    onClose()
  }

  return (
    <Dialog
      open={!!target}
      onClose={close}
      title={`Report this ${noun}`}
      description="The event organizers will review it. Nobody is told who reported it."
      footer={
        <>
          <Button variant="ghost" onClick={close} disabled={report.isPending}>
            Cancel
          </Button>
          <Button
            variant="danger"
            disabled={!reason}
            isLoading={report.isPending}
            onClick={() =>
              target &&
              reason &&
              report.mutate(
                { target: { kind: target.kind, id: target.id }, reason, details: details.trim() || undefined },
                {
                  onSuccess: () => {
                    toast.success(`Thanks, the ${noun} was reported`)
                    close()
                  },
                },
              )
            }
          >
            Report
          </Button>
        </>
      }
    >
      <div className="flex flex-col gap-3">
        {target?.preview && (
          <blockquote className="line-clamp-4 rounded-card border border-border bg-surface-muted p-3 text-body-sm whitespace-pre-wrap text-ink">
            {target.preview}
          </blockquote>
        )}
        {report.isError && (
          <Alert tone="danger" title="The report wasn’t sent">
            {describeAuthError(report.error)}
          </Alert>
        )}
        <SelectField label="Reason" placeholder="Choose a reason" options={reportReasons} value={reason} onChange={(e) => setReason(e.target.value as WallReportReason)} />
        <TextareaField
          label="Anything else the organizers should know?"
          optional
          rows={3}
          maxLength={500}
          showCount
          value={details}
          onChange={(e) => setDetails(e.target.value)}
        />
      </div>
    </Dialog>
  )
}
