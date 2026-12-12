import { Building2, CalendarDays, Flag, Users } from 'lucide-react'
import { PageHeader } from '@/components/layout/PageHeader'
import { StatCard } from '@/components/ui/StatCard'
import { SystemStatusCard } from '@/features/system/components/SystemStatusCard'

/** Platform admin overview: KPI row (filled by the analytics module) and live system status. */
export function AdminOverviewPage() {
  return (
    <>
      <PageHeader title="Platform overview" description="Health and activity across all organizations." />
      <div className="mb-8 grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard label="Organizations" value={null} icon={<Building2 aria-hidden="true" />} />
        <StatCard label="Users" value={null} icon={<Users aria-hidden="true" />} />
        <StatCard label="Active events" value={null} icon={<CalendarDays aria-hidden="true" />} />
        <StatCard label="Open reports" value={null} icon={<Flag aria-hidden="true" />} />
      </div>
      <div className="max-w-xl">
        <SystemStatusCard />
      </div>
    </>
  )
}
