import type { ReactNode } from 'react'
import { Button } from '@/components/ui/Button'
import { Dialog } from './Dialog'

export interface ConfirmDialogProps {
  open: boolean
  onClose: () => void
  onConfirm: () => void
  title: string
  description?: ReactNode
  confirmLabel?: string
  cancelLabel?: string
  /** "danger" for destructive or irreversible actions (delete, re-draw, reveal). */
  tone?: 'default' | 'danger'
  /** Shows a spinner and blocks dismissal while the action runs. */
  isPending?: boolean
  children?: ReactNode
}

/**
 * Asks before an irreversible action. The cancel button is focused first so a stray Enter
 * never confirms a destructive action.
 */
export function ConfirmDialog({
  open,
  onClose,
  onConfirm,
  title,
  description,
  confirmLabel = 'Confirm',
  cancelLabel = 'Cancel',
  tone = 'default',
  isPending = false,
  children,
}: ConfirmDialogProps) {
  return (
    <Dialog
      open={open}
      onClose={onClose}
      title={title}
      description={description}
      size="sm"
      dismissible={!isPending}
      hideCloseButton
      footer={
        <>
          <Button variant="outline" onClick={onClose} disabled={isPending} data-autofocus fullWidth className="sm:w-auto">
            {cancelLabel}
          </Button>
          <Button
            variant={tone === 'danger' ? 'danger' : 'primary'}
            onClick={onConfirm}
            isLoading={isPending}
            fullWidth
            className="sm:w-auto"
          >
            {confirmLabel}
          </Button>
        </>
      }
    >
      {children}
    </Dialog>
  )
}
