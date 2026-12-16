import { AlertTriangle, Building2, CalendarDays, Flag, MailWarning, ShieldCheck, UserPlus, Users } from 'lucide-react'
import { ErrorState } from '@/components/feedback/ErrorState'
import { PageHeader } from '@/components/layout/PageHeader'
import { ButtonLink } from '@/components/ui/Button'
import { StatCard } from '@/components/ui/StatCard'
import { SystemStatusCard } from '@/features/system/components/SystemStatusCard'
import { useAdminOverview } from './hooks'

/** Platform overview: live counts (no personal data) and system status. */
export function AdminOverviewPage() {
  const { data, isPending, isError, error, refetch } = useAdminOverview()
  const v = (n: number | undefined) => (isPending ? undefined : (n ?? null))
  return (
    <>
      <PageHeader
        title="Platform overview"
        description="Health and activity across all organizations."
        actions={
          <ButtonLink to="/admin/moderation" variant="outline" leftIcon={<Flag aria-hidden="true" />}>
            Moderation queue
          </ButtonLink>
        }
      />
      {isError ? (
        <ErrorState title="We couldn’t load the overview" error={error} onRetry={() => void refetch()} />
      ) : (
        <div className="mb-8 grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
          <StatCard
            label="Organizations"
            value={v(data?.organizations)}
            isLoading={isPending}
            description={data ? `${data.suspendedOrganizations} suspended` : undefined}
            icon={<Building2 aria-hidden="true" />}
          />
          <StatCard
            label="Users"
            value={v(data?.users)}
            isLoading={isPending}
            description={data ? `${data.suspendedUsers} suspended` : undefined}
            icon={<Users aria-hidden="true" />}
          />
          <StatCard
            label="Active events"
            value={v(data?.activeEvents)}
            isLoading={isPending}
            description={data ? `${data.events} events in total` : undefined}
            icon={<CalendarDays aria-hidden="true" />}
          />
          <StatCard label="Open reports" value={v(data?.openReports)} isLoading={isPending} icon={<Flag aria-hidden="true" />} />
          <StatCard label="New users (7 days)" value={v(data?.newUsersLast7Days)} isLoading={isPending} icon={<UserPlus aria-hidden="true" />} />
          <StatCard label="New events (7 days)" value={v(data?.newEventsLast7Days)} isLoading={isPending} icon={<CalendarDays aria-hidden="true" />} />
          <StatCard
            label="Failed e-mails (24 h)"
            value={v(data?.failedEmailsLast24Hours)}
            isLoading={isPending}
            icon={data && data.failedEmailsLast24Hours > 0 ? <AlertTriangle aria-hidden="true" /> : <MailWarning aria-hidden="true" />}
          />
          <StatCard label="Platform staff" value={v(data?.staff)} isLoading={isPending} icon={<ShieldCheck aria-hidden="true" />} />
        </div>
      )}
      <div className="max-w-xl">
        <SystemStatusCard />
      </div>
    </>
  )
}
