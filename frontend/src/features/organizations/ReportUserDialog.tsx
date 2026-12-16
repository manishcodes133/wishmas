import { useState } from 'react'
import { useMutation } from '@tanstack/react-query'
import { useToast } from '@/components/feedback/useToast'
import { SelectField } from '@/components/forms/SelectField'
import { TextareaField } from '@/components/forms/TextareaField'
import { Dialog } from '@/components/overlay/Dialog'
import { Button } from '@/components/ui/Button'
import { describeAuthError } from '@/features/auth/errors'
import { apiClient } from '@/services/apiClient'

const reasons = [
  { value: 'HARASSMENT', label: 'Harassment or bullying' },
  { value: 'INAPPROPRIATE', label: 'Inappropriate behaviour' },
  { value: 'SPAM', label: 'Spam or scams' },
  { value: 'IMPERSONATION', label: 'Pretending to be someone else' },
  { value: 'OTHER', label: 'Something else' },
]

/**
 * Report a member to Wishmas platform moderators (not to the organization's organizers).
 * The reported person is not told who reported them.
 */
export function ReportUserDialog({ organizationId, user, onClose }: { organizationId: string; user: { userId: string; displayName: string } | null; onClose: () => void }) {
  const toast = useToast()
  const [reason, setReason] = useState('HARASSMENT')
  const [details, setDetails] = useState('')
  const report = useMutation({
    mutationFn: (u: { userId: string }) =>
      apiClient.post(`/api/v1/users/${u.userId}/reports`, { organizationId, reason, details: details.trim() || undefined }),
  })
  const close = () => {
    setDetails('')
    setReason('HARASSMENT')
    onClose()
  }
  return (
    <Dialog
      open={!!user}
      onClose={close}
      title={`Report ${user?.displayName ?? ''}`}
      description="Your report goes to Wishmas moderators, not to this organization’s organizers. They won’t tell the person who reported them."
      footer={
        <>
          <Button variant="ghost" onClick={close}>
            Cancel
          </Button>
          <Button
            variant="danger"
            isLoading={report.isPending}
            onClick={() =>
              user &&
              report.mutate(user, {
                onSuccess: () => {
                  toast.success('Report sent', 'Thank you. Our moderators will look into it.')
                  close()
                },
                onError: (e) => toast.error('Couldn’t send the report', describeAuthError(e)),
              })
            }
          >
            Send report
          </Button>
        </>
      }
    >
      <div className="flex flex-col gap-4">
        <SelectField label="What’s wrong?" value={reason} options={reasons} onChange={(e) => setReason(e.target.value)} />
        <TextareaField
          label="Details"
          optional
          rows={3}
          maxLength={500}
          showCount
          value={details}
          onChange={(e) => setDetails(e.target.value)}
          hint="What happened, and where? Don’t include passwords or payment details."
        />
      </div>
    </Dialog>
  )
}
