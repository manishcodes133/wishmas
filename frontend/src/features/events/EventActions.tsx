import { Ban, CalendarCheck, DoorClosed, DoorOpen } from 'lucide-react'
import { useState } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { useToast } from '@/components/feedback/useToast'
import { TextareaField } from '@/components/forms/TextareaField'
import { ConfirmDialog } from '@/components/overlay/ConfirmDialog'
import { Dialog } from '@/components/overlay/Dialog'
import { Button } from '@/components/ui/Button'
import { describeAuthError } from '@/features/auth/errors'
import { ApiClientError } from '@/services/apiClient'
import { useCancelEvent, useCloseRegistration, useOpenRegistration, usePublishEvent } from './hooks'
import { formatInZone } from './labels'
import type { WishmasEvent } from './types'

/** Explicit lifecycle actions, shown only when the server says the caller may take them. */
export function EventActions({ event }: { event: WishmasEvent }) {
  const toast = useToast()
  const publish = usePublishEvent(event.id)
  const open = useOpenRegistration(event.id)
  const close = useCloseRegistration(event.id)
  const [dialog, setDialog] = useState<'publish' | 'open' | 'close' | 'cancel' | null>(null)
  const p = event.permissions
  // Whether the opening time is still ahead, measured when a dialog is opened (not on every render).
  const [early, setEarly] = useState(false)
  const show = (which: 'publish' | 'open' | 'close' | 'cancel') => {
    setEarly(!!event.registration.opensAt && new Date(event.registration.opensAt).getTime() > Date.now())
    setDialog(which)
  }

  const fail = (title: string) => (error: unknown) => {
    setDialog(null)
    const fields = error instanceof ApiClientError && error.fieldErrors.length > 0 ? error.fieldErrors.map((f) => f.message).join(' ') : null
    toast.error(title, fields ?? describeAuthError(error))
  }

  if (!p.canPublish && !p.canOpenRegistration && !p.canCloseRegistration && !p.canCancel) return null

  return (
    <div className="flex flex-wrap gap-2">
      {p.canPublish && (
        <Button leftIcon={<CalendarCheck aria-hidden="true" />} onClick={() => show('publish')}>
          Publish
        </Button>
      )}
      {p.canOpenRegistration && (
        <Button variant="secondary" leftIcon={<DoorOpen aria-hidden="true" />} onClick={() => show('open')}>
          Open registration
        </Button>
      )}
      {p.canCloseRegistration && (
        <Button variant="secondary" leftIcon={<DoorClosed aria-hidden="true" />} onClick={() => show('close')}>
          Close registration
        </Button>
      )}
      {p.canCancel && (
        <Button variant="ghost" leftIcon={<Ban aria-hidden="true" />} onClick={() => show('cancel')}>
          Cancel event
        </Button>
      )}

      <ConfirmDialog
        open={dialog === 'publish'}
        onClose={() => !publish.isPending && setDialog(null)}
        isPending={publish.isPending}
        title="Publish this event?"
        description={
          early
            ? `Every member of ${event.organizationName} will be able to see it. Registration opens automatically on ${formatInZone(event.registration.opensAt, event.timeZone)}.`
            : `Every member of ${event.organizationName} will be able to see it, and registration opens straight away because its opening time has passed.`
        }
        confirmLabel="Publish"
        onConfirm={() =>
          publish.mutate(undefined, {
            onSuccess: () => {
              setDialog(null)
              toast.success('Event published', 'Members can now see it.')
            },
            onError: fail('The event could not be published'),
          })
        }
      />

      <ConfirmDialog
        open={dialog === 'open'}
        onClose={() => !open.isPending && setDialog(null)}
        isPending={open.isPending}
        title={early ? 'Open registration early?' : 'Open registration now?'}
        description={
          early
            ? `Registration is scheduled to open on ${formatInZone(event.registration.opensAt, event.timeZone)}. Opening it now is recorded in the event history as an early opening.`
            : 'Members can sign up as soon as registration opens.'
        }
        confirmLabel={early ? 'Open early' : 'Open registration'}
        onConfirm={() =>
          open.mutate(early, {
            onSuccess: () => {
              setDialog(null)
              toast.success('Registration is open')
            },
            onError: fail('Registration could not be opened'),
          })
        }
      />

      <ConfirmDialog
        open={dialog === 'close'}
        onClose={() => !close.isPending && setDialog(null)}
        isPending={close.isPending}
        title="Close registration now?"
        description={`Nobody else can sign up${event.registration.allowLateRegistration ? ' (except late registrations, if you allow them)' : ''}. Registration cannot be reopened afterwards.`}
        confirmLabel="Close registration"
        onConfirm={() =>
          close.mutate(undefined, {
            onSuccess: () => {
              setDialog(null)
              toast.success('Registration is closed')
            },
            onError: fail('Registration could not be closed'),
          })
        }
      />

      <CancelEventDialog event={event} open={dialog === 'cancel'} onClose={() => setDialog(null)} />
    </div>
  )
}

function CancelEventDialog({ event, open, onClose }: { event: WishmasEvent; open: boolean; onClose: () => void }) {
  const toast = useToast()
  const cancel = useCancelEvent(event.id)
  const [reason, setReason] = useState('')
  const [touched, setTouched] = useState(false)
  const trimmed = reason.trim()
  const error = !touched ? undefined : trimmed.length < 5 ? 'Give a reason of at least 5 characters' : trimmed.length > 500 ? 'Keep the reason under 500 characters' : /[<>]/.test(trimmed) ? 'The reason contains invalid characters' : undefined

  const close = () => {
    if (cancel.isPending) return
    onClose()
    window.setTimeout(() => {
      setReason('')
      setTouched(false)
      cancel.reset()
    }, 200)
  }

  const confirm = () => {
    setTouched(true)
    if (trimmed.length < 5 || trimmed.length > 500 || /[<>]/.test(trimmed)) return
    cancel.mutate(trimmed, {
      onSuccess: () => {
        close()
        toast.success('Event cancelled', 'It stays visible with your reason, and can no longer change.')
      },
    })
  }

  return (
    <Dialog
      open={open}
      onClose={close}
      title={`Cancel ${event.name}?`}
      description="This cannot be undone."
      footer={
        <>
          <Button variant="ghost" onClick={close} disabled={cancel.isPending}>
            Keep the event
          </Button>
          <Button variant="danger" onClick={confirm} isLoading={cancel.isPending}>
            Cancel event
          </Button>
        </>
      }
    >
      <div className="flex flex-col gap-4">
        <ul className="list-disc pl-5 text-body-sm text-ink-muted">
          <li>The event stops: registration, matching and the exchange will not happen.</li>
          <li>Members can still see the event, marked as cancelled, with the reason you give.</li>
          <li>The event, its settings and its history are kept. It cannot be reopened or edited.</li>
        </ul>
        {cancel.isError && (
          <Alert tone="danger" title="The event could not be cancelled">
            {describeAuthError(cancel.error)}
          </Alert>
        )}
        <TextareaField
          label="Reason"
          required
          rows={3}
          maxLength={500}
          hint="Shown to members."
          value={reason}
          error={error}
          onChange={(e) => setReason(e.target.value)}
          onBlur={() => setTouched(true)}
        />
      </div>
    </Dialog>
  )
}
