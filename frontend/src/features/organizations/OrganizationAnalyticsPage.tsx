import { useQuery } from '@tanstack/react-query'
import { CalendarDays, CheckCircle2, Users } from 'lucide-react'
import { useParams } from 'react-router'
import { EmptyState } from '@/components/feedback/EmptyState'
import { ErrorState } from '@/components/feedback/ErrorState'
import { ProgressBar } from '@/components/feedback/Progress'
import { SkeletonCard } from '@/components/feedback/Skeleton'
import { Badge } from '@/components/ui/Badge'
import { Card, CardHeader } from '@/components/ui/Card'
import { StatCard } from '@/components/ui/StatCard'
import { Table, TableBody, TableCell, TableHead, TableHeaderCell, TableRow } from '@/components/ui/Table'
import { statusLabels, statusTones } from '@/features/events/labels'
import type { EventStatus } from '@/features/events/types'
import { apiClient } from '@/services/apiClient'
import { useOrganization } from './hooks'

interface Rate {
  done: number
  total: number
}

interface OrganizationAnalytics {
  organizationId: string
  events: number
  eventsByStatus: Record<string, number>
  participants: number
  registrations: number
  registrationCompletion: Rate
  wishlistCompletion: Rate
  matchingCompletion: Rate
  giftProgress: { assignments: number; notStarted: number; planning: number; purchased: number; delivered: number; exchanged: number }
  eventCompletion: Rate
  perEvent: {
    eventId: string
    name: string
    status: string
    approved: number
    pending: number
    wishlistsCompleted: number
    matched: boolean
    assignments: number
    giftsDelivered: number
  }[]
}

const pct = (r: Rate) => (r.total === 0 ? 0 : Math.round((r.done / r.total) * 100))

/** Owners and admins: aggregate statistics for the organization. Counts only, no names or pairs. */
export function OrganizationAnalyticsPage() {
  const { organizationId = '' } = useParams()
  const { data: org } = useOrganization(organizationId)
  const { data, isPending, isError, error, refetch } = useQuery({
    queryKey: ['organizations', organizationId, 'analytics'],
    queryFn: async () => (await apiClient.get<OrganizationAnalytics>(`/api/v1/organizations/${organizationId}/analytics`)).data,
    enabled: !!org?.permissions.canManageMembers,
    retry: false,
  })

  if (!org) return null
  if (!org.permissions.canManageMembers) {
    return <EmptyState title="Analytics are for owners and admins" description="Ask an owner or admin of this organization if you need these figures." />
  }
  if (isPending) {
    return (
      <div className="grid gap-4 sm:grid-cols-3">
        <SkeletonCard />
        <SkeletonCard />
        <SkeletonCard />
      </div>
    )
  }
  if (isError) return <ErrorState title="We couldn’t load analytics" error={error} onRetry={() => void refetch()} />
  if (data.events === 0) {
    return <EmptyState icon={<CalendarDays aria-hidden="true" />} title="No events yet" description="Figures appear here once your organization runs an event." />
  }

  const g = data.giftProgress
  const rates: { label: string; rate: Rate; hint: string }[] = [
    { label: 'Registration completion', rate: data.registrationCompletion, hint: 'approved of approved + waiting for approval' },
    { label: 'Wishlist completion', rate: data.wishlistCompletion, hint: 'approved participants with a completed wishlist' },
    { label: 'Matching completion', rate: data.matchingCompletion, hint: 'events drawn of those past registration' },
    { label: 'Event completion', rate: data.eventCompletion, hint: 'revealed of published events' },
  ]

  return (
    <div className="flex flex-col gap-6">
      <div className="grid gap-4 sm:grid-cols-3">
        <StatCard label="Events" value={data.events} icon={<CalendarDays aria-hidden="true" />} />
        <StatCard label="Participants" value={data.participants} description="different people approved in any event" icon={<Users aria-hidden="true" />} />
        <StatCard label="Registrations" value={data.registrations} description="all sign-ups, including withdrawn" icon={<CheckCircle2 aria-hidden="true" />} />
      </div>

      <div className="grid gap-6 lg:grid-cols-2">
        <Card>
          <CardHeader title="Progress" description="Across all your events" />
          <ul className="mt-4 flex flex-col gap-4">
            {rates.map((r) => (
              <li key={r.label}>
                <div className="mb-1 flex items-baseline justify-between gap-3 text-body-sm">
                  <span className="text-ink">{r.label}</span>
                  <span className="tabular-nums text-ink-muted">
                    {r.rate.done} of {r.rate.total} · {pct(r.rate)}%
                  </span>
                </div>
                <ProgressBar value={pct(r.rate)} label={`${r.label}: ${pct(r.rate)}%`} />
                <p className="mt-1 text-caption text-ink-muted">{r.hint}</p>
              </li>
            ))}
          </ul>
        </Card>
        <Card>
          <CardHeader title="Gift preparation" description={`${g.assignments} gifts to prepare in current draws`} />
          {g.assignments === 0 ? (
            <p className="mt-4 text-body-sm text-ink-muted">No names have been drawn yet.</p>
          ) : (
            <ul className="mt-4 flex flex-col gap-3">
              {[
                { label: 'Not started', n: g.notStarted },
                { label: 'Planning or chosen', n: g.planning },
                { label: 'Bought or on its way', n: g.purchased },
                { label: 'Delivered', n: g.delivered },
                { label: 'Exchanged', n: g.exchanged },
              ].map((s) => (
                <li key={s.label}>
                  <div className="mb-1 flex justify-between text-body-sm">
                    <span className="text-ink">{s.label}</span>
                    <span className="tabular-nums text-ink-muted">{s.n}</span>
                  </div>
                  <ProgressBar value={Math.round((s.n / g.assignments) * 100)} label={`${s.label}: ${s.n} of ${g.assignments}`} />
                </li>
              ))}
            </ul>
          )}
        </Card>
      </div>

      {data.perEvent.length > 0 && (
        <Table caption="By event (latest 50)">
          <TableHead>
            <TableRow>
              <TableHeaderCell>Event</TableHeaderCell>
              <TableHeaderCell>Stage</TableHeaderCell>
              <TableHeaderCell>Approved</TableHeaderCell>
              <TableHeaderCell>Waiting</TableHeaderCell>
              <TableHeaderCell>Wishlists done</TableHeaderCell>
              <TableHeaderCell>Drawn</TableHeaderCell>
              <TableHeaderCell>Gifts delivered</TableHeaderCell>
            </TableRow>
          </TableHead>
          <TableBody>
            {data.perEvent.map((e) => (
              <TableRow key={e.eventId}>
                <TableCell className="font-medium text-ink">{e.name}</TableCell>
                <TableCell>
                  <Badge tone={statusTones[e.status as EventStatus] ?? 'neutral'}>{statusLabels[e.status as EventStatus] ?? e.status}</Badge>
                </TableCell>
                <TableCell className="tabular-nums">{e.approved}</TableCell>
                <TableCell className="tabular-nums">{e.pending}</TableCell>
                <TableCell className="tabular-nums">
                  {e.wishlistsCompleted} of {e.approved}
                </TableCell>
                <TableCell>{e.matched ? 'Yes' : 'No'}</TableCell>
                <TableCell className="tabular-nums">{e.matched ? `${e.giftsDelivered} of ${e.assignments}` : '—'}</TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      )}
    </div>
  )
}
