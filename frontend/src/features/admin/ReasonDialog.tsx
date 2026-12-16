import { useState } from 'react'
import { TextareaField } from '@/components/forms/TextareaField'
import { Dialog } from '@/components/overlay/Dialog'
import { Button } from '@/components/ui/Button'

/**
 * A confirmation that requires a written reason (or justification). The reason is stored in the
 * audit log, so the dialog says so.
 */
export function ReasonDialog({
  open,
  onClose,
  onSubmit,
  title,
  description,
  label = 'Reason',
  confirmLabel,
  tone = 'primary',
  minLength = 5,
  isPending,
  error,
}: {
  open: boolean
  onClose: () => void
  onSubmit: (reason: string) => void
  title: string
  description: string
  label?: string
  confirmLabel: string
  tone?: 'primary' | 'danger'
  minLength?: number
  isPending?: boolean
  error?: string
}) {
  const [reason, setReason] = useState('')
  const tooShort = reason.trim().length < minLength
  const close = () => {
    setReason('')
    onClose()
  }
  return (
    <Dialog
      open={open}
      onClose={close}
      title={title}
      description={description}
      footer={
        <>
          <Button variant="ghost" onClick={close}>
            Cancel
          </Button>
          <Button variant={tone === 'danger' ? 'danger' : 'primary'} disabled={tooShort} isLoading={isPending} onClick={() => onSubmit(reason.trim())}>
            {confirmLabel}
          </Button>
        </>
      }
    >
      <TextareaField
        label={label}
        rows={3}
        maxLength={500}
        showCount
        value={reason}
        error={error}
        hint={`At least ${minLength} characters. Recorded in the audit log.`}
        onChange={(e) => setReason(e.target.value)}
      />
    </Dialog>
  )
}
