import { Building2, CalendarDays, CalendarRange, Users } from 'lucide-react'
import { useState } from 'react'
import { ErrorState } from '@/components/feedback/ErrorState'
import { SkeletonCard } from '@/components/feedback/Skeleton'
import { PageHeader } from '@/components/layout/PageHeader'
import { Card, CardHeader } from '@/components/ui/Card'
import { StatCard } from '@/components/ui/StatCard'
import { cn } from '@/lib/cn'
import { statusLabels } from '@/features/events/labels'
import type { EventStatus } from '@/features/events/types'
import { usePlatformAnalytics } from './hooks'
import { TrendChart, type TrendMetric } from './TrendChart'

const periods = [7, 30, 90]
const metrics: { value: TrendMetric; label: string; group: 'growth' | 'activity' }[] = [
  { value: 'newUsers', label: 'New users', group: 'growth' },
  { value: 'registrations', label: 'Event registrations', group: 'growth' },
  { value: 'newEvents', label: 'New events', group: 'growth' },
  { value: 'newOrganizations', label: 'New organizations', group: 'growth' },
  { value: 'chatMessages', label: 'Chat messages', group: 'activity' },
  { value: 'wallPosts', label: 'Wall posts', group: 'activity' },
  { value: 'cardsSent', label: 'Greeting cards', group: 'activity' },
]

/** Platform analytics: totals and daily counts. Aggregates only: no names, contents or pairs. */
export function AdminAnalyticsPage() {
  const [days, setDays] = useState(30)
  const [growth, setGrowth] = useState<TrendMetric>('newUsers')
  const [activity, setActivity] = useState<TrendMetric>('chatMessages')
  const { data, isPending, isError, error, refetch } = usePlatformAnalytics(days)

  return (
    <>
      <PageHeader
        title="Analytics"
        description="Aggregated platform metrics (UTC days). No individual assignments, wishlists or messages are ever shown."
        actions={<Pills label="Reporting period" options={periods.map((d) => ({ value: d, label: `${d} days` }))} value={days} onChange={setDays} />}
      />
      {isError ? (
        <ErrorState title="We couldn’t load analytics" error={error} onRetry={() => void refetch()} />
      ) : (
        <>
          <div className="mb-6 grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
            <StatCard label="Organizations" value={data?.organizations} isLoading={isPending} icon={<Building2 aria-hidden="true" />} />
            <StatCard label="Users" value={data?.users} isLoading={isPending} icon={<Users aria-hidden="true" />} />
            <StatCard label="Events" value={data?.events} isLoading={isPending} icon={<CalendarRange aria-hidden="true" />} />
            <StatCard label="Active events" value={data?.activeEvents} isLoading={isPending} icon={<CalendarDays aria-hidden="true" />} />
          </div>
          {isPending ? (
            <div className="grid gap-6 lg:grid-cols-2">
              <SkeletonCard />
              <SkeletonCard />
            </div>
          ) : (
            <div className="grid gap-6 lg:grid-cols-2">
              {(['growth', 'activity'] as const).map((group) => {
                const value = group === 'growth' ? growth : activity
                const set = group === 'growth' ? setGrowth : setActivity
                const options = metrics.filter((m) => m.group === group)
                return (
                  <Card key={group}>
                    <CardHeader title={group === 'growth' ? 'Registration trends' : 'Platform activity'} description={`Per day, last ${data.days} days`} />
                    <div className="mt-3">
                      <Pills label="Metric" options={options.map((m) => ({ value: m.value, label: m.label }))} value={value} onChange={set} />
                    </div>
                    <div className="mt-4">
                      <TrendChart points={data.trend} metric={value} label={options.find((m) => m.value === value)!.label} />
                    </div>
                  </Card>
                )
              })}
              <Card className="lg:col-span-2">
                <CardHeader title="Events by stage" description="All time" />
                <ul className="mt-4 grid gap-2 sm:grid-cols-3 lg:grid-cols-5">
                  {Object.entries(data.eventsByStatus).length === 0 ? (
                    <li className="text-body-sm text-ink-muted">No events yet.</li>
                  ) : (
                    Object.entries(data.eventsByStatus).map(([status, count]) => (
                      <li key={status} className="flex items-baseline justify-between rounded-control border border-border px-3 py-2">
                        <span className="text-body-sm text-ink-muted">{statusLabels[status as EventStatus] ?? status}</span>
                        <span className="font-display text-subheading tabular-nums text-ink">{count}</span>
                      </li>
                    ))
                  )}
                </ul>
              </Card>
            </div>
          )}
        </>
      )}
    </>
  )
}

function Pills<T extends string | number>({ label, options, value, onChange }: { label: string; options: { value: T; label: string }[]; value: T; onChange: (v: T) => void }) {
  return (
    <div role="group" aria-label={label} className="flex flex-wrap gap-2">
      {options.map((o) => (
        <button
          key={String(o.value)}
          type="button"
          aria-pressed={value === o.value}
          onClick={() => onChange(o.value)}
          className={cn(
            'rounded-full border px-3 py-1 text-label transition-colors',
            value === o.value ? 'border-primary bg-primary-soft text-primary-ink' : 'border-border text-ink-muted hover:bg-surface-muted',
          )}
        >
          {o.label}
        </button>
      ))}
    </div>
  )
}
