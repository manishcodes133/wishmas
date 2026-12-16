import { Building2, CalendarDays, Ticket } from 'lucide-react'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { SkeletonList } from '@/components/feedback/Skeleton'
import { PageHeader, Section } from '@/components/layout/PageHeader'
import { ButtonLink } from '@/components/ui/Button'
import { useAuth } from '@/features/auth/authContext'
import { useMyOrganizations } from '@/features/organizations/hooks'
import { useMyEvents } from '@/features/participants/hooks'
import { MyEventCard } from '@/features/participants/MyEventCard'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

/** Participant home: current events first, then a way into organizations or an invitation. */
export function ParticipantHomePage() {
  useDocumentTitle('Home')
  const { user } = useAuth()
  const events = useMyEvents('active', 0)
  const organizations = useMyOrganizations()
  const orgCount = organizations.data?.filter((o) => o.membershipStatus === 'ACTIVE').length

  return (
    <>
      <PageHeader
        title={user ? `Hello, ${user.effectiveName}` : 'Your Wishmas'}
        description="Your events, wishlist and Secret Santa in one place."
        actions={
          <ButtonLink to="/join" variant="outline" leftIcon={<Ticket className="size-4" aria-hidden="true" />}>
            Use an invitation link
          </ButtonLink>
        }
      />

      <Section
        title="Your current events"
        actions={
          events.data && events.data.totalItems > events.data.items.length ? (
            <ButtonLink to="/app/events" variant="ghost" size="sm">
              See all {events.data.totalItems}
            </ButtonLink>
          ) : undefined
        }
      >
        {events.isPending && <SkeletonList rows={2} />}
        {events.isError && <ErrorState title="We couldn’t load your events" error={events.error} onRetry={() => void events.refetch()} />}
        {events.data && events.data.items.length === 0 && (
          <EmptyState
            icon={<CalendarDays aria-hidden="true" />}
            title="You haven’t joined an event yet"
            description={
              orgCount
                ? 'Open one of your organizations to see its events and join one.'
                : 'When an organizer invites you, open the invitation link, or create your own organization.'
            }
            action={
              <ButtonLink to="/app/organizations" leftIcon={<Building2 className="size-4" aria-hidden="true" />}>
                {orgCount ? 'Your organizations' : 'Organizations'}
              </ButtonLink>
            }
          />
        )}
        {events.data && events.data.items.length > 0 && (
          <ul className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
            {events.data.items.slice(0, 6).map((e) => (
              <li key={e.eventId}>
                <MyEventCard event={e} />
              </li>
            ))}
          </ul>
        )}
      </Section>
    </>
  )
}
