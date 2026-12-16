import { CalendarDays } from 'lucide-react'
import { Link, Navigate } from 'react-router'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { SkeletonList } from '@/components/feedback/Skeleton'
import { PageHeader } from '@/components/layout/PageHeader'
import { ButtonLink } from '@/components/ui/Button'
import { useMyEvents } from '@/features/participants/hooks'
import { MyEventCard } from '@/features/participants/MyEventCard'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

/** The event section that a top-level shortcut opens. */
export type EventSection = 'wishlist' | 'chat' | 'gift'

const copy: Record<EventSection, { title: string; description: string }> = {
  wishlist: { title: 'Wishlist', description: 'Each event has its own wishlist. Choose the event.' },
  chat: { title: 'Messages', description: 'Anonymous chats belong to an event. Choose the event.' },
  gift: { title: 'Gifts', description: 'Gifts are tracked per event. Choose the event.' },
}

/**
 * Wishlists, chats and gifts all belong to one event. With one confirmed current event this opens that
 * section directly; with several it lets the person choose.
 */
export function EventShortcutPage({ section }: { section: EventSection }) {
  const { title, description } = copy[section]
  useDocumentTitle(title)
  const { data, isPending, isError, error, refetch } = useMyEvents('active', 0)
  const confirmed = data?.items.filter((e) => e.participantStatus === 'APPROVED') ?? []

  if (data && confirmed.length === 1 && data.totalItems === data.items.length) {
    return <Navigate replace to={`/app/events/${confirmed[0]!.eventId}/${section}`} />
  }

  return (
    <>
      <PageHeader title={title} description={description} />
      {isPending && <SkeletonList rows={2} />}
      {isError && <ErrorState title="We couldn’t load your events" error={error} onRetry={() => void refetch()} />}
      {data && confirmed.length === 0 && (
        <EmptyState
          icon={<CalendarDays aria-hidden="true" />}
          title="No confirmed events"
          description="Once an organizer confirms your place in an event, its section appears here."
          action={<ButtonLink to="/app/events">My events</ButtonLink>}
        />
      )}
      {confirmed.length > 0 && (
        <ul className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
          {confirmed.map((e) => (
            <li key={e.eventId}>
              <MyEventCard event={e} to={`/app/events/${e.eventId}/${section}`} />
            </li>
          ))}
        </ul>
      )}
      {data && data.totalItems > data.items.length && (
        <p className="mt-5 text-body-sm text-ink-muted">
          Showing your latest events. Older ones are in <Link to="/app/events" className="font-medium text-primary underline-offset-2 hover:underline">My events</Link>.
        </p>
      )}
    </>
  )
}
