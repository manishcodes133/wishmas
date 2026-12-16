import { AlertTriangle, CalendarClock, CheckCircle2, Circle, History, Settings, Users } from 'lucide-react'
import { Alert } from '@/components/feedback/Alert'
import { ErrorState } from '@/components/feedback/ErrorState'
import { Stepper } from '@/components/feedback/Progress'
import { SkeletonList } from '@/components/feedback/Skeleton'
import { Badge } from '@/components/ui/Badge'
import { ButtonLink } from '@/components/ui/Button'
import { Card, CardHeader } from '@/components/ui/Card'
import { StatCard } from '@/components/ui/StatCard'
import { GiftProgressCard } from '@/features/gifts/GiftProgressCard'
import { ParticipationPanel } from '@/features/participants/ParticipationPanel'
import { useCurrentEvent } from './useCurrentEvent'
import { useEventDashboard } from './hooks'
import { attentionLabels, formatInZone, lifecyclePath, phaseLabels, statusLabels } from './labels'

/** Progress, milestones and things needing attention. Everything shown comes from the server. */
export function EventDashboardPage() {
  const event = useCurrentEvent()
  const { data, isPending, isError, error, refetch } = useEventDashboard(event.id)

  if (isPending) return <SkeletonList rows={4} />
  if (isError) return <ErrorState title="We couldn’t load the dashboard" error={error} onRetry={() => void refetch()} />

  const zone = event.timeZone
  const r = data.event.registration
  const steps = lifecyclePath.map((status) => ({ id: status, label: statusLabels[status] }))

  return (
    <div className="flex flex-col gap-5">
      <ParticipationPanel event={event} redirectOnJoin={false} />
      <Card>
        <CardHeader title="Progress" description={data.progressStep < 0 ? 'This event was cancelled.' : `Step ${data.progressStep + 1} of ${data.progressSteps}`} />
        {data.progressStep >= 0 ? (
          <div className="overflow-x-auto pb-2">
            <Stepper steps={steps} currentIndex={data.progressStep} className="min-w-[44rem]" />
          </div>
        ) : (
          <Badge tone="danger">Cancelled</Badge>
        )}
      </Card>

      {data.attention.length > 0 && (
        <Alert tone="warning" title="Coming up">
          <ul className="list-disc pl-5">
            {data.attention.map((key) => (
              <li key={key}>{attentionLabels[key] ?? key}</li>
            ))}
          </ul>
        </Alert>
      )}

      {data.publishIssues.length > 0 && (
        <Alert tone="info" title="Before you can publish" action={<ButtonLink size="sm" variant="secondary" to={`/app/events/${event.id}/settings`}>Open settings</ButtonLink>}>
          <ul className="list-disc pl-5">
            {data.publishIssues.map((issue) => (
              <li key={issue.field + issue.message}>{issue.message}</li>
            ))}
          </ul>
        </Alert>
      )}

      <div className="grid gap-4 sm:grid-cols-3">
        <StatCard label="Registration" value={phaseLabels[data.registrationPhase]} icon={<CalendarClock aria-hidden="true" />} description={r.closesAt ? `Closes ${formatInZone(r.closesAt, zone)}` : 'No closing date yet'} />
        <StatCard
          label="Participants"
          value={String(data.event.participantCount ?? 0)}
          icon={<Users aria-hidden="true" />}
          description={r.participantLimit ? `of ${r.participantLimit}` : 'No limit'}
        />
        <StatCard label="Capacity" value={r.participantLimit ? String(r.participantLimit) : 'No limit'} icon={<Users aria-hidden="true" />} description={`At least ${r.minimumParticipants} needed`} />
      </div>

      <div className="grid gap-5 lg:grid-cols-2">
        <Card>
          <CardHeader icon={<CalendarClock aria-hidden="true" />} title="Milestones" description={`In ${zone.replaceAll('_', ' ')}`} />
          {data.milestones.length === 0 ? (
            <p className="text-body-sm text-ink-muted">No dates set yet.</p>
          ) : (
            <ol className="flex flex-col gap-3">
              {data.milestones.map((m) => (
                <li key={m.key} className="flex items-start gap-3">
                  {m.passed ? <CheckCircle2 className="mt-0.5 size-4 shrink-0 text-success" aria-hidden="true" /> : <Circle className="mt-0.5 size-4 shrink-0 text-ink-muted" aria-hidden="true" />}
                  <div>
                    <p className="text-body-sm text-ink">
                      {m.label}
                      <span className="sr-only">{m.passed ? ' (passed)' : ' (upcoming)'}</span>
                    </p>
                    <p className="text-helper text-ink-muted">{formatInZone(m.at, zone)}</p>
                  </div>
                </li>
              ))}
            </ol>
          )}
        </Card>

        {event.permissions.isOrganizer ? (
          <Card>
            <CardHeader icon={<History aria-hidden="true" />} title="History" />
            <ol className="flex flex-col gap-3">
              {data.history.map((change, i) => (
                <li key={i} className="text-body-sm">
                  <p className="text-ink">
                    {change.from ? `${statusLabels[change.from]} → ${statusLabels[change.to]}` : `Created as ${statusLabels[change.to].toLowerCase()}`}
                    {change.overrideUsed && (
                      <Badge tone="warning" size="sm" className="ml-2">
                        Early
                      </Badge>
                    )}
                  </p>
                  <p className="text-helper text-ink-muted">
                    {change.actor} · {formatInZone(change.at, zone)}
                  </p>
                  {change.reason && <p className="mt-1 text-helper text-ink-muted">“{change.reason}”</p>}
                </li>
              ))}
            </ol>
          </Card>
        ) : (
          <Card>
            <CardHeader icon={<AlertTriangle aria-hidden="true" />} title="What happens next" />
            <p className="text-body-sm text-ink-muted">Once registration closes, the organizers run the Secret Santa matching and you’ll find out who you are buying for.</p>
          </Card>
        )}
      </div>

      {event.permissions.isOrganizer && (event.status === 'ACTIVE' || event.status === 'REVEAL_PENDING' || event.status === 'COMPLETED') && (
        <GiftProgressCard eventId={event.id} />
      )}

      {event.permissions.isOrganizer && (
        <div className="flex flex-wrap gap-2">
          <ButtonLink variant="outline" to={`/app/events/${event.id}/settings`} leftIcon={<Settings aria-hidden="true" />}>
            Event settings
          </ButtonLink>
          <ButtonLink variant="ghost" to={`/app/events/${event.id}/participants`} leftIcon={<Users aria-hidden="true" />}>
            Manage participants
          </ButtonLink>
        </div>
      )}
    </div>
  )
}
