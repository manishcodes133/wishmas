import { Save } from 'lucide-react'
import { useEffect, useMemo, useState } from 'react'
import { Alert } from '@/components/feedback/Alert'
import { EmptyState } from '@/components/feedback/EmptyState'
import { useToast } from '@/components/feedback/useToast'
import { ConfirmDialog } from '@/components/overlay/ConfirmDialog'
import { Button } from '@/components/ui/Button'
import { Card } from '@/components/ui/Card'
import { describeAuthError } from '@/features/auth/errors'
import { applyServerFieldErrors } from '@/lib/form'
import { ApiClientError } from '@/services/apiClient'
import { useCurrentEvent } from './useCurrentEvent'
import { EventFormFields } from './EventFormFields'
import { useEventForm } from './useEventForm'
import { useUpdateEvent } from './hooks'
import { statusLabels } from './labels'
import { lockedFields, toInput, valuesFromEvent, type EventValues } from './schema'

/** Changes that affect people who may already be relying on the event, so they are confirmed first. */
const sensitive: (keyof EventValues)[] = [
  'registrationClosesAt',
  'giftExchangeAt',
  'giftPurchaseDeadline',
  'matchingScheduledAt',
  'revealScheduledAt',
  'hasBudgetLimit',
  'minimumBudget',
  'maximumBudget',
  'currency',
  'participantLimit',
  'timeZone',
]

/** Edit an event. What can change depends on its status; locked fields are shown but disabled. */
export function EventSettingsPage() {
  const event = useCurrentEvent()
  const toast = useToast()
  const update = useUpdateEvent(event.id)
  const defaults = useMemo(() => valuesFromEvent(event), [event])
  const form = useEventForm(defaults)
  const locked = useMemo(() => lockedFields(event.status), [event.status])
  const [pending, setPending] = useState<EventValues | null>(null)

  // After a save (or a lifecycle change) the server's answer becomes the new baseline.
  useEffect(() => {
    form.reset(defaults)
  }, [defaults, form])

  if (!event.permissions.isOrganizer) {
    return <EmptyState title="Only owners and admins can change this event" />
  }
  if (!event.permissions.canEdit) {
    return (
      <EmptyState
        title="This event can no longer be changed"
        description={
          event.status === 'COMPLETED' || event.status === 'CANCELLED'
            ? `${statusLabels[event.status]} events are kept exactly as they were.`
            : 'The organization is read-only at the moment.'
        }
      />
    )
  }

  const save = (values: EventValues) =>
    update.mutate(toInput(values), {
      onSuccess: () => {
        setPending(null)
        toast.success('Changes saved')
      },
      onError: (error) => {
        setPending(null)
        if (error instanceof ApiClientError) applyServerFieldErrors(form, error)
      },
    })

  const submit = form.handleSubmit((values) => {
    const dirty = form.formState.dirtyFields as Partial<Record<keyof EventValues, unknown>>
    const touchesSensitive = event.status !== 'DRAFT' && sensitive.some((field) => dirty[field])
    if (touchesSensitive) setPending(values)
    else save(values)
  })

  const serverError = update.error instanceof ApiClientError && update.error.fieldErrors.length > 0 ? null : update.error

  return (
    <form noValidate onSubmit={submit} className="flex flex-col gap-5">
      {locked.size > 0 && (
        <Alert tone="info" title={`Some settings are locked while the event is ${statusLabels[event.status].toLowerCase()}`}>
          {event.status === 'UPCOMING' || event.status === 'REGISTRATION_OPEN' || event.status === 'REGISTRATION_CLOSED'
            ? 'The event type is fixed once published; the opening time and time zone are fixed once registration has opened.'
            : 'From matching onwards only the name, description, cover image and message can change.'}
        </Alert>
      )}
      {!!serverError && (
        <Alert tone="danger" title="We couldn’t save your changes">
          {describeAuthError(serverError)}
        </Alert>
      )}
      {(['basics', 'budget', 'registration', 'schedule'] as const).map((step) => (
        <Card key={step}>
          <EventFormFields form={form} step={step} locked={locked} />
        </Card>
      ))}
      <div className="sticky bottom-0 -mx-1 flex justify-end gap-2 bg-background/90 px-1 py-3 backdrop-blur">
        <Button type="button" variant="ghost" onClick={() => form.reset(defaults)} disabled={!form.formState.isDirty || update.isPending}>
          Discard changes
        </Button>
        <Button type="submit" leftIcon={<Save aria-hidden="true" />} isLoading={update.isPending && !pending} disabled={!form.formState.isDirty || update.isPending}>
          Save changes
        </Button>
      </div>

      <ConfirmDialog
        open={!!pending}
        onClose={() => !update.isPending && setPending(null)}
        isPending={update.isPending}
        title="Change dates, budget or capacity?"
        description="Members may already be planning around the current settings. Let them know about the change once it is saved."
        confirmLabel="Save changes"
        onConfirm={() => pending && save(pending)}
      />
    </form>
  )
}
