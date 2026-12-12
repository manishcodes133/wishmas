import { Inbox } from 'lucide-react'
import type { ReactNode } from 'react'
import { cn } from '@/lib/cn'

export interface EmptyStateProps {
  title: string
  description?: ReactNode
  icon?: ReactNode
  /** Primary next step, e.g. a ButtonLink to "Create event". */
  action?: ReactNode
  secondaryAction?: ReactNode
  /** "card" adds a dashed container; "plain" for use inside an existing card. */
  variant?: 'card' | 'plain'
  className?: string
}

/** Shown when a list or page has no data yet. Always tell people what to do next. */
export function EmptyState({ title, description, icon, action, secondaryAction, variant = 'card', className }: EmptyStateProps) {
  return (
    <div
      className={cn(
        'flex flex-col items-center px-6 py-12 text-center',
        variant === 'card' && 'rounded-card border border-dashed border-border-strong bg-surface',
        className,
      )}
    >
      <span className="mb-4 flex size-14 items-center justify-center rounded-full bg-secondary-soft text-primary ring-8 ring-primary-soft [&_svg]:size-6">
        {icon ?? <Inbox aria-hidden="true" />}
      </span>
      <h3 className="text-subheading text-ink">{title}</h3>
      {description && <p className="mt-1.5 max-w-sm text-body-sm text-ink-muted">{description}</p>}
      {(action || secondaryAction) && (
        <div className="mt-6 flex flex-wrap items-center justify-center gap-3">
          {action}
          {secondaryAction}
        </div>
      )}
    </div>
  )
}
