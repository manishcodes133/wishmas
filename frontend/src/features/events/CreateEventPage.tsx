import { ArrowLeft, ArrowRight, CalendarCheck, Save } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { useNavigate, useParams } from 'react-router'
import { Alert } from '@/components/feedback/Alert'
import { EmptyState } from '@/components/feedback/EmptyState'
import { Stepper } from '@/components/feedback/Progress'
import { useToast } from '@/components/feedback/useToast'
import { PageHeader } from '@/components/layout/PageHeader'
import { Button, ButtonLink } from '@/components/ui/Button'
import { Card } from '@/components/ui/Card'
import { describeAuthError } from '@/features/auth/errors'
import { useOrganization } from '@/features/organizations/hooks'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'
import { applyServerFieldErrors } from '@/lib/form'
import { ApiClientError } from '@/services/apiClient'
import { EventFormFields } from './EventFormFields'
import { useEventForm } from './useEventForm'
import { useCreateEvent } from './hooks'
import { formatBudget, formatLocal, typeLabels } from './labels'
import { emptyEvent, publishProblems, stepFields, toInput, type EventValues, type StepId } from './schema'

const steps: { id: StepId | 'review'; label: string; description: string }[] = [
  { id: 'basics', label: 'Basics', description: 'Name and type' },
  { id: 'budget', label: 'Budget', description: 'Gift spend' },
  { id: 'registration', label: 'Registration', description: 'Who and when' },
  { id: 'schedule', label: 'Schedule', description: 'Key dates' },
  { id: 'review', label: 'Review', description: 'Save or publish' },
]

/** Which step shows a given field, so a server error can take the organizer straight to it. */
function stepOf(field: string): number {
  const index = steps.findIndex((step) => step.id !== 'review' && (stepFields[step.id] as readonly string[]).includes(field))
  return index === -1 ? 0 : index
}

/**
 * Five-step creation wizard. One form holds every step, so going back and forth never loses input;
 * "Next" validates only the current step, and saving validates everything. The server validates
 * again and its field errors are mapped back onto the right step.
 */
export function CreateEventPage() {
  const { organizationId = '' } = useParams()
  const navigate = useNavigate()
  const toast = useToast()
  useDocumentTitle('Create an event')
  const { data: org } = useOrganization(organizationId)
  const create = useCreateEvent(organizationId)
  const form = useEventForm(emptyEvent())
  const [index, setIndex] = useState(0)
  const [problems, setProblems] = useState<string[]>([])
  const heading = useRef<HTMLDivElement>(null)

  useEffect(() => {
    heading.current?.focus()
  }, [index])

  if (org && !org.permissions.canUpdateDetails) {
    return (
      <EmptyState
        title="Only owners and admins can create events"
        description="Ask an organizer of this organization if you would like to run an event."
        action={<ButtonLink to={`/app/organizations/${organizationId}/events`}>Back to events</ButtonLink>}
      />
    )
  }

  const current = steps[index]!
  const next = async () => {
    if (current.id === 'review') return
    const valid = await form.trigger([...stepFields[current.id]] as (keyof EventValues)[], { shouldFocus: true })
    if (valid) setIndex((i) => Math.min(i + 1, steps.length - 1))
  }

  const submit = (publish: boolean) => {
    if (create.isPending) return
    setProblems([])
    void form.handleSubmit(
      (values) => {
        if (publish) {
          const issues = publishProblems(values)
          if (issues.length > 0) {
            setProblems(issues.map((issue) => issue.message))
            return
          }
        }
        create.mutate(toInput(values, publish), {
          onSuccess: (event) => {
            toast.success(publish ? 'Event published' : 'Draft saved', publish ? `${event.name} is now visible to members.` : 'Only organizers can see it until you publish.')
            void navigate(`/app/events/${event.id}`)
          },
          onError: (error) => {
            if (error instanceof ApiClientError && applyServerFieldErrors(form, error)) {
              setIndex(stepOf(error.fieldErrors[0]!.field))
            }
          },
        })
      },
      (errors) => {
        const first = Object.keys(errors)[0]
        if (first) setIndex(stepOf(first))
      },
    )()
  }

  const values = form.watch()
  const serverError = create.error instanceof ApiClientError && create.error.fieldErrors.length > 0 ? null : create.error

  return (
    <div className="mx-auto max-w-3xl">
      <PageHeader
        title="Create an event"
        description={org ? `For ${org.name}. You can save a draft at any point and finish later.` : undefined}
        breadcrumbs={[
          { label: 'Organizations', to: '/app/organizations' },
          ...(org ? [{ label: org.name, to: `/app/organizations/${org.id}` }] : []),
          { label: 'Events', to: `/app/organizations/${organizationId}/events` },
          { label: 'Create' },
        ]}
      />

      <Stepper steps={steps.map(({ id, label, description }) => ({ id, label, description }))} currentIndex={index} className="mb-6" />

      <Card>
        <div ref={heading} tabIndex={-1} className="sr-only">
          Step {index + 1} of {steps.length}: {current.label}
        </div>
        <form
          noValidate
          onSubmit={(event) => {
            event.preventDefault()
            if (current.id !== 'review') void next()
          }}
          className="flex flex-col gap-6"
        >
          {!!serverError && (
            <Alert tone="danger" title="We couldn’t save the event">
              {describeAuthError(serverError)}
            </Alert>
          )}

          {current.id === 'review' ? (
            <Review values={values} problems={problems} onEdit={setIndex} />
          ) : (
            <EventFormFields form={form} step={current.id} />
          )}

          <div className="flex flex-col-reverse gap-3 border-t border-border pt-5 sm:flex-row sm:items-center">
            {index > 0 ? (
              <Button type="button" variant="ghost" leftIcon={<ArrowLeft aria-hidden="true" />} onClick={() => setIndex(index - 1)} disabled={create.isPending}>
                Back
              </Button>
            ) : (
              <ButtonLink to={`/app/organizations/${organizationId}/events`} variant="ghost">
                Cancel
              </ButtonLink>
            )}
            <div className="flex flex-col-reverse gap-3 sm:ml-auto sm:flex-row">
              <Button type="button" variant="secondary" leftIcon={<Save aria-hidden="true" />} onClick={() => submit(false)} isLoading={create.isPending && !create.variables?.publish} disabled={create.isPending}>
                Save draft
              </Button>
              {current.id === 'review' ? (
                <Button type="button" leftIcon={<CalendarCheck aria-hidden="true" />} onClick={() => submit(true)} isLoading={create.isPending && !!create.variables?.publish} disabled={create.isPending}>
                  Publish event
                </Button>
              ) : (
                <Button type="submit" rightIcon={<ArrowRight aria-hidden="true" />}>
                  Next
                </Button>
              )}
            </div>
          </div>
        </form>
      </Card>
    </div>
  )
}

