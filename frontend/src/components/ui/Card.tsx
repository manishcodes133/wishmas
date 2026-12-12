import type { HTMLAttributes, ReactNode } from 'react'
import { cn } from '@/lib/cn'

export type CardVariant = 'default' | 'muted' | 'outline' | 'festive' | 'inverse'

const variants: Record<CardVariant, string> = {
  default: 'border border-border bg-surface shadow-card',
  muted: 'bg-surface-muted',
  outline: 'border border-border-strong bg-transparent',
  // Subtle gold edge for highlighted, celebratory content (assignment, reveal).
  festive: 'border border-gold-300 bg-surface shadow-glow-gold',
  inverse: 'bg-surface-inverse text-ink-inverse',
}

export interface CardProps extends HTMLAttributes<HTMLDivElement> {
  variant?: CardVariant
  /** Hover lift for clickable cards. Put the link/button inside; the card is not focusable itself. */
  interactive?: boolean
  padding?: 'none' | 'sm' | 'md' | 'lg'
}

const paddings = { none: '', sm: 'p-4', md: 'p-5 sm:p-6', lg: 'p-6 sm:p-8' }

export function Card({ variant = 'default', interactive, padding = 'md', className, ...props }: CardProps) {
  return (
    <div
      className={cn(
        'relative rounded-card',
        variants[variant],
        paddings[padding],
        interactive &&
          'transition-[transform,box-shadow,border-color] duration-200 ease-festive hover:-translate-y-0.5 hover:border-green-200 hover:shadow-raised focus-within:shadow-raised',
        className,
      )}
      {...props}
    />
  )
}

export function CardHeader({
  title,
  description,
  action,
  icon,
  className,
}: {
  title: ReactNode
  description?: ReactNode
  action?: ReactNode
  icon?: ReactNode
  className?: string
}) {
  return (
    <div className={cn('mb-4 flex items-start gap-3', className)}>
      {icon && (
        <span className="flex size-10 shrink-0 items-center justify-center rounded-control bg-secondary-soft text-primary [&_svg]:size-5">
          {icon}
        </span>
      )}
      <div className="min-w-0 flex-1">
        <h3 className="text-subheading text-ink">{title}</h3>
        {description && <p className="mt-0.5 text-body-sm text-ink-muted">{description}</p>}
      </div>
      {action && <div className="shrink-0">{action}</div>}
    </div>
  )
}

export function CardFooter({ className, ...props }: HTMLAttributes<HTMLDivElement>) {
  return <div className={cn('mt-5 flex flex-wrap items-center justify-end gap-2 border-t border-border pt-4', className)} {...props} />
}
