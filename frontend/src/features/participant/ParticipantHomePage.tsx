import { CalendarDays, Ticket } from 'lucide-react'
import { EmptyState } from '@/components/feedback/EmptyState'
import { PageHeader } from '@/components/layout/PageHeader'
import { ButtonLink } from '@/components/ui/Button'

/** Participant home. Event cards and deadlines arrive with the events and participants modules. */
export function ParticipantHomePage() {
  return (
    <>
      <PageHeader eyebrow="Season’s greetings" title="Your Wishmas" description="Your events, wishlist and Secret Santa in one place." />
      <EmptyState
        icon={<CalendarDays aria-hidden="true" />}
        title="You haven’t joined an event yet"
        description="When an organizer invites you, the event will appear here with your deadlines and Secret Santa."
        action={
          <ButtonLink to="/join" leftIcon={<Ticket className="size-4" aria-hidden="true" />}>
            Join an event
          </ButtonLink>
        }
      />
    </>
  )
}
