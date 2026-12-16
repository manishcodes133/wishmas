import { Gift } from 'lucide-react'
import { ProgressBar } from '@/components/feedback/Progress'
import { Card, CardHeader } from '@/components/ui/Card'
import { useGiftProgress } from './hooks'
import { giftStatusLabels } from './labels'

/** Organizers: aggregate gift progress. Never who gives what to whom. */
export function GiftProgressCard({ eventId }: { eventId: string }) {
  const { data } = useGiftProgress(eventId, true)
  if (!data || data.assignments === 0) return null

  return (
    <Card>
      <CardHeader icon={<Gift aria-hidden="true" />} title="Gift progress" description="Totals only. Individual gifts stay private to each Secret Santa." />
      <ProgressBar value={data.purchasedOrLater} max={data.assignments} label={`${data.purchasedOrLater} of ${data.assignments} gifts bought`} size="sm" />
      <ul className="mt-4 grid grid-cols-2 gap-x-4 gap-y-1 text-body-sm sm:grid-cols-4">
        {data.byStatus.map((s) => (
          <li key={s.status} className="flex justify-between gap-2">
            <span className="text-ink-muted">{giftStatusLabels[s.status]}</span>
            <span className="tabular-nums text-ink">{s.count}</span>
          </li>
        ))}
      </ul>
      <p className="mt-3 text-helper text-ink-muted">
        {data.receivedConfirmed} confirmed received · {data.overBudget} estimated above the budget
      </p>
    </Card>
  )
}
