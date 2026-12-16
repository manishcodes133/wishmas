import { CalendarDays } from 'lucide-react'
import { Link } from 'react-router'
import { Badge } from '@/components/ui/Badge'
import { EventCover } from '@/features/events/EventCover'
import { formatInZone, statusLabels, statusTones } from '@/features/events/labels'
import { participantStatusLabels, participantStatusTones } from './labels'
import type { MyEvent } from './types'

/** One of the signed-in user's events, linking to `to` (the event dashboard by default). */
export function MyEventCard({ event: e, to }: { event: MyEvent; to?: string }) {
  return (
    <Link
      to={to ?? `/app/events/${e.eventId}/dashboard`}
      className="flex h-full flex-col overflow-hidden rounded-card border border-border bg-surface transition-shadow hover:shadow-raised focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-focus"
    >
      <EventCover src={e.coverImageUrl} type={e.eventType} className="h-24" />
      <div className="flex flex-1 flex-col gap-2 p-4">
        <div className="flex flex-wrap gap-2">
          <Badge size="sm" tone={participantStatusTones[e.participantStatus]}>
            {participantStatusLabels[e.participantStatus]}
          </Badge>
          <Badge size="sm" tone={statusTones[e.eventStatus]}>
            {statusLabels[e.eventStatus]}
          </Badge>
          {e.participantStatus === 'APPROVED' && !e.onboardingComplete && (
            <Badge size="sm" tone="gold">
              Finish getting ready
            </Badge>
          )}
        </div>
        <h2 className="text-subheading text-ink">{e.eventName}</h2>
        <p className="text-body-sm text-ink-muted">{e.organizationName}</p>
        <p className="mt-auto flex items-center gap-2 text-body-sm text-ink-muted">
          <CalendarDays className="size-4" aria-hidden="true" />
          {e.giftExchangeAt ? formatInZone(e.giftExchangeAt, e.timeZone) : 'Exchange date not set'}
        </p>
      </div>
    </Link>
  )
}
