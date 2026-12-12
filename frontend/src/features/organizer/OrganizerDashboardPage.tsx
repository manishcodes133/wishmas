import { CalendarDays, CalendarPlus, Mail, Users } from 'lucide-react'
import { EmptyState } from '@/components/feedback/EmptyState'
import { PageHeader, Section } from '@/components/layout/PageHeader'
import { ButtonLink } from '@/components/ui/Button'
import { StatCard } from '@/components/ui/StatCard'

/**
 * Organizer dashboard layout: KPI row + events section. Values are `null` (rendered as "—") until
 * the organizations/events modules provide real figures.
 */
export function OrganizerDashboardPage() {
  return (
    <>
      <PageHeader
        title="Organizer dashboard"
        description="Plan exchanges, invite members and keep every event on schedule."
        actions={
          <ButtonLink to="/organizer/events/new" leftIcon={<CalendarPlus className="size-4" aria-hidden="true" />}>
            Create event
          </ButtonLink>
        }
      />
      <div className="mb-10 grid gap-4 sm:grid-cols-3">
        <StatCard label="Active events" value={null} icon={<CalendarDays aria-hidden="true" />} />
        <StatCard label="Members" value={null} icon={<Users aria-hidden="true" />} />
        <StatCard label="Pending invitations" value={null} icon={<Mail aria-hidden="true" />} />
      </div>
      <Section title="Events" description="Exchanges run by your organization.">
        <EmptyState
          icon={<CalendarPlus aria-hidden="true" />}
          title="No events yet"
          description="Create your first gift exchange to set dates, a budget and invite participants."
          action={<ButtonLink to="/organizer/events/new">Create your first event</ButtonLink>}
        />
      </Section>
    </>
  )
}
