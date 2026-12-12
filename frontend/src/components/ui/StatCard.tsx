import type { ReactNode } from 'react'
import { cn } from '@/lib/cn'
import { Card } from './Card'
import { Skeleton } from '@/components/feedback/Skeleton'

export interface StatCardProps {
  label: string
  /** Real value from the API. `null` renders an em dash ("no data"), never an invented number. */
  value: ReactNode | null
  icon?: ReactNode
  description?: ReactNode
  isLoading?: boolean
  className?: string
}

/** Metric tile for organizer dashboards and admin analytics. */
export function StatCard({ label, value, icon, description, isLoading, className }: StatCardProps) {
  return (
    <Card className={cn('flex flex-col gap-3', className)}>
      <div className="flex items-center justify-between gap-3">
        <p className="text-label text-ink-muted">{label}</p>
        {icon && <span className="text-secondary [&_svg]:size-5">{icon}</span>}
      </div>
      {isLoading ? (
        <Skeleton className="h-9 w-24" />
      ) : (
        <p className="text-title tabular-nums text-ink">{value ?? <span className="text-ink-subtle">—</span>}</p>
      )}
      {description && <p className="text-helper text-ink-muted">{description}</p>}
    </Card>
  )
}
