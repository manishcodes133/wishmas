import { useState } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { useToast } from '@/components/feedback/useToast'
import { SelectField } from '@/components/forms/SelectField'
import { TextareaField } from '@/components/forms/TextareaField'
import { Dialog } from '@/components/overlay/Dialog'
import { Button } from '@/components/ui/Button'
import { describeAuthError } from '@/features/auth/errors'
import { useReportMessage } from './hooks'
import type { ChatMessage, ReportReason } from './types'

const reasons: { value: ReportReason; label: string }[] = [
  { value: 'HARASSMENT', label: 'Harassment or bullying' },
  { value: 'INAPPROPRIATE', label: 'Inappropriate content' },
  { value: 'SPAM', label: 'Spam' },
  { value: 'IDENTITY', label: 'Trying to find out or reveal identities' },
  { value: 'OTHER', label: 'Something else' },
]

/** Reports go to moderators. The other person is not told who reported them. */
export function ReportMessageDialog({ conversationId, message, onClose }: { conversationId: string; message: ChatMessage | null; onClose: () => void }) {
  const toast = useToast()
  const [reason, setReason] = useState<ReportReason | ''>('')
  const [details, setDetails] = useState('')
  const report = useReportMessage(conversationId)

  const close = () => {
    if (report.isPending) return
    setReason('')
    setDetails('')
    report.reset()
    onClose()
  }

  return (
    <Dialog
      open={!!message}
      onClose={close}
      title="Report this message"
      description="Moderators will review it. The other person isn’t told who reported it."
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
              message &&
              reason &&
              report.mutate(
                { messageId: message.id, reason, details: details.trim() || undefined },
                {
                  onSuccess: () => {
                    toast.success('Thanks — the message was reported')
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
        {message && <blockquote className="rounded-card border border-border bg-surface-muted p-3 text-body-sm whitespace-pre-wrap text-ink">{message.body}</blockquote>}
        {report.isError && (
          <Alert tone="danger" title="The report wasn’t sent">
            {describeAuthError(report.error)}
          </Alert>
        )}
        <SelectField label="Reason" placeholder="Choose a reason" options={reasons} value={reason} onChange={(e) => setReason(e.target.value as ReportReason)} />
        <TextareaField label="Anything else moderators should know?" optional rows={3} maxLength={500} showCount value={details} onChange={(e) => setDetails(e.target.value)} />
      </div>
    </Dialog>
  )
}
