import { ChartColumn, Gift, MessagesSquare, Users } from 'lucide-react'
import { EmptyState } from '@/components/feedback/EmptyState'
import { PageHeader } from '@/components/layout/PageHeader'
import { Tab, TabList, TabPanel, Tabs } from '@/components/navigation/Tabs'
import { Card, CardHeader } from '@/components/ui/Card'
import { StatCard } from '@/components/ui/StatCard'

const periods = [
  { value: '7d', label: 'Last 7 days' },
  { value: '30d', label: 'Last 30 days' },
  { value: 'season', label: 'This season' },
]

/**
 * Analytics layout: period tabs, KPI row and chart panels. All values are empty until the
 * analytics module exposes aggregated, privacy-preserving metrics.
 */
export function AdminAnalyticsPage() {
  return (
    <>
      <PageHeader title="Analytics" description="Aggregated platform metrics. No individual assignments are ever shown." />
      <Tabs defaultValue="30d" variant="pills">
        <TabList label="Reporting period">
          {periods.map((period) => (
            <Tab key={period.value} value={period.value}>
              {period.label}
            </Tab>
          ))}
        </TabList>
        {periods.map((period) => (
          <TabPanel key={period.value} value={period.value}>
            <div className="grid gap-4 sm:grid-cols-3">
              <StatCard label="New users" value={null} icon={<Users aria-hidden="true" />} />
              <StatCard label="Gifts exchanged" value={null} icon={<Gift aria-hidden="true" />} />
              <StatCard label="Chat messages" value={null} icon={<MessagesSquare aria-hidden="true" />} />
            </div>
            <div className="mt-6 grid gap-6 lg:grid-cols-2">
              {['Event activity', 'Participation funnel'].map((title) => (
                <Card key={title}>
                  <CardHeader title={title} description={period.label} />
                  <EmptyState
                    variant="plain"
                    icon={<ChartColumn aria-hidden="true" />}
                    title="No data yet"
                    description="Charts appear once events are running."
                    className="py-8"
                  />
                </Card>
              ))}
            </div>
          </TabPanel>
        ))}
      </Tabs>
    </>
  )
}