function Review({ values, problems, onEdit }: { values: EventValues; problems: string[]; onEdit: (step: number) => void }) {
  const zone = values.timeZone.replaceAll('_', ' ')
  const rows: { step: number; title: string; items: [string, string][] }[] = [
    {
      step: 0,
      title: 'Basics',
      items: [
        ['Name', values.name || '—'],
        ['Type', typeLabels[values.eventType]],
        ['Description', values.description || '—'],
      ],
    },
    {
      step: 1,
      title: 'Budget',
      items: [
        [
          'Budget',
          formatBudget({
            hasBudgetLimit: values.hasBudgetLimit,
            minimumBudget: values.minimumBudget === '' ? null : Number(values.minimumBudget),
            maximumBudget: values.maximumBudget === '' ? null : Number(values.maximumBudget),
            currency: values.currency,
          }),
        ],
      ],
    },
    {
      step: 2,
      title: 'Registration',
      items: [
        ['Opens', formatLocal(values.registrationOpensAt)],
        ['Closes', formatLocal(values.registrationClosesAt)],
        ['Participants', `${values.minimumParticipants || 3} minimum${values.participantLimit ? `, ${values.participantLimit} maximum` : ', no maximum'}`],
      ],
    },
    {
      step: 3,
      title: `Schedule (${zone})`,
      items: [
        ['Matching', formatLocal(values.matchingScheduledAt)],
        ['Buy gifts by', formatLocal(values.giftPurchaseDeadline)],
        ['Gift exchange', formatLocal(values.giftExchangeAt)],
        ['Reveal', formatLocal(values.revealScheduledAt)],
      ],
    },
  ]
  return (
    <div className="flex flex-col gap-5">
      <div>
        <h2 className="text-subheading text-ink">Review</h2>
        <p className="mt-1 text-body-sm text-ink-muted">
          A draft is visible only to organizers. Publishing shows the event to every member; registration then opens automatically at the time you set.
        </p>
      </div>
      {problems.length > 0 && (
        <Alert tone="warning" title="Almost there — a few things are needed to publish">
          <ul className="list-disc pl-5">
            {problems.map((problem) => (
              <li key={problem}>{problem}</li>
            ))}
          </ul>
        </Alert>
      )}
      {rows.map((row) => (
        <section key={row.title} className="rounded-card border border-border p-4">
          <div className="mb-2 flex items-center justify-between gap-2">
            <h3 className="text-label text-ink">{row.title}</h3>
            <Button type="button" size="sm" variant="ghost" onClick={() => onEdit(row.step)}>
              Edit
            </Button>
          </div>
          <dl className="grid gap-x-4 gap-y-1 sm:grid-cols-[10rem_1fr]">
            {row.items.map(([label, value]) => (
              <div key={label} className="contents">
                <dt className="text-body-sm text-ink-muted">{label}</dt>
                <dd className="break-words text-body-sm text-ink">{value}</dd>
              </div>
            ))}
          </dl>
        </section>
      ))}
    </div>
  )
}
