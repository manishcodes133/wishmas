import { CalendarDays, Settings2, Users, Wallet } from 'lucide-react'
import type { ReactNode } from 'react'
import { Card, CardHeader } from '@/components/ui/Card'
import { ParticipationPanel } from '@/features/participants/ParticipationPanel'
import { useCurrentEvent } from './useCurrentEvent'
import { formatBudget, formatInZone } from './labels'
import { useMyParticipation } from '@/features/participants/hooks'
import { AnnouncementBanner } from '@/features/wall/AnnouncementBanner'

function Rows({ items }: { items: [string, ReactNode][] }) {
  return (
    <dl className="grid gap-x-4 gap-y-2 sm:grid-cols-[11rem_1fr]">
      {items.map(([label, value]) => (
        <div key={label} className="contents">
          <dt className="text-body-sm text-ink-muted">{label}</dt>
          <dd className="break-words text-body-sm text-ink">{value}</dd>
        </div>
      ))}
    </dl>
  )
}

const yesNo = (value: boolean) => (value ? 'Yes' : 'No')

/** Everything about the event, read-only. Dates are shown in the event's own time zone. */
export function EventOverviewPage() {
  const event = useCurrentEvent()
  const at = (iso: string | null) => formatInZone(iso, event.timeZone)
  const r = event.registration
  const { data: mine } = useMyParticipation(event.status !== 'DRAFT' ? event.id : undefined)
  const wallVisible =
    event.participation.wallEnabled && event.status !== 'DRAFT' && (event.permissions.isOrganizer || mine?.participant?.status === 'APPROVED')

  return (
    <div className="grid gap-5 lg:grid-cols-2">
      {wallVisible && (
        <div className="lg:col-span-2">
          <AnnouncementBanner eventId={event.id} enabled={wallVisible} />
        </div>
      )}
      <div className="lg:col-span-2">
        <ParticipationPanel event={event} />
      </div>
      {(event.description || event.customMessage) && (
        <Card className="lg:col-span-2">
          {event.description && <p className="whitespace-pre-line text-body text-ink">{event.description}</p>}
          {event.customMessage && (
            <blockquote className="mt-4 border-l-2 border-gold-300 pl-4 text-body-sm italic text-ink-muted first:mt-0 whitespace-pre-line">{event.customMessage}</blockquote>
          )}
        </Card>
      )}

      <Card>
        <CardHeader icon={<CalendarDays aria-hidden="true" />} title="Key dates" description={`In ${event.timeZone.replaceAll('_', ' ')}`} />
        <Rows
          items={[
            ['Registration opens', at(r.opensAt)],
            ['Registration closes', at(r.closesAt)],
            ['Matching', at(event.schedule.matchingScheduledAt)],
            ['Buy gifts by', at(event.schedule.giftPurchaseDeadline)],
            ['Gift exchange', at(event.schedule.giftExchangeAt)],
            ['Reveal', at(event.schedule.revealScheduledAt)],
          ]}
        />
      </Card>

      <Card>
        <CardHeader icon={<Wallet aria-hidden="true" />} title="Budget" />
        <p className="text-heading text-ink">{formatBudget(event.budget)}</p>
      </Card>

      <Card>
        <CardHeader icon={<Users aria-hidden="true" />} title="Registration" />
        <Rows
          items={[
            ['Taking part', String(event.participantCount ?? 0)],
            ['Limit', r.participantLimit ? String(r.participantLimit) : 'No limit'],
            ['Minimum', String(r.minimumParticipants)],
            ['Self sign-up', yesNo(r.allowSelfRegistration)],
            ['Organizer approval', yesNo(r.requireOrganizerApproval)],
            ['Late registration', yesNo(r.allowLateRegistration)],
            ['Members may withdraw', yesNo(r.allowMemberWithdrawal)],
          ]}
        />
      </Card>

      <Card>
        <CardHeader icon={<Settings2 aria-hidden="true" />} title="Participation" />
        <Rows
          items={[
            ['Wishlist required', yesNo(event.participation.requireWishlist)],
            ['Anonymous chat', yesNo(event.participation.allowAnonymousChat)],
            ['Wishlist changes after matching', yesNo(event.participation.allowWishlistUpdatesAfterMatching)],
            ['Christmas Wall', event.participation.wallEnabled ? (event.participation.allowAnonymousWallPosts ? 'On, anonymous posts allowed' : 'On') : 'Off'],
            ['Created by', event.createdBy],
            ...(event.publishedAt ? ([['Published', at(event.publishedAt)]] as [string, ReactNode][]) : []),
            ...(event.cancelledAt ? ([['Cancelled', at(event.cancelledAt)]] as [string, ReactNode][]) : []),
          ]}
        />
      </Card>
    </div>
  )
}
