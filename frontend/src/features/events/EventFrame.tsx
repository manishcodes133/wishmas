import { NavLink, Outlet, useParams } from 'react-router'
import { Alert } from '@/components/feedback/Alert'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { Skeleton } from '@/components/feedback/Skeleton'
import { PageHeader } from '@/components/layout/PageHeader'
import { Badge } from '@/components/ui/Badge'
import { ButtonLink } from '@/components/ui/Button'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'
import { cn } from '@/lib/cn'
import { ApiClientError } from '@/services/apiClient'
import { EventActions } from './EventActions'
import { EventCover } from './EventCover'
import { useConversations } from '@/features/chat/hooks'
import { useMyParticipation } from '@/features/participants/hooks'
import { useEvent } from './hooks'
import { statusLabels, statusTones, typeLabels } from './labels'
import { useActivities } from '@/features/games/hooks'

const tab = 'inline-flex h-11 items-center border-b-2 px-1 text-label transition-colors focus-visible:outline-2 focus-visible:outline-focus'

/** Header, lifecycle actions and sub-navigation for one event. Pages render inside via <Outlet />. */
export function EventFrame() {
  const { eventId } = useParams()
  const { data: event, isPending, isError, error, refetch } = useEvent(eventId)
  const { data: mine } = useMyParticipation(event && event.status !== 'DRAFT' ? event.id : undefined)
  const chatEnabled =
    !!event?.participation.allowAnonymousChat &&
    mine?.participant?.status === 'APPROVED' &&
    (event.status === 'ACTIVE' || event.status === 'REVEAL_PENDING' || event.status === 'COMPLETED')
  const { data: chats } = useConversations(event?.id ?? '', chatEnabled)
  const chatUnread = chats?.reduce((sum, c) => sum + c.unread, 0) ?? 0
  const activitiesVisible = !!event && event.status !== 'DRAFT' && (event.permissions.isOrganizer || mine?.participant?.status === 'APPROVED')
  const { data: activities } = useActivities(event?.id ?? '', activitiesVisible)
  const enabledActivities = activities?.activities.filter((a) => a.settings.enabled) ?? []
  const cardsEnabled = enabledActivities.some((a) => a.settings.activity === 'GREETING_CARDS')
  const gamesEnabled = enabledActivities.some((a) => a.settings.activity !== 'GREETING_CARDS')
  const unreadCards = enabledActivities.find((a) => a.settings.activity === 'GREETING_CARDS')?.progress?.unreadCards ?? 0
  useDocumentTitle(event?.name ?? 'Event')

  if (isPending) {
    return (
      <div aria-busy="true" className="flex flex-col gap-4">
        <Skeleton className="h-36 w-full" />
        <Skeleton className="h-10 w-72" />
        <Skeleton className="h-48 w-full" />
      </div>
    )
  }

  if (isError) {
    const status = error instanceof ApiClientError ? error.status : 0
    if (status === 404 || status === 403) {
      return (
        <EmptyState
          title={status === 404 ? 'Event not found' : 'You don’t have access right now'}
          description={
            status === 404
              ? 'It may not exist, or you may not have access to it. Events are only visible to members of their organization.'
              : 'Your membership of this event’s organization is suspended.'
          }
          action={<ButtonLink to="/app/organizations">Back to your organizations</ButtonLink>}
        />
      )
    }
    return <ErrorState title="We couldn’t load this event" error={error} onRetry={() => void refetch()} />
  }

  const base = `/app/events/${event.id}`
  const approved = mine?.participant?.status === 'APPROVED'
  const matchedStage = event.status === 'ACTIVE' || event.status === 'REVEAL_PENDING' || event.status === 'COMPLETED'
  const links = [
    { to: base, label: 'Overview', end: true, show: true },
    { to: `${base}/dashboard`, label: 'Dashboard', end: false, show: true },
    { to: `${base}/my-santa`, label: 'My Secret Santa', end: false, show: approved && matchedStage },
    { to: `${base}/gift`, label: 'My gift', end: false, show: approved && matchedStage },
    { to: `${base}/chat`, label: chatUnread > 0 ? `Chat (${chatUnread})` : 'Chat', end: false, show: chatEnabled },
    {
      to: `${base}/wall`,
      label: 'Christmas Wall',
      end: false,
      show: event.participation.wallEnabled && event.status !== 'DRAFT' && (event.permissions.isOrganizer || approved),
    },
    { to: `${base}/games`, label: 'Games', end: false, show: activitiesVisible && (gamesEnabled || event.permissions.isOrganizer) },
    { to: `${base}/cards`, label: unreadCards > 0 ? `Cards (${unreadCards})` : 'Cards', end: false, show: activitiesVisible && cardsEnabled },
    {
      to: `${base}/reveal`,
      label: event.status === 'COMPLETED' ? 'Reveal' : 'Guess & reveal',
      end: false,
      show: (matchedStage && approved) || (event.permissions.isOrganizer && event.status !== 'CANCELLED'),
    },
    { to: `${base}/wishlist`, label: 'My wishlist', end: false, show: approved },
    {
      to: `${base}/participants`,
      label: 'Participants',
      end: false,
      show: event.permissions.isOrganizer || mine?.participant?.status === 'APPROVED',
    },
    {
      to: `${base}/matching`,
      label: 'Matching',
      end: false,
      show: event.permissions.isOrganizer && event.status !== 'DRAFT' && event.status !== 'CANCELLED',
    },
    { to: `${base}/settings`, label: 'Settings', end: false, show: event.permissions.isOrganizer },
  ].filter((link) => link.show)

  return (
    <>
      <PageHeader
        title={event.name}
        breadcrumbs={[
          { label: 'Organizations', to: '/app/organizations' },
          { label: event.organizationName, to: `/app/organizations/${event.organizationId}` },
          { label: 'Events', to: `/app/organizations/${event.organizationId}/events` },
          { label: event.name },
        ]}
        actions={<EventActions event={event} />}
      />
      <div className="-mt-2 mb-5 flex flex-wrap items-center gap-2">
        <Badge tone={statusTones[event.status]}>{statusLabels[event.status]}</Badge>
        <Badge>{typeLabels[event.eventType]}</Badge>
        <Badge tone="neutral">{event.timeZone.replaceAll('_', ' ')}</Badge>
      </div>

      <div className="overflow-hidden rounded-card border border-border">
        <EventCover src={event.coverImageUrl} type={event.eventType} className="h-36 sm:h-44" />
      </div>

      {event.status === 'CANCELLED' && (
        <Alert tone="danger" className="mt-5" title="This event was cancelled">
          {event.cancellationReason}
        </Alert>
      )}
      {event.status === 'DRAFT' && (
        <Alert tone="info" className="mt-5" title="Draft">
          Only owners and admins can see this event until it is published.
        </Alert>
      )}

      <nav aria-label={`${event.name} sections`} className="mt-6 flex gap-6 overflow-x-auto border-b border-border">
        {links.map((link) => (
          <NavLink
            key={link.to}
            to={link.to}
            end={link.end}
            className={({ isActive }) => cn(tab, isActive ? 'border-primary text-primary' : 'border-transparent text-ink-muted hover:text-ink')}
          >
            {link.label}
          </NavLink>
        ))}
      </nav>

      <div className="mt-6 sm:mt-8">
        <Outlet context={event} />
      </div>
    </>
  )
}
